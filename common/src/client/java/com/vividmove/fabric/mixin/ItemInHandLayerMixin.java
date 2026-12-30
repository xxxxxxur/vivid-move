package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.VividMoveAnimations;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
abstract class ItemInHandLayerMixin {
    @Unique private boolean vividMove$pushedItemBone;

    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void vividMove$applyThirdPersonItemBone(LivingEntity entity, ItemStack stack,
                                                     ItemDisplayContext context, HumanoidArm arm,
                                                     PoseStack poses, MultiBufferSource buffers,
                                                     int light, CallbackInfo ci) {
        vividMove$pushedItemBone = false;
        if (entity instanceof AbstractClientPlayer player
                && (context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                && VividMoveAnimations.usesItemBoneForArm(player, arm)) {
            poses.pushPose();
            if (VividMoveAnimations.applyThirdPersonItem(player, poses)) vividMove$pushedItemBone = true;
            else poses.popPose();
        }
        if (entity instanceof AbstractClientPlayer player
                && stack.getItem() instanceof net.minecraft.world.item.FishingRodItem) {
            com.vividmove.fabric.FishingLineAnchorClient.capture(player, poses);
        }
    }

    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            shift = At.Shift.AFTER))
    private void vividMove$clearThirdPersonItemBone(LivingEntity entity, ItemStack stack,
                                                     ItemDisplayContext context, HumanoidArm arm,
                                                     PoseStack poses, MultiBufferSource buffers,
                                                     int light, CallbackInfo ci) {
        if (vividMove$pushedItemBone) {
            poses.popPose();
            vividMove$pushedItemBone = false;
        }
    }
}
