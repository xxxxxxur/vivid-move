package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Vector3f;

/** Hit pivots in LivingEntityRenderer's mirrored, scaled model coordinates. */
public final class HitReactionTransform {
    // LivingEntityRenderer translates by -1.501 after mirroring/scaling the model.
    static final float FEET_Y = 1.501F;

    private HitReactionTransform() {}

    public static float bodyPivotY(PoseStack poses, float worldHeight) {
        float scaleY = poses.last().pose().getScale(new Vector3f()).y;
        return scaleY > 1e-6F && Float.isFinite(scaleY) && Float.isFinite(worldHeight)
                ? FEET_Y - Math.max(0, worldHeight) / (2 * scaleY) : FEET_Y;
    }

    public static void rotate(PoseStack poses, float pivotY, float x, float y, float z) {
        poses.translate(0, pivotY, 0);
        poses.mulPose(Axis.ZP.rotationDegrees(z));
        poses.mulPose(Axis.YP.rotationDegrees(y));
        poses.mulPose(Axis.XP.rotationDegrees(x));
        poses.translate(0, -pivotY, 0);
    }

    public static void squash(PoseStack poses, float width, float height) {
        poses.translate(0, FEET_Y, 0);
        poses.scale(width, height, width);
        poses.translate(0, -FEET_Y, 0);
    }
}
