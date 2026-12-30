package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.VehiclePlacementAnimation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.minecraft.client.renderer.entity.MinecartRenderer")
abstract class MinecartPlacementAnimationMixin {
    @Unique private boolean vividMove$placementPose;
    @Inject(method = "render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), require = 0)
    private void vividMove$begin(Entity entity, float yaw, float partialTick, PoseStack poses,
                                 MultiBufferSource buffers, int light, CallbackInfo ci) {
        vividMove$placementPose = VehiclePlacementAnimation.apply(entity, poses, partialTick);
    }
    @Inject(method = "render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("RETURN"), require = 0)
    private void vividMove$end(Entity entity, float yaw, float partialTick, PoseStack poses,
                               MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (vividMove$placementPose) poses.popPose();
        vividMove$placementPose = false;
    }
}
