package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.ItemPickupAnimationClient;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Applies the captured pickup scale around each submitted item render state. */
@Pseudo
@Mixin(targets = "net.minecraft.client.particle.ItemPickupParticleGroup$State")
abstract class ModernItemPickupParticleStateMixin {
    @Redirect(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lnet/minecraft/client/renderer/state/CameraRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V"),
            require = 0)
    private void vividMove$submitScaledPickup(EntityRenderDispatcher dispatcher,
                                               EntityRenderState state,
                                               CameraRenderState camera,
                                               double x, double y, double z,
                                               PoseStack poses, SubmitNodeCollector collector) {
        poses.pushPose();
        float scale = ItemPickupAnimationClient.modernScale(state);
        poses.scale(scale, scale, scale);
        dispatcher.submit(state, camera, x, y, z, poses, collector);
        poses.popPose();
    }
}
