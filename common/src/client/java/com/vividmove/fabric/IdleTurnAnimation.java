package com.vividmove.fabric;

/** Render-frame interpolation for the tick-driven idle turn-in-place leg cycle. */
public final class IdleTurnAnimation {
    // At the pelvis speed limit a step covers 21 degrees in six ticks. A slow
    // turn accumulates the same angle, then takes a smaller, complete step.
    private static final int STEP_TICKS = 6;
    private static final float STEP_DEGREES = 21;
    private float pendingYaw;
    private float peak;
    private float turnDirection;
    private boolean raiseLeft;
    private int elapsed = STEP_TICKS;

    IdleTurnAnimation() {}

    void reset() {
        pendingYaw = 0;
        peak = 0;
        elapsed = STEP_TICKS;
    }

    void advance(float pelvisTurn) {
        pendingYaw += pelvisTurn;
        if (elapsed < STEP_TICKS) elapsed++;
        // Opposite turns cancel while waiting. Once airborne, finish the lift
        // before the opposite foot can leave the ground.
        if (elapsed < STEP_TICKS || Math.abs(pendingYaw) < STEP_DEGREES) return;
        turnDirection = Math.signum(pendingYaw);
        raiseLeft = peak == 0 ? turnDirection > 0 : !raiseLeft;
        peak = Math.clamp(Math.abs(pelvisTurn) / 3.5F, 0.55F, 1.0F);
        pendingYaw -= turnDirection * STEP_DEGREES;
        elapsed = 0;
    }

    float lift(float partialTick) {
        if (elapsed >= STEP_TICKS) return 0;
        double radians = phase(elapsed, elapsed + 1, partialTick) * Math.PI / STEP_TICKS;
        float height = movement(radians, peak, turnDirection);
        return raiseLeft ? height : -height;
    }

    float turnDirection() { return turnDirection; }

    public static double phase(double previous, double current, float partialTick) {
        float t = Math.max(0.0F, Math.min(1.0F, partialTick));
        return previous + (current - previous) * t;
    }

    public static float direction(float previous, float current, float partialTick) {
        float t = Math.max(0.0F, Math.min(1.0F, partialTick));
        return previous + (current - previous) * t;
    }

    public static float movement(double phase, float step, float direction) {
        return (float) Math.abs(Math.sin(phase)) * Math.max(0.0F, step) * Math.abs(direction);
    }
}
