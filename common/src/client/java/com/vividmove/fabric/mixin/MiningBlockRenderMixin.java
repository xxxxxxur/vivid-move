package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vividmove.fabric.MiningBlockFeedbackClient;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockRenderDispatcher.class)
abstract class MiningBlockRenderMixin {
    @Inject(method = "renderBatched", at = @At("HEAD"), cancellable = true)
    private void vividMove$hideOriginalMinedBlock(BlockState state, BlockPos pos,
                                                   BlockAndTintGetter level, PoseStack poses,
                                                   VertexConsumer vertices, boolean checkSides,
                                                   RandomSource random, CallbackInfo ci) {
        if (MiningBlockFeedbackClient.shouldHide(pos)) ci.cancel();
    }
}
