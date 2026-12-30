package com.vividmove.fabric.mixin;

import com.vividmove.fabric.ProjectileRenderDelayClient;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
abstract class ProjectileRenderDelayMixin {
    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private void vividMove$hideFirstProjectileTick(Entity entity, Frustum frustum,
                                                   double cameraX, double cameraY, double cameraZ,
                                                   CallbackInfoReturnable<Boolean> cir) {
        // Start the delay only when vanilla would actually draw the projectile.
        if (cir.getReturnValueZ() && ProjectileRenderDelayClient.shouldHide(entity)) {
            cir.setReturnValue(false);
        }
    }
}
