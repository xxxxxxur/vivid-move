package com.vividmove.fabric.mixin;

import com.vividmove.fabric.VividMoveAnimations;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Render-state equivalent of the legacy shield-pose smoothing hook. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelShieldPoseMixin {
    @Unique private boolean vividMove$smoothShieldPose;

    // Vanilla twists the chest and displaces both shoulders before PAL applies the attack.
    @Inject(method = "setupAttackAnimation", at = @At("HEAD"), cancellable = true)
    private void vividMove$skipVanillaSwing(HumanoidRenderState state, CallbackInfo ci) {
        if (state instanceof AvatarRenderState avatar
                && vividMove$player(avatar) instanceof AbstractClientPlayer player
                && VividMoveAnimations.replacesVanillaSwing(player)) {
            ci.cancel();
        }
    }

    @Inject(method = {"poseRightArm", "poseLeftArm"}, at = @At("HEAD"))
    private void vividMove$beginArmPose(HumanoidRenderState state, CallbackInfo ci) {
        vividMove$smoothShieldPose = state instanceof AvatarRenderState avatar
                && vividMove$player(avatar) instanceof AbstractClientPlayer player
                && VividMoveAnimations.smoothsVanillaShieldPose(player);
    }

    @Inject(method = {"poseRightArm", "poseLeftArm"}, at = @At("RETURN"))
    private void vividMove$endArmPose(HumanoidRenderState state, CallbackInfo ci) {
        vividMove$smoothShieldPose = false;
    }

    @Inject(method = "poseBlockingArm", at = @At("HEAD"), cancellable = true)
    private void vividMove$replaceBinaryBlockPose(ModelPart arm, boolean rightArm, CallbackInfo ci) {
        if (vividMove$smoothShieldPose) ci.cancel();
    }

    @Unique
    private static net.minecraft.world.entity.Entity vividMove$player(AvatarRenderState state) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        return state.id == 0 || level == null ? null : level.getEntity(state.id);
    }
}
