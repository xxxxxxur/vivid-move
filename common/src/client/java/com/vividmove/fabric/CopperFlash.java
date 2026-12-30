package com.vividmove.fabric;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pair copper stage changes with a bolt or the per-block sparks from vanilla's lightning walk. */
final class CopperFlash {
    private static final int WINDOW = 4;
    private static final int LIMIT = 64;
    private static final Map<BlockPos, Integer> SPARKS = new HashMap<>();
    private static final Map<BlockPos, Integer> BOLTS = new HashMap<>();
    private static final Map<BlockPos, Change> CHANGES = new HashMap<>();

    private CopperFlash() {}

    private static final class Change {
        final BlockState before;
        final BlockState after;
        final int tick;
        final ResourceLocation oldTexture;
        final ResourceLocation nextTexture;
        List<Surface> surfaces;
        float start;

        Change(BlockState before, BlockState after, int tick) {
            this.before = before;
            this.after = after;
            this.tick = tick;
            oldTexture = texture(before);
            nextTexture = texture(after);
        }
    }

    record Surface(Direction face, float depth, byte[] arrival) {}

    static void clear() {
        SPARKS.clear();
        BOLTS.clear();
        CHANGES.clear();
    }

    static boolean idle() {
        return CHANGES.isEmpty();
    }

    static void strike(BlockPos pos, int tick) {
        if (VividMoveClientConfig.copperFlashStrength() > 0 && BOLTS.size() < 24) BOLTS.put(pos.immutable(), tick);
    }

    static void spark(BlockPos pos, int tick) {
        if (VividMoveClientConfig.copperFlashStrength() > 0 && SPARKS.size() < 128) SPARKS.put(pos.immutable(), tick);
    }

    static void changed(BlockPos pos, BlockState before, BlockState after, int tick) {
        if (VividMoveClientConfig.copperFlashStrength() <= 0 || before.is(after.getBlock())) return;
        if (!(before.getBlock() instanceof WeatheringCopper)) return;
        Change previous = CHANGES.remove(pos);
        if (!(after.getBlock() instanceof WeatheringCopper) || CHANGES.size() >= LIMIT) return;
        if (!cleaned(before.getBlock(), after.getBlock()) || texture(after) == null) return;
        // A lightning walk can visit the same block several times in the same tick.
        if (previous != null && tick - previous.tick <= 1) before = previous.before;
        CHANGES.put(pos.immutable(), new Change(before, after, tick));
    }

    static boolean cleaned(Block oldBlock, Block newBlock) {
        Block block = oldBlock;
        for (int stage = 0; stage < 3; stage++) {
            block = WeatheringCopper.getPrevious(block).orElse(null);
            if (block == null) return false;
            if (block == newBlock) return true;
        }
        return false;
    }

    private static ResourceLocation texture(BlockState state) {
        var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String path = key.getPath();
        if (path.endsWith("_stairs") || path.endsWith("_slab")) {
            path = path.substring(0, path.lastIndexOf('_'));
        }
        if (path.endsWith("copper_bulb")) {
            if (state.getValue(BlockStateProperties.LIT)) path += "_lit";
            if (state.getValue(BlockStateProperties.POWERED)) path += "_powered";
        } else if (!path.endsWith("copper") && !path.equals("copper_block") && !path.endsWith("copper_grate")) {
            // Doors, rods, chests and chains do not use a cube texture.
            return null;
        }
        return ResourceLocation.fromNamespaceAndPath(key.getNamespace(), "textures/block/" + path + ".png");
    }

    static void tick(ClientLevel world, int tick) {
        float strength = VividMoveClientConfig.copperFlashStrength();
        if (strength <= 0) {
            clear();
            return;
        }
        SPARKS.values().removeIf(when -> tick - when > WINDOW);
        BOLTS.values().removeIf(when -> tick - when > WINDOW);
        CHANGES.entrySet().removeIf(entry -> {
            BlockPos pos = entry.getKey();
            Change change = entry.getValue();
            if (!world.hasChunkAt(pos) || !world.getBlockState(pos).is(change.after.getBlock())) return true;
            if (change.surfaces != null) return tick - change.start >= duration(strength);
            BlockPos bolt = null;
            double nearest = Double.MAX_VALUE;
            for (BlockPos candidate : BOLTS.keySet()) {
                double distance = pos.distSqr(candidate);
                if (distance < nearest) {
                    nearest = distance;
                    bolt = candidate;
                }
            }
            boolean spark = SPARKS.containsKey(pos);
            // Only the direct strike (including a rod above the block) may lack its own spark.
            if (!spark && (bolt == null || nearest > 4)) return tick - change.tick > WINDOW;
            if (bolt == null || nearest > 196) {
                if (tick - change.tick < 2) return false;
                bolt = pos.above();
                nearest = 1;
            }
            Vec3 direction = Vec3.atCenterOf(bolt).subtract(Vec3.atCenterOf(pos));
            if (direction.lengthSqr() < .001) direction = new Vec3(0, 1, 0);
            double max = Math.max(Math.abs(direction.y), Math.max(Math.abs(direction.x), Math.abs(direction.z)));
            Vec3 origin = direction.scale(.5 / max).add(.5, .5, .5);
            change.start = tick + (float) Math.min(4, Math.sqrt(nearest) * .65);
            change.surfaces = surfaces(change.after.getShape(world, pos).toAabbs(), origin, pos.hashCode());
            return false;
        });
    }

