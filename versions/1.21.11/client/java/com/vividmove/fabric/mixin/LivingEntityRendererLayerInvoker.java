package com.vividmove.fabric.mixin;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Cross-loader access to LivingEntityRenderer#addLayer in 1.21.11. */
@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererLayerInvoker {
    @Invoker("addLayer")
    boolean vividMove$addLayer(RenderLayer<?, ?> layer);
}
