package com.vividmove.fabric.mixin;

import com.vividmove.fabric.MiningBlockFeedbackClient;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Legacy Sodium world-slice hook whose block lookup accepts BlockPos. */
@Pseudo
@Mixin(targets = {
        "net.caffeinemc.mods.sodium.client.world.LevelSlice",
        "me.jellysquid.mods.sodium.client.world.WorldSlice"
}, remap = false)
abstract class SodiumWorldSliceBlockPosMiningMixin {
    @Inject(method = "getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void vividMove$airForMiningTarget(BlockPos pos,
                                              CallbackInfoReturnable<BlockState> cir) {
        if (MiningBlockFeedbackClient.shouldHideModern(pos)) {
            cir.setReturnValue(MiningBlockFeedbackClient.hiddenCompilationState());
        }
    }
}
