package com.vividmove.fabric;

/** Keeps a passive walk-off in stride while the feet can reach a nearby tread. */
public final class GroundAirTransition {
    private int airborneTicks;
    private boolean committed;
    private boolean passiveDescent;

    public boolean delay(boolean airborne, double verticalVelocity, boolean immediateAir) {
        return delay(airborne, verticalVelocity, immediateAir, false);
    }

    public boolean delay(boolean airborne, double verticalVelocity, boolean immediateAir, boolean nearbyFloor) {
        if (!airborne) {
            airborneTicks = 0;
            committed = false;
            passiveDescent = false;
            return false;
        }
        // Zero velocity is common on the first walk-off frame. Only upward
        // motion bypasses the delay; a later jump apex never starts it again.
        if (immediateAir || verticalVelocity > 0) {
            committed = true;
            passiveDescent = false;
        } else if (!committed && airborneTicks >= (nearbyFloor ? 7 : 5)) {
            committed = true;
            passiveDescent = true;
        }
        airborneTicks++;
        return !committed;
    }

    /** True after a held walk-off commits to air, until ground is reached again. */
    public boolean passiveDescent() {
        return committed && passiveDescent;
    }
}
