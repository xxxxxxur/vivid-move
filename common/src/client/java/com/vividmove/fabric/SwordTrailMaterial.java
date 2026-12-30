package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** Opaque alpha-tested trail: binary noise pixels write color and depth. */
public final class SwordTrailMaterial extends RenderStateShard {
    private SwordTrailMaterial() { super("vivid_move_weapon_trail", () -> {}, () -> {}); }

    public static RenderType create(ResourceLocation texture) {
        return RenderType.create("vivid_move_weapon_trail", DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
                VertexFormat.Mode.QUADS, 256, false, false, RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_TEXT_SHADER)
                        .setTextureState(new TextureStateShard(texture, false, false))
                        // Legacy 1.21.1 RenderType defaults to back-face
                        // culling. A swept ribbon has no meaningful front face,
                        // and its winding can flip as the hand crosses the body.
                        // Disable culling explicitly so both sides remain stable.
                        .setCullState(NO_CULL).setLightmapState(LIGHTMAP)
                        .setWriteMaskState(COLOR_DEPTH_WRITE)
                        .createCompositeState(false));
    }
}
