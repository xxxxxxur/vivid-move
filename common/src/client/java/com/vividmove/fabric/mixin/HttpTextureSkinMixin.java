package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.vividmove.fabric.SkinPixelSampler;
import net.minecraft.client.renderer.texture.HttpTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HttpTexture.class)
abstract class HttpTextureSkinMixin {
    @Inject(method = "upload", at = @At("HEAD"), require = 0)
    private void vividMove$captureInnerFace(NativeImage image, CallbackInfo ci) {
        SkinPixelSampler.capture(this, image);
    }
}
