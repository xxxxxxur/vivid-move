package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.HitFeedbackClient;
import com.vividmove.fabric.GroundFooting;
import com.vividmove.fabric.SimulatedLegIkClient;
import com.vividmove.fabric.EntityTeleportAnimation;
import com.vividmove.fabric.DeathTiltClient;
import com.vividmove.fabric.VividMoveAnimations;
import com.vividmove.fabric.VehiclePlacementAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingEntityRenderer.class, priority = 1100)
abstract class LivingEntityRendererHeadMixin {
    @Shadow protected EntityModel<?> model;
    private static final java.util.Map<LivingEntityRenderState, net.minecraft.world.entity.LivingEntity>
            vividMove$entities = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    @Redirect(method = "setupRotations", at = @At(value = "INVOKE",
            target = "Lcom/mojang/math/Axis;rotationDegrees(F)Lorg/joml/Quaternionf;", ordinal = 1),
            require = 0)
    private org.joml.Quaternionf vividMove$directionalDeathTilt(com.mojang.math.Axis axis, float degrees,
                                                               LivingEntityRenderState renderState,
                                                               PoseStack poses, float bodyYaw, float scale) {
        return DeathTiltClient.rotation(vividMove$entities.get(renderState), bodyYaw, degrees, axis);
    }

