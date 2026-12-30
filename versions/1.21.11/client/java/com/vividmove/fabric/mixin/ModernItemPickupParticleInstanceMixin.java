package com.vividmove.fabric.mixin;

import com.vividmove.fabric.ItemPickupAnimationClient;
import com.vividmove.fabric.ModernPickupParticleAccess;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ItemPickupParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Captures the interpolated pickup scale while modern particle state is extracted. */
@Pseudo
@Mixin(targets = "net.minecraft.client.particle.ItemPickupParticleGroup$ParticleInstance")
abstract class ModernItemPickupParticleInstanceMixin {
    @Inject(method = "fromParticle", at = @At("HEAD"), require = 0)
    private static void vividMove$capturePickupScale(ItemPickupParticle particle, Camera camera,
                                                      float partialTick,
                                                      CallbackInfoReturnable<Object> cir) {
        ModernPickupParticleAccess access = (ModernPickupParticleAccess) particle;
        ItemPickupAnimationClient.captureModernScale(access.vividMove$pickupRenderState(),
                access.vividMove$pickupLife(), partialTick);
    }
}
