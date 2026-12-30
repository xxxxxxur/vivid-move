package com.vividmove.fabric;

public final class MovementInertia {
    public static final float MAX_HORIZONTAL_STEP = 0.65F;
    public static final float MAX_VERTICAL_STEP = 0.45F;

    private MovementInertia() {}

    public static float targetWeight(boolean runEnabled, boolean walkEnabled,
                                      float runStrength, float walkRelativeStrength,
                                      boolean runHeld, boolean walking, boolean waterborne) {
        float strength = runEnabled && runHeld ? runStrength
                : walkEnabled && (walking || waterborne) ? runStrength * walkRelativeStrength : 0.0F;
        // Water accelerates and brakes more gradually than land. At the old
        // walking amplitude its already-small impulse was barely visible.
        // Keep both existing controls, but compensate for that weaker input.
        // Increase walking on land even for existing saved strength settings;
        // running and the already-amplified swimming response stay unchanged.
        float landWalking = walking && !(runEnabled && runHeld) ? 1.75F : 1.0F;
        return strength * (waterborne ? 2.5F : landWalking);
    }

    /** Bounded spring integration prevents one tick's acceleration spike becoming a pose-frame jump. */
    public static float springVelocity(float value, float velocity, float impulse,
                                       float restoringForce, float damping, float maximumStep) {
        if (!Float.isFinite(value) || !Float.isFinite(velocity) || !Float.isFinite(impulse)) return 0.0F;
        float target = Math.max(-maximumStep, Math.min(maximumStep,
                (velocity + impulse - value * restoringForce) * damping));
        // Limit acceleration as well as displacement: rapid alternating inputs
        // must decelerate the spring before reversing its direction.
        return velocity + (target - velocity) * 0.25F;
    }
}
