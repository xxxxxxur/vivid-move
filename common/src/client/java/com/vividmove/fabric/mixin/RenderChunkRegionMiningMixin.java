package com.vividmove.fabric.mixin;

import com.vividmove.fabric.MiningBlockFeedbackClient;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hides the target before the vanilla section compiler reaches model dispatch. */
@Pseudo
@Mixin(targets = "net.minecraft.client.renderer.chunk.RenderChunkRegion")
abstract class RenderChunkRegionMiningMixin {
    @Inject(method = "getBlockState", at = @At("HEAD"), cancellable = true, require = 0)
    private void vividMove$airForMiningTarget(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        if (MiningBlockFeedbackClient.shouldHide(pos)) {
            cir.setReturnValue(MiningBlockFeedbackClient.hiddenCompilationState());
        }
    }
}
