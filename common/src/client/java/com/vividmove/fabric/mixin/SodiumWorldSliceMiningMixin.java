package com.vividmove.fabric.mixin;

import com.vividmove.fabric.MiningBlockFeedbackClient;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sodium 0.8+ world-slice hook with int coordinates */
@Pseudo
@Mixin(targets = {
        "net.caffeinemc.mods.sodium.client.world.LevelSlice",
        "me.jellysquid.mods.sodium.client.world.WorldSlice"
}, remap = false)
abstract class SodiumWorldSliceMiningMixin {

    @Inject(method = "getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void vividMove$airForMiningTarget(int x, int y, int z,
                                              CallbackInfoReturnable<BlockState> cir) {
        if (MiningBlockFeedbackClient.shouldHideModern(x, y, z)) {
            cir.setReturnValue(MiningBlockFeedbackClient.hiddenCompilationState());
        }
    }
}
