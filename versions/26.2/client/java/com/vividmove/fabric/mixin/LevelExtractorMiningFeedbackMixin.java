package com.vividmove.fabric.mixin;

import com.vividmove.fabric.MiningBlockFeedbackRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
abstract class LevelExtractorMiningFeedbackMixin {
    @Inject(method = "extractBlockDestroyAnimation", at = @At("RETURN"))
    private void vividMove$extractMiningFeedback(Camera camera, LevelRenderState frame, CallbackInfo ci) {
        MiningBlockFeedbackRenderer.extract(Minecraft.getInstance(), frame);
    }
}
