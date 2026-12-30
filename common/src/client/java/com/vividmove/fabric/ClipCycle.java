package com.vividmove.fabric;

/** A looping animation measured in PAL ticks. The render interval may run backward or stand still. */
final class ClipCycle {
    private float length = 1.0F;
    private float start;
    private float step;

    void start(float duration, float normalizedPhase) {
        length = duration;
        start = normalizedPhase * length;
        step = 0;
    }

    void travel(float cycles) {
        advance(cycles * length);
    }

    void advance(float ticks) {
        start = sample(1.0F);
        step = ticks;
    }

    float sample(float partialTick) {
        float time = (start + partialTick * step) % length;
        return time < 0 ? time + length : time;
    }

    boolean crossesTick(float marker) {
        if (marker >= length) return false;
        float elapsed = start - marker;
        if (elapsed < 0) elapsed += length;
        return elapsed < step;
    }

    int remainingTicks() {
        float next = sample(1.0F);
        return next < 0.0001F ? 0 : (int) Math.ceil(length - next);
    }
}
