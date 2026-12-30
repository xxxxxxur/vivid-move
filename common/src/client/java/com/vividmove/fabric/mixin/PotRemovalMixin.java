package com.vividmove.fabric.mixin;

import com.vividmove.fabric.WorldMotionClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntity.class)
abstract class PotRemovalMixin {
    // The chunk discards its block entity before ClientLevel.sendBlockUpdated.
    @Inject(method = "setRemoved", at = @At("HEAD"))
    private void vividMove$savePotFaces(CallbackInfo ci) {
        if ((Object) this instanceof DecoratedPotBlockEntity pot && pot.getLevel() instanceof ClientLevel world) {
            WorldMotionClient.potRemoved(world, pot);
        }
    }
}
