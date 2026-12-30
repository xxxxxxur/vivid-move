package com.vividmove.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Player.class)
public interface PlayerAttackInvoker {
    @Invoker("getEnchantedDamage")
    float vividMove$getEnchantedDamage(Entity target, float baseDamage, DamageSource source);
}
