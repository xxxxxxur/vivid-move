package com.vividmove.neoforge;

import com.vividmove.fabric.BlockSurfaceRenderer;
import com.vividmove.fabric.WorldDetailMesh;
import com.vividmove.fabric.MiningBlockFeedbackClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

final class MiningBlockFeedbackRenderer {
    private MiningBlockFeedbackRenderer() {}

    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft client = Minecraft.getInstance();
        var pos = MiningBlockFeedbackClient.target();
        float amount = MiningBlockFeedbackClient.amplitude(
                event.getPartialTick().getGameTimeDeltaPartialTick(false));
        float completionScale = MiningBlockFeedbackClient.completionScale(
                event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (client.level == null) return;
        var buffers = client.renderBuffers().bufferSource();
        for (var batch : WorldDetailMesh.extract(client.level, event.getCamera().getPosition(),
                event.getPartialTick().getGameTimeDeltaPartialTick(false))) {
            var type = net.minecraft.client.renderer.RenderType.entityCutoutNoCull(batch.texture());
            batch.draw(event.getPoseStack().last(), buffers.getBuffer(type));
            buffers.endBatch(type);
        }
        var surfaces = BlockSurfaceRenderer.extract(client, event.getCamera().getPosition(),
                event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (!surfaces.isEmpty()) {
            var type = net.minecraft.client.renderer.RenderType.solid();
            BlockSurfaceRenderer.draw(surfaces, event.getPoseStack().last(), buffers.getBuffer(type));
            buffers.endBatch(type);
        }
        if (pos == null) {
            for (var retired : MiningBlockFeedbackClient.additionalBlocks(client.level, event.getPartialTick().getGameTimeDeltaPartialTick(false))) {
                renderRetiring(client, event, buffers, retired);
            }
            buffers.endBatch();
            return;
        }
        var state = MiningBlockFeedbackClient.renderedState();
        if (!MiningBlockFeedbackClient.supportsReplacement(state)) return;
        var camera = event.getCamera().getPosition();
        var poses = event.getPoseStack();
        poses.pushPose();
        poses.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        var direction = MiningBlockFeedbackClient.miningDirection();
        var hit = MiningBlockFeedbackClient.hitPoint();
        poses.translate(hit.x, hit.y, hit.z);
        poses.mulPose(com.mojang.math.Axis.XP.rotationDegrees((float) direction.z * amount * 5.5F));
        poses.mulPose(com.mojang.math.Axis.ZP.rotationDegrees((float) -direction.x * amount * 5.5F));
        poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees((float) (hit.x - 0.5D) * amount * 3.0F));
        poses.translate(0.5D - hit.x, 0.5D - hit.y, 0.5D - hit.z);
        poses.translate(direction.x * amount * 0.18F,
                direction.y * amount * 0.18F,
                direction.z * amount * 0.18F);
        float scale = Math.max(0.015F, (1.015F + amount * 0.10F) * completionScale);
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        poses.scale(scale * MiningBlockFeedbackClient.blockUseScaleX(partialTick),
                scale * MiningBlockFeedbackClient.blockUseScaleY(partialTick),
                scale * MiningBlockFeedbackClient.blockUseScaleX(partialTick));
        poses.translate(-0.5D, -0.5D, -0.5D);
        var layer = net.minecraft.client.renderer.ItemBlockRenderTypes.getMovingBlockRenderType(state);
        var base = buffers.getBuffer(layer);
        MiningBlockFeedbackClient.beginReplacementPass();
        try {
            client.getBlockRenderer().renderBatched(state, pos, client.level, poses, base,
                    true, net.minecraft.util.RandomSource.create(state.getSeed(pos)));
        } finally {
            MiningBlockFeedbackClient.endReplacementPass();
        }
        int destroyStage = client.gameMode == null ? -1 : client.gameMode.getDestroyStage();
        if (destroyStage >= 0) {
            destroyStage = Math.min(destroyStage, net.minecraft.client.resources.model.ModelBakery.DESTROY_TYPES.size() - 1);
            var crackBase = buffers.getBuffer(
                    net.minecraft.client.resources.model.ModelBakery.DESTROY_TYPES.get(destroyStage));
            var crack = new com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator(
                    crackBase, poses.last(), 1.0F);
            MiningBlockFeedbackClient.beginReplacementPass();
            try {
                client.getBlockRenderer().renderBreakingTexture(state, pos, client.level, poses, crack);
            } finally {
                MiningBlockFeedbackClient.endReplacementPass();
            }
        }
        poses.popPose();
        for (var retired : MiningBlockFeedbackClient.additionalBlocks(client.level, event.getPartialTick().getGameTimeDeltaPartialTick(false))) {
            renderRetiring(client, event, buffers, retired);
        }
        buffers.endBatch();
    }

    private static void renderRetiring(Minecraft client, RenderLevelStageEvent event,
                                       net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers,
                                       MiningBlockFeedbackClient.RetiringSnapshot retired) {
        if (!MiningBlockFeedbackClient.supportsReplacement(retired.state())) return;
        var poses = event.getPoseStack();
        var camera = event.getCamera().getPosition();
        var pos = retired.pos();
        poses.pushPose();
        poses.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        if (retired.localTransform() != null) {
            poses.mulPose(retired.localTransform());
        } else {
            poses.translate(0.5D, 0.5D, 0.5D);
            poses.scale(1.015F, 1.015F, 1.015F);
            poses.translate(-0.5D, -0.5D, -0.5D);
        }
        var layer = net.minecraft.client.renderer.ItemBlockRenderTypes.getMovingBlockRenderType(retired.state());
        var base = buffers.getBuffer(layer);
        MiningBlockFeedbackClient.beginReplacementPass();
        try {
            client.getBlockRenderer().renderBatched(retired.state(), pos, client.level, poses, base,
                    true, net.minecraft.util.RandomSource.create(retired.state().getSeed(pos)));
        } finally {
            MiningBlockFeedbackClient.endReplacementPass();
            poses.popPose();
        }
    }
}
