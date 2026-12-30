package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;

/** Maps the final PAL item bone into held-item coordinates without changing the bone. */
public final class ItemAnimationTransform {
    private ItemAnimationTransform() {}

    public static void apply(PoseStack poses, PlayerAnimBone item, boolean scalingEnabled) {
        poses.translate(-item.getPosX() / 16.0F, -item.getPosZ() / 16.0F, item.getPosY() / 16.0F);
        poses.mulPose(Axis.ZP.rotation(-item.getRotY()));
        poses.mulPose(Axis.YP.rotation(-item.getRotZ()));
        poses.mulPose(Axis.XP.rotation(-item.getRotX()));
        // Skip only the animation's scale. Keep vanilla/model sizing and the
        // incoming hand pose, including when a keyframe scales an item to zero.
        // Match the rotation axes: animation X -> item X, Y -> Z, Z -> Y.
        // Basis-direction signs cancel for scale, so do not negate the values.
        if (scalingEnabled) poses.scale(item.getScaleX(), item.getScaleZ(), item.getScaleY());
    }
}
