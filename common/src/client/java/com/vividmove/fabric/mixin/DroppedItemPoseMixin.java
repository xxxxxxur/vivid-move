package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.DropPoseClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(ItemEntityRenderer.class)
abstract class DroppedItemPoseMixin {
    @ModifyArgs(method = "render(Lnet/minecraft/world/entity/item/ItemEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
    private void vividMove$inherit(Args args, ItemEntity item, float yaw, float partial, PoseStack poses,
                                    MultiBufferSource buffers, int light) {
        var pose = DropPoseClient.sample(item, partial, item.getSpin(partial));
        if (pose == null) return;
        var model = Minecraft.getInstance().getItemRenderer().getModel(item.getItem(), item.level(), null, item.getId());
        pose.apply(poses, args.get(1), model.getTransforms().ground.translation.y);
        args.set(1, 0.0F);
    }
}
