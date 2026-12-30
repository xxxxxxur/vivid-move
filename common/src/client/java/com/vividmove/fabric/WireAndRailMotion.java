package com.vividmove.fabric;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** Replaces the static cutout only while its rail or wire moves. Never alters world collision. */
final class WireAndRailMotion {
    private static final ResourceLocation STRING = ResourceLocation.withDefaultNamespace("textures/block/tripwire.png");
    private static final Map<BlockPos, RailTurn> TURNS = new HashMap<>();
    private static final Map<BlockPos, Wave> WAVES = new HashMap<>();
    private static final Map<BlockPos, Pulse> SOURCES = new HashMap<>();
    private static final Map<BlockPos, Integer> RESTORING = new HashMap<>();
    // Only published snapshots are inspected by asynchronous chunk builders.
    private static volatile LongOpenHashSet hidden = new LongOpenHashSet();

    private WireAndRailMotion() {}

    enum Pulse { CONNECT, RELEASE, PRESS, SHEARS, SNAP }
    private record Wave(Pulse pulse, int start, BlockPos source, Direction axis, int lo, int hi) {}

    static boolean idle() {
        return TURNS.isEmpty() && WAVES.isEmpty();
    }

    static void clear() {
        TURNS.clear();
        WAVES.clear();
        SOURCES.clear();
        RESTORING.clear();
        hidden = new LongOpenHashSet();
    }

    static boolean hidden(int x, int y, int z) {
        LongOpenHashSet view = hidden;
        return !view.isEmpty() && view.contains(BlockPos.asLong(x, y, z));
    }

    static void changed(BlockPos pos, BlockState before, BlockState after, int tick) {
        float rail = VividMoveClientConfig.railSwitchStrength();
        if (rail > 0 && before.is(Blocks.RAIL) && after.is(Blocks.RAIL)
                && (TURNS.size() < 64 || TURNS.containsKey(pos))) {
            var turn = RailTurn.create(before.getValue(RailBlock.SHAPE), after.getValue(RailBlock.SHAPE),
                    tick, TURNS.get(pos), rail);
            if (turn != null) {
                TURNS.put(pos.immutable(), turn);
                RESTORING.remove(pos);
            }
        }
        if (VividMoveClientConfig.tripwireTensionStrength() <= 0 || SOURCES.size() >= 128) return;
        boolean oldWire = before.is(Blocks.TRIPWIRE);
        boolean newWire = after.is(Blocks.TRIPWIRE);
        boolean wasTaut = oldWire && before.getValue(TripWireBlock.ATTACHED);
        boolean taut = newWire && after.getValue(TripWireBlock.ATTACHED);
        if (oldWire && !newWire && (wasTaut || SOURCES.containsKey(pos) || WAVES.containsKey(pos))) {
            Minecraft client = Minecraft.getInstance();
            boolean sheared = before.getValue(TripWireBlock.DISARMED);
            // The server can remove the string before sending its intermediate disarmed state.
            if (client.player != null && client.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(pos)
                    && client.player.getMainHandItem().is(Items.SHEARS)) sheared = true;
            SOURCES.put(pos.immutable(), sheared ? Pulse.SHEARS : Pulse.SNAP);
        } else if (taut != wasTaut) {
            SOURCES.putIfAbsent(pos.immutable(), taut ? Pulse.CONNECT : Pulse.RELEASE);
        } else if (taut && before.getValue(TripWireBlock.POWERED) != after.getValue(TripWireBlock.POWERED)) {
            SOURCES.put(pos.immutable(), after.getValue(TripWireBlock.POWERED) ? Pulse.PRESS : Pulse.RELEASE);
        } else if (before.is(Blocks.TRIPWIRE_HOOK) && before.getValue(TripWireHookBlock.ATTACHED)
                && !after.is(Blocks.TRIPWIRE_HOOK)) {
            SOURCES.put(pos.immutable(), Pulse.SNAP);
        }
    }

