package com.vividmove.fabric;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.ResourceLocation;

/** Opaque alpha-tested trail: binary noise pixels write color and depth. */
public final class SwordTrailMaterial {
    private SwordTrailMaterial() {}

    public static RenderType create(ResourceLocation texture) {
        var pipeline = RenderPipeline.builder(RenderPipelines.TEXT_SNIPPET, RenderPipelines.FOG_SNIPPET)
                .withLocation(ResourceLocation.fromNamespaceAndPath("vivid_move", "pipeline/weapon_trail"))
                .withVertexShader("core/rendertype_text").withFragmentShader("core/rendertype_text")
                .withSampler("Sampler0").withSampler("Sampler2").withoutBlend().withDepthWrite(true).build();
        return RenderType.create("vivid_move_weapon_trail", RenderSetup.builder(pipeline)
                .withTexture("Sampler0", texture).useLightmap().createRenderSetup());
    }
}
