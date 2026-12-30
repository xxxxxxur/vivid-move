package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.SwordTrailClient;
import com.vividmove.fabric.SwordTrailRenderer;
import net.minecraft.client.model.TridentModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntityWithoutLevelRenderer.class)
abstract class TridentTrailMixin {
    @Inject(method = "renderByItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/TridentModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V",
            shift = At.Shift.AFTER))
    private void vividMove$captureTrident(ItemStack stack, ItemDisplayContext display, PoseStack poses,
                                         MultiBufferSource buffers, int light, int overlay, CallbackInfo ci) {
        // Capture before the special renderer pops its reflected model matrix.
        if (SwordTrailClient.needsCapture()) SwordTrailRenderer.renderTrident(poses, buffers, TridentModel.TEXTURE);
    }
}
