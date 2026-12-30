package com.vividmove.fabric.mixin;

import com.vividmove.fabric.HitFeedbackClient;
import com.vividmove.fabric.VividMoveClientConfig;
import com.vividmove.fabric.LegacyPlayerPosePipeline;
import com.vividmove.fabric.LegacyHeadRenderOverride;
import com.vividmove.fabric.PlayerEyeAnimation;
import com.vividmove.fabric.SimulatedLegIkClient;
import com.vividmove.fabric.VividMoveAnimations;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Older renderer equivalent of the 1.21.11 final-pose stage. Keeping the
 * correction on PlayerModel's RETURN means it observes exactly the pose PAL
 * just wrote, without a second renderer-local yaw interpretation.
 */
@Mixin(value = PlayerModel.class, priority = 2100)
abstract class PlayerModelFinalPoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", at = @At("RETURN"))
    private void vividMove$applyFinalPose(Entity entity, float limbSwing, float limbAmount,
                                          float age, float netHeadYaw, float headPitch,
                                          CallbackInfo ci) {
        if (!(entity instanceof AbstractClientPlayer player)) return;
        PlayerModel<?> model = (PlayerModel<?>) (Object) this;
        float partialTick = net.minecraft.client.Minecraft.getInstance().getTimer()
                .getGameTimeDeltaPartialTick(false);
        if (LegacyPlayerPosePipeline.restoreFinalPose(player, model)) {
            LegacyHeadRenderOverride.register(player, model.head, model.hat, partialTick);
            return;
        }
        boolean animationsEnabled = VividMoveAnimations.playerAnimationsEnabled(player);

        boolean thirdPartyPose = VividMoveAnimations.hasHigherPriorityAnimation(player);
        if (animationsEnabled && !thirdPartyPose) {
            VividMoveAnimations.applyCrouchPose(player, model.body, model.head, model.leftArm,
                    model.rightArm, model.leftLeg, model.rightLeg, partialTick);
        }
        HitFeedbackClient.applyPlayer(player.getId(), model.body, model.head,
                model.leftArm, model.rightArm, model.leftLeg, model.rightLeg);

        if (animationsEnabled && !thirdPartyPose) {
            SimulatedLegIkClient.applyLegIk(player, model.leftLeg, model.rightLeg,
                    SimulatedLegIkClient.visualStepOffset(player, partialTick), partialTick);
            SimulatedLegIkClient.applyLandingIk(model.leftLeg, model.rightLeg,
                    VividMoveAnimations.landingCompressionPixels(player, partialTick));
        }
        boolean worldView = net.minecraft.client.Minecraft.getInstance().screen == null
                && !player.isPassenger();
        if (animationsEnabled && worldView) {
            VividMoveAnimations.applyUpperBodyViewFollow(player, model.body, model.head,
                    model.leftArm, model.rightArm, partialTick);
        }
        if (!VividMoveClientConfig.palHeadCompatibility() && animationsEnabled && !thirdPartyPose && worldView) {
            VividMoveAnimations.applyViewFacingHead(player, model.head, partialTick);
        } else if (!VividMoveClientConfig.palHeadCompatibility() || !animationsEnabled || thirdPartyPose) {
            VividMoveAnimations.resetHeadSolver(player);
        }
        if (animationsEnabled && !VividMoveClientConfig.palHeadCompatibility()) {
            model.head.xRot += (float) Math.toRadians(12.0F) * PlayerEyeAnimation.headDroop(player);
        }
        vividMove$copyOverlays(model);
        LegacyHeadRenderOverride.register(player, model.head, model.hat, partialTick);
        LegacyPlayerPosePipeline.saveFinalPose(player, model);
    }


    private static void vividMove$copyOverlays(PlayerModel<?> model) {
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }
}