    static void tick(Minecraft client, int tick) {
        if (idle() && SOURCES.isEmpty() && hidden.isEmpty()) return;
        ClientLevel level = client.level;
        if (VividMoveClientConfig.tripwireTensionStrength() > 0) {
            // One placement may change all 40 attachment flags. Coalesce each line before drawing it.
            for (var entry : SOURCES.entrySet()) {
                spread(level, entry.getKey(), Direction.EAST, entry.getValue(), tick);
                spread(level, entry.getKey(), Direction.SOUTH, entry.getValue(), tick);
            }
        }
        SOURCES.clear();
        TURNS.entrySet().removeIf(entry -> {
            BlockPos pos = entry.getKey();
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(Blocks.RAIL)) return true;
            boolean done = VividMoveClientConfig.railSwitchStrength() <= 0 || entry.getValue().finished(level, pos, tick);
            return done && retired(pos, tick);
        });
        WAVES.entrySet().removeIf(entry -> {
            BlockPos pos = entry.getKey();
            if (!level.hasChunkAt(pos)) return true;
            var state = level.getBlockState(pos);
            if (!state.is(Blocks.TRIPWIRE) && !state.is(Blocks.TRIPWIRE_HOOK)) return true;
            Wave wave = entry.getValue();
            double distance = Math.max(-wave.lo, wave.hi);
            boolean done = tick - wave.start > 8 + distance * .38 || VividMoveClientConfig.tripwireTensionStrength() <= 0;
            return done && retired(pos, tick);
        });
        RESTORING.keySet().removeIf(pos -> !TURNS.containsKey(pos) && !WAVES.containsKey(pos));
        var next = new LongOpenHashSet();
        for (BlockPos pos : TURNS.keySet()) if (!RESTORING.containsKey(pos)) next.add(pos.asLong());
        for (BlockPos pos : WAVES.keySet()) if (!RESTORING.containsKey(pos)) next.add(pos.asLong());
        LongOpenHashSet old = hidden;
        if (next.equals(old)) return;
        hidden = next;
        var dirty = new LongOpenHashSet();
        for (long key : old) if (!next.contains(key)) dirty.add(key);
        for (long key : next) if (!old.contains(key)) dirty.add(key);
        var sections = new LongOpenHashSet();
        for (long key : dirty) {
            BlockPos pos = BlockPos.of(key);
            long section = BlockPos.asLong(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
            if (sections.add(section) && level.hasChunkAt(pos)) MiningBlockFeedbackClient.markSectionDirty(client, pos);
        }
    }

    // Leave a stationary copy until the terrain builder has had time to put back its own mesh.
    private static boolean retired(BlockPos pos, int tick) {
        return tick - RESTORING.computeIfAbsent(pos, p -> tick) >= 3;
    }

    private static void spread(ClientLevel world, BlockPos source, Direction axis, Pulse pulse, int tick) {
        Wave previous = WAVES.get(source);
        if (previous != null && previous.start == tick && previous.axis == axis
                && previous.pulse.ordinal() >= pulse.ordinal()) return;
        int lo = -length(world, source, axis.getOpposite());
        int hi = length(world, source, axis);
        if (lo == hi) {
            // A single strand between two hooks has no neighboring string. Ignore its unused axis.
            var next = world.getBlockState(source.relative(axis));
            var prev = world.getBlockState(source.relative(axis.getOpposite()));
            if (!next.is(Blocks.TRIPWIRE_HOOK) && !prev.is(Blocks.TRIPWIRE_HOOK)) return;
        }
        Wave wave = new Wave(pulse, tick, source, axis, lo, hi);
        for (int i = lo - 1; i <= hi + 1; i++) {
            BlockPos pos = source.relative(axis, i);
            BlockState state = world.getBlockState(pos);
            if (i < lo || i > hi) {
                Direction inward = i < lo ? axis : axis.getOpposite();
                if (!state.is(Blocks.TRIPWIRE_HOOK) || state.getValue(TripWireHookBlock.FACING) != inward) continue;
            } else if (!state.is(Blocks.TRIPWIRE)) continue;
            Wave current = WAVES.get(pos);
            if (current != null && current.start == tick && current.pulse.ordinal() >= pulse.ordinal()) continue;
            if (current == null && WAVES.size() >= 192) continue;
            WAVES.put(pos, wave);
            RESTORING.remove(pos);
        }
    }

    private static int length(ClientLevel world, BlockPos pos, Direction direction) {
        int length = 0;
        while (length < 40) {
            pos = pos.relative(direction);
            if (!world.hasChunkAt(pos) || !world.getBlockState(pos).is(Blocks.TRIPWIRE)) break;
            length++;
        }
        return length;
    }

