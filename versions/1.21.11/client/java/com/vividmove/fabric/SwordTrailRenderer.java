package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.ResourceLocation;

public final class SwordTrailRenderer {
    static final int TRAIL_ORDER = Integer.MAX_VALUE;
    private static final ResourceLocation TRAIL = ResourceLocation.fromNamespaceAndPath(
            "vivid_move", "textures/effect/trail.png");
    private static final RenderType MATERIAL = SwordTrailMaterial.create(TRAIL);

    private SwordTrailRenderer() {}

    public static void render(PoseStack poses, SubmitNodeCollector nodes, net.minecraft.client.renderer.texture.TextureAtlasSprite sprite) {
        SwordTrailClient.Mesh mesh = SwordTrailClient.capture(poses, sprite);
        if (mesh == null) return;
        submit(mesh, nodes);
    }

    public static void renderTrident(PoseStack poses, SubmitNodeCollector nodes, ResourceLocation texture) {
        SwordTrailClient.Mesh mesh = SwordTrailClient.captureTrident(poses, texture);
        if (mesh != null) submit(mesh, nodes);
    }

    static void submit(SwordTrailClient.Mesh mesh, SubmitNodeCollector nodes) {
        PoseStack root = new PoseStack();
        root.mulPose(mesh.pose());
        // The world-text shader samples the lightmap without directional face shading.
        // Capture immutable vertices and light now; the collector executes after the item
        // render state and animation poses have been reused for other entities.
        // Custom geometry within one order is grouped by material, not by call
        // order. Keep trail ribbons out of the eyes/skin group so those
        // depth-writing layers cannot be drawn over a nearer ribbon.
        nodes.order(TRAIL_ORDER).submitCustomGeometry(root, MATERIAL, (pose, out) -> {
            for (var vertex : mesh.vertices()) {
                out.addVertex(pose.pose(), vertex.x(), vertex.y(), vertex.z())
                        .setColor(vertex.color()).setUv(vertex.life(), vertex.across())
                        .setLight(SwordTrailRenderData.light(mesh.light(), VividMoveClientConfig.swordTrailEmissive()));
            }
        });
    }
}
