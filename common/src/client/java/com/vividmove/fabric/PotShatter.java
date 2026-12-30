package com.vividmove.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

/** The break event, chunk change, projectile removal and sherd stacks may arrive in different ticks. */
final class PotShatter {
    private static final Map<BlockPos, Break> POTS = new HashMap<>();
    private static final Map<ItemEntity, Spawn> SPAWNS = new IdentityHashMap<>();
    private static final Map<ItemEntity, Panel> MATCHED = new IdentityHashMap<>();
    private static final int WINDOW = 4;

    private PotShatter() {}

    private record Spawn(Vec3 position, int tick) {}

    private static final class Break {
        final BlockPos pos;
        final int created;
        Panel[] panels;
        Direction impact;
        boolean removed;
        boolean cracked;
        int start = -1;

        Break(BlockPos pos, int tick) {
            this.pos = pos;
            created = tick;
        }
    }

    static void clear() {
        POTS.clear();
        SPAWNS.clear();
        MATCHED.clear();
    }

    static boolean idle() {
        return POTS.isEmpty();
    }

    private static Break pending(BlockPos pos, int tick) {
        if (POTS.size() >= 64 && !POTS.containsKey(pos)) return null;
        return POTS.computeIfAbsent(pos.immutable(), p -> new Break(p, tick));
    }

    static void capture(DecoratedPotBlockEntity pot, int tick) {
        Break event = pending(pot.getBlockPos(), tick);
        if (event == null || event.panels != null || !pot.getBlockState().is(Blocks.DECORATED_POT)) return;
        event.cracked |= pot.getBlockState().getValue(DecoratedPotBlock.CRACKED);
        var sides = pot.getDecorations();
        // Vanilla renders its front part at local +Z, with yaw 180 - facing.yaw.
        Direction facing = pot.getDirection();
        event.panels = new Panel[] {
                new Panel(event, facing.getOpposite(), material(sides.front())),
                new Panel(event, facing, material(sides.back())),
                new Panel(event, facing.getCounterClockWise(), material(sides.left())),
                new Panel(event, facing.getClockWise(), material(sides.right()))
        };
    }

    private static Item material(Optional<Item> potSide) {
        return potSide.orElse(Items.BRICK);
    }

    static void cracked(BlockPos pos, int tick) {
        Break event = pending(pos, tick);
        if (event != null) event.cracked = true;
    }

