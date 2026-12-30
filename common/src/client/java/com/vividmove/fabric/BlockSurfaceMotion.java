package com.vividmove.fabric;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ConcretePowderBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/** Short-lived surface replacements. The section mesh and collision shape always stay vanilla. */
final class BlockSurfaceMotion {
    private static final int LIMIT = 96;
    private static final Map<BlockPos, Change> ACTIVE = new HashMap<>();
    private static final Map<BlockPos, Arrival> ARRIVALS = new HashMap<>();
    private static final Map<BlockPos, Integer> BREAKS = new HashMap<>();
    private static final Direction[] SIDES = Direction.values();

    private BlockSurfaceMotion() {}

    record Change(BlockState before, BlockState after, int start, int wetFaces, boolean shatter) {
        boolean anvil() {
            return before.getBlock() instanceof AnvilBlock;
        }

        float progress(float now) {
            float strength = anvil() ? VividMoveClientConfig.anvilCracksStrength()
                    : VividMoveClientConfig.concreteCuringStrength();
            if (strength <= 0) return 1;
            float duration = shatter ? 7 : anvil() ? 9 : 12;
            return Math.clamp((now - start) / (duration * strength), 0, 1);
        }
    }

    private record Arrival(BlockState state, int tick) {}

    static void clear() {
        ACTIVE.clear();
        ARRIVALS.clear();
        BREAKS.clear();
    }

    static Map<BlockPos, Change> active() {
        return ACTIVE;
    }

    static void tick(ClientLevel world, int tick) {
        ACTIVE.entrySet().removeIf(entry -> entry.getValue().progress(tick) >= 1
                || !world.hasChunkAt(entry.getKey()) || !world.getBlockState(entry.getKey()).is(entry.getValue().after.getBlock()));
        ARRIVALS.values().removeIf(value -> tick - value.tick > 4);
        BREAKS.values().removeIf(time -> tick - time > 4);
    }

    static void changed(ClientLevel world, BlockPos pos, BlockState before, BlockState after, int tick) {
        if (before.is(after.getBlock())) return;
        ACTIVE.remove(pos);
        if (before.getBlock() instanceof AnvilBlock && after.isAir()
                && VividMoveClientConfig.anvilCracksStrength() > 0) {
            remember(pos, before, tick);
            if (BREAKS.containsKey(pos)) shatter(pos, before, after, tick);
            return;
        }
        Arrival arrival = ARRIVALS.get(pos);
        if (arrival != null && (before.isAir() || !before.getFluidState().isEmpty())) {
            before = arrival.state;
        }
        start(world, pos, before, after, tick);
    }

    static void placed(ClientLevel world, BlockPos pos, BlockState powder, int tick) {
        start(world, pos, powder, world.getBlockState(pos), tick);
    }

    static void landed(ClientLevel world, FallingBlockEntity entity, int tick) {
        BlockState before = entity.getBlockState();
        if (!(before.getBlock() instanceof ConcretePowderBlock) && !(before.getBlock() instanceof AnvilBlock)) return;
        // The last synchronized position can still be above the landing cell.
        BlockPos pos = entity.blockPosition();
        int steps = Math.clamp((int) Math.ceil(-entity.getDeltaMovement().y) + 1, 1, 4);
        for (int i = 0; i <= steps; i++) {
            BlockPos cell = pos.below(i);
            BlockState after = world.getBlockState(cell);
            if (after.isAir() || !after.getFluidState().isEmpty()) {
                remember(cell, before, tick);
                if (before.getBlock() instanceof AnvilBlock && BREAKS.containsKey(cell)) {
                    shatter(cell, before, after, tick);
                    return;
                }
            } else {
                start(world, cell, before, after, tick);
                break;
            }
        }
    }

    private static void remember(BlockPos pos, BlockState before, int tick) {
        if (ARRIVALS.size() < LIMIT) ARRIVALS.put(pos.immutable(), new Arrival(before, tick));
    }

    static void broken(ClientLevel world, BlockPos pos, int tick) {
        if (VividMoveClientConfig.anvilCracksStrength() <= 0) return;
        if (BREAKS.size() < LIMIT) BREAKS.put(pos.immutable(), tick);
        Arrival arrival = ARRIVALS.get(pos);
        if (arrival != null && arrival.state.getBlock() instanceof AnvilBlock && world.getBlockState(pos).isAir()) {
            shatter(pos, arrival.state, Blocks.AIR.defaultBlockState(), tick);
        }
    }

    private static void shatter(BlockPos pos, BlockState before, BlockState after, int tick) {
        if (ACTIVE.size() < LIMIT) ACTIVE.putIfAbsent(pos.immutable(), new Change(before, after, tick, 0, true));
    }

    private static void start(ClientLevel world, BlockPos pos, BlockState before, BlockState after, int tick) {
        if (ACTIVE.size() >= LIMIT || ACTIVE.containsKey(pos)) return;
        if (after.getBlock() instanceof AnvilBlock && VividMoveClientConfig.anvilCracksStrength() > 0) {
            if (damage(after) > damage(before) && damage(before) >= 0) {
                ACTIVE.put(pos.immutable(), new Change(before, after, tick, 0, false));
            }
            return;
        }
        if (VividMoveClientConfig.concreteCuringStrength() <= 0 || after.isAir()) return;
        var id = BuiltInRegistries.BLOCK.getKey(after.getBlock());
        if (id == null || !id.getPath().endsWith("_concrete")) return;
        ResourceLocation powderId = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_powder");
        Block powder = BuiltInRegistries.BLOCK.getOptional(powderId).orElse(null);
        if (!(powder instanceof ConcretePowderBlock)) return;
        int wet = 0;
        for (Direction face : SIDES) {
            BlockPos side = pos.relative(face);
            if (world.getFluidState(side).is(FluidTags.WATER)
                    && !world.getBlockState(side).isFaceSturdy(world, side, face.getOpposite())) {
                wet |= 1 << face.ordinal();
            }
        }
        // A falling powder can replace the last water cell. There is no
        // remaining adjacent face in that case, so start at the submerged base.
        if (!before.is(powder) && !before.getFluidState().is(FluidTags.WATER)) return;
        if (wet == 0) wet = 1 << Direction.DOWN.ordinal();
        ACTIVE.put(pos.immutable(), new Change(powder.defaultBlockState(), after, tick, wet, false));
    }

    private static int damage(BlockState state) {
        if (state.is(Blocks.ANVIL)) return 0;
        if (state.is(Blocks.CHIPPED_ANVIL)) return 1;
        return state.is(Blocks.DAMAGED_ANVIL) ? 2 : -1;
    }

    static float distanceToWater(int faces, float x, float y, float z) {
        float result = 1;
        for (Direction face : SIDES) {
            if ((faces & (1 << face.ordinal())) == 0) continue;
            float distance = switch (face) {
                case WEST -> x;
                case EAST -> 1 - x;
                case DOWN -> y;
                case UP -> 1 - y;
                case NORTH -> z;
                case SOUTH -> 1 - z;
            };
            result = Math.min(result, distance);
        }
        return result;
    }
}
