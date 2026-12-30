package com.vividmove.fabric.mixin;

import com.vividmove.fabric.VividMoveAnimations;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the authored shield clip ease in instead of inheriting vanilla's binary arm snap. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelShieldPoseMixin {
    @Unique private boolean vividMove$smoothShieldPose;

    // Vanilla twists the chest and displaces both shoulders before PAL applies the attack.
    @Inject(method = "setupAttackAnimation", at = @At("HEAD"), cancellable = true)
    private void vividMove$skipVanillaSwing(LivingEntity entity, float ageInTicks, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player
                && VividMoveAnimations.replacesVanillaSwing(player)) {
            ci.cancel();
        }
    }

    @Inject(method = {"poseRightArm", "poseLeftArm"}, at = @At("HEAD"))
    private void vividMove$beginArmPose(LivingEntity entity, CallbackInfo ci) {
        vividMove$smoothShieldPose = entity instanceof AbstractClientPlayer player
                && VividMoveAnimations.smoothsVanillaShieldPose(player);
    }

    @Inject(method = {"poseRightArm", "poseLeftArm"}, at = @At("RETURN"))
    private void vividMove$endArmPose(LivingEntity entity, CallbackInfo ci) {
        vividMove$smoothShieldPose = false;
    }

    @Inject(method = "poseBlockingArm", at = @At("HEAD"), cancellable = true)
    private void vividMove$replaceBinaryBlockPose(ModelPart arm, boolean rightArm, CallbackInfo ci) {
        if (vividMove$smoothShieldPose) ci.cancel();
    }
}
