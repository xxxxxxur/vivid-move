package com.vividmove.fabric.mixin;

import com.vividmove.fabric.VividMoveAnimations;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class LocalPlayerDropMixin {
    @Inject(method = "dropItem", at = @At("RETURN"))
    private void vividMove$playDropAnimation(LocalPlayer player, boolean dropAll, CallbackInfo ci) {
        VividMoveAnimations.startDropGesture(player);
    }
}
