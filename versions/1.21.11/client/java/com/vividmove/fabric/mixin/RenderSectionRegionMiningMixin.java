package com.vividmove.fabric.mixin;

import com.vividmove.fabric.MiningBlockFeedbackClient;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hides Vivid Move's replacement block from the 1.21.11 section compiler. */
@Mixin(RenderSectionRegion.class)
abstract class RenderSectionRegionMiningMixin {
    @Inject(method = "getBlockState", at = @At("HEAD"), cancellable = true)
    private void vividMove$hideAnimatedBlock(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        if (MiningBlockFeedbackClient.shouldHideModern(pos)) {
            cir.setReturnValue(MiningBlockFeedbackClient.hiddenCompilationState());
        }
    }
}
