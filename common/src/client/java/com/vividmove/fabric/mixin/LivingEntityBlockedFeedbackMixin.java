package com.vividmove.fabric.mixin;

import com.vividmove.fabric.HitFeedbackClient;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEntityBlockedFeedbackMixin {
    @Inject(method = "handleEntityEvent", at = @At("HEAD"))
    private void vividMove$blockedImpact(byte event, CallbackInfo ci) {
        if (event == 29) HitFeedbackClient.startBlocked((LivingEntity) (Object) this);
    }
}
