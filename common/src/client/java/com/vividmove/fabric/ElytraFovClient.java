package com.vividmove.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** Smooth speed-driven FOV addition used only while actively fall-flying. */
public final class ElytraFovClient {
    private static float previousAddition;
    private static float addition;

    private ElytraFovClient() {}

    public static void tick(Minecraft client) {
        previousAddition = addition;
        float target = 0.0F;
        if (client.player != null && client.player.isFallFlying()
                && VividMoveClientConfig.elytraSpeedFov()) {
            // Below 0.45 blocks/tick the flight is effectively coasting. Above
            // it, FOV grows continuously with total air speed and reaches the
            // default 18-degree addition at 1.8 blocks/tick.
            float speed = (float) client.player.getDeltaMovement().length();
            float normalized = Mth.clamp((speed - 0.45F) / 1.35F, 0.0F, 1.0F);
            float eased = normalized * normalized * (3.0F - 2.0F * normalized);
            target = 18.0F * eased * VividMoveClientConfig.elytraSpeedFovStrength();
        }
        addition += (target - addition) * 0.24F;
        if (Math.abs(target - addition) < 0.01F) addition = target;
    }

    public static float adjust(float original, float partialTick) {
        if (!VividMoveClientConfig.elytraSpeedFov()) return original;
        return original + Mth.lerp(partialTick, previousAddition, addition);
    }

    public static double adjust(double original, float partialTick) {
        return original + (adjust(0.0F, partialTick));
    }
}