    static void changed(ClientLevel level, BlockPos pos, BlockState before, BlockState after, int tick) {
        if (!before.is(Blocks.DECORATED_POT)) {
            if (after.is(Blocks.DECORATED_POT)) POTS.remove(pos);
            return;
        }
        if (after.is(Blocks.DECORATED_POT)) {
            if (after.getValue(DecoratedPotBlock.CRACKED)) cracked(pos, tick);
            return;
        }
        Break event = pending(pos, tick);
        if (event == null) return;
        event.removed = true;
        event.cracked |= before.getValue(DecoratedPotBlock.CRACKED);
        for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, new AABB(pos).inflate(3))) {
            if (impact(event, projectile)) break;
        }
        if (event.impact == null && Minecraft.getInstance().hitResult instanceof BlockHitResult hit
                && hit.getBlockPos().equals(pos)) event.impact = hit.getDirection();
    }

    static void projectile(ClientLevel level, Projectile projectile, int tick) {
        Vec3 from = projectile.position();
        Vec3 step = projectile.getDeltaMovement();
        if (step.lengthSqr() < .001) return;
        // A fast arrow can despawn while the client is still interpolating its final few blocks.
        for (int i = 0; i <= 8; i++) {
            BlockPos pos = BlockPos.containing(from.add(step.scale(i * .25)));
            if (POTS.containsKey(pos) || level.getBlockState(pos).is(Blocks.DECORATED_POT)) {
                Break event = pending(pos, tick);
                if (event != null && impact(event, projectile)) break;
            }
        }
    }

    private static boolean impact(Break event, Projectile projectile) {
        Vec3 velocity = projectile.getDeltaMovement();
        if (velocity.lengthSqr() < .001) return false;
        Vec3 from = projectile.position().subtract(velocity);
        Vec3 to = projectile.position().add(velocity.scale(2));
        BlockHitResult hit = AABB.clip(java.util.List.of(new AABB(.0625, 0, .0625, .9375, 1, .9375)),
                from, to, event.pos);
        if (hit == null) return false;
        event.impact = hit.getDirection();
        return true;
    }

    static void added(ItemEntity item, int tick) {
        if (SPAWNS.size() < 192) SPAWNS.put(item, new Spawn(item.position(), tick));
    }

    static void tick(int tick) {
        if (VividMoveClientConfig.potShatterStrength() <= 0) {
            clear();
            return;
        }
        POTS.values().removeIf(event -> tick - (event.start < 0 ? event.created : event.start)
                > (event.start < 0 ? WINDOW : 11));
        MATCHED.entrySet().removeIf(entry -> entry.getKey().isRemoved()
                || POTS.get(entry.getValue().event.pos) != entry.getValue().event);
        SPAWNS.entrySet().removeIf(entry -> {
            var spawn = entry.getValue();
            var item = entry.getKey();
            if (item.isRemoved() || tick - spawn.tick > WINDOW) return true;
            if (POTS.isEmpty() || item.getItem().isEmpty()) return false;
            Panel nearest = null;
            double score = 1.45;
            for (Break event : POTS.values()) {
                if (!event.removed || event.panels == null || Math.abs(spawn.tick - event.created) > WINDOW) continue;
                if (event.start >= 0 && tick - event.start > WINDOW) continue;
                for (Panel panel : event.panels) {
                    if (panel.drop != null || !item.getItem().is(panel.item)) continue;
                    double distance = spawn.position.distanceToSqr(panel.origin);
                    if (distance < score) {
                        score = distance;
                        nearest = panel;
                    }
                }
            }
            if (nearest == null) return false;
            nearest.drop = item;
            nearest.event.cracked = true;
            MATCHED.put(item, nearest);
            return true;
        });
        for (Break event : POTS.values()) {
            if (event.start < 0 && event.panels != null && event.removed && event.cracked) event.start = tick;
        }
    }

    private static final class Panel {
        final Break event;
        final Direction face;
        final Item item;
        final Vec3 origin;
        final Vec3 normal;
        final ResourceLocation texture;
        ItemEntity drop;

        Panel(Break event, Direction face, Item item) {
            this.event = event;
            this.face = face;
            this.item = item;
            normal = new Vec3(face.getStepX(), 0, face.getStepZ());
            origin = Vec3.atCenterOf(event.pos).add(normal.scale(7.0 / 16));
            texture = pattern(BuiltInRegistries.ITEM.getKey(item));
        }

        float progress(float now) {
            return Math.clamp((now - event.start - delay(event.impact, face)) / 8, 0, 1);
        }

        Vec3 center(float t, float strength) {
            double outward = (.84 * t - .36 * t * t) * strength;
            if (event.impact == face) outward *= .65;
            return origin.add(normal.scale(outward)).add(0, (.66 * t - 1.1 * t * t) * strength, 0);
        }

        Quaternionf rotation(float t, float strength) {
            float yaw = (float) Math.atan2(normal.x, normal.z);
            float turn = t * strength * (face.getStepX() == 0 ? .54F : -.54F);
            return new Quaternionf().rotateY(yaw + turn).rotateX(t * 1.75F * strength).rotateZ(turn * .7F);
        }
    }

    static float delay(Direction impact, Direction face) {
        if (impact == null || impact.getAxis() == Direction.Axis.Y || face == impact) return 0;
        return face == impact.getOpposite() ? 1.7F : .85F;
    }

    static ResourceLocation pattern(ResourceLocation item) {
        String path = item.getPath();
        String name = path.endsWith("_pottery_sherd") ? path.replace("_pottery_sherd", "_pottery_pattern")
                : "decorated_pot_side";
        return ResourceLocation.fromNamespaceAndPath(item.getNamespace(), "textures/entity/decorated_pot/" + name + ".png");
    }

    static void extract(WorldDetailMesh mesh) {
        float strength = VividMoveClientConfig.potShatterStrength();
        if (strength <= 0) return;
        for (Break event : POTS.values()) {
            if (event.start < 0) continue;
            int light = mesh.light(event.pos);
            for (Panel panel : event.panels) {
                float t = panel.progress(mesh.now);
                float size = 1 - WorldMotionClient.settle((t - .36F) / .46F);
                if (size <= 0) continue;
                Vec3 center = panel.center(t, strength).subtract(mesh.camera);
                Quaternionf rotation = panel.rotation(t, strength);
                Vec3 right = rotate(rotation, .4375F * size, 0);
                Vec3 up = rotate(rotation, 0, .5F * size);
                mesh.quad(panel.texture, light, -1, center.subtract(right).add(up), center.subtract(right).subtract(up),
                        center.add(right).subtract(up), center.add(right).add(up), 1, 0, 15, 16);
            }
        }
    }

    private static Vec3 rotate(Quaternionf rotation, float x, float y) {
        Vector3f v = rotation.transform(new Vector3f(x, y, 0));
        return new Vec3(v.x, v.y, v.z);
    }

    static DropPoseClient.Pose sample(ItemEntity entity, float partial, float spin) {
        Panel panel = MATCHED.get(entity);
        float strength = VividMoveClientConfig.potShatterStrength();
        if (panel == null || strength <= 0 || !entity.getItem().is(panel.item)) return null;
        float t = panel.progress(WorldMotionClient.time(partial));
        if (t >= 1) return null;
        float visible = WorldMotionClient.settle((t - .36F) / .46F);
        float weight = 1 - WorldMotionClient.settle((t - .55F) / .45F);
        Vec3 delta = panel.center(t, strength).subtract(entity.getPosition(partial)).scale(weight);
        var rotation = DropPoseClient.rotationOffset(panel.rotation(t, strength), spin, t * 8, weight);
        return new DropPoseClient.Pose(delta, rotation, Math.max(.01F, visible), weight);
    }
}
