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

/** 1.21.11+ uses render states instead of passing the boat to render(). */
@Pseudo
@Mixin(targets = "net.minecraft.client.renderer.entity.AbstractBoatRenderer")
abstract class ModernBoatPlacementAnimationMixin {
    @Unique private boolean vividMove$modernBoatPose;

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;Lnet/minecraft/client/renderer/entity/state/BoatRenderState;F)V",
            at = @At("TAIL"), require = 0)
    private void vividMove$captureBoat(@Coerce Object boat, @Coerce Object state,
                                       float partialTick, CallbackInfo ci) {
        VehiclePlacementAnimation.captureModernBoat(boat, state, partialTick);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At("HEAD"), require = 0)
    private void vividMove$beginModernBoat(@Coerce Object state, PoseStack poses,
                                           @Coerce Object collector, @Coerce Object camera,
                                           CallbackInfo ci) {
        vividMove$modernBoatPose = VehiclePlacementAnimation.applyModernBoat(state, poses);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At("RETURN"), require = 0)
    private void vividMove$endModernBoat(@Coerce Object state, PoseStack poses,
                                         @Coerce Object collector, @Coerce Object camera,
                                         CallbackInfo ci) {
        if (vividMove$modernBoatPose) poses.popPose();
        vividMove$modernBoatPose = false;
    }
}
