package com.vividmove.fabric;

import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/** Opaque alpha-tested trail: binary noise pixels write color and reverse-Z depth. */
public final class SwordTrailMaterial {
    private SwordTrailMaterial() {}

    public static RenderType create(Identifier texture) {
        var pipeline = RenderPipeline.builder(RenderPipelines.WORLD_TEXT_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("vivid_move", "pipeline/weapon_trail"))
                .withVertexShader("core/text").withFragmentShader("core/text")
                // 26.2 uses reverse Z: larger depth is nearer to the camera.
                .withColorTargetState(ColorTargetState.DEFAULT)
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true)).build();
        return RenderType.create("vivid_move_weapon_trail", RenderSetup.builder(pipeline)
                .withTexture("Sampler0", texture).useLightmap().createRenderSetup());
    }
}
