package com.vividmove.mixin;

import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FoodData.class)
public interface FoodDataAccessor {
    @Accessor("exhaustionLevel") float vividMove$getExhaustionLevel();
    @Accessor("exhaustionLevel") void vividMove$setExhaustionLevel(float value);
}
