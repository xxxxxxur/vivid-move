package com.vividmove.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Client observations only. The game still owns every block, drop and collision. */
public final class WorldMotionClient {
    private static final Map<BlockPos, Join> CHESTS = new HashMap<>();
    private static ClientLevel level;
    private static int tick;

    private WorldMotionClient() {}

    private static void useLevel(ClientLevel current) {
        if (current == level) return;
        level = current;
        tick = 0;
        CHESTS.clear();
        BlockSurfaceMotion.clear();
        PotShatter.clear();
        WireAndRailMotion.clear();
        CopperFlash.clear();
        DropPoseClient.clear();
        VehicleImpact.clear();
    }

    static boolean nearby(Vec3 position) {
        var player = Minecraft.getInstance().player;
        return player != null && player.position().distanceToSqr(position) < 48 * 48;
    }

    static void tick(Minecraft client) {
        useLevel(client.level);
        if (level == null || client.player == null || client.isPaused()) return;
        tick++;
        CHESTS.values().removeIf(join -> tick - join.start > 8);
        BlockSurfaceMotion.tick(level, tick);
        PotShatter.tick(tick);
        WireAndRailMotion.tick(client, tick);
        CopperFlash.tick(level, tick);
        boolean drops = VividMoveClientConfig.dropPoseStrength() > 0;
        boolean impacts = VividMoveClientConfig.vehicleImpactStrength() > 0;
        if (!drops) DropPoseClient.clear();
        if (!impacts) VehicleImpact.clear();
        if (!drops && !impacts) return;
        for (Entity entity : level.entitiesForRendering()) {
            if (entity.isRemoved()) continue;
            if (drops) DropPoseClient.observe(entity, tick);
            if (impacts) VehicleImpact.observe(entity, tick);
        }
        if (drops) DropPoseClient.tick(tick);
        if (impacts) VehicleImpact.tick(level, tick);
    }

    public static void blockChanged(ClientLevel world, BlockPos pos, BlockState before, BlockState after) {
        if (world != Minecraft.getInstance().level || before == after) return;
        if (!nearby(Vec3.atCenterOf(pos))) return;
        useLevel(world);
        if (after.getBlock() instanceof ChestBlock && VividMoveClientConfig.chestJoinStrength() > 0) {
            ChestType oldType = before.is(after.getBlock()) ? before.getValue(ChestBlock.TYPE) : ChestType.SINGLE;
            ChestType newType = after.getValue(ChestBlock.TYPE);
            if (oldType != newType) {
                boolean split = newType == ChestType.SINGLE;
                ChestType half = split ? oldType : newType;
                // In the renderer LEFT owns x=0..1 and RIGHT owns x=15..16.
                float side = half == ChestType.LEFT ? 1 : -1;
                float start = split ? -side * 7.5F : side * 7.5F;
                Join previous = CHESTS.get(pos);
                if (previous != null && previous.type == oldType) {
                    // Reversing a join mid-slide changes the lock's local origin.
                    start += previous.offset(tick);
                }
                if (CHESTS.size() < 128 || previous != null) {
                    CHESTS.put(pos.immutable(), new Join(newType, start, tick));
                }
            }
        } else {
            CHESTS.remove(pos);
        }
        if (!before.isAir() && !before.is(after.getBlock()) && after.canBeReplaced()
                && VividMoveClientConfig.dropPoseStrength() > 0) {
            DropPoseClient.block(pos, before, tick);
        }
        if (VividMoveClientConfig.potShatterStrength() > 0) PotShatter.changed(world, pos, before, after, tick);
        WireAndRailMotion.changed(pos, before, after, tick);
        CopperFlash.changed(pos, before, after, tick);
        BlockSurfaceMotion.changed(world, pos, before, after, tick);
    }

