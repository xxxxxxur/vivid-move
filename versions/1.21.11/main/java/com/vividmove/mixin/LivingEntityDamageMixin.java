package com.vividmove.mixin;

import com.vividmove.combat.AttackContext;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
abstract class LivingEntityDamageMixin {
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float vividMove$scaleAttackDamage(float amount) {
        return AttackContext.scaleDamage(amount, ((LivingEntity) (Object) this).getId());
    }

    @ModifyVariable(method = "knockback", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private double vividMove$scaleAttackKnockback(double strength) {
        return AttackContext.scaleKnockback(strength);
    }
}
