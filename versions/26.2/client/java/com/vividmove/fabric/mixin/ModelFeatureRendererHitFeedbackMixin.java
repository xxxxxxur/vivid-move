package com.vividmove.fabric.mixin;

import com.vividmove.fabric.HitFeedbackClient;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ModelFeatureRenderer.class, priority = 2100)
abstract class ModelFeatureRendererHitFeedbackMixin {
    // The deferred pass rebuilds the pose after LivingEntityRenderer prepared the layers.
    @Inject(method = "prepareModel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/Model;setupAnim(Ljava/lang/Object;)V",
            shift = At.Shift.AFTER))
    private void vividMove$applyFinalMobFeedback(ModelFeatureRenderer.Submit<?> submit, CallbackInfo ci) {
        HitFeedbackClient.applyFinalModel(submit.state(), submit.model());
    }
}
