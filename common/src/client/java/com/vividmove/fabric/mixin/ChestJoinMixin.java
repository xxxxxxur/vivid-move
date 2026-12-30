package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.WorldMotionClient;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChestRenderer.class)
abstract class ChestJoinMixin {
    @Shadow @Final private ModelPart lock;
    @Shadow @Final private ModelPart lid;
    @Shadow @Final private ModelPart doubleLeftLock;
    @Shadow @Final private ModelPart doubleRightLock;
    @Shadow @Final private ModelPart doubleLeftLid;
    @Shadow @Final private ModelPart doubleRightLid;
    @Unique private ModelPart vividMove$latch;
    @Unique private ModelPart vividMove$lid;
    @Unique private float vividMove$latchX;
    @Unique private float vividMove$lidX;

    @Inject(method = "render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("HEAD"))
    private void vividMove$slide(BlockEntity chest, float partial, PoseStack poses,
                                 MultiBufferSource buffers, int light, int overlay, CallbackInfo ci) {
        var state = chest.getBlockState();
        if (!chest.hasLevel() || !(state.getBlock() instanceof ChestBlock)) return;
        ChestType type = state.getValue(ChestBlock.TYPE);
        float shift = WorldMotionClient.chestOffset(chest.getBlockPos(), type, partial);
        if (shift == 0) return;
        vividMove$latch = switch (type) {
            case SINGLE -> lock;
            case LEFT -> doubleLeftLock;
            case RIGHT -> doubleRightLock;
        };
        vividMove$lid = switch (type) {
            case SINGLE -> lid;
            case LEFT -> doubleLeftLid;
            case RIGHT -> doubleRightLid;
        };
        vividMove$latchX = vividMove$latch.x;
        vividMove$lidX = vividMove$lid.x;
        vividMove$latch.x += shift;
        vividMove$lid.x += shift * .075F;
    }

    @Inject(method = "render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("RETURN"))
    private void vividMove$restore(CallbackInfo ci) {
        if (vividMove$latch == null) return;
        vividMove$latch.x = vividMove$latchX;
        vividMove$lid.x = vividMove$lidX;
        vividMove$latch = null;
        vividMove$lid = null;
    }
}
