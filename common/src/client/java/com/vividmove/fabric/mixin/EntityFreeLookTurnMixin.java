package com.vividmove.fabric.mixin;

import com.vividmove.fabric.FreeLookClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Captures free-look before Entity mutates either rotation interpolation endpoint. */
@Mixin(Entity.class)
abstract class EntityFreeLookTurnMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void vividMove$captureFreeLook(double horizontal, double vertical, CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        Minecraft client = Minecraft.getInstance();
        if (entity == client.player && client.player != null && FreeLookClient.capturesInput()) {
            FreeLookClient.captureTurnDelta(client.player, horizontal, vertical);
            ci.cancel();
        }
    }
}
