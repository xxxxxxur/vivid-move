package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.vividmove.fabric.SkinPixelSampler;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.core.ClientAsset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

/** Captures processed skin pixels before 1.21.11 transfers them into a GPU asset. */
@Mixin(SkinTextureDownloader.class)
abstract class HttpTextureSkinMixin {
    @Inject(method = "registerTextureInManager", at = @At("HEAD"), require = 0)
    private void vividMove$captureInnerFace(ClientAsset.Texture texture, NativeImage image,
                                             CallbackInfoReturnable<CompletableFuture<ClientAsset.Texture>> cir) {
        SkinPixelSampler.capture(texture.texturePath(), image);
    }
}