    private static float duration(float strength) {
        return 3 + 7 * strength;
    }

    // Full blocks, slabs and stair corners lie on the half-block grid. Test each quadrant
    // on both sides of its plane, keeping only exposed pixels, including inside stair risers.
    static List<Surface> surfaces(List<AABB> boxes, Vec3 origin, int seed) {
        List<Surface> faces = new ArrayList<>();
        Vector3f point = new Vector3f();
        for (Direction face : Direction.values()) {
            for (int plane = 0; plane <= 1; plane++) {
                float depth = plane * .5F;
                byte[] arrival = new byte[256];
                boolean visible = false;
                for (int y = 0; y < 16; y += 8) {
                    for (int x = 0; x < 16; x += 8) {
                        float u = (x + 4) / 16F;
                        float v = (y + 4) / 16F;
                        if (!inside(boxes, BlockSurfaceRenderer.coordinates(point, face, Direction.NORTH, u, v, -depth - .02F))
                                || inside(boxes, BlockSurfaceRenderer.coordinates(point, face, Direction.NORTH, u, v, -depth + .02F))) continue;
                        visible = true;
                        for (int iy = y; iy < y + 8; iy++) {
                            for (int ix = x; ix < x + 8; ix++) {
                                BlockSurfaceRenderer.coordinates(point, face, Direction.NORTH, (ix + .5F) / 16,
                                        (iy + .5F) / 16, -depth);
                                arrival[iy * 16 + ix] = (byte) (1 + Math.round(115 * arrival(origin, point, seed)));
                            }
                        }
                    }
                }
                if (visible) faces.add(new Surface(face, depth, arrival));
            }
        }
        return faces;
    }

    private static boolean inside(List<AABB> boxes, Vector3f point) {
        for (AABB box : boxes) if (box.contains(point.x, point.y, point.z)) return true;
        return false;
    }

    static float arrival(Vec3 origin, Vector3f point, int seed) {
        double dx = point.x - origin.x, dy = point.y - origin.y, dz = point.z - origin.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double phase = (seed & 255) * .09;
        // Branches are evaluated in 3D, so a bright fork continues across a block edge.
        double fork = Math.abs(Math.sin(14 * dx + 9 * dz + 3 * Math.sin(5 * dy + phase)));
        double branch = Math.abs(Math.sin(16 * dy - 11 * dz + 2 * Math.sin(7 * dx + phase)));
        return (float) Math.clamp(distance * (.5 + .23 * Math.min(fork, branch)), 0, .99);
    }

    static void extract(WorldDetailMesh mesh) {
        float strength = VividMoveClientConfig.copperFlashStrength();
        if (strength <= 0) return;
        for (var entry : CHANGES.entrySet()) {
            Change change = entry.getValue();
            if (change.surfaces == null) continue;
            BlockPos pos = entry.getKey();
            Vec3 base = Vec3.atLowerCornerOf(pos).subtract(mesh.camera);
            if (base.lengthSqr() > 40 * 40) continue;
            float progress = (mesh.now - change.start) / duration(strength);
            if (progress >= 1) continue;
            int front = (int) (progress * 123);
            for (Surface surface : change.surfaces) {
                Direction face = surface.face;
                double side = (base.x + .5) * face.getStepX() + (base.y + .5) * face.getStepY()
                        + (base.z + .5) * face.getStepZ();
                if (side >= surface.depth - .5F) continue;
                int light = mesh.light(pos.relative(face));
                for (int y = 0; y < 16; y++) {
                    int start = 0;
                    int run = 0;
                    for (int x = 0; x <= 16; x++) {
                        int age = x < 16 ? surface.arrival[y * 16 + x] : 0;
                        int next = 0;
                        if (age != 0) {
                            if (age > front) next = 1;
                            else if (age > front - 7) next = 2;
                            else next = 3;
                        }
                        if (run == next) continue;
                        if (run != 0) {
                            var texture = run == 1 ? change.oldTexture : change.nextTexture;
                            mesh.quad(texture, run == 2 ? 0xf000f0 : light, run == 2 ? 0xfffff3d2 : -1,
                                    vertex(base, surface, start, y), vertex(base, surface, start, y + 1),
                                    vertex(base, surface, x, y + 1), vertex(base, surface, x, y), start, y, x, y + 1);
                        }
                        run = next;
                        start = x;
                    }
                }
            }
        }
    }

    private static Vec3 vertex(Vec3 base, Surface surface, int x, int y) {
        var p = BlockSurfaceRenderer.coordinates(new Vector3f(), surface.face, Direction.NORTH,
                x / 16F, y / 16F, .0015F - surface.depth);
        return base.add(p.x, p.y, p.z);
    }
}
