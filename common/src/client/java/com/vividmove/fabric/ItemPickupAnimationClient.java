package com.vividmove.fabric;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** Client-only effects layered onto vanilla's three-tick item pickup particle. */
public final class ItemPickupAnimationClient {
    private static final float PICKUP_LIFETIME_TICKS = 3.0F;
    private static final Map<Object, Float> MODERN_SCALES =
            Collections.synchronizedMap(new WeakHashMap<>());

    private ItemPickupAnimationClient() {}

    public static void spawnPlane(double x, double y, double z) {
        ImpactWaveClient.spawn(new Vec3(x, y + 0.06D, z),
                new Vec3(0.0D, 1.0D, 0.0D), 0.34F, 0.68F);
    }

    public static float scale(int life, float partialTick) {
        float progress = Mth.clamp((life + partialTick) / PICKUP_LIFETIME_TICKS,
                0.0F, 1.0F);
        float smooth = progress * progress * (3.0F - 2.0F * progress);
        float pop = 1.0F + Mth.sin(progress * (float) Math.PI) * 0.26F;
        return Math.max(0.025F, (1.0F - smooth) * pop);
    }

    public static void captureModernScale(Object renderState, int life, float partialTick) {
        if (renderState != null) MODERN_SCALES.put(renderState, scale(life, partialTick));
    }

    public static float modernScale(Object renderState) {
        return renderState == null ? 1.0F : MODERN_SCALES.getOrDefault(renderState, 1.0F);
    }
}
