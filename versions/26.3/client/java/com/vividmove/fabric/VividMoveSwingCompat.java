package com.vividmove.fabric;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;

/** Small adapter for the structured swing state introduced in 26.3. */
public final class VividMoveSwingCompat {
    private VividMoveSwingCompat() {}

    public static InteractionHand hand(LivingEntity entity) {
        var swing = entity.getCurrentSwing();
        return swing == null ? InteractionHand.MAIN_HAND : swing.hand();
    }

    public static int startTick(LivingEntity entity) {
        var swing = entity.getCurrentSwing();
        if (swing == null) return entity.tickCount;
        return entity.tickCount - Math.round(entity.getSwingAnimation(0.0F) * swing.durationTicks());
    }

    public static void swing(LivingEntity entity, InteractionHand hand) {
        entity.swing(hand, entity.getItemInHand(hand).getAttackAnimation(), false);
    }
}
