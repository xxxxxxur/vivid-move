package com.vividmove.fabric.mixin;

import com.vividmove.fabric.VividMoveAnimations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerTeleportMixin {
    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void vividMove$playTeleportEffect(ClientboundPlayerPositionPacket packet,
                                               CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player != null) VividMoveAnimations.startTeleportEffect(player);
    }
}
