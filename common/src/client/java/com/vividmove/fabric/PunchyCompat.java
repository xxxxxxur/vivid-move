package com.vividmove.fabric;

import com.vividmove.VividMove;
import net.minecraft.world.InteractionHand;

import java.lang.reflect.Method;

/** Optional bridge for Punchy's first-person attack/item state machine. */
final class PunchyCompat {
    private static boolean resolved;
    private static Method recordAttack;

    private PunchyCompat() {}

    static void recordAttack(InteractionHand hand) {
        resolve();
        if (recordAttack == null) return;
        try {
            recordAttack.invoke(null, hand);
        } catch (ReflectiveOperationException exception) {
            // Disable a bridge that no longer matches instead of breaking
            // attacks when Punchy changes its optional internal API.
            recordAttack = null;
            VividMove.LOGGER.debug("Punchy attack compatibility hook failed", exception);
        }
    }

    private static void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            Class<?> tracker = Class.forName(
                    "punchy.client.state.AttackActionTracker",
                    false,
                    PunchyCompat.class.getClassLoader());
            recordAttack = tracker.getMethod("recordAttack", InteractionHand.class);
        } catch (ClassNotFoundException | NoSuchMethodException ignored) {
            // Punchy is optional; absence is the normal case.
        }
    }
}
