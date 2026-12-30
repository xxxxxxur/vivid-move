package com.vividmove.fabric;

/** One vertical pulse per descent. Vanilla clears fallDistance on contact,
 * so measure the drop from the apex using the same samples as locomotion. */
final class LandingCamera {
    private double drop;
    private double speed;
    private int age = 12;
    private float amplitude;
    private boolean water;

    void tick(double dy, boolean onGround, boolean inWater, boolean reset, int minimumHeight) {
        if (reset) {
            drop = speed = 0;
            amplitude = 0;
            return;
        }
        if (age < 12) age++;
        if (dy > 0) {
            drop = speed = 0;
        } else {
            drop -= dy;
            speed = Math.max(speed, -dy);
        }
        if (!onGround && !inWater) return;
        if (drop >= minimumHeight && speed > 0.25) {
            water = inWater;
            float energy = (float) Math.clamp((drop - minimumHeight) / 12, 0, 1);
            amplitude = (0.045F + 0.085F * energy) * (float) Math.min(speed / 0.6, 1);
            age = 0;
        }
        drop = speed = 0;
    }

    float offset(float partialTick, float groundStrength, float waterStrength) {
        if (amplitude == 0) return 0;
        float t = age + partialTick;
        if (water) {
            // Water absorbs the impact over a longer downstroke without a hard rebound.
            return amplitude * waterStrength * 0.72F * pulse(t, 3.5F, 11);
        }
        float compression = pulse(t, 1.3F, 4.2F);
        float recovery = pulse(t - 4.2F, 1.1F, 3);
        return amplitude * groundStrength * (compression - 0.16F * recovery);
    }

    private static float pulse(float t, float peak, float end) {
        if (t <= 0 || t >= end) return 0;
        float x = t < peak ? t / peak : (end - t) / (end - peak);
        return x * x * (3 - 2 * x);
    }
}
