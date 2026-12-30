package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vividmove.fabric.MiningBlockFeedbackClient;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lower-level fallback for renderers that bypass BlockRenderDispatcher#renderBatched. */
@Mixin(ModelBlockRenderer.class)
abstract class ModelBlockRendererMiningMixin {
    @Inject(method = "tesselateBlock", at = @At("HEAD"), cancellable = true)
    private void vividMove$hideCompiledMiningTarget(BlockAndTintGetter level, BakedModel model,
                                                     BlockState state, BlockPos pos, PoseStack poses,
                                                     VertexConsumer vertices, boolean checkSides,
                                                     RandomSource random, long seed, int overlay,
                                                     CallbackInfo ci) {
        if (MiningBlockFeedbackClient.shouldHide(pos)) ci.cancel();
    }
}
