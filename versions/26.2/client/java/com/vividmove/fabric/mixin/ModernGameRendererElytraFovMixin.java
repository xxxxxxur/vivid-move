package com.vividmove.fabric.mixin;

import com.vividmove.fabric.ElytraFovClient;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// World FOV now belongs to Camera; leave the separate HUD FOV unchanged.
// Run before default-priority return modifiers (including Zoomify), allowing
// their transform to consume the elytra contribution instead of being bypassed.
@Mixin(value = Camera.class, priority = 1100)
abstract class ModernGameRendererElytraFovMixin {
    @ModifyReturnValue(method = "calculateFov(F)F", at = @At("RETURN"))
    private float vividMove$elytraSpeedFov(float fov, float partialTick) {
        return ElytraFovClient.adjust(fov, partialTick);
    }
}
