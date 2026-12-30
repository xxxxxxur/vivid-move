package com.vividmove.fabric.mixin;

import com.vividmove.fabric.MiningBlockFeedbackClient;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optional Sodium 0.8+ lookup boundary used by the 1.21.11 mesh compiler. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
abstract class ModernSodiumLevelSliceMiningMixin {
    @Inject(method = "getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void vividMove$hideByCoordinates(int x, int y, int z,
                                             CallbackInfoReturnable<BlockState> cir) {
        if (MiningBlockFeedbackClient.shouldHideModern(x, y, z)) {
            cir.setReturnValue(MiningBlockFeedbackClient.hiddenCompilationState());
        }
    }

    @Inject(method = "getBlockState(Lnet/minecraft/core/BlockPos;)"
            + "Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void vividMove$hideByPosition(BlockPos pos,
                                          CallbackInfoReturnable<BlockState> cir) {
        if (MiningBlockFeedbackClient.shouldHideModern(pos)) {
            cir.setReturnValue(MiningBlockFeedbackClient.hiddenCompilationState());
        }
    }
}
