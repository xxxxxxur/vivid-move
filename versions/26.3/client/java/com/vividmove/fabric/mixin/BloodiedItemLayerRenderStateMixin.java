package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.BloodItemRenderStateAccess;
import com.vividmove.fabric.BloodiedItemQueueRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(ItemStackRenderState.LayerRenderState.class)
abstract class BloodiedItemLayerRenderStateMixin {
    @Shadow @Final private ItemStackRenderState this$0;
    @Shadow private ItemQuads quads;

    @Inject(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitItem(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;III[ILnet/minecraft/client/resources/model/geometry/ItemQuads;Lnet/minecraft/client/renderer/item/ItemStackRenderState$FoilType;)V"),
            cancellable = true, locals = LocalCapture.CAPTURE_FAILSOFT, require = 0)
    private void vividMove$bloodiedItem(PoseStack poses, SubmitNodeCollector nodes,
                                        int light, int overlay, int outline, CallbackInfo ci,
                                        int[] tints) {
        if (this$0 instanceof BloodItemRenderStateAccess bloodState
                && BloodiedItemQueueRenderer.submit(
                bloodState.vividMove$getBloodStack(),
                poses, nodes, light, overlay, tints, quads.all())) {
            poses.popPose();
            ci.cancel();
        }
    }
}