    @Redirect(method = "setupRotations", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V",
            ordinal = 1), require = 0)
    private void vividMove$directionalDeathTilt263(PoseStack targetPoses,
                                                    com.mojang.math.Axis axis, float degrees,
                                                    LivingEntityRenderState renderState,
                                                    PoseStack poses, float bodyYaw, float scale) {
        targetPoses.mulPose(DeathTiltClient.rotation(
                vividMove$entities.get(renderState), bodyYaw, degrees, axis));
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("RETURN"))
    private void vividMove$captureEntity(net.minecraft.world.entity.LivingEntity entity,
                                         LivingEntityRenderState renderState, float partialTick,
                                         CallbackInfo ci) {
        vividMove$entities.put(renderState, entity);
        HitFeedbackClient.bindRenderState(renderState, entity.getId());
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At("HEAD"))
    private void vividMove$prepare(LivingEntityRenderState renderState, PoseStack poses,
                                   SubmitNodeCollector nodes, CameraRenderState camera,
                                   CallbackInfo ci) {
        com.vividmove.fabric.PlayerPosePipeline.begin(renderState);
        AbstractClientPlayer player = vividMove$player(renderState);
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
        if (player == null) return;
        float partialTick = vividMove$partialTick();
        var offset = net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher()
                .getRenderer(renderState).getRenderOffset(renderState);
        com.vividmove.fabric.SwordTrailClient.entityRoot(player, poses, partialTick,
                renderState.x + offset.x, renderState.y + offset.y, renderState.z + offset.z, renderState.lightCoords);
        if (VividMoveAnimations.needsPoseFrame(player)) {
            com.vividmove.fabric.PlayerPosePipeline.setGroundFrame(renderState, new GroundFooting.Frame(
                    poses, renderState.x + offset.x, renderState.y + offset.y, renderState.z + offset.z));
        }
        VividMoveAnimations.prepareRenderFrame(player, partialTick);
        if (VividMoveAnimations.playerAnimationsEnabled(player)
                && !VividMoveAnimations.isInventoryPlayerPreview()
                && VividMoveAnimations.overridesVanillaBodyRotation(player)) {
            // Since 1.21.11 the yaw passed to setupRotations lives in the render
            // state rather than in an argument to LivingEntityRenderer#render.
            // Keep it in sync with the yaw used by the world-facing head solver.
            float bodyYaw = VividMoveAnimations.effectiveRendererBodyYaw(player, partialTick);
            renderState.bodyRot = bodyYaw;
        }
        // The state-based model reads its vanilla limb cycle from these fields.
        // Authored movement clips own that cycle just as they do on older versions.
        if (VividMoveAnimations.playerAnimationsEnabled(player)) {
            renderState.walkAnimationSpeed *= VividMoveAnimations.vanillaWalkPoseWeight(player, partialTick);
        }
    }

    // 1.21.11 stores the root matrix when submitModel is called, then performs
    // the actual PlayerModel#setupAnim much later in ModelFeatureRenderer. Root
    // edits made after the layer-only setupAnim therefore never reached the
    // main model. Apply them before both the main submit and all layer submits.
    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;getRenderType(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;ZZZ)Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private void vividMove$applyRootPoseBeforeSubmit(LivingEntityRenderState renderState, PoseStack poses,
                                                     SubmitNodeCollector nodes, CameraRenderState camera,
                                                     CallbackInfo ci) {
        net.minecraft.world.entity.LivingEntity entity = vividMove$entities.get(renderState);
        if (entity == null) return;
        float partialTick = vividMove$partialTick();
        AbstractClientPlayer player = vividMove$player(renderState);
        float visualStepOffset = 0.0F;
        if (player != null && VividMoveAnimations.playerAnimationsEnabled(player)) {
            SimulatedLegIkClient.applyLedgeBodySmoothing(player, poses, partialTick);
            VehiclePlacementAnimation.applyPassengerTranslation(player, poses, partialTick);
            VividMoveAnimations.applyMotionInertiaRoot(player, poses, partialTick);
            VividMoveAnimations.applyRunningTurnTilt(player, poses, partialTick);
            VividMoveAnimations.applyCrouchRootTransition(player, poses, partialTick);
            if (!player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET).isEmpty()) {
                poses.translate(0.0F, -1.0F / 18.0F, 0.0F);
            }
            visualStepOffset = SimulatedLegIkClient.applyStepSmoothing(player, poses, partialTick);
            com.vividmove.fabric.PlayerPosePipeline.setVisualStep(renderState, visualStepOffset);
        } else {
            EntityTeleportAnimation.apply(entity, poses, partialTick);
        }
        // Root feedback is model-agnostic. Apply the same whole-entity impulse
        // to every living renderer; final-model hooks add optional bone detail.
        HitFeedbackClient.applyWholeBody(entity, poses);
        if (player != null) {
            var frame = com.vividmove.fabric.PlayerPosePipeline.groundFrame(renderState);
            if (frame != null) frame.finish(poses);
            com.vividmove.fabric.SwordTrailClient.playerSpaceRoot(player, poses);
        }
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Ljava/lang/Object;)V",
                    shift = At.Shift.AFTER))
    private void vividMove$finishPose(LivingEntityRenderState renderState, PoseStack poses,
                                      SubmitNodeCollector nodes, CameraRenderState camera,
                                      CallbackInfo ci) {
        AbstractClientPlayer player = vividMove$player(renderState);
        net.minecraft.world.entity.LivingEntity entity = vividMove$entities.get(renderState);
        if (entity == null) return;
        float partialTick = vividMove$partialTick();
        if (model instanceof HumanoidModel<?> humanoid) {
            // PlayerModel is finalized from PlayerModelFinalPoseMixin. That
            // hook runs both for the layer preparation and for deferred main
            // model drawing, after PAL has written its complete pose.
            if (player == null || !(model instanceof PlayerModel)) {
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
        if (player != null && model instanceof PlayerModel) return;
    }

    private static AbstractClientPlayer vividMove$player(LivingEntityRenderState state) {
        if (!(state instanceof AvatarRenderState avatar) || avatar.id == 0) return null;
        var level = net.minecraft.client.Minecraft.getInstance().level;
        return level != null && level.getEntity(avatar.id) instanceof AbstractClientPlayer player ? player : null;
    }

    private static float vividMove$partialTick() {
        return net.minecraft.client.Minecraft.getInstance().getDeltaTracker()
                .getGameTimeDeltaPartialTick(false);
    }

}
