package com.vividmove.fabric;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * Gives the immediate 1.21.1 renderer the same one-final-pose-per-render
 * contract used by the deferred 1.21.11 render-state pipeline.
 */
public final class LegacyPlayerPosePipeline {
    private static final ThreadLocal<RenderPose> CURRENT = new ThreadLocal<>();

    private LegacyPlayerPosePipeline() {}

    public static void begin(AbstractClientPlayer player, GroundFooting.Frame frame) {
        CURRENT.set(new RenderPose(player.getId(), null, frame));
    }

    public static GroundFooting.Frame groundFrame(AbstractClientPlayer player) {
        RenderPose render = CURRENT.get();
        return render != null && render.playerId == player.getId() ? render.frame : null;
    }

    /** Restores the first final pose if this render calls setupAnim again. */
    public static boolean restoreFinalPose(AbstractClientPlayer player, PlayerModel<?> model) {
        if (BetterCombatCompat.isAnimationActive(player)) return false;
        RenderPose render = CURRENT.get();
        if (render == null || render.playerId != player.getId() || render.pose == null) return false;
        render.pose.load(model);
        return true;
    }

    public static void saveFinalPose(AbstractClientPlayer player, PlayerModel<?> model) {
        if (BetterCombatCompat.isAnimationActive(player)) {
            CURRENT.remove();
            return;
        }
        RenderPose render = CURRENT.get();
        if (render == null || render.playerId != player.getId()) return;
        CURRENT.set(new RenderPose(player.getId(), FinalPose.capture(model), render.frame));
    }

    private record RenderPose(int playerId, FinalPose pose, GroundFooting.Frame frame) {}

    private record FinalPose(PartPose head, PartPose body,
                             PartPose leftArm, PartPose rightArm,
                             PartPose leftLeg, PartPose rightLeg,
                             PartPose hat, PartPose jacket,
                             PartPose leftSleeve, PartPose rightSleeve,
                             PartPose leftPants, PartPose rightPants) {
        private static FinalPose capture(PlayerModel<?> model) {
            return new FinalPose(model.head.storePose(), model.body.storePose(),
                    model.leftArm.storePose(), model.rightArm.storePose(),
                    model.leftLeg.storePose(), model.rightLeg.storePose(),
                    model.hat.storePose(), model.jacket.storePose(),
                    model.leftSleeve.storePose(), model.rightSleeve.storePose(),
                    model.leftPants.storePose(), model.rightPants.storePose());
        }

        private void load(PlayerModel<?> model) {
            model.head.loadPose(head);
            model.body.loadPose(body);
            model.leftArm.loadPose(leftArm);
            model.rightArm.loadPose(rightArm);
            model.leftLeg.loadPose(leftLeg);
            model.rightLeg.loadPose(rightLeg);
            model.hat.loadPose(hat);
            model.jacket.loadPose(jacket);
            model.leftSleeve.loadPose(leftSleeve);
            model.rightSleeve.loadPose(rightSleeve);
            model.leftPants.loadPose(leftPants);
            model.rightPants.loadPose(rightPants);
        }
    }
}
