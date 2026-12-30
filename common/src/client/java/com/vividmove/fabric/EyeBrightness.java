package com.vividmove.fabric;

/** Half-second reversible fade from the scene's light to full-bright eyes. */
final class EyeBrightness {
    private static final int TRANSITION_TICKS = 10;
    private int previousTicks;
    private int ticks;

    static boolean enabled(VividMoveClientConfig.EyeBrightnessMode mode, boolean beneficialEffect) {
        return switch (mode) {
            case OFF -> false;
            case POSITIVE_EFFECTS -> beneficialEffect;
            case ALWAYS -> true;
        };
    }

    void tick(boolean enabled) {
        previousTicks = ticks;
        ticks = Math.max(0, Math.min(TRANSITION_TICKS, ticks + (enabled ? 1 : -1)));
    }

    int light(int sceneLight, float partialTick) {
        float fraction = Math.max(0.0F, Math.min(1.0F, partialTick));
        float progress = (previousTicks + (ticks - previousTicks) * fraction) / TRANSITION_TICKS;
        float strength = progress * progress * (3.0F - 2.0F * progress);
        if (strength <= 0.0F) return sceneLight;
        // Interpolate the two lightmap coordinates separately, never the packed
        // integer. Eyelids retain scene lighting; only the eye surface uses this.
        int block = sceneLight & 0xFFFF;
        int sky = (sceneLight >>> 16) & 0xFFFF;
        block = Math.round(block + (240 - block) * strength);
        sky = Math.round(sky + (240 - sky) * strength);
        return block | (sky << 16);
    }
}
