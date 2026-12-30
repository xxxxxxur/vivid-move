package com.vividmove.fabric;

import com.vividmove.combat.AttackType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Client-only visual feedback for 1.21.11 kinetic spear hits. */
public final class SpearHitFeedbackClient {
    private static long lastFeedbackTick = Long.MIN_VALUE;
    private static int lastTargetId = Integer.MIN_VALUE;
    private static Object lastLevel;

    private SpearHitFeedbackClient() {}

    public static void trigger(LocalPlayer player, Entity preferredTarget) {
        if (!holdingActiveSpear(player)) return;
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        if (lastLevel != client.level) {
            lastLevel = client.level;
            lastFeedbackTick = Long.MIN_VALUE;
            lastTargetId = Integer.MIN_VALUE;
        }

        Vec3 direction = player.getDeltaMovement();
        if (direction.lengthSqr() < 1.0E-5D) direction = player.getLookAngle();
        direction = direction.normalize();

        Entity target = preferredTarget;
        Vec3 impact = null;
        if (target == null && client.hitResult instanceof EntityHitResult crosshairHit) {
            target = crosshairHit.getEntity();
            impact = crosshairHit.getLocation();
        }
        if (target == null) {
            HitResult traced = ProjectileUtil.getHitResultOnViewVector(player,
                    candidate -> candidate != player && candidate.isPickable()
                            && !candidate.isSpectator(), 8.0D);
            if (traced instanceof EntityHitResult entityHit) {
                target = entityHit.getEntity();
                impact = entityHit.getLocation();
            }
        }
        if (impact == null && target != null) {
            Vec3 start = player.getEyePosition();
            impact = target.getBoundingBox().inflate(0.08D)
                    .clip(start, start.add(direction.scale(8.0D)))
                    .orElse(target.getBoundingBox().getCenter());
        }
        if (impact == null) {
            impact = player.getEyePosition().add(direction.scale(2.5D));
        }

        long tick = client.level.getGameTime();
        int targetId = target == null ? -1 : target.getId();
        if (lastFeedbackTick != Long.MIN_VALUE && tick - lastFeedbackTick <= 2L
                && (targetId == lastTargetId || targetId == -1)) return;
        lastFeedbackTick = tick;
        lastTargetId = targetId;

        if (target != null) {
            HitFeedbackClient.start(player.getId(), target.getId(), AttackType.THRUST);
        }
        ImpactWaveClient.spawn(impact, direction, 0.78F);
        HitFeedbackClient.spawnProjectileImpact(impact, direction);
        HitFeedbackClient.startSpearShake();
    }

    private static boolean holdingActiveSpear(LocalPlayer player) {
        if (player.isUsingItem() && isSpear(player.getUseItem())) return true;
        // The server event can arrive one client tick after use ended.
        return isSpear(player.getMainHandItem()) || isSpear(player.getOffhandItem());
    }

    private static boolean isSpear(net.minecraft.world.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return "minecraft".equals(id.getNamespace()) && id.getPath().endsWith("_spear");
    }
}
