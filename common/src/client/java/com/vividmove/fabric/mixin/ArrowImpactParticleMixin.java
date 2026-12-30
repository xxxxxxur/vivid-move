package com.vividmove.fabric.mixin;

import com.vividmove.fabric.HitFeedbackClient;
import com.vividmove.fabric.ImpactWaveClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractArrow.class)
abstract class ArrowImpactParticleMixin {
    @Unique private boolean vividMove$impactWaveSpawned;

    @Inject(method = "tick", at = @At("HEAD"))
    private void vividMove$predictClientImpact(CallbackInfo ci) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        if (vividMove$impactWaveSpawned || !arrow.level().isClientSide
                || arrow.getOwner() != Minecraft.getInstance().player) return;
        HitResult hit = net.minecraft.world.entity.projectile.ProjectileUtil.getHitResultOnMoveVector(
                arrow, entity -> entity != arrow.getOwner() && entity.isPickable()
                        && !entity.isSpectator());
        if (hit.getType() != HitResult.Type.MISS) {
            net.minecraft.world.phys.Vec3 start = arrow.position();
            net.minecraft.world.phys.Vec3 end = start.add(arrow.getDeltaMovement());
            vividMove$spawn(hit instanceof EntityHitResult entityHit
                    ? vividMove$entityIntersection(entityHit, start, end) : hit.getLocation());
        }
    }

    @Inject(method = "onHitEntity", at = @At("HEAD"))
    private void vividMove$entityImpact(EntityHitResult hit, CallbackInfo ci) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        net.minecraft.world.phys.Vec3 movement = arrow.getDeltaMovement();
        net.minecraft.world.phys.Vec3 start = arrow.position().subtract(movement);
        net.minecraft.world.phys.Vec3 end = arrow.position().add(movement);
        vividMove$spawn(vividMove$entityIntersection(hit, start, end));
    }

    @Inject(method = "onHitBlock", at = @At("HEAD"))
    private void vividMove$blockImpact(BlockHitResult hit, CallbackInfo ci) {
        vividMove$spawn(hit.getLocation());
    }

    private void vividMove$spawn(net.minecraft.world.phys.Vec3 location) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        if (vividMove$impactWaveSpawned || !arrow.level().isClientSide
                || arrow.getOwner() != Minecraft.getInstance().player) return;
        vividMove$impactWaveSpawned = true;
        ImpactWaveClient.spawn(location, arrow.getDeltaMovement(), 0.72F);
        if (!(arrow instanceof ThrownTrident)) {
            HitFeedbackClient.spawnProjectileImpact(location, arrow.getDeltaMovement());
        }
    }

    @Unique
    private net.minecraft.world.phys.Vec3 vividMove$entityIntersection(
            EntityHitResult hit, net.minecraft.world.phys.Vec3 start,
            net.minecraft.world.phys.Vec3 end) {
        // EntityHitResult#getLocation may be constructed from Entity#position,
        // whose Y coordinate is the feet. Recompute the literal surface point
        // along this projectile's flight segment instead.
        return hit.getEntity().getBoundingBox().clip(start, end)
                .orElseGet(() -> hit.getEntity().getBoundingBox().inflate(0.3D).clip(start, end)
                        .orElse(hit.getLocation()));
    }
}
