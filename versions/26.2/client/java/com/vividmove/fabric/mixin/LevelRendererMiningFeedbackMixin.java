package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.MiningBlockFeedbackRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMiningFeedbackMixin {
    // Called even with no cracks: impact release and the break shrink tail still need drawing.
    @Inject(method = "submitBlockDestroyAnimation", at = @At("HEAD"))
    private void vividMove$submitMiningFeedback(PoseStack poses, SubmitNodeCollector collector,
                                                LevelRenderState frame, CallbackInfo ci) {
        MiningBlockFeedbackRenderer.submit(poses, collector, frame);
    }
}
