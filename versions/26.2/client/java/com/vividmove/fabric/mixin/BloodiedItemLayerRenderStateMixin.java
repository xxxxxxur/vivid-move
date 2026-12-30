package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.BloodItemRenderStateAccess;
import com.vividmove.fabric.BloodiedItemQueueRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.List;

@Mixin(ItemStackRenderState.LayerRenderState.class)
abstract class BloodiedItemLayerRenderStateMixin {
    // 26.2 runs directly in Mojang's namespace (no intermediary mappings),
    // so shadow the synthetic outer-instance field by its actual JVM name.
    @Shadow @Final private ItemStackRenderState this$0;
    @Shadow @Final private List<BakedQuad> quads;

    // Fabric Renderer API redirects the same submitItem call. Injecting before
    // it is composable with that redirect; a second Redirect made Fabric's own
    // required injector fail and crashed 26.2 during game initialization.
    @Inject(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitItem(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;III[ILjava/util/List;Lnet/minecraft/client/renderer/item/ItemStackRenderState$FoilType;)V"),
            cancellable = true, locals = LocalCapture.CAPTURE_FAILSOFT, require = 0)
    private void vividMove$bloodiedItem(PoseStack poses, SubmitNodeCollector nodes,
                                        int light, int overlay, int outline, CallbackInfo ci,
                                        int[] tints) {
        if (this$0 instanceof BloodItemRenderStateAccess bloodState
                && BloodiedItemQueueRenderer.submit(
                bloodState.vividMove$getBloodStack(),
                poses, nodes, light, overlay, tints, quads)) {
            // The target method pushed and transformed the item pose before
            // this injection point, so balance it when replacing submission.
            poses.popPose();
            ci.cancel();
        }
    }
}
