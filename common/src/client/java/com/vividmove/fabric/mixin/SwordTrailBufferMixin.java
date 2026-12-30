package com.vividmove.fabric.mixin;

import com.vividmove.fabric.SwordTrailRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Finish opaque/cutout player layers before blending depthless weapon trails. */
@Mixin(MultiBufferSource.BufferSource.class)
abstract class SwordTrailBufferMixin {
    @Inject(method = "endBatch()V", at = @At("RETURN"))
    private void vividMove$flushTrailsAfterLayers(CallbackInfo ci) {
        SwordTrailRenderer.flush((MultiBufferSource.BufferSource) (Object) this);
    }
}
