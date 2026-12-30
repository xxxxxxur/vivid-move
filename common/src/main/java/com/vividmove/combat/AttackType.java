package com.vividmove.combat;

public enum AttackType {
    THRUST,
    UPPERCUT,
    SMASH,
    SWEEP_LEFT,
    SWEEP_RIGHT;

    public String serializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}

