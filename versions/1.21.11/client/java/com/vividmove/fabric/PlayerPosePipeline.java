package com.vividmove.fabric;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** Per-submit values shared by the 1.21.11 state and deferred model pipelines. */
public final class PlayerPosePipeline {
    private static final Map<LivingEntityRenderState, Float> VISUAL_STEPS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<LivingEntityRenderState, GroundFooting.Frame> GROUND_FRAMES =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<AvatarRenderState, FinalPose> FINAL_POSES =
            Collections.synchronizedMap(new WeakHashMap<>());

    private PlayerPosePipeline() {}

    public static void begin(LivingEntityRenderState state) {
        VISUAL_STEPS.remove(state);
        GROUND_FRAMES.remove(state);
        if (state instanceof AvatarRenderState avatar) FINAL_POSES.remove(avatar);
    }

    public static void setGroundFrame(LivingEntityRenderState state, GroundFooting.Frame frame) {
        GROUND_FRAMES.put(state, frame);
    }

    public static GroundFooting.Frame groundFrame(LivingEntityRenderState state) {
        return GROUND_FRAMES.get(state);
    }

    public static void setVisualStep(LivingEntityRenderState state, float step) {
        VISUAL_STEPS.put(state, step);
    }

    public static float visualStep(AvatarRenderState state) {
        return VISUAL_STEPS.getOrDefault(state, 0.0F);
    }

    /** Restores the first final pose when deferred rendering calls setupAnim again. */
    public static boolean restoreFinalPose(AvatarRenderState state, PlayerModel model) {
        FinalPose pose = FINAL_POSES.get(state);
        if (pose == null) return false;
        model.head.loadPose(pose.head);
        model.body.loadPose(pose.body);
        model.leftArm.loadPose(pose.leftArm);
        model.rightArm.loadPose(pose.rightArm);
        model.leftLeg.loadPose(pose.leftLeg);
        model.rightLeg.loadPose(pose.rightLeg);
        resetOverlayLocalPoses(model);
        return true;
    }

    public static void saveFinalPose(AvatarRenderState state, PlayerModel model) {
        resetOverlayLocalPoses(model);
        FINAL_POSES.put(state, new FinalPose(model.head.storePose(), model.body.storePose(),
                model.leftArm.storePose(), model.rightArm.storePose(), model.leftLeg.storePose(),
                model.rightLeg.storePose()));
    }

    /**
     * In 1.21.11 skin overlays are children of their inner ModelParts. Their
     * transforms are local, not parallel copies as in 1.21.1. Copying the
     * parent pose here applies every translation/rotation twice.
     */
    public static void resetOverlayLocalPoses(PlayerModel model) {
        model.hat.loadPose(PartPose.ZERO);
        model.jacket.loadPose(PartPose.ZERO);
        model.leftSleeve.loadPose(PartPose.ZERO);
        model.rightSleeve.loadPose(PartPose.ZERO);
        model.leftPants.loadPose(PartPose.ZERO);
        model.rightPants.loadPose(PartPose.ZERO);
    }

    private record FinalPose(PartPose head, PartPose body, PartPose leftArm, PartPose rightArm,
                             PartPose leftLeg, PartPose rightLeg) {}
}
