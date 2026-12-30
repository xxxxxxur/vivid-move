package com.vividmove.fabric.mixin;

import com.vividmove.fabric.HitFeedbackClient;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** BlocksAttacks.onBlocked broadcasts the shield sound at the defender's feet. */
@Mixin(ClientPacketListener.class)
abstract class ShieldBlockSoundMixin {
    @Inject(method = "handleSoundEvent", at = @At("RETURN"))
    private void vividMove$shieldContact(ClientboundSoundPacket packet, CallbackInfo ci) {
        if (packet.getSound().value() == SoundEvents.SHIELD_BLOCK.value()) {
            HitFeedbackClient.onShieldSound(new Vec3(packet.getX(), packet.getY(), packet.getZ()));
        }
    }
}
