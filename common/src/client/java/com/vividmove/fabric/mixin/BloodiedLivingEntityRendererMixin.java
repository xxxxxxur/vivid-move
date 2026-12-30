package com.vividmove.fabric.mixin;

import com.vividmove.fabric.BloodVisualState;
import com.vividmove.fabric.BloodiedTextureCache;
import com.vividmove.fabric.VividMoveClientConfig;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntityRenderer.class)
abstract class BloodiedLivingEntityRendererMixin {
    @ModifyVariable(method = "getRenderType", at = @At("STORE"), ordinal = 0, require = 0)
    private ResourceLocation vividMove$bloodiedBodyTexture(ResourceLocation texture,
                                                           LivingEntity entity,
                                                           boolean bodyVisible,
                                                           boolean translucent,
                                                           boolean glowing) {
        double blood = BloodVisualState.bodyBlood(entity);
        if (blood <= 0.0D) return texture;
        if (entity instanceof Player) {
            return VividMoveClientConfig.bodyBlood()
                    ? BloodiedTextureCache.body(texture, blood, VividMoveClientConfig.bodyBloodStrength()) : texture;
        }
        return VividMoveClientConfig.entityBlood()
                ? BloodiedTextureCache.body(texture, blood, VividMoveClientConfig.entityBloodStrength()) : texture;
    }
}
