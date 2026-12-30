package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.VehiclePlacementAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.21.11+ minecart bridge for the entity render-state pipeline. */
@Pseudo
@Mixin(targets = "net.minecraft.client.renderer.entity.AbstractMinecartRenderer")
abstract class ModernMinecartPlacementAnimationMixin {
    @Unique private boolean vividMove$modernMinecartPose;

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/vehicle/minecart/AbstractMinecart;Lnet/minecraft/client/renderer/entity/state/MinecartRenderState;F)V",
            at = @At("TAIL"), require = 0)
    private void vividMove$captureMinecart(@Coerce Object minecart, @Coerce Object state,
                                           float partialTick, CallbackInfo ci) {
        VehiclePlacementAnimation.captureModernMinecart(minecart, state, partialTick);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/MinecartRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At("HEAD"), require = 0)
    private void vividMove$beginModernMinecart(@Coerce Object state, PoseStack poses,
                                               @Coerce Object collector, @Coerce Object camera,
                                               CallbackInfo ci) {
        vividMove$modernMinecartPose = VehiclePlacementAnimation.applyModernMinecart(state, poses);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/MinecartRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At("RETURN"), require = 0)
    private void vividMove$endModernMinecart(@Coerce Object state, PoseStack poses,
                                             @Coerce Object collector, @Coerce Object camera,
                                             CallbackInfo ci) {
        if (vividMove$modernMinecartPose) poses.popPose();
        vividMove$modernMinecartPose = false;
    }
}
