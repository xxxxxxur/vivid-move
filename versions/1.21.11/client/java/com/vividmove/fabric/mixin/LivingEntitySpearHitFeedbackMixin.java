package com.vividmove.fabric.mixin;

import com.vividmove.fabric.SpearHitFeedbackClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Receives the server-authoritative kinetic-hit event in multiplayer. */
@Mixin(LivingEntity.class)
abstract class LivingEntitySpearHitFeedbackMixin {
    @Inject(method = "handleEntityEvent", at = @At("TAIL"))
    private void vividMove$kineticHitFeedback(byte event, CallbackInfo ci) {
        if (event == 2 && (Object) this instanceof LocalPlayer player) {
            SpearHitFeedbackClient.trigger(player, null);
        }
    }
}
