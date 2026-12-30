package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.SwordTrailClient;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class SwordTrailHandMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void vividMove$firstPersonTrailRoot(AbstractClientPlayer player, float partialTick,
                                                 float pitch, InteractionHand hand, float swing,
                                                 ItemStack stack, float equipProgress, PoseStack poses,
                                                 MultiBufferSource buffers, int light, CallbackInfo ci) {
        SwordTrailClient.firstPersonRoot(player, poses, partialTick, light);
    }

    @Inject(method = "renderItem", at = @At("HEAD"))
    private void vividMove$beginSword(LivingEntity entity, ItemStack stack, ItemDisplayContext display,
                                      boolean leftHand, PoseStack poses, MultiBufferSource buffers,
                                      int light, CallbackInfo ci) {
        SwordTrailClient.begin(entity, stack, display);
    }

    @Inject(method = "renderItem", at = @At("RETURN"))
    private void vividMove$endSword(LivingEntity entity, ItemStack stack, ItemDisplayContext display,
                                    boolean leftHand, PoseStack poses, MultiBufferSource buffers,
                                    int light, CallbackInfo ci) {
        SwordTrailClient.end();
    }
}
