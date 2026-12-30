package com.vividmove.fabric.mixin;

import com.vividmove.fabric.BloodiedTextureCache;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EquipmentLayerRenderer.class)
abstract class BloodiedEquipmentLayerRendererMixin {
    @Unique private final ThreadLocal<ItemStack> vividMove$armorStack = new ThreadLocal<>();

    @Inject(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
            at = @At("HEAD"), require = 0)
    private void vividMove$captureArmor(EquipmentClientInfo.LayerType layerType,
                                        ResourceKey<EquipmentAsset> asset, Model<?> model, Object state,
                                        ItemStack stack, PoseStack poses, SubmitNodeCollector nodes, int light,
                                        ResourceLocation playerTexture, int outline, int order,
                                        CallbackInfo ci) {
        vividMove$armorStack.set(stack);
    }

    @ModifyArg(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;armorCutoutNoCull(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;"), require = 0)
    private ResourceLocation vividMove$bloodiedArmorTexture(ResourceLocation texture) {
        ItemStack stack = vividMove$armorStack.get();
        return BloodiedTextureCache.shouldUseEquipmentTexture(stack)
                ? BloodiedTextureCache.equipment(texture, stack) : texture;
    }

    @Inject(method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
            at = @At("RETURN"), require = 0)
    private void vividMove$clearArmor(EquipmentClientInfo.LayerType layerType,
                                      ResourceKey<EquipmentAsset> asset, Model<?> model, Object state,
                                      ItemStack stack, PoseStack poses, SubmitNodeCollector nodes, int light,
                                      ResourceLocation playerTexture, int outline, int order,
                                      CallbackInfo ci) {
        vividMove$armorStack.remove();
    }
}
