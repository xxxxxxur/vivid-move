package com.vividmove.fabric.mixin;

import com.vividmove.fabric.BloodRenderStateAccess;
import com.vividmove.fabric.BloodVisualState;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class BloodiedLivingEntityRenderStateMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"), require = 0)
    private void vividMove$storeBlood(LivingEntity entity, LivingEntityRenderState state,
                                      float partialTick, CallbackInfo ci) {
        if (state instanceof BloodRenderStateAccess bloodState) {
            bloodState.vividMove$setBlood(BloodVisualState.bodyBlood(entity), entity instanceof Player);
        }
    }
}
