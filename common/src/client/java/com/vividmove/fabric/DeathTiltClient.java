package com.vividmove.fabric;

import com.mojang.math.Axis;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.WeakHashMap;

/** Remembers world-space knockback independently of hit-feedback settings. */
public final class DeathTiltClient {
    private static final Map<LivingEntity, State> STATES = new WeakHashMap<>();
    private static final double MIN_HORIZONTAL_SPEED_SQUARED = 1.0E-4D;

    private DeathTiltClient() {}

    public static void clear() {
        STATES.clear();
    }

    public static void observe(LivingEntity entity, Vec3 previousVelocity, boolean newHurt) {
        if (!VividMoveClientConfig.directionalDeathTilt()) {
            STATES.remove(entity);
            return;
        }
        State state = STATES.computeIfAbsent(entity, ignored -> new State());
        boolean dying = entity.isDeadOrDying();
        if (!dying) state.deathDirection = null;
        if (newHurt) {
            state.hitDirection = null;
            state.hurtTick = entity.tickCount;
        }
        // Hurt and motion packets can arrive on adjacent client ticks. Accept
        // a late impulse briefly, but never let friction turn the corpse back
        // around or keep changing its direction throughout the death animation.
        boolean recentHurt = entity.tickCount - state.hurtTick <= 3;
        if ((recentHurt || dying) && (!dying || entity.deathTime <= 2)) {
            Vec3 velocity = entity.getDeltaMovement();
            Vec3 impulse = previousVelocity == null ? velocity : velocity.subtract(previousVelocity);
            if (horizontal(impulse) != null && (newHurt
                    || impulse.x * velocity.x + impulse.z * velocity.z > 0.0D)) {
                state.hitDirection = horizontal(impulse);
                if (dying) state.deathDirection = state.hitDirection;
            }
        }
        if (dying && state.deathDirection == null) {
            state.deathDirection = recentHurt ? state.hitDirection : null;
            if (state.deathDirection == null) state.deathDirection = horizontal(entity.getDeltaMovement());
            if (state.deathDirection == null) {
                var source = entity.getLastDamageSource();
                Vec3 origin = source == null ? null : source.getSourcePosition();
                if (origin != null) state.deathDirection = horizontal(entity.position().subtract(origin));
            }
        }
    }

    public static Quaternionf rotation(LivingEntity entity, float bodyYaw, float degrees, Axis vanillaAxis) {
        if (!VividMoveClientConfig.directionalDeathTilt() || entity == null || !entity.isDeadOrDying()) {
            return vanillaAxis.rotationDegrees(degrees);
        }
        State state = STATES.get(entity);
        if (state == null || state.deathDirection == null) return vanillaAxis.rotationDegrees(degrees);
        // setupRotations has already applied Y(180 - bodyYaw). Undo that yaw
        // when expressing the world-space fall direction in the model's frame.
        Vec3 direction = state.deathDirection;
        double yaw = Math.toRadians(180.0F - bodyYaw);
        float localX = (float) (Math.cos(yaw) * direction.x - Math.sin(yaw) * direction.z);
        float localZ = (float) (Math.sin(yaw) * direction.x + Math.cos(yaw) * direction.z);
        // axis cross UP = fall direction; keep vanilla's angle and timing.
        return new Quaternionf().rotationAxis((float) Math.toRadians(degrees), localZ, 0.0F, -localX);
    }

    private static Vec3 horizontal(Vec3 vector) {
        double lengthSquared = vector.x * vector.x + vector.z * vector.z;
        return lengthSquared < MIN_HORIZONTAL_SPEED_SQUARED ? null
                : new Vec3(vector.x, 0.0D, vector.z).scale(1.0D / Math.sqrt(lengthSquared));
    }

    private static final class State {
        private int hurtTick = -1000;
        private Vec3 hitDirection;
        private Vec3 deathDirection;
    }
}
