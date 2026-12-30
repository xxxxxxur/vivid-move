package com.vividmove.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityAttackTickerAccessor {
    @Accessor("attackStrengthTicker") int vividMove$getAttackStrengthTicker();
    @Accessor("attackStrengthTicker") void vividMove$setAttackStrengthTicker(int value);
}
