package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

public final class SwordTrailRenderer {
    private static final ResourceLocation TRAIL = ResourceLocation.fromNamespaceAndPath(
            "vivid_move", "textures/effect/trail.png");
    private static final RenderType MATERIAL = SwordTrailMaterial.create(TRAIL);
    private static final java.util.Map<MultiBufferSource, java.util.List<SwordTrailClient.Mesh>> PENDING =
            new java.util.WeakHashMap<>();

    private SwordTrailRenderer() {}

    public static void render(PoseStack poses, MultiBufferSource buffers, net.minecraft.client.renderer.texture.TextureAtlasSprite sprite) {
        SwordTrailClient.Mesh mesh = SwordTrailClient.capture(poses, sprite);
        if (mesh == null) return;
        submit(mesh, buffers);
    }

    public static void renderTrident(PoseStack poses, MultiBufferSource buffers, ResourceLocation texture) {
        SwordTrailClient.Mesh mesh = SwordTrailClient.captureTrident(poses, texture);
        if (mesh != null) submit(mesh, buffers);
    }

    private static void submit(SwordTrailClient.Mesh mesh, MultiBufferSource buffers) {
        // Switching the shared buffer here would draw the ribbon before
        // later eye/skin layers. Wait until this source's complete batch ends.
        // Glowing players use an OutlineBufferSource wrapper. Trails have no
        // outline pass; schedule them with the world source that wrapper uses.
        if (!(buffers instanceof MultiBufferSource.BufferSource)) {
            buffers = net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource();
        }
        PENDING.computeIfAbsent(buffers, ignored -> new java.util.ArrayList<>()).add(mesh);
    }

    public static void flush(MultiBufferSource.BufferSource buffers) {
        var meshes = PENDING.remove(buffers);
        if (meshes == null || meshes.isEmpty()) return;
        // The world-text material multiplies RGB by the lightmap but has no
        // normal/directional lighting. Both windings share the same world light.
        // One material batch sorts the ribbons together, after all player layers.
        VertexConsumer out = buffers.getBuffer(MATERIAL);
        for (var mesh : meshes) {
            for (var vertex : mesh.vertices()) {
                out.addVertex(mesh.pose(), vertex.x(), vertex.y(), vertex.z())
                        .setColor(vertex.color()).setUv(vertex.life(), vertex.across())
                        .setLight(SwordTrailRenderData.light(mesh.light(), VividMoveClientConfig.swordTrailEmissive()));
            }
        }
        // Use the typed overload: do not recursively finish the entire source.
        buffers.endBatch(MATERIAL);
    }
}
