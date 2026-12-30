package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

import java.util.ArrayList;
import java.util.List;

/** Extract live world data once, then submit only frozen model, tint and pose data. */
public final class MiningBlockFeedbackRenderer {
    private static final Vec3 CENTER = new Vec3(0.5, 0.5, 0.5);

    private MiningBlockFeedbackRenderer() {}

    public static void extract(Minecraft client, LevelRenderState frame) {
        var output = (MiningFeedbackRenderState) frame;
        output.vividMove$setMiningBlocks(List.of());
        output.vividMove$setSurfaces(List.of());
        output.vividMove$setDetails(List.of());
        if (client.level == null || frame.cameraRenderState == null
                || frame.cameraRenderState.pos == null) return;

        var blocks = new ArrayList<Snapshot>();
        Vec3 camera = frame.cameraRenderState.pos;
        float partialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        output.vividMove$setDetails(WorldDetailMesh.extract(client.level, camera, partialTick));
        output.vividMove$setSurfaces(BlockSurfaceRenderer.extract(client, camera, partialTick));
        BlockPos target = MiningBlockFeedbackClient.target();
        if (target != null) {
            int stage = client.gameMode == null ? -1 : client.gameMode.getDestroyStage();
            for (var breaking : frame.blockBreakingRenderStates) {
                if (target.equals(breaking.blockPos())) stage = Math.max(stage, breaking.progress());
            }
            Snapshot active = extractBlock(client, camera, target, MiningBlockFeedbackClient.renderedState(),
                    MiningBlockFeedbackClient.miningDirection(), MiningBlockFeedbackClient.hitPoint(),
                    MiningBlockFeedbackClient.amplitude(partialTick),
                    MiningBlockFeedbackClient.completionScale(partialTick),
                    MiningBlockFeedbackClient.blockUseScaleX(partialTick),
                    MiningBlockFeedbackClient.blockUseScaleY(partialTick), stage);
            if (active != null) {
                blocks.add(active);
                // The replacement owns this crack, including its tilt and shrink.
                frame.blockBreakingRenderStates.removeIf(breaking -> target.equals(breaking.blockPos()));
            }
        }
        for (var retired : MiningBlockFeedbackClient.additionalBlocks(client.level, partialTick)) {
            Snapshot block = extractBlock(client, camera, retired.pos(), retired.state(),
                    Vec3.ZERO, CENTER, 0, 1, 1, 1, -1);
            if (block != null && retired.localTransform() != null) {
                Vec3 base = Vec3.atLowerCornerOf(retired.pos()).subtract(camera);
                var transform = new org.joml.Matrix4f().translation((float) base.x, (float) base.y, (float) base.z)
                        .mul(retired.localTransform());
                block = new Snapshot(transform, block.mesh(), -1);
            }
            if (block != null) blocks.add(block);
        }
        output.vividMove$setMiningBlocks(List.copyOf(blocks));
    }

    private static Snapshot extractBlock(Minecraft client, Vec3 camera, BlockPos pos, BlockState state,
                                          Vec3 direction, Vec3 hit, float amount, float completion,
                                          float scaleX, float scaleY, int stage) {
        if (!MiningBlockFeedbackClient.supportsReplacement(state)) return null;
        var model = client.getModelManager().getBlockStateModelSet().get(state);
        var lighting = new MiningBlockLighting();
        MiningBlockFeedbackClient.beginReplacementPass();
        try {
            // Terrain lighting samples the unchanged voxel and its neighbors.
            // Keep all faces because the animated block can expose hidden sides.
            var tessellator = new ModelBlockRenderer(client.options.ambientOcclusion().get(),
                    false, client.getBlockColors());
            tessellator.tesselateBlock(lighting, 0, 0, 0, client.level, pos, state, model, state.getSeed(pos));
            var mesh = lighting.freeze();
            if (mesh.quads().isEmpty()) return null;
            var transform = MiningBlockTransform.create(Vec3.atLowerCornerOf(pos).subtract(camera),
                    direction, hit, amount, completion, scaleX, scaleY);
            // The captured geometry already includes vanilla's position-dependent offset.
            return new Snapshot(transform, mesh,
                    Math.min(stage, ModelBakery.DESTROY_TYPES.size() - 1));
        } finally {
            MiningBlockFeedbackClient.endReplacementPass();
        }
    }

    public static void submit(PoseStack poses, SubmitNodeCollector collector, LevelRenderState frame) {
        for (var batch : ((MiningFeedbackRenderState) frame).vividMove$details()) {
            var type = net.minecraft.client.renderer.rendertype.RenderTypes.entityCutoutNoCull(batch.texture());
            collector.submitCustomGeometry(poses, type, batch::draw);
        }
        var surfaces = ((MiningFeedbackRenderState) frame).vividMove$surfaces();
        if (!surfaces.isEmpty()) {
            collector.submitCustomGeometry(poses, net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock(),
                    (pose, out) -> BlockSurfaceRenderer.draw(surfaces, pose, out));
        }
        for (Snapshot block : ((MiningFeedbackRenderState) frame).vividMove$miningBlocks()) {
            poses.pushPose();
            try {
                poses.mulPose(block.transform());
                for (var batch : block.mesh().batches()) {
                    collector.submitCustomGeometry(poses, batch.type(), batch);
                }
                if (block.crackStage() >= 0) {
                    collector.submitCustomGeometry(poses, ModelBakery.DESTROY_TYPES.get(block.crackStage()),
                            block.mesh()::renderCracks);
                }
            } finally {
                poses.popPose();
            }
        }
    }

    public record Snapshot(Matrix4fc transform, MiningBlockLighting.Mesh mesh, int crackStage) {}
}
