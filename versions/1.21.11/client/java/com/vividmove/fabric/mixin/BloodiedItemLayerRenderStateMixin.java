package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.BloodItemRenderStateAccess;
import com.vividmove.fabric.BloodiedItemQueueRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ItemStackRenderState.LayerRenderState.class)
abstract class BloodiedItemLayerRenderStateMixin {
    @Shadow @Final private ItemStackRenderState field_55345;
    @Shadow @Final private int[] tintLayers;
    @Shadow @Final private List<BakedQuad> quads;

    // Renderer API implementations may redirect submitItem themselves. An
    // Inject composes with those redirects, while competing Redirects can make
    // either mod fail its required injection check during client startup.
    // This cosmetic hook is also explicitly optional: if the call changes or
    // disappears, vanilla/modded item rendering continues without blood.
    @Inject(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitItem(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;III[ILjava/util/List;Lnet/minecraft/client/renderer/rendertype/RenderType;Lnet/minecraft/client/renderer/item/ItemStackRenderState$FoilType;)V"),
            cancellable = true, require = 0)
    private void vividMove$bloodiedItem(PoseStack poses, SubmitNodeCollector nodes,
                                        int light, int overlay, int outline, CallbackInfo ci) {
        if (field_55345 instanceof BloodItemRenderStateAccess bloodState
                && BloodiedItemQueueRenderer.submit(
                bloodState.vividMove$getBloodStack(),
                poses, nodes, light, overlay, tintLayers, quads)) {
            // submit() pushed and transformed the pose before this point.
            poses.popPose();
            ci.cancel();
        }
    }
}
