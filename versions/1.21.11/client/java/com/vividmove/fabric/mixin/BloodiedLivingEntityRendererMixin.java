package com.vividmove.fabric.mixin;

import com.vividmove.fabric.BloodRenderStateAccess;
import com.vividmove.fabric.BloodiedTextureCache;
import com.vividmove.fabric.VividMoveClientConfig;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntityRenderer.class)
abstract class BloodiedLivingEntityRendererMixin {
    @ModifyVariable(method = "getRenderType", at = @At("STORE"), ordinal = 0, require = 0)
    private ResourceLocation vividMove$bloodiedBodyTexture(ResourceLocation texture,
                                                           LivingEntityRenderState state,
                                                           boolean bodyVisible,
                                                           boolean translucent,
                                                           boolean glowing) {
        if (!(state instanceof BloodRenderStateAccess bloodState)) return texture;
        double blood = bloodState.vividMove$getBlood();
        if (blood <= 0.0D) return texture;
        if (bloodState.vividMove$isPlayer()) {
            return VividMoveClientConfig.bodyBlood()
                    ? BloodiedTextureCache.body(texture, blood, VividMoveClientConfig.bodyBloodStrength()) : texture;
        }
        return VividMoveClientConfig.entityBlood()
                ? BloodiedTextureCache.body(texture, blood, VividMoveClientConfig.entityBloodStrength()) : texture;
    }
}
