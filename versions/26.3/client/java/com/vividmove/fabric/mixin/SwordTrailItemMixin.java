package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.SwordTrailRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStackRenderState.LayerRenderState.class)
abstract class SwordTrailItemMixin {
    @Shadow
    private ItemQuads quads;
    @Shadow
    private net.minecraft.client.resources.model.sprite.Material.Baked particleMaterial;

    @Inject(method = "submit", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void vividMove$captureRenderedBlade(PoseStack poses, SubmitNodeCollector nodes,
                                                int light, int overlay, int outline, CallbackInfo ci) {
        if (!com.vividmove.fabric.SwordTrailClient.needsCapture()) return;
        var allQuads = quads.all();
        var sprite = allQuads.isEmpty() ? (particleMaterial == null ? null : particleMaterial.sprite())
                : allQuads.getFirst().materialInfo().sprite();
        SwordTrailRenderer.render(poses, nodes, sprite);
    }
}
