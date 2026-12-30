package com.vividmove.fabric;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Draws only the selected block again, transformed around its own center. */
public final class MiningBlockFeedbackRenderer {
    private MiningBlockFeedbackRenderer() {}

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            Minecraft client = Minecraft.getInstance();
            var pos = MiningBlockFeedbackClient.target();
            float amount = MiningBlockFeedbackClient.amplitude(context.tickCounter().getGameTimeDeltaPartialTick(false));
            float completionScale = MiningBlockFeedbackClient.completionScale(
                    context.tickCounter().getGameTimeDeltaPartialTick(false));
            if (client.level == null || context.matrixStack() == null || context.consumers() == null) return;
            for (var batch : WorldDetailMesh.extract(client.level, context.camera().getPosition(),
                    context.tickCounter().getGameTimeDeltaPartialTick(false))) {
                var type = net.minecraft.client.renderer.RenderType.entityCutoutNoCull(batch.texture());
                batch.draw(context.matrixStack().last(), context.consumers().getBuffer(type));
            }
            var surfaces = BlockSurfaceRenderer.extract(client, context.camera().getPosition(),
                    context.tickCounter().getGameTimeDeltaPartialTick(false));
            if (!surfaces.isEmpty()) {
                BlockSurfaceRenderer.draw(surfaces, context.matrixStack().last(),
                        context.consumers().getBuffer(net.minecraft.client.renderer.RenderType.solid()));
            }
            if (pos == null) {
                for (var retired : MiningBlockFeedbackClient.additionalBlocks(client.level, context.tickCounter().getGameTimeDeltaPartialTick(false))) {
                    renderRetiring(client, context, retired);
                }
                return;
            }
            var state = MiningBlockFeedbackClient.renderedState();
            if (!MiningBlockFeedbackClient.supportsReplacement(state)) return;
            var camera = context.camera().getPosition();
            var poses = context.matrixStack();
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
            // The slight baseline expansion covers the cached chunk copy until
            // its asynchronously dirtied section has rebuilt without this block.
            float scale = Math.max(0.015F, (1.015F + amount * 0.10F) * completionScale);
            poses.scale(scale * MiningBlockFeedbackClient.blockUseScaleX(
                            context.tickCounter().getGameTimeDeltaPartialTick(false)),
                    scale * MiningBlockFeedbackClient.blockUseScaleY(
                            context.tickCounter().getGameTimeDeltaPartialTick(false)),
                    scale * MiningBlockFeedbackClient.blockUseScaleX(
                            context.tickCounter().getGameTimeDeltaPartialTick(false)));
            poses.translate(-0.5D, -0.5D, -0.5D);
            // renderSingleBlock is an item-style path: it has no world tint
            // context and uses one packed light value for the entire model.
            // Render through the world tessellator at the real BlockPos so
            // biome colors, per-face light and ambient occlusion match the
            // surrounding chunk exactly.
            var layer = net.minecraft.client.renderer.ItemBlockRenderTypes.getMovingBlockRenderType(state);
            var base = context.consumers().getBuffer(layer);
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
                var crackBase = context.consumers().getBuffer(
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
            for (var retired : MiningBlockFeedbackClient.additionalBlocks(client.level, context.tickCounter().getGameTimeDeltaPartialTick(false))) {
                renderRetiring(client, context, retired);
            }
        });
    }

    private static void renderRetiring(Minecraft client,
                                        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext context,
                                        MiningBlockFeedbackClient.RetiringSnapshot retired) {
        if (!MiningBlockFeedbackClient.supportsReplacement(retired.state())) return;
        var poses = context.matrixStack();
        var camera = context.camera().getPosition();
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
        var base = context.consumers().getBuffer(layer);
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
