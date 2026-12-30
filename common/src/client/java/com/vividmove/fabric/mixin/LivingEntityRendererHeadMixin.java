package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.VividMoveAnimations;
import com.vividmove.fabric.VehiclePlacementAnimation;
import com.vividmove.fabric.HitFeedbackClient;
import com.vividmove.fabric.LegacyPlayerPosePipeline;
import com.vividmove.fabric.LegacyHeadRenderOverride;
import com.vividmove.fabric.GroundFooting;
import com.vividmove.fabric.SimulatedLegIkClient;
import com.vividmove.fabric.EntityTeleportAnimation;
import com.vividmove.fabric.DeathTiltClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(value = LivingEntityRenderer.class, priority = 1100)
abstract class LivingEntityRendererHeadMixin<T extends LivingEntity, M extends EntityModel<T>> {
    @Shadow protected M model;

    // The second axis rotation in setupRotations is vanilla's death roll.
    // Change only its axis so special renderer flip angles remain intact.
    @Redirect(method = "setupRotations", at = @At(value = "INVOKE",
            target = "Lcom/mojang/math/Axis;rotationDegrees(F)Lorg/joml/Quaternionf;", ordinal = 1))
    private org.joml.Quaternionf vividMove$directionalDeathTilt(com.mojang.math.Axis axis, float degrees,
                                                               T entity, PoseStack poses, float age,
                                                               float bodyYaw, float partialTick, float scale) {
        return DeathTiltClient.rotation(entity, bodyYaw, degrees, axis);
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"))
    private void vividMove$prepareAnimationRenderClock(T entity, float entityYaw, float partialTick,
                                                        PoseStack poses, MultiBufferSource buffers,
                                                        int light, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player) {
            var position = player.getPosition(partialTick);
            var offset = net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher()
                    .getRenderer(player).getRenderOffset(player, partialTick);
            com.vividmove.fabric.SwordTrailClient.entityRoot(player, poses, partialTick,
                    position.x + offset.x, position.y + offset.y, position.z + offset.z, light);
            LegacyHeadRenderOverride.begin();
            LegacyPlayerPosePipeline.begin(player, VividMoveAnimations.needsPoseFrame(player)
                    ? new GroundFooting.Frame(poses, position.x + offset.x,
                            position.y + offset.y, position.z + offset.z) : null);
            VividMoveAnimations.prepareRenderFrame(player, partialTick);
        }
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN"))
    private void vividMove$clearHeadTargets(T entity, float entityYaw, float partialTick,
                                          PoseStack poses, MultiBufferSource buffers,
                                          int light, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer) LegacyHeadRenderOverride.begin();
    }

    // Vanilla rotates the entire rendered player with a separately smoothed
    // yBodyRot before PAL and our authored root animation run. Sampling and
    // cancelling that rotation afterward can use different interpolation
    // frames during an A/D reversal, which produces a one-frame double turn.
    // Replace the renderer input itself while one of our animations controls
    // the body, leaving no vanilla body lean/turn to stack in the first place.
    @ModifyArgs(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V"))
    private void vividMove$disableVanillaBodyRotation(Args args) {
        LivingEntity entity = args.get(0);
        if (entity instanceof AbstractClientPlayer player) {
            float partialTick = args.get(4);
            if (VividMoveAnimations.playerAnimationsEnabled(player)
                    && !VividMoveAnimations.isInventoryPlayerPreview()
                    && VividMoveAnimations.overridesVanillaBodyRotation(player)) {
                args.set(3, VividMoveAnimations.effectiveRendererBodyYaw(player, partialTick));
            }
        }
    }

    // Authored idle/ground/air clips own the limb cycle continuously, so the
    // vanilla walk amount must not animate underneath PAL's transition target.
    @ModifyArgs(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V"))
    private void vividMove$blendOutVanillaWalkPose(Args args, T entity, float entityYaw,
                                                    float partialTick, PoseStack poses,
                                                    MultiBufferSource buffers, int light) {
        if (args.get(0) instanceof AbstractClientPlayer player) {
            if (!VividMoveAnimations.playerAnimationsEnabled(player)) return;
            float vanillaWeight = VividMoveAnimations.vanillaWalkPoseWeight(player, partialTick);
            args.set(2, (float) args.get(2) * vanillaWeight);
        }
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V"))
    private void vividMove$clearPreviousHitPose(T entity, float entityYaw, float partialTick,
                                                 PoseStack poses, MultiBufferSource buffers,
                                                 int light, CallbackInfo ci) {
        if (model instanceof HumanoidModel<?> humanoid) {
            HitFeedbackClient.resetPose(humanoid.body, humanoid.head, humanoid.leftArm,
                    humanoid.rightArm, humanoid.leftLeg, humanoid.rightLeg);
            SimulatedLegIkClient.resetPose(humanoid.leftLeg, humanoid.rightLeg);
        } else if (model instanceof QuadrupedModelAccessor quadruped) {
            HitFeedbackClient.resetPose(quadruped.vividMove$getBody(), quadruped.vividMove$getHead(),
                    quadruped.vividMove$getLeftFrontLeg(), quadruped.vividMove$getRightFrontLeg(),
                    quadruped.vividMove$getLeftHindLeg(), quadruped.vividMove$getRightHindLeg());
        } else {
            HitFeedbackClient.resetDetected(model);
        }
    }

    // PlayerModelFinalPoseMixin now owns the post-PAL model correction. This
    // renderer stage retains only whole-root transforms and non-player feedback.
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",
                    shift = At.Shift.AFTER))
    private void vividMove$headFollowsCamera(T entity, float entityYaw, float partialTick,
                                             PoseStack poses, MultiBufferSource buffers,
                                             int light, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player && model instanceof PlayerModel<?>
                && VividMoveAnimations.playerAnimationsEnabled(player)) {
            SimulatedLegIkClient.applyLedgeBodySmoothing(player, poses, partialTick);
            VehiclePlacementAnimation.applyPassengerTranslation(player, poses, partialTick);
            VividMoveAnimations.applyMotionInertiaRoot(player, poses, partialTick);
            VividMoveAnimations.applyRunningTurnTilt(player, poses, partialTick);
            VividMoveAnimations.applyCrouchRootTransition(player, poses, partialTick);
            if (!player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET).isEmpty()) {
                // At this point the renderer has mirrored model Y, so negative
                // local Y raises the complete player in world space.
                poses.translate(0.0F, -1.0F / 18.0F, 0.0F);
            }
            SimulatedLegIkClient.applyStepSmoothing(player, poses, partialTick);
        } else {
            EntityTeleportAnimation.apply(entity, poses, partialTick);
        }
        // The renderer-root reaction is independent of model anatomy and must
        // affect every living entity. Bone detail remains conditional below.
        HitFeedbackClient.applyWholeBody(entity, poses);

