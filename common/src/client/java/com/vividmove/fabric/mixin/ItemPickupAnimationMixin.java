package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.ItemPickupAnimationClient;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ItemPickupParticle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pickup plane and scale animation for the legacy direct entity renderer. */
@Mixin(ItemPickupParticle.class)
abstract class ItemPickupAnimationMixin {
    @Shadow private int life;

    @Inject(method = "<init>(Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;Lnet/minecraft/client/renderer/RenderBuffers;Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)V",
            at = @At("TAIL"))
    private void vividMove$spawnPickupPlane(EntityRenderDispatcher dispatcher, RenderBuffers buffers,
                                             ClientLevel level, Entity item, Entity target,
                                             CallbackInfo ci) {
        ItemPickupAnimationClient.spawnPlane(item.getX(),
                item.getY() + item.getBbHeight() * 0.5D, item.getZ());
    }

    @Redirect(method = "render(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/client/Camera;F)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void vividMove$renderScaledPickup(EntityRenderDispatcher dispatcher, Entity entity,
                                               double x, double y, double z, float yaw,
                                               float partialTick, PoseStack poses,
                                               MultiBufferSource buffers, int light) {
        poses.pushPose();
        float scale = ItemPickupAnimationClient.scale(life, partialTick);
        poses.scale(scale, scale, scale);
        dispatcher.render(entity, x, y, z, yaw, partialTick, poses, buffers, light);
        poses.popPose();
    }
}
