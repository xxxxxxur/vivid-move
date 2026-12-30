package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.VividMoveAnimations;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
abstract class ItemInHandLayerMixin {
    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void vividMove$beginSwordTrail(ArmedEntityRenderState state, ItemStackRenderState itemState,
                                           ItemStack stack, HumanoidArm arm, PoseStack poses,
                                           SubmitNodeCollector nodes, int light, CallbackInfo ci) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        var entity = state instanceof AvatarRenderState avatar && level != null
                ? level.getEntity(avatar.id) : null;
        com.vividmove.fabric.SwordTrailClient.begin(entity instanceof AbstractClientPlayer player ? player : null,
                stack, arm == HumanoidArm.RIGHT ? net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                        : net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND);
    }

    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V",
            shift = At.Shift.AFTER))
    private void vividMove$endSwordTrail(ArmedEntityRenderState state, ItemStackRenderState itemState,
                                         ItemStack stack, HumanoidArm arm, PoseStack poses,
                                         SubmitNodeCollector nodes, int light, CallbackInfo ci) {
        com.vividmove.fabric.SwordTrailClient.end();
    }

    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void vividMove$applyLayeredItemBone(ArmedEntityRenderState state,
                                                ItemStackRenderState itemState,
                                                ItemStack stack, HumanoidArm arm,
                                                PoseStack poses, SubmitNodeCollector nodes,
                                                int light, CallbackInfo ci) {
        if (!(state instanceof AvatarRenderState avatar) || avatar.id == 0) return;
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level != null && level.getEntity(avatar.id) instanceof AbstractClientPlayer player) {
            boolean shieldUse = state.ticksUsingItem(arm) != 0.0F
                    && VividMoveAnimations.replacesVanillaShieldItemTransform(player, arm, stack);
            if (!shieldUse && !VividMoveAnimations.usesItemBoneForArm(player, arm)) return;
            if (VividMoveAnimations.replacesVanillaSpearItemTransform(player, arm, stack)
                    || shieldUse) {
                // ItemInHandLayer has already appended the ArmPose use-item
                // matrix by the time this injection runs. Remove its binary
                // shield rotation (or dynamic spear rotation) so the authored
                // item bone and the action fade are the only visible curve.
                // Recreate that exact matrix from identity and append its
                // inverse, leaving the hand transform intact for our authored
                // item bone. This remains exact as Mojang's charge curve moves.
                PoseStack vanillaSpear = new PoseStack();
                var armPose = arm == HumanoidArm.RIGHT ? state.rightArmPose : state.leftArmPose;
                armPose.animateUseItem(state, vanillaSpear, state.ticksUsingItem(arm), arm, stack);
                poses.mulPose(new Matrix4f(vanillaSpear.last().pose()).invert());
            }
            if (state.attackTime > 0.0F && state.mainArm == arm
                    && state.swingAnimationType == net.minecraft.world.item.SwingAnimationType.STAB
                    && VividMoveAnimations.replacesVanillaSpearAttackItemTransform(player, arm, stack)) {
                // The original order is hand * attack * use. The use inverse
                // above is therefore followed by the attack inverse here.
                PoseStack vanillaAttack = new PoseStack();
                net.minecraft.client.model.effects.SpearAnimations.thirdPersonAttackItem(state, vanillaAttack);
                poses.mulPose(new Matrix4f(vanillaAttack.last().pose()).invert());
            }
            VividMoveAnimations.applyThirdPersonItem(player, poses);
        }
    }
}
