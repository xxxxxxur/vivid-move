package com.vividmove.fabric.mixin;

import com.vividmove.fabric.BlockSurfaceRenderer;
import com.vividmove.fabric.WorldDetailMesh;
import com.vividmove.fabric.MiningBlockFeedbackRenderer;
import com.vividmove.fabric.MiningFeedbackRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(LevelRenderState.class)
abstract class LevelRenderStateMiningMixin implements MiningFeedbackRenderState {
    @Unique private List<WorldDetailMesh.Batch> vividMove$details = List.of();

    @Override
    public List<WorldDetailMesh.Batch> vividMove$details() {
        return vividMove$details;
    }

    @Override
    public void vividMove$setDetails(List<WorldDetailMesh.Batch> details) {
        vividMove$details = details;
    }

    @Unique private List<BlockSurfaceRenderer.Patch> vividMove$surfaces = List.of();

    @Override
    public List<BlockSurfaceRenderer.Patch> vividMove$surfaces() {
        return vividMove$surfaces;
    }

    @Override
    public void vividMove$setSurfaces(List<BlockSurfaceRenderer.Patch> surfaces) {
        vividMove$surfaces = surfaces;
    }

    @Unique private List<MiningBlockFeedbackRenderer.Snapshot> vividMove$miningBlocks = List.of();

    @Override
    public List<MiningBlockFeedbackRenderer.Snapshot> vividMove$miningBlocks() {
        return vividMove$miningBlocks;
    }

    @Override
    public void vividMove$setMiningBlocks(List<MiningBlockFeedbackRenderer.Snapshot> blocks) {
        vividMove$miningBlocks = blocks;
    }

    @Inject(method = "reset", at = @At("RETURN"))
    private void vividMove$clearMiningFeedback(CallbackInfo ci) {
        vividMove$miningBlocks = List.of();
        vividMove$surfaces = List.of();
        vividMove$details = List.of();
    }
}
