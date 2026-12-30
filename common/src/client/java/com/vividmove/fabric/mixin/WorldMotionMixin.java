package com.vividmove.fabric.mixin;

import com.vividmove.fabric.WorldMotionClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class WorldMotionMixin {
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void vividMove$changed(BlockPos pos, BlockState oldState, BlockState state, int flags, CallbackInfo ci) {
        WorldMotionClient.blockChanged((ClientLevel) (Object) this, pos, oldState, state);
    }

    @Inject(method = "levelEvent", at = @At("HEAD"))
    private void vividMove$levelEvent(net.minecraft.world.entity.player.Player source, int event,
                                      BlockPos pos, int data, CallbackInfo ci) {
        if (event == net.minecraft.world.level.block.LevelEvent.SOUND_ANVIL_BROKEN) {
            WorldMotionClient.anvilBroken((ClientLevel) (Object) this, pos);
        } else if (event == net.minecraft.world.level.block.LevelEvent.PARTICLES_ELECTRIC_SPARK && data == -1) {
            WorldMotionClient.electricSpark((ClientLevel) (Object) this, pos);
        } else if (event == 2001 || event == net.minecraft.world.level.block.LevelEvent.PARTICLES_DESTROY_BLOCK) {
            // 26.4 split the silent event from the original break event (2001).
            WorldMotionClient.breakEvent((ClientLevel) (Object) this, pos, data);
        }
    }

    @Inject(method = "addEntity", at = @At("RETURN"))
    private void vividMove$added(Entity entity, CallbackInfo ci) {
        WorldMotionClient.added((ClientLevel) (Object) this, entity);
    }

    @Inject(method = "removeEntity", at = @At("HEAD"))
    private void vividMove$removed(int id, Entity.RemovalReason reason, CallbackInfo ci) {
        ClientLevel world = (ClientLevel) (Object) this;
        WorldMotionClient.removed(world, world.getEntity(id));
    }
}
