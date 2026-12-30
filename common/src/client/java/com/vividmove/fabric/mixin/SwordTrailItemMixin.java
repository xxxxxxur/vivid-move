package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.SwordTrailRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
abstract class SwordTrailItemMixin {
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void vividMove$captureRenderedBlade(ItemStack stack, ItemDisplayContext display, boolean leftHand,
                                                PoseStack poses, MultiBufferSource buffers, int light,
                                                int overlay, BakedModel model, CallbackInfo ci) {
        if (!com.vividmove.fabric.SwordTrailClient.needsCapture()) return;
        var quads = model.getQuads(null, null, net.minecraft.util.RandomSource.create(42));
        var sprite = quads.isEmpty() ? model.getParticleIcon() : quads.get(0).getSprite();
        SwordTrailRenderer.render(poses, buffers, sprite);
    }
}
