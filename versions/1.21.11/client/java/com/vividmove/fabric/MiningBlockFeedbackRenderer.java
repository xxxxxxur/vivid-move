package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Renders the transformed mining block inside 1.21.11's extracted render pass. */
public final class MiningBlockFeedbackRenderer {
    private MiningBlockFeedbackRenderer() {}

    public static void render(PoseStack poses,
                              MultiBufferSource.BufferSource buffers,
                              LevelRenderState levelState) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || levelState.cameraRenderState == null
                || levelState.cameraRenderState.pos == null) {
            return;
        }

        float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = levelState.cameraRenderState.pos;
        for (var batch : WorldDetailMesh.extract(client.level, camera, partialTick)) {
            var type = net.minecraft.client.renderer.rendertype.RenderTypes.entityCutoutNoCull(batch.texture());
            batch.draw(poses.last(), buffers.getBuffer(type));
            buffers.endBatch(type);
        }
        var surfaces = BlockSurfaceRenderer.extract(client, camera, partialTick);
        if (!surfaces.isEmpty()) {
            var type = net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock();
            BlockSurfaceRenderer.draw(surfaces, poses.last(), buffers.getBuffer(type));
            buffers.endBatch(type);
        }
        BlockPos target = MiningBlockFeedbackClient.target();
        if (target != null) {
            BlockState state = MiningBlockFeedbackClient.renderedState();
            if (MiningBlockFeedbackClient.supportsReplacement(state)) {
                renderActive(client, poses, buffers, camera, target, state, partialTick);
                // Vanilla extracted this crack before the section replacement was
                // submitted. Remove only our target so it is not drawn once more
                // at the untransformed block position below this injection.
                levelState.blockBreakingRenderStates.removeIf(breaking -> target.equals(breaking.blockPos));
            }
        }

        for (var retired : MiningBlockFeedbackClient.additionalBlocks(client.level, partialTick)) {
            renderRetiring(client, poses, buffers, camera, retired);
        }
    }

    private static void renderActive(Minecraft client,
                                     PoseStack poses,
                                     MultiBufferSource.BufferSource buffers,
                                     Vec3 camera,
                                     BlockPos pos,
                                     BlockState state,
                                     float partialTick) {
        float amount = MiningBlockFeedbackClient.amplitude(partialTick);
        float completionScale = MiningBlockFeedbackClient.completionScale(partialTick);
        Vec3 direction = MiningBlockFeedbackClient.miningDirection();
        Vec3 hit = MiningBlockFeedbackClient.hitPoint();

        poses.pushPose();
        poses.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        poses.translate(hit.x, hit.y, hit.z);
        poses.mulPose(Axis.XP.rotationDegrees((float) direction.z * amount * 5.5F));
        poses.mulPose(Axis.ZP.rotationDegrees((float) -direction.x * amount * 5.5F));
        poses.mulPose(Axis.YP.rotationDegrees((float) (hit.x - 0.5D) * amount * 3.0F));
        poses.translate(0.5D - hit.x, 0.5D - hit.y, 0.5D - hit.z);
        poses.translate(direction.x * amount * 0.18F,
                direction.y * amount * 0.18F,
                direction.z * amount * 0.18F);
        float scale = Math.max(0.015F, (1.015F + amount * 0.10F) * completionScale);
        poses.scale(scale * MiningBlockFeedbackClient.blockUseScaleX(partialTick),
                scale * MiningBlockFeedbackClient.blockUseScaleY(partialTick),
                scale * MiningBlockFeedbackClient.blockUseScaleX(partialTick));
        poses.translate(-0.5D, -0.5D, -0.5D);

        renderBlock(client, poses, buffers, pos, state);
        int destroyStage = client.gameMode == null ? -1 : client.gameMode.getDestroyStage();
        if (destroyStage >= 0) {
            destroyStage = Math.min(destroyStage, ModelBakery.DESTROY_TYPES.size() - 1);
            var crackBase = buffers.getBuffer(ModelBakery.DESTROY_TYPES.get(destroyStage));
            var crack = new SheetedDecalTextureGenerator(crackBase, poses.last(), 1.0F);
            MiningBlockFeedbackClient.beginReplacementPass();
            try {
                client.getBlockRenderer().renderBreakingTexture(state, pos, client.level, poses, crack);
            } finally {
                MiningBlockFeedbackClient.endReplacementPass();
            }
        }
        poses.popPose();
    }

    private static void renderRetiring(Minecraft client,
                                       PoseStack poses,
                                       MultiBufferSource.BufferSource buffers,
                                       Vec3 camera,
                                       MiningBlockFeedbackClient.RetiringSnapshot retired) {
        if (!MiningBlockFeedbackClient.supportsReplacement(retired.state())) return;
        BlockPos pos = retired.pos();
        poses.pushPose();
        poses.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        if (retired.localTransform() != null) {
            poses.mulPose(retired.localTransform());
        } else {
            poses.translate(0.5D, 0.5D, 0.5D);
            poses.scale(1.015F, 1.015F, 1.015F);
            poses.translate(-0.5D, -0.5D, -0.5D);
        }
        renderBlock(client, poses, buffers, pos, retired.state());
        poses.popPose();
    }

    private static void renderBlock(Minecraft client,
                                    PoseStack poses,
                                    MultiBufferSource.BufferSource buffers,
                                    BlockPos pos,
                                    BlockState state) {
        // Use the terrain tessellator at the original voxel. It retains biome
        // tint, per-vertex light and Minecraft's ambient-occlusion setting.
        // Do not cull faces that can become visible when the block tilts.
        MiningBlockFeedbackClient.beginReplacementPass();
        try {
            // Terrain vertices already include directional shading; do not light them again as an item.
            VertexConsumer vertices = buffers.getBuffer(ItemBlockRenderTypes.getMovingBlockRenderType(state));
            var model = client.getBlockRenderer().getBlockModel(state);
            List<BlockModelPart> parts = model.collectParts(
                    net.minecraft.util.RandomSource.create(state.getSeed(pos)));
            client.getBlockRenderer().renderBatched(state, pos, client.level, poses, vertices, false, parts);
        } finally {
            MiningBlockFeedbackClient.endReplacementPass();
        }
    }
}
