package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;

/** Match nearby spawns by item, position and tick in either packet order. Never move the actual entity. */
public final class DropPoseClient {
    private static final int WINDOW = 4;
    private static final int DURATION = 8;
    private static final ArrayDeque<Origin> ORIGINS = new ArrayDeque<>();
    private static final Map<ItemEntity, Spawn> PENDING = new IdentityHashMap<>();
    private static final Map<ItemEntity, Transition> ACTIVE = new IdentityHashMap<>();
    private static final Map<ItemFrame, FrameItem> FRAMES = new IdentityHashMap<>();
    private static final Map<ArmorStand, Equipment> STANDS = new IdentityHashMap<>();
    private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND };

    private DropPoseClient() {}

    static void clear() {
        ORIGINS.clear();
        PENDING.clear();
        ACTIVE.clear();
        FRAMES.clear();
        STANDS.clear();
    }

    private record Origin(Item item, Vec3 position, Quaternionf rotation, float scale, Vec3 velocity,
                          int tick, boolean equipment, BlockPos sourceBlock) {}
    private record Spawn(Vec3 position, int tick) {}
    private record Transition(Origin source, int start) {}
    private record FrameItem(Item item, int rotation) {}

    private static void remember(Origin origin) {
        if (origin.item == Items.AIR) return;
        if (ORIGINS.size() >= 192) ORIGINS.removeFirst();
        ORIGINS.addLast(origin);
    }

    static void block(BlockPos pos, BlockState state, int tick) {
        Item item = state.getBlock().asItem();
        if (item == Items.AIR) return;
        Quaternionf rotation = new Quaternionf();
        Vec3 center = Vec3.atCenterOf(pos);
        float scale = state.isSolid() ? 1.9F : 1.35F;
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) || state.hasProperty(BlockStateProperties.FACING)) {
            Direction facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                    ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : state.getValue(BlockStateProperties.FACING);
            rotation = facingRotation(state, facing);
            if (state.getBlock() instanceof WallTorchBlock) {
                center = center.add(-.28 * facing.getStepX(), .1, -.28 * facing.getStepZ());
            }
        } else if (state.hasProperty(BlockStateProperties.AXIS)) {
            switch (state.getValue(BlockStateProperties.AXIS)) {
                case X -> rotation.rotateZ(1.5707964F);
                case Z -> rotation.rotateX(1.5707964F);
                default -> { }
            }
        } else if (state.getBlock() instanceof BaseRailBlock rail) {
            var shape = state.getValue(rail.getShapeProperty());
            float slope = 0;
            switch (shape) {
                case EAST_WEST, ASCENDING_EAST, ASCENDING_WEST -> rotation.rotateY(1.5707964F);
                default -> { }
            }
            switch (shape) {
                case ASCENDING_NORTH, ASCENDING_WEST -> slope = .7853982F;
                case ASCENDING_SOUTH, ASCENDING_EAST -> slope = -.7853982F;
                default -> { }
            }
            center = center.add(0, slope == 0 ? -.44 : 0, 0);
            rotation.rotateX(-1.5707964F + slope);
        }
        remember(new Origin(item, center, rotation, scale, Vec3.ZERO, tick, false, pos.immutable()));
    }

    private static Quaternionf facingRotation(BlockState state, Direction facing) {
        // Orientable cubes have their front on -Z. Anvils and chest models start on +Z.
        if (facing.getAxis() == Direction.Axis.Y) {
            return new Quaternionf().rotationX(facing.getStepY() * 1.5707964F);
        }
        float yaw = (float) Math.atan2(facing.getStepX(), facing.getStepZ());
        if (state.getBlock() instanceof WallTorchBlock) return new Quaternionf().rotationY(yaw).rotateX(.38F);
        if (!(state.getBlock() instanceof AnvilBlock || state.getBlock() instanceof ChestBlock)) {
            yaw -= (float) Math.PI;
        }
        return new Quaternionf().rotationY(yaw);
    }

    static void falling(FallingBlockEntity falling, int tick) {
        Vec3 velocity = falling.getDeltaMovement();
        Vec3 center = falling.position().add(0, .49, 0);
        BlockState state = falling.getBlockState();
        Quaternionf rotation = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? facingRotation(state, state.getValue(BlockStateProperties.HORIZONTAL_FACING)) : new Quaternionf();
        remember(new Origin(state.getBlock().asItem(), center, rotation,
                3.9F, velocity, tick, false, null));
    }

    static void added(ItemEntity item, int tick) {
        // The synchronized stack commonly arrives one packet after addEntity.
        if (PENDING.size() < 192) PENDING.put(item, new Spawn(item.position(), tick));
    }

    static void observe(Entity entity, int tick) {
        if (entity instanceof ItemFrame frame && WorldMotionClient.nearby(frame.position())) {
            FrameItem old = FRAMES.get(frame);
            ItemStack stack = frame.getItem();
            if (old != null && !stack.is(old.item)) {
                frameDrop(frame, old, tick);
                FRAMES.remove(frame);
            }
            if (!stack.isEmpty() && (old == null || !stack.is(old.item) || old.rotation != frame.getRotation())) {
                FRAMES.put(frame, new FrameItem(stack.getItem(), frame.getRotation()));
            }
        } else if (entity instanceof ArmorStand stand && WorldMotionClient.nearby(stand.position())) {
            STANDS.computeIfAbsent(stand, ignored -> new Equipment()).read(stand);
        }
    }

    private static void frameDrop(ItemFrame frame, FrameItem old, int tick) {
        Direction normal = frame.getDirection();
        Quaternionf rotation = new Quaternionf().rotationTo(0, 0, 1,
                normal.getStepX(), normal.getStepY(), normal.getStepZ());
        rotation.rotateZ((float) (-old.rotation * Math.PI / 4));
        remember(new Origin(old.item, frame.position(), rotation, 1.35F, Vec3.ZERO, tick, false, null));
    }

    private static final class Equipment {
        private final Item[] items = new Item[SLOTS.length];

        void read(ArmorStand stand) {
            for (int i = 0; i < SLOTS.length; i++) items[i] = stand.getItemBySlot(SLOTS[i]).getItem();
        }

        void release(ArmorStand stand, int tick) {
            float yaw = (float) -Math.toRadians(stand.getYRot());
            double size = stand.isSmall() ? .5 : 1;
            for (int i = 0; i < SLOTS.length; i++) {
                if (items[i] == Items.AIR) continue;
                var slot = SLOTS[i];
                double height = switch (slot) {
                    case HEAD -> 1.73;
                    case CHEST -> 1.26;
                    case LEGS -> .69;
                    case FEET -> .18;
                    default -> .93;
                };
                double side = slot == EquipmentSlot.MAINHAND ? -.37 : slot == EquipmentSlot.OFFHAND ? .37 : 0;
                var standAngles = switch (slot) {
                    case HEAD -> stand.getHeadPose();
                    case MAINHAND -> stand.getRightArmPose();
                    case OFFHAND -> stand.getLeftArmPose();
                    default -> stand.getBodyPose();
                };
                Vec3 pos = stand.position().add(new Vec3(side, height, 0).scale(size).yRot(yaw));
                Quaternionf rotation = new Quaternionf().rotateY(yaw).rotateZYX(
                        (float) Math.toRadians(standAngles.getZ()), (float) Math.toRadians(standAngles.getY()),
                        (float) Math.toRadians(standAngles.getX()));
                remember(new Origin(items[i], pos, rotation, 1.4F, Vec3.ZERO, tick, true, null));
            }
        }
    }

    static void tick(int tick) {
        FRAMES.entrySet().removeIf(entry -> {
            ItemFrame frame = entry.getKey();
            if (frame.isRemoved()) frameDrop(frame, entry.getValue(), tick);
            return frame.isRemoved() || !WorldMotionClient.nearby(frame.position());
        });
        STANDS.entrySet().removeIf(entry -> {
            ArmorStand stand = entry.getKey();
            if (stand.isRemoved()) entry.getValue().release(stand, tick);
            return stand.isRemoved() || !WorldMotionClient.nearby(stand.position());
        });
        ORIGINS.removeIf(source -> tick - source.tick > WINDOW);
        ACTIVE.entrySet().removeIf(entry -> entry.getKey().isRemoved() || tick - entry.getValue().start > DURATION);
        PENDING.entrySet().removeIf(entry -> {
            ItemEntity item = entry.getKey();
            Spawn spawn = entry.getValue();
            if (item.isRemoved() || tick - spawn.tick > WINDOW) return true;
            if (item.getItem().isEmpty()) return false;
            Origin best = null;
            double score = Double.MAX_VALUE;
            for (Origin source : ORIGINS) {
                if (!item.getItem().is(source.item)) continue;
                double distance = source.position.distanceToSqr(spawn.position);
                if (distance > (source.equipment ? 4.0 : 1.45)) continue;
                double cost = distance + Math.abs(spawn.tick - source.tick) * .12;
                if (cost < score) {
                    best = source;
                    score = cost;
                }
            }
            if (best == null) return false;
            ORIGINS.remove(best);
            if (best.sourceBlock != null) {
                float inherited = MiningBlockFeedbackClient.handOffToDrop(best.sourceBlock);
                if (inherited > 0) {
                    best = new Origin(best.item, best.position, best.rotation, inherited * 4,
                            best.velocity, best.tick, false, best.sourceBlock);
                }
            }
            ACTIVE.put(item, new Transition(best, tick));
            return true;
        });
    }

    public static Pose sample(ItemEntity item, float partial, float spin) {
        Pose panel = PotShatter.sample(item, partial, spin);
        if (panel != null) return panel;
        Transition transition = ACTIVE.get(item);
        if (transition == null || !item.getItem().is(transition.source.item)) return null;
        float t = (WorldMotionClient.time(partial) - transition.start) / DURATION;
        float strength = VividMoveClientConfig.dropPoseStrength();
        if (t >= 1 || strength <= 0) return null;
        Origin source = transition.source;
        float weight = (1 - WorldMotionClient.settle(t)) * Math.min(1, strength);
        double arc = Math.sin(t * Math.PI) * .14 * strength;
        Vec3 drift = source.velocity.scale(Math.min(1, t * 3)).scale(.35);
        Vec3 delta = source.position.add(drift).subtract(item.getPosition(partial)).scale(weight);
        Quaternionf offset = rotationOffset(source.rotation, spin, t * DURATION, weight);
        return new Pose(delta.add(0, arc, 0), offset, 1 + (source.scale - 1) * weight, weight);
    }

    static Quaternionf rotationOffset(Quaternionf source, float spin, float elapsed, float weight) {
        // Both supported spin clocks add 1/20 radian per tick. Interpolate
        // against the fixed start angle to avoid flipping arcs across 180°.
        float advance = elapsed / 20;
        return new Quaternionf().rotationY(spin - advance).slerp(source, weight)
                .rotateY(advance * (1 - weight) - spin);
    }

    /** Applied inside the item's own push/pop. Vanilla still supplies the final bob and spin. */
    public record Pose(Vec3 delta, Quaternionf rotation, float scale, float weight) {
        public void apply(PoseStack poses, float hover, float modelCenterY) {
            poses.translate(delta.x, delta.y + (1 - weight) * hover, delta.z);
            poses.mulPose(rotation);
            poses.scale(scale, scale, scale);
            // Ground display translation is applied inside the model, after our scale.
            poses.translate(0, -modelCenterY * weight, 0);
        }
    }
}
