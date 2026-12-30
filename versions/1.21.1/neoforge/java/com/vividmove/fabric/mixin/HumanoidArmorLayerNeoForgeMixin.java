package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.BloodiedTextureCache;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** NeoForge adds pose arguments and widens renderModel's model parameter. */
@Mixin(HumanoidArmorLayer.class)
abstract class HumanoidArmorLayerNeoForgeMixin {
    @Unique private final ThreadLocal<ItemStack> vividMove$armorStack = new ThreadLocal<>();

    @Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
            at = @At("HEAD"), require = 0)
    private void vividMove$captureBloodiedArmor(PoseStack poses, MultiBufferSource buffers,
                                                LivingEntity entity, EquipmentSlot slot, int light,
                                                net.minecraft.client.model.HumanoidModel<?> model,
                                                float limbSwing, float limbAmount, float partialTick,
                                                float age, float yaw, float pitch, CallbackInfo ci) {
        vividMove$armorStack.set(entity.getItemBySlot(slot));
    }

    @ModifyArg(method = "renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/Model;ILnet/minecraft/resources/ResourceLocation;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/RenderType;armorCutoutNoCull(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"), require = 0)
    private ResourceLocation vividMove$useBloodiedArmorTexture(ResourceLocation texture) {
        ItemStack stack = vividMove$armorStack.get();
        return net.minecraft.client.Minecraft.getInstance().screen == null
                && BloodiedTextureCache.shouldUseEquipmentTexture(stack)
                ? BloodiedTextureCache.equipment(texture, stack) : texture;
    }

    @Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
            at = @At("RETURN"), require = 0)
    private void vividMove$clearBloodiedArmor(PoseStack poses, MultiBufferSource buffers,
                                              LivingEntity entity, EquipmentSlot slot, int light,
                                              net.minecraft.client.model.HumanoidModel<?> model,
                                              float limbSwing, float limbAmount, float partialTick,
                                              float age, float yaw, float pitch, CallbackInfo ci) {
        vividMove$armorStack.remove();
    }
}
