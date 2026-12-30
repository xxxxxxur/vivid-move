package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.VividMoveAnimations;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the armor equip scale independent from the optional blood renderer. */
@Mixin(HumanoidArmorLayer.class)
abstract class HumanoidArmorEquipAnimationMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void vividMove$pushArmorCurve(PoseStack poses, MultiBufferSource buffers, int light,
                                          LivingEntity entity, float limbSwing, float limbAmount,
                                          float partialTick, float age, float yaw, float pitch,
                                          CallbackInfo ci) {
        poses.pushPose();
        if (entity instanceof AbstractClientPlayer player) {
            float scale = VividMoveAnimations.armorEquipScale(player, partialTick);
            poses.scale(scale, scale, scale);
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void vividMove$popArmorCurve(PoseStack poses, MultiBufferSource buffers, int light,
                                         LivingEntity entity, float limbSwing, float limbAmount,
                                         float partialTick, float age, float yaw, float pitch,
                                         CallbackInfo ci) {
        poses.popPose();
    }
}
