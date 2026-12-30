package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.vividmove.fabric.NeoForgeGpuValidationCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Unwraps NeoForge validation textures before Sodium binds shader samplers. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.shader.DefaultShaderInterface",
        remap = false)
abstract class ModernSodiumNeoForgeShaderTextureMixin {
    @Redirect(method = "bindTexture",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/textures/GpuTextureView;texture()"
                            + "Lcom/mojang/blaze3d/textures/GpuTexture;",
                    remap = false),
            require = 0)
    private GpuTexture vividMove$unwrapBoundTexture(GpuTextureView textureView) {
        return NeoForgeGpuValidationCompat.unwrapTexture(textureView.texture());
    }
}
