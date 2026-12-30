package com.vividmove.fabric.mixin;

import com.vividmove.fabric.HitFeedbackClient;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies mob limb reactions after 1.21.11's deferred final setupAnim. */
@Mixin(value = ModelFeatureRenderer.class, priority = 2100)
abstract class ModelFeatureRendererHitFeedbackMixin {
    @Inject(method = "renderModel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/Model;setupAnim(Ljava/lang/Object;)V",
            shift = At.Shift.AFTER))
    private <S> void vividMove$applyFinalMobFeedback(SubmitNodeStorage.ModelSubmit<S> submit,
                                                      RenderType renderType,
                                                      com.mojang.blaze3d.vertex.VertexConsumer vertices,
                                                      OutlineBufferSource outlines,
                                                      MultiBufferSource.BufferSource crumbling,
                                                      CallbackInfo ci) {
        HitFeedbackClient.applyFinalModel(submit.state(), submit.model());
    }
}
