package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Client-observed spawn and large-position-change effects for non-player living entities. */
public final class EntityTeleportAnimation {
    public static final int DURATION_TICKS = 5;
    private static final double TELEPORT_DISTANCE_SQR = 16.0D;
    private static final Map<Integer, State> STATES = new HashMap<>();
    private static Object levelIdentity;
    private static long tick;

    private EntityTeleportAnimation() {}

    public static void tick(Minecraft client) {
        tick++;
        if (client.level == null) {
            STATES.clear();
            levelIdentity = null;
            return;
        }
        if (levelIdentity != client.level) {
            STATES.clear();
            levelIdentity = client.level;
        }
        if (!effectsEnabled()) {
            STATES.clear();
            return;
        }

        Set<Integer> present = tick % 200L == 0L ? new HashSet<>() : null;
        for (net.minecraft.world.entity.Entity entity : client.level.entitiesForRendering()) {
            // This feature is deliberately living-entity-only. Boats and
            // minecarts are therefore excluded alongside all other vehicles.
            if (!(entity instanceof LivingEntity living)
                    || living instanceof AbstractClientPlayer || living.isRemoved()) continue;
            if (present != null) present.add(living.getId());
            State state = STATES.get(living.getId());
            boolean triggered = false;
            if (state == null || state.entityIdentity != living) {
                state = new State(living);
                STATES.put(living.getId(), state);
                start(living, state);
                triggered = true;
            } else {
                double dx = living.getX() - state.lastX;
                double dy = living.getY() - state.lastY;
                double dz = living.getZ() - state.lastZ;
                if (dx * dx + dy * dy + dz * dz >= TELEPORT_DISTANCE_SQR) {
                    start(living, state);
                    triggered = true;
                }
            }
            state.lastX = living.getX();
            state.lastY = living.getY();
            state.lastZ = living.getZ();
            if (!triggered && state.effectTicks > 0) state.effectTicks--;
        }
        if (present != null) STATES.keySet().removeIf(id -> !present.contains(id));
    }

    private static void start(LivingEntity entity, State state) {
        state.effectTicks = DURATION_TICKS;
        ImpactWaveClient.spawn(new Vec3(entity.getX(),
                        entity.getY() + entity.getBbHeight() * 0.5D, entity.getZ()),
                new Vec3(0.0D, 1.0D, 0.0D),
                Math.max(1.0F, VividMoveClientConfig.teleportEffectsStrength()),
                0.16F * Math.min(1.0F, VividMoveClientConfig.teleportEffectsStrength()));
    }

    public static void apply(LivingEntity entity, PoseStack poses, float partialTick) {
        if (entity instanceof AbstractClientPlayer || !effectsEnabled()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || entity.level() != client.level) return;
        if (levelIdentity != client.level) {
            STATES.clear();
            levelIdentity = client.level;
        }
        State state = STATES.get(entity.getId());
        if (state == null || state.entityIdentity != entity) {
            // Spawn packets can arrive after END_CLIENT_TICK. Initializing here
            // makes the very first rendered frame use the squash animation.
            state = new State(entity);
            STATES.put(entity.getId(), state);
            start(entity, state);
        } else {
            double dx = entity.getX() - state.lastX;
            double dy = entity.getY() - state.lastY;
            double dz = entity.getZ() - state.lastZ;
            if (dx * dx + dy * dy + dz * dz >= TELEPORT_DISTANCE_SQR) {
                // Detect a snap before the next client tick when the packet was
                // handled between ticking and rendering.
                start(entity, state);
            }
            state.lastX = entity.getX();
            state.lastY = entity.getY();
            state.lastZ = entity.getZ();
        }
        if (state.effectTicks <= 0) return;
        applySquash(poses, state.effectTicks, partialTick);
    }

    private static boolean effectsEnabled() {
        return VividMoveClientConfig.mobTeleportEffects()
                && VividMoveClientConfig.teleportEffects()
                && VividMoveClientConfig.teleportEffectsStrength() > 0.0F;
    }

    /** Non-player teleport effect. Players settle through a rigid upper-body rotation. */
    public static void applySquash(PoseStack poses, int effectTicks, float partialTick) {
        float progress = net.minecraft.util.Mth.clamp(
                (DURATION_TICKS - effectTicks + partialTick) / DURATION_TICKS,
                0.0F, 1.0F);
        // Hold the zero-width silhouette for the first full tick, then return
        // over 0.20 seconds with a restrained overshoot.
        float returnProgress = net.minecraft.util.Mth.clamp((progress - 0.20F) / 0.80F,
                0.0F, 1.0F);
        float remaining = 1.0F - returnProgress;
        float curve = 1.0F - remaining * remaining * remaining
                + (float) Math.sin(returnProgress * Math.PI * 3.0D) * remaining * 0.12F;
        float effectStrength = VividMoveClientConfig.teleportEffectsStrength();
        float horizontal = net.minecraft.util.Mth.lerp(effectStrength,
                1.0F, net.minecraft.util.Mth.lerp(curve, 0.0F, 1.0F));
        float vertical = net.minecraft.util.Mth.lerp(effectStrength,
                1.0F, net.minecraft.util.Mth.lerp(curve, 2.8F, 1.0F));
        poses.scale(horizontal, vertical, horizontal);
    }

    private static final class State {
        private final Object entityIdentity;
        private double lastX;
        private double lastY;
        private double lastZ;
        private int effectTicks;

        private State(LivingEntity entity) {
            entityIdentity = entity;
            lastX = entity.getX();
            lastY = entity.getY();
            lastZ = entity.getZ();
        }
    }
}
