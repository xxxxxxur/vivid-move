package com.vividmove.combat;

import java.util.Locale;

/** Physical attack classification. This does not replace Minecraft's DamageType. */
public enum AttackAttribute {
    BLUNT,
    PIERCE,
    SLASH;

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
