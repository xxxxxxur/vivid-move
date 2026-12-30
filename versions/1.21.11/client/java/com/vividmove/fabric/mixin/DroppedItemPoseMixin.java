package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.DropPoseClient;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

@Mixin(ItemEntityRenderer.class)
abstract class DroppedItemPoseMixin {
    @Unique private final Map<ItemEntityRenderState, DropPoseClient.Pose> vividMove$drops =
            Collections.synchronizedMap(new WeakHashMap<>());

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",
            at = @At("RETURN"))
    private void vividMove$extract(ItemEntity item, ItemEntityRenderState state, float partial, CallbackInfo ci) {
        float spin = ItemEntity.getSpin(state.ageInTicks, state.bobOffset);
        var pose = DropPoseClient.sample(item, partial, spin);
        if (pose == null) vividMove$drops.remove(state);
        else vividMove$drops.put(state, pose);
    }

    @ModifyArgs(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
    private void vividMove$inherit(Args args, ItemEntityRenderState state, PoseStack poses,
                                    SubmitNodeCollector collector, CameraRenderState camera) {
        var pose = vividMove$drops.get(state);
        if (pose == null) return;
        var box = state.item.getModelBoundingBox();
        pose.apply(poses, args.get(1), (float) ((box.minY + box.maxY) * .5));
        args.set(1, 0.0F);
    }
}
