package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** 26.2 item-quad adapter for the shared procedural blood textures. */
public final class BloodiedItemQueueRenderer {
    private BloodiedItemQueueRenderer() {}

    public static boolean submit(ItemStack stack, com.mojang.blaze3d.vertex.PoseStack poses,
                                 SubmitNodeCollector nodes, int light, int overlay, int[] tints,
                                 List<BakedQuad> quads) {
        if (!BloodiedTextureCache.shouldUseItemTexture(stack) || quads.isEmpty()) return false;
        for (BakedQuad quad : quads) {
            var material = quad.materialInfo();
            TextureAtlasSprite sprite = material.sprite();
            var texture = BloodiedTextureCache.item(sprite.contents().name(), stack);
            int tint = 0xFFFFFFFF;
            if (material.isTinted() && material.tintIndex() >= 0 && material.tintIndex() < tints.length) {
                tint = tints[material.tintIndex()];
            }
            QuadInstance lighting = new QuadInstance();
            lighting.setColor(tint);
            lighting.setLightCoords(light);
            lighting.setOverlayCoords(overlay);
            nodes.submitCustomGeometry(poses, RenderTypes.entityTranslucent(texture), (pose, consumer) ->
                    new SpriteConsumer(consumer, sprite).putBakedQuad(pose, quad, lighting));
        }
        return true;
    }

    private record SpriteConsumer(VertexConsumer delegate, TextureAtlasSprite sprite) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { delegate.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { delegate.setColor(r, g, b, a); return this; }
        @Override public VertexConsumer setColor(int color) { delegate.setColor(color); return this; }
        @Override public VertexConsumer setUv(float u, float v) {
            delegate.setUv((u - sprite.getU0()) / Math.max(1.0E-6F, sprite.getU1() - sprite.getU0()),
                    (v - sprite.getV0()) / Math.max(1.0E-6F, sprite.getV1() - sprite.getV0()));
            return this;
        }
        @Override public VertexConsumer setUv1(int u, int v) { delegate.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { delegate.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { delegate.setNormal(x, y, z); return this; }
        @Override public VertexConsumer setLineWidth(float width) { delegate.setLineWidth(width); return this; }
    }
}
