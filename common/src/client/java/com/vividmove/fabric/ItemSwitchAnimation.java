package com.vividmove.fabric;

/** Bezier-eased generic item motion, preserving the original overlay for authored draw clips. */
public final class ItemSwitchAnimation {
    private ItemSwitchAnimation() {}

    public static float scale(float switchProgress) {
        return scale(switchProgress, false);
    }

    public static float scale(float switchProgress, boolean authoredDraw) {
        float x = itemProgress(switchProgress, authoredDraw) - 1.0F;
        float eased = 1.0F + 2.70158F * x * x * x + 1.70158F * x * x;
        return 0.30F + 0.70F * eased;
    }

    public static float rotation(float switchProgress) {
        return rotation(switchProgress, false);
    }

    public static float rotation(float switchProgress, boolean authoredDraw) {
        float remaining = 1.0F - itemProgress(switchProgress, authoredDraw);
        return remaining * remaining * 160.0F;
    }

    private static float itemProgress(float switchProgress, boolean authoredDraw) {
        // Keep the original six-tick clock. Stateless evaluation means every
        // new selection immediately starts the effect, even during a switch.
        float progress = Math.max(0.0F, Math.min(1.0F, switchProgress));
        if (authoredDraw) return progress;
        // Cubic Bezier (0,0), (1/3,0), (2/3,1), (1,1): the time axis
        // is linear, so its eased value needs no iterative inversion. Zero
        // endpoint slopes soften the start and settle without changing the
        // existing scale overshoot, spin range, or six-tick duration.
        return progress * progress * (3.0F - 2.0F * progress);
    }
}
