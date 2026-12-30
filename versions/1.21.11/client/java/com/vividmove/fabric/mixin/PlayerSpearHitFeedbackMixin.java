package com.vividmove.fabric.mixin;

import com.vividmove.fabric.SpearHitFeedbackClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class PlayerSpearHitFeedbackMixin {
    @Inject(method = "stabAttack", at = @At("RETURN"))
    private void vividMove$kineticSpearImpact(EquipmentSlot slot, Entity target, float damage,
                                               boolean hurt, boolean knockback, boolean dismount,
                                               CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || !((Object) this instanceof LocalPlayer player)) return;
        SpearHitFeedbackClient.trigger(player, target);
    }
}
