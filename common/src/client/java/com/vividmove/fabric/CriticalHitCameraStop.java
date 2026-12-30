package com.vividmove.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Holds camera translation only; render-time rotation and hit shake remain live. */
public final class CriticalHitCameraStop {
    private static Entity owner;
    private static Object level;
    private static Object perspective;
    private static Vec3 lastPosition;
    private static Vec3 heldPosition;
    private static int remainingTicks;

    private CriticalHitCameraStop() {}

    public static void start(AbstractClientPlayer player) {
        Minecraft client = Minecraft.getInstance();
        if (!VividMoveClientConfig.criticalFreeze() || player != client.player
                || client.getCameraEntity() != player) return;
        if (owner != player || level != client.level
                || perspective != client.options.getCameraType()) reset();
        if (remainingTicks == 0) heldPosition = lastPosition;
        remainingTicks = Math.max(remainingTicks, VividMoveClientConfig.criticalFreezeTicks());
    }

    public static void tick() {
        if (remainingTicks > 0 && --remainingTicks == 0) heldPosition = null;
    }

    public static Vec3 position(Entity entity, Vec3 current) {
        Minecraft client = Minecraft.getInstance();
        Object cameraType = client.options.getCameraType();
        if (entity != client.player || entity != client.getCameraEntity()) {
            reset();
            return current;
        }
        if (owner != entity || level != client.level || perspective != cameraType) {
            // A pending first-frame stop has no previous camera position to reuse.
            boolean pending = owner == null && remainingTicks > 0;
            int ticks = remainingTicks;
            reset();
            owner = entity;
            level = client.level;
            perspective = cameraType;
            if (pending) remainingTicks = ticks;
        }
        if (!VividMoveClientConfig.criticalFreeze()) {
            remainingTicks = 0;
            heldPosition = null;
        }
        if (remainingTicks > 0) {
            if (heldPosition == null) heldPosition = current;
            lastPosition = heldPosition;
            return heldPosition;
        }
        lastPosition = current;
        return current;
    }

    public static void reset() {
        owner = null;
        level = null;
        perspective = null;
        lastPosition = null;
        heldPosition = null;
        remainingTicks = 0;
    }
}
