package com.vividmove.fabric.mixin;

import com.vividmove.fabric.ElytraFovClient;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GameRenderer.class, priority = 1100)
abstract class GameRendererElytraFovMixin {
    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private double vividMove$elytraSpeedFov(double fov, Camera camera, float partialTick,
                                             boolean changingFov) {
        return ElytraFovClient.adjust(fov, partialTick);
    }
}
