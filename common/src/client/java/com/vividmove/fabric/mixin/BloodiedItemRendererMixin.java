package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vividmove.fabric.BloodVisualState;
import com.vividmove.fabric.BloodiedTextureCache;
import net.minecraft.client.color.item.ItemColors;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** 1.20.1/1.21.1 immediate-mode item replacement for stained held tools. */
@Mixin(ItemRenderer.class)
abstract class BloodiedItemRendererMixin {
    @Shadow @Final private ItemColors itemColors;
    @Unique private final ThreadLocal<MultiBufferSource> vividMove$itemBuffers = new ThreadLocal<>();

    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void vividMove$captureBuffers(ItemStack stack, ItemDisplayContext display, boolean leftHand,
                                          PoseStack poses, MultiBufferSource buffers, int light,
                                          int overlay, BakedModel model, CallbackInfo ci) {
        vividMove$itemBuffers.set(buffers);
    }

    @Inject(method = "render", at = @At("RETURN"), require = 0)
    private void vividMove$clearBuffers(ItemStack stack, ItemDisplayContext display, boolean leftHand,
                                        PoseStack poses, MultiBufferSource buffers, int light,
                                        int overlay, BakedModel model, CallbackInfo ci) {
        vividMove$itemBuffers.remove();
    }

    @Inject(method = "renderModelLists", at = @At("HEAD"), cancellable = true, require = 0)
    private void vividMove$renderBloodiedModel(BakedModel model, ItemStack stack, int light, int overlay,
                                               PoseStack poses, VertexConsumer original, CallbackInfo ci) {
        MultiBufferSource buffers = vividMove$itemBuffers.get();
        if (buffers == null || !BloodiedTextureCache.shouldUseItemTexture(stack)) return;
        RandomSource random = RandomSource.create();
        for (Direction direction : Direction.values()) {
            random.setSeed(42L);
            vividMove$renderQuads(poses, buffers, model.getQuads(null, direction, random), stack, light, overlay);
        }
        random.setSeed(42L);
        vividMove$renderQuads(poses, buffers, model.getQuads(null, null, random), stack, light, overlay);
        ci.cancel();
    }

    @Unique
    private void vividMove$renderQuads(PoseStack poses, MultiBufferSource buffers, List<BakedQuad> quads,
                                       ItemStack stack, int light, int overlay) {
        for (BakedQuad quad : quads) {
            TextureAtlasSprite sprite = quad.getSprite();
            var texture = BloodiedTextureCache.item(sprite.contents().name(), stack);
            VertexConsumer delegate = ItemRenderer.getFoilBufferDirect(
                    buffers, RenderType.entityTranslucent(texture), true, stack.hasFoil());
            VertexConsumer consumer = new SpriteConsumer(delegate, sprite);
            int tint = quad.isTinted() ? itemColors.getColor(stack, quad.getTintIndex()) : 0xFFFFFF;
            consumer.putBulkData(poses.last(), quad,
                    (tint >> 16 & 255) / 255.0F, (tint >> 8 & 255) / 255.0F,
                    (tint & 255) / 255.0F, 1.0F, light, overlay);
        }
    }

    @Unique
    private record SpriteConsumer(VertexConsumer delegate, TextureAtlasSprite sprite) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { delegate.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { delegate.setColor(r, g, b, a); return this; }
        @Override public VertexConsumer setUv(float u, float v) {
            delegate.setUv((u - sprite.getU0()) / Math.max(1.0E-6F, sprite.getU1() - sprite.getU0()),
                    (v - sprite.getV0()) / Math.max(1.0E-6F, sprite.getV1() - sprite.getV0()));
            return this;
        }
        @Override public VertexConsumer setUv1(int u, int v) { delegate.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { delegate.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { delegate.setNormal(x, y, z); return this; }
    }
}