    static void appendHooks(java.util.List<MiningBlockFeedbackClient.RetiringSnapshot> blocks,
                            ClientLevel level, float partial) {
        for (var entry : WAVES.entrySet()) {
            BlockPos pos = entry.getKey();
            if (pos.equals(MiningBlockFeedbackClient.target())) continue;
            BlockState state = level.getBlockState(pos);
            if (!state.is(Blocks.TRIPWIRE_HOOK)) continue;
            Wave wave = entry.getValue();
            Direction face = state.getValue(TripWireHookBlock.FACING);
            double distance = Math.max(0, Math.sqrt(pos.distSqr(wave.source)) - .5);
            if (wave.pulse == Pulse.CONNECT) distance = 0;
            double time = WorldMotionClient.time(partial) - wave.start - distance * .38;
            float strength = RESTORING.containsKey(pos) ? 0 : VividMoveClientConfig.tripwireTensionStrength();
            float angle = (float) height(wave.pulse, time, distance) * strength * 1.5F;
            // Tilt the original hook model around its mounting plate, keeping pack-specific geometry.
            float x = .5F - .45F * face.getStepX();
            float z = .5F - .45F * face.getStepZ();
            Matrix4f local = new Matrix4f().translate(x, .375F, z)
                    .rotateX(-face.getStepZ() * angle).rotateZ(face.getStepX() * angle)
                    .translate(-x, -.375F, -z);
            blocks.add(new MiningBlockFeedbackClient.RetiringSnapshot(pos, state, Vec3.ZERO, Vec3.ZERO, local));
        }
    }

    static void extract(WorldDetailMesh mesh) {
        for (var entry : TURNS.entrySet()) {
            BlockPos pos = entry.getKey();
            if (mesh.world.getBlockState(pos).is(Blocks.RAIL)) entry.getValue().draw(mesh, pos, RESTORING.containsKey(pos));
        }
        for (var entry : WAVES.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState state = mesh.world.getBlockState(pos);
            if (!state.is(Blocks.TRIPWIRE)) continue;
            Wave wave = entry.getValue();
            float strength = RESTORING.containsKey(pos) ? 0 : VividMoveClientConfig.tripwireTensionStrength();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                boolean connected = state.getValue(switch (side) {
                    case NORTH -> TripWireBlock.NORTH;
                    case SOUTH -> TripWireBlock.SOUTH;
                    case WEST -> TripWireBlock.WEST;
                    default -> TripWireBlock.EAST;
                });
                if (!connected) continue;
                drawHalf(mesh, pos, side, state.getValue(TripWireBlock.ATTACHED), wave, strength);
            }
        }
    }

    private static void drawHalf(WorldDetailMesh mesh, BlockPos pos, Direction side, boolean taut,
                                 Wave wave, float strength) {
        int light = mesh.light(pos);
        Vec3 center = Vec3.atLowerCornerOf(pos).subtract(mesh.camera).add(.5, 1.5 / 16, .5);
        Vec3 along = new Vec3(side.getStepX(), 0, side.getStepZ());
        Vec3 half = new Vec3(-along.z, 0, along.x).scale(1.0 / 64);
        boolean alongX = wave.axis == Direction.EAST;
        double relative = alongX ? pos.getX() - wave.source.getX() : pos.getZ() - wave.source.getZ();
        int sign = alongX ? side.getStepX() : side.getStepZ();
        int row = taut ? 6 : 4;
        Vec3 last = null;
        for (int i = 0; i <= 2; i++) {
            double offset = relative + i * .25 * sign;
            double distance = Math.abs(offset);
            double nearestHook = Math.min(offset - wave.lo + .5, wave.hi - offset + .5);
            double age = mesh.now - wave.start;
            if (wave.pulse == Pulse.CONNECT) distance = nearestHook;
            double rise = height(wave.pulse, age - distance * .38, distance);
            // The returning pulse is weaker and has opposite phase.
            if (wave.pulse == Pulse.PRESS || wave.pulse == Pulse.RELEASE) {
                rise -= .42 * height(wave.pulse, age - (distance + 2 * nearestHook) * .38, distance);
            }
            Vec3 point = center.add(along.scale(i * .25)).add(0, Math.max(-.081, rise * strength), 0);
            if (last != null) {
                mesh.quad(STRING, light, -1, last.subtract(half), last.add(half), point.add(half),
                        point.subtract(half), 0, row, 16, row + 2);
            }
            last = point;
        }
    }

    static double height(Pulse pulse, double time, double distance) {
        if (time <= 0 || time >= 7) return 0;
        double amplitude = switch (pulse) {
            case CONNECT -> -.048;
            case PRESS -> -.086;
            case RELEASE -> .068;
            case SNAP -> .14;
            case SHEARS -> .036;
        };
        double phase = time * Math.PI / 1.9;
        double fade = (1 - time / 7) * (1 - time / 7);
        return amplitude * Math.sin(phase) * fade / (1 + distance * .043);
    }
}
