package com.vividmove.fabric.mixin;

import com.vividmove.fabric.VividMoveClientCore;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftAttackMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void vividMove$replaceConfiguredWeaponAttack(CallbackInfoReturnable<Boolean> cir) {
        Minecraft client = (Minecraft) (Object) this;
        if (VividMoveClientCore.beginConfiguredAttack(client)) {
            cir.setReturnValue(false);
        } else {
            com.vividmove.fabric.MiningBlockFeedbackClient.attackStarted(client);
        }
    }

    @Inject(method = "startAttack", at = @At("RETURN"))
    private void vividMove$detectInstantBlockBreak(CallbackInfoReturnable<Boolean> cir) {
        com.vividmove.fabric.MiningBlockFeedbackClient.attackFinished((Minecraft) (Object) this);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"))
    private void vividMove$captureHeldMining(boolean attacking, CallbackInfo ci) {
        if (attacking) {
            com.vividmove.fabric.MiningBlockFeedbackClient.beginInstantBreakProbe(
                    (Minecraft) (Object) this);
        }
    }

    @Inject(method = "continueAttack", at = @At("RETURN"))
    private void vividMove$detectHeldInstantBlockBreak(boolean attacking, CallbackInfo ci) {
        if (attacking) {
            com.vividmove.fabric.MiningBlockFeedbackClient.finishInstantBreakProbe(
                    (Minecraft) (Object) this);
        }
    }

}
