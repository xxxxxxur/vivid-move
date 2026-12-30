package com.vividmove.fabric;

import java.util.List;

/** Mining snapshots belong to the same extracted frame as the vanilla world state. */
public interface MiningFeedbackRenderState {
    List<WorldDetailMesh.Batch> vividMove$details();
    void vividMove$setDetails(List<WorldDetailMesh.Batch> details);

    List<BlockSurfaceRenderer.Patch> vividMove$surfaces();
    void vividMove$setSurfaces(List<BlockSurfaceRenderer.Patch> surfaces);
    List<MiningBlockFeedbackRenderer.Snapshot> vividMove$miningBlocks();
    void vividMove$setMiningBlocks(List<MiningBlockFeedbackRenderer.Snapshot> blocks);
}
