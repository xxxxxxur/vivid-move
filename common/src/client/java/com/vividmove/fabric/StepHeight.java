package com.vividmove.fabric;

import java.util.ArrayDeque;

/** Smooths only terrain displacement. All coordinates remain relative to vanilla's interpolated Y. */
final class StepHeight {
    private record Change(long tick, float height, float duration) {}
    private final ArrayDeque<Change> changes = new ArrayDeque<>();
    private long tick;

    void advance(float height, float duration) {
        tick++;
        while (!changes.isEmpty() && tick - changes.getFirst().tick >= changes.getFirst().duration) {
            changes.removeFirst();
        }
        if (height != 0) changes.addLast(new Change(tick, height, duration));
    }

    void clear() {
        changes.clear();
    }

    boolean active() {
        return !changes.isEmpty();
    }

    float offset(float partialTick) {
        float offset = 0;
        // Let each riser finish independently. Restarting a single blend on
        // every stair would discard the velocity of the preceding one.
        for (Change change : changes) {
            float age = (tick - change.tick) + partialTick;
            float progress = Math.min(1, age / change.duration);
            float displayed;
            if (change.height > 0) {
                displayed = progress * progress * (3 - 2 * progress);
            } else {
                // Integrate a triangular velocity kernel over two ticks.
                // Consecutive falling samples sum to a linear velocity blend.
                float edge = Math.min(progress, 1 - progress);
                float area = 2 * edge * edge;
                displayed = progress < .5F ? area : 1 - area;
            }
            offset += change.height * (Math.min(age, 1) - displayed);
        }
        return offset;
    }
}
