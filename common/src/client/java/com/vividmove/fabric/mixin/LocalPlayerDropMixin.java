package com.vividmove.fabric.mixin;

import com.vividmove.fabric.VividMoveAnimations;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerDropMixin {
    @Inject(method = "drop(Z)Z", at = @At("RETURN"))
    private void vividMove$playDropAnimation(boolean dropAll,
                                              CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            VividMoveAnimations.startDropGesture((LocalPlayer) (Object) this);
        }
    }
}
