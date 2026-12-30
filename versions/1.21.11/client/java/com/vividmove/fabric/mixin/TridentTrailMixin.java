package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.SwordTrailClient;
import com.vividmove.fabric.SwordTrailRenderer;
import net.minecraft.client.model.object.projectile.TridentModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.TridentSpecialRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TridentSpecialRenderer.class)
abstract class TridentTrailMixin {
    @Inject(method = "submit", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void vividMove$captureTrident(ItemDisplayContext display, PoseStack poses, SubmitNodeCollector nodes,
                                         int light, int overlay, boolean foil, int outline, CallbackInfo ci) {
        if (SwordTrailClient.needsCapture()) SwordTrailRenderer.renderTrident(poses, nodes, TridentModel.TEXTURE);
    }
}
