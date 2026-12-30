package com.vividmove.fabric;

import net.minecraft.world.entity.LivingEntity;

/** Separates upright surface floating from actual swimming and grounded wading. */
public enum WaterMovementState {
    NONE,
    SWIMMING,
    SURFACE_AIR;

    public boolean usesVanillaBodyYaw(boolean sprinting) {
        // Upright swim clips already contain their sideways turn. Adding
        // vanilla's movement-facing yaw turns that pose twice. Sprint swimming
        // still uses vanilla's facing along with its horizontal swim pose.
        return this == SWIMMING && sprinting;
    }

    public static WaterMovementState resolve(LivingEntity player) {
        if (player.isPassenger() || player.isFallFlying()) return NONE;
        // Preserve the swim pose at the surface and when brushing the seabed.
        if (player.isUnderWater() || player.isSwimming()) return SWIMMING;
        if (player.isInWater() && !player.onGround()) return SURFACE_AIR;
        return NONE;
    }
}
