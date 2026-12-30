package com.vividmove.data;

import com.vividmove.combat.AttackDefinition;
import com.vividmove.combat.AttackAttribute;
import com.vividmove.combat.AttackType;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public record WeaponAttackSet(ResourceLocation item, ResourceLocation tag, AttackAttribute defaultAttackAttribute,
                              Map<AttackType, AttackDefinition> attacks) {
    public WeaponAttackSet {
        if ((item == null) == (tag == null)) {
            throw new IllegalArgumentException("Exactly one of item or tag must be supplied");
        }
        attacks = Map.copyOf(new EnumMap<>(attacks));
        Objects.requireNonNull(defaultAttackAttribute, "defaultAttackAttribute");
    }
}
