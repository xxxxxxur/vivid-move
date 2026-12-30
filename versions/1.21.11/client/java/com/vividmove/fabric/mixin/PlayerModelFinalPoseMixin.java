package com.vividmove.fabric.mixin;

import com.vividmove.fabric.HitFeedbackClient;
import com.vividmove.fabric.VividMoveClientConfig;
import com.vividmove.fabric.PlayerEyeAnimation;
import com.vividmove.fabric.PlayerPosePipeline;
import com.vividmove.fabric.SimulatedLegIkClient;
import com.vividmove.fabric.VividMoveAnimations;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replays the 1.21.1 final-pose stage after PAL's 1.21.11 setupAnim hook.
 * PAL uses priority 2001. RETURN callbacks are appended in ascending mixin
 * priority, so this higher-priority callback executes after PAL and is also
 * invoked during deferred main-model drawing.
 */
@Mixin(value = PlayerModel.class, priority = 2100)
abstract class PlayerModelFinalPoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",
            at = @At("RETURN"))
    private void vividMove$applyFinalPose(AvatarRenderState state, CallbackInfo ci) {
        AbstractClientPlayer player = vividMove$player(state);
        if (player == null) return;
        PlayerModel model = (PlayerModel) (Object) this;
        // LivingEntityRenderer prepares layers eagerly but draws the main model
        // later. Reuse one exact final pose so the eyes and head cannot advance
        // the smoothing solver independently within the same rendered frame.
        if (PlayerPosePipeline.restoreFinalPose(state, model)) return;
        float partialTick = net.minecraft.client.Minecraft.getInstance().getDeltaTracker()
                .getGameTimeDeltaPartialTick(false);
        boolean animationsEnabled = VividMoveAnimations.playerAnimationsEnabled(player);

        boolean thirdPartyPose = VividMoveAnimations.hasHigherPriorityAnimation(player);
        if (animationsEnabled && !thirdPartyPose) {
            VividMoveAnimations.applyCrouchPose(player, model.body, model.head, model.leftArm,
                    model.rightArm, model.leftLeg, model.rightLeg, partialTick);
            if (player.isCrouching() || VividMoveAnimations.smoothedCrouchPoseWeight(player, partialTick) > 0) {
                PlayerPosePipeline.resetOverlayLocalPoses(model);
            }
        }
        HitFeedbackClient.applyPlayer(player.getId(), model.body, model.head,
                model.leftArm, model.rightArm, model.leftLeg, model.rightLeg);

        if (animationsEnabled && !thirdPartyPose) {
            SimulatedLegIkClient.applyLegIk(player, model.leftLeg, model.rightLeg,
                    PlayerPosePipeline.visualStep(state), partialTick);
            SimulatedLegIkClient.applyLandingIk(model.leftLeg, model.rightLeg,
                    VividMoveAnimations.landingCompressionPixels(player, partialTick));
            VividMoveAnimations.plantFeet(player, PlayerPosePipeline.groundFrame(state),
                    model.leftLeg, model.rightLeg, partialTick);
        }
        boolean worldView = net.minecraft.client.Minecraft.getInstance().screen == null
                && !player.isPassenger();
        if (animationsEnabled && worldView) {
            VividMoveAnimations.applyUpperBodyViewFollow(player, model.body, model.head,
                    model.leftArm, model.rightArm, partialTick);
        }
        VividMoveAnimations.finishUpperBody(player, PlayerPosePipeline.groundFrame(state),
                model.body, model.leftArm, model.rightArm, partialTick);
        if (!VividMoveClientConfig.palHeadCompatibility() && animationsEnabled && !thirdPartyPose && worldView) {
            VividMoveAnimations.applyViewFacingHead(player, model.head, partialTick);
        } else if (!VividMoveClientConfig.palHeadCompatibility() || !animationsEnabled || thirdPartyPose) {
            VividMoveAnimations.resetHeadSolver(player);
        }
        if (animationsEnabled && !VividMoveClientConfig.palHeadCompatibility()) {
            model.head.xRot += (float) Math.toRadians(12.0F) * PlayerEyeAnimation.headDroop(player);
        }
        PlayerPosePipeline.saveFinalPose(state, model);
    }

    private static AbstractClientPlayer vividMove$player(AvatarRenderState state) {
        if (state.id == 0) return null;
        var level = net.minecraft.client.Minecraft.getInstance().level;
        return level != null && level.getEntity(state.id) instanceof AbstractClientPlayer player
                ? player : null;
    }

}
