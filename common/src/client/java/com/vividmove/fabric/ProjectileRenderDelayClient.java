package com.vividmove.fabric;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.Map;
import java.util.WeakHashMap;

public final class ProjectileRenderDelayClient {
    private static final Map<Entity, Integer> FIRST_RENDER_TICKS = new WeakHashMap<>();

    private ProjectileRenderDelayClient() {}

    public static boolean shouldHide(Entity entity) {
        if (!VividMoveClientConfig.projectileRenderDelay() || !(entity instanceof Projectile)) return false;
        Integer firstTick = FIRST_RENDER_TICKS.get(entity);
        if (firstTick == null) {
            // Spawn packets can be processed before the entity tick, so the
            // first drawable frame can already have age 1. Start the one-tick
            // window at that frame; never hide an older, newly visible entity.
            if (entity.tickCount > 1) return false;
            firstTick = entity.tickCount;
            FIRST_RENDER_TICKS.put(entity, firstTick);
        }
        return entity.tickCount == firstTick;
    }
}
