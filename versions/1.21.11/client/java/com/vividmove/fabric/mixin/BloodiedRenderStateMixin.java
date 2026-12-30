package com.vividmove.fabric.mixin;

import com.vividmove.fabric.BloodRenderStateAccess;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
abstract class BloodiedRenderStateMixin implements BloodRenderStateAccess {
    @Unique private double vividMove$blood;
    @Unique private boolean vividMove$player;

    @Override
    public void vividMove$setBlood(double blood, boolean player) {
        vividMove$blood = blood;
        vividMove$player = player;
    }

    @Override public double vividMove$getBlood() { return vividMove$blood; }
    @Override public boolean vividMove$isPlayer() { return vividMove$player; }
}
