package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vividmove.fabric.MiningBlockFeedbackClient;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Direct 1.21.11 fallback when a compiler obtains the real state elsewhere. */
@Mixin(BlockRenderDispatcher.class)
abstract class ModernMiningBlockRenderMixin {
    @Inject(method = "renderBatched(Lnet/minecraft/world/level/block/state/BlockState;"
            + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;"
            + "ZLjava/util/List;)V", at = @At("HEAD"), cancellable = true)
    private void vividMove$hideVertexConsumerBlock(BlockState state, BlockPos pos,
                                                    BlockAndTintGetter level, PoseStack poses,
                                                    VertexConsumer vertices, boolean checkSides,
                                                    List<BlockModelPart> parts, CallbackInfo ci) {
        if (MiningBlockFeedbackClient.shouldHideModern(pos)) ci.cancel();
    }
}
