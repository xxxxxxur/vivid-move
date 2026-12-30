package com.vividmove.fabric;

/** Renderer-independent trail coverage and lighting rules. */
public final class SwordTrailRenderData {
    public static final int FULL_BRIGHT = 0x00F000F0;

    private SwordTrailRenderData() {}

    public static int light(int worldLight, boolean emissive) {
        return emissive ? FULL_BRIGHT : worldLight;
    }

    public static float lifeU(double age, double lifetime, boolean fade) {
        if (!fade) return 0.0F;
        if (!Double.isFinite(age) || !Double.isFinite(lifetime) || lifetime <= 0.0D) return 1.0F;
        return (float) Math.max(0.0D, Math.min(1.0D, age / lifetime));
    }
}