    public static void placedPowder(net.minecraft.world.phys.BlockHitResult hit, BlockState clicked,
                                    net.minecraft.world.item.ItemStack stack) {
        if (VividMoveClientConfig.concreteCuringStrength() <= 0 || clicked == null
                || !(stack.getItem() instanceof net.minecraft.world.item.BlockItem item)
                || !(item.getBlock() instanceof net.minecraft.world.level.block.ConcretePowderBlock)) return;
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null) return;
        useLevel(world);
        BlockPos pos = clicked.canBeReplaced() ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection());
        // Vanilla can place the already-hardened state without ever showing powder.
        BlockSurfaceMotion.placed(world, pos, item.getBlock().defaultBlockState(), tick);
    }

    public static void anvilBroken(ClientLevel world, BlockPos pos) {
        if (world != Minecraft.getInstance().level || !nearby(Vec3.atCenterOf(pos))) return;
        useLevel(world);
        BlockSurfaceMotion.broken(world, pos, tick);
    }

    public static void potRemoved(ClientLevel world, DecoratedPotBlockEntity pot) {
        if (VividMoveClientConfig.potShatterStrength() <= 0 || world != Minecraft.getInstance().level
                || !nearby(Vec3.atCenterOf(pot.getBlockPos()))) return;
        useLevel(world);
        PotShatter.capture(pot, tick);
    }

    public static void breakEvent(ClientLevel world, BlockPos pos, int data) {
        if (world != Minecraft.getInstance().level || VividMoveClientConfig.potShatterStrength() <= 0) return;
        BlockState broken = Block.stateById(data);
        if (!broken.is(Blocks.DECORATED_POT) || !broken.getValue(DecoratedPotBlock.CRACKED)
                || !nearby(Vec3.atCenterOf(pos))) return;
        useLevel(world);
        PotShatter.cracked(pos, tick);
    }

    public static void electricSpark(ClientLevel world, BlockPos pos) {
        if (world != Minecraft.getInstance().level || !nearby(Vec3.atCenterOf(pos))) return;
        useLevel(world);
        CopperFlash.spark(pos, tick);
    }

    public static void added(ClientLevel world, Entity entity) {
        if (world != Minecraft.getInstance().level || !nearby(entity.position())) return;
        useLevel(world);
        if (entity instanceof LightningBolt) {
            CopperFlash.strike(entity.blockPosition(), tick);
        } else if (entity instanceof ItemEntity item) {
            if (VividMoveClientConfig.dropPoseStrength() > 0) DropPoseClient.added(item, tick);
            if (VividMoveClientConfig.potShatterStrength() > 0) PotShatter.added(item, tick);
        }
    }

    public static void removed(ClientLevel world, Entity entity) {
        if (entity == null || world != Minecraft.getInstance().level || !nearby(entity.position())) return;
        useLevel(world);
        if (entity instanceof Projectile projectile && VividMoveClientConfig.potShatterStrength() > 0) {
            PotShatter.projectile(world, projectile, tick);
        }
        if (entity instanceof FallingBlockEntity falling) {
            BlockSurfaceMotion.landed(world, falling, tick);
            if (VividMoveClientConfig.dropPoseStrength() > 0) DropPoseClient.falling(falling, tick);
        }
    }

    static float time(float partial) {
        return tick + partial;
    }

    public static float chestOffset(BlockPos pos, ChestType type, float partial) {
        Join join = CHESTS.get(pos);
        if (join == null || type != join.type) return 0;
        float strength = VividMoveClientConfig.chestJoinStrength();
        float travel = join.offset(time(partial));
        return Math.clamp(travel * strength, -7.5F, 7.5F);
    }

    static float settle(float progress) {
        float t = Math.clamp(progress, 0, 1);
        return t * t * (3 - 2 * t);
    }

    record Join(ChestType type, float distance, int start) {
        float offset(float time) {
            float t = (time - start) / 7;
            if (t >= 1) return 0;
            float remaining = 1 - settle(t / .72F);
            // Only the single latch can safely overshoot the centre. A double
            // latch must stay on its own side of the seam.
            float bounce = settle((t - .6F) / .2F) * (1 - settle((t - .8F) / .2F));
            return distance * (remaining + (type == ChestType.SINGLE ? -.07F : .035F) * bounce);
        }
    }
}
