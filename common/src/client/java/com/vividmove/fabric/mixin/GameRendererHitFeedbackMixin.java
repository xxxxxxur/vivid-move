package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.HitFeedbackClient;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererHitFeedbackMixin {
    @Inject(method = "bobView", at = @At("TAIL"))
    private void vividMove$applyHitCameraShake(PoseStack poses, float partialTick, CallbackInfo ci) {
        HitFeedbackClient.applyCamera(poses, partialTick);
    }
}
