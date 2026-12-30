package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.MiningBlockFeedbackRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Installs mining feedback in the 1.21.11 extracted world-render pipeline. */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMiningFeedbackMixin {
    @Inject(method = "renderBlockDestroyAnimation", at = @At("HEAD"))
    private void vividMove$renderMiningFeedback(PoseStack poses,
                                                 MultiBufferSource.BufferSource buffers,
                                                 LevelRenderState levelState,
                                                 CallbackInfo ci) {
        MiningBlockFeedbackRenderer.render(poses, buffers, levelState);
    }
}
