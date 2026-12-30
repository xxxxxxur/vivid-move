package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.LegacyHeadRenderOverride;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Uses a direct quaternion for registered player head parts on 1.21.1. */
@Mixin(value = ModelPart.class, priority = 900)
abstract class ModelPartHeadRotationMixin {
    @Inject(method = "copyFrom", at = @At("RETURN"))
    private void vividMove$copyHeadTarget(ModelPart source, CallbackInfo ci) {
        LegacyHeadRenderOverride.copyTarget(source, (ModelPart) (Object) this);
    }

    @Inject(method = "translateAndRotate(Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At("HEAD"), cancellable = true)
    private void vividMove$applyActualParentHeadRotation(PoseStack poses, CallbackInfo ci) {
        if (LegacyHeadRenderOverride.applyIfRegistered((ModelPart) (Object) this, poses)) {
            ci.cancel();
        }
    }
}
