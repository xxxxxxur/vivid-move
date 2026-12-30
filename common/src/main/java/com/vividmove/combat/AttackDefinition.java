package com.vividmove.combat;

public record AttackDefinition(
        AttackType type,
        float damageMultiplier,
        float knockbackMultiplier,
        float verticalKnockback,
        AttackAttribute attackAttribute,
        float range,
        float arcDegrees,
        int maxTargets,
        int chargeFreezeTick,
        int chargeTicks,
        float chargedDamageMultiplier
) {
    public AttackDefinition {
        damageMultiplier = Math.max(0.0F, damageMultiplier);
        knockbackMultiplier = Math.max(0.0F, knockbackMultiplier);
        verticalKnockback = Math.max(0.0F, verticalKnockback);
        range = Math.max(0.1F, range);
        arcDegrees = Math.clamp(arcDegrees, 1.0F, 360.0F);
        maxTargets = Math.clamp(maxTargets, 1, 64);
        chargeFreezeTick = Math.max(0, chargeFreezeTick);
        chargeTicks = Math.max(0, chargeTicks);
        chargedDamageMultiplier = Math.max(1.0F, chargedDamageMultiplier);
    }

    public float damageForCharge(int heldTicks) {
        if (chargeTicks == 0 || heldTicks < chargeTicks) return damageMultiplier;
        return damageMultiplier * chargedDamageMultiplier;
    }

    public AttackDefinition resolve(AttackType resolvedType, AttackAttribute weaponDefault) {
        return new AttackDefinition(resolvedType, damageMultiplier, knockbackMultiplier, verticalKnockback,
                attackAttribute == null ? weaponDefault : attackAttribute, range, arcDegrees,
                maxTargets, chargeFreezeTick, chargeTicks, chargedDamageMultiplier);
    }
}
