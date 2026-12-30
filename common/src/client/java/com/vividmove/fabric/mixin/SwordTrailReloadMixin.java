package com.vividmove.fabric.mixin;

import com.vividmove.fabric.SwordTrailResources;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class SwordTrailReloadMixin {
    @Inject(method = "onResourceLoadFinished", at = @At("RETURN"))
    private void vividMove$reloadSwordTrails(CallbackInfo ci) {
        SwordTrailResources.reload(Minecraft.getInstance().getResourceManager());
    }
}