        // KCC applies bone detail after the final animation pose. Doing it in
        // HumanoidModel#setupAnim lets PAL overwrite it afterward.
        if (model instanceof HumanoidModel<?> humanoid) {
            if (entity instanceof AbstractClientPlayer player
                    && VividMoveAnimations.playerAnimationsEnabled(player)) {
                VividMoveAnimations.applyLeashPull(player, poses, humanoid.body,
                        humanoid.leftArm, humanoid.rightArm, humanoid.leftLeg, humanoid.rightLeg,
                        partialTick);
            }
            // PlayerModelFinalPoseMixin applies this before the renderer reaches
            // this point, at the same PAL-finalization boundary as 1.21.11.
            if (!(entity instanceof AbstractClientPlayer && model instanceof PlayerModel<?>)) {
                HitFeedbackClient.apply(entity.getId(), humanoid.body, humanoid.head,
                        humanoid.leftArm, humanoid.rightArm, humanoid.leftLeg, humanoid.rightLeg);
            }
        } else if (model instanceof QuadrupedModelAccessor quadruped) {
            HitFeedbackClient.applyQuadruped(entity.getId(), quadruped.vividMove$getBody(),
                    quadruped.vividMove$getHead(), quadruped.vividMove$getLeftFrontLeg(),
                    quadruped.vividMove$getRightFrontLeg(), quadruped.vividMove$getLeftHindLeg(),
                    quadruped.vividMove$getRightHindLeg());
        } else {
            HitFeedbackClient.applyDetected(entity.getId(), model);
        }
        if (entity instanceof AbstractClientPlayer player && model instanceof PlayerModel<?> playerModel) {
            var frame = LegacyPlayerPosePipeline.groundFrame(player);
            if (frame != null) {
                frame.finish(poses);
                VividMoveAnimations.plantFeet(player, frame, playerModel.leftLeg, playerModel.rightLeg, partialTick);
            }
            VividMoveAnimations.finishUpperBody(player, frame, playerModel.body,
                    playerModel.leftArm, playerModel.rightArm, partialTick);
            // Leash pull is renderer-root aware and is applied just above, after
            // the final model hook. Refresh overlays once more so it reaches
            // sleeves, jacket and pants as well.
            playerModel.jacket.copyFrom(playerModel.body);
            playerModel.rightSleeve.copyFrom(playerModel.rightArm);
            playerModel.leftSleeve.copyFrom(playerModel.leftArm);
            playerModel.rightPants.copyFrom(playerModel.rightLeg);
            playerModel.leftPants.copyFrom(playerModel.leftLeg);
            playerModel.hat.copyFrom(playerModel.head);
            LegacyPlayerPosePipeline.saveFinalPose(player, playerModel);
            com.vividmove.fabric.SwordTrailClient.playerSpaceRoot(player, poses);
        }
    }

}
