package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.vividmove.fabric.NeoForgeGpuValidationCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Bridges Sodium 0.8.13 to NeoForge's validation GPU wrapper.
 *
 * <p>Sodium's chunk renderer directly casts the render target textures to
 * {@code GlTexture}. NeoForge 21.11 wraps those textures in
 * {@code ValidationGpuTexture}, so both the color cast and the later depth
 * lookup fail unless the real OpenGL texture is exposed at this boundary.</p>
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer",
        remap = false)
abstract class ModernSodiumNeoForgeTextureMixin {
    @Redirect(method = "begin",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;getColorTexture()"
                            + "Lcom/mojang/blaze3d/textures/GpuTexture;",
                    remap = false),
            require = 0)
    private GpuTexture vividMove$unwrapColorTexture(RenderTarget target) {
        return unwrapValidationTexture(target.getColorTexture());
    }

    @Redirect(method = "begin",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;getDepthTexture()"
                            + "Lcom/mojang/blaze3d/textures/GpuTexture;",
                    remap = false),
            require = 0)
    private GpuTexture vividMove$unwrapDepthTexture(RenderTarget target) {
        return unwrapValidationTexture(target.getDepthTexture());
    }

    @Redirect(method = "begin",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/RenderSystem;getDevice()"
                            + "Lcom/mojang/blaze3d/systems/GpuDevice;",
                    remap = false),
            require = 0)
    private GpuDevice vividMove$unwrapDevice() {
        return NeoForgeGpuValidationCompat.unwrapDevice(RenderSystem.getDevice());
    }

    private static GpuTexture unwrapValidationTexture(GpuTexture texture) {
        return NeoForgeGpuValidationCompat.unwrapTexture(texture);
    }
}
