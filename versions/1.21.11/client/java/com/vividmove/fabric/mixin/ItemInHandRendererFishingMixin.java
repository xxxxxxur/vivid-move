package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.FishingLineAnchorClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.21.11 SubmitNodeCollector equivalent of the 1.21.1 rod-anchor hook. */
@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererFishingMixin {
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"))
    private void vividMove$firstPersonRodAnchor(AbstractClientPlayer player, float partialTick,
                                                 float pitch, InteractionHand hand, float swing,
                                                 ItemStack stack, float equipProgress, PoseStack poses,
                                                 SubmitNodeCollector submitNodes, int light,
                                                 CallbackInfo ci) {
        if (stack.getItem() instanceof FishingRodItem) {
            FishingLineAnchorClient.capture(player, poses);
        }
    }
}
