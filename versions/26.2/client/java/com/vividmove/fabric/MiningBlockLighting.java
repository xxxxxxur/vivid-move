package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Freezes the terrain tessellator's per-corner AO, tint and light for deferred drawing. */
public final class MiningBlockLighting implements BlockQuadOutput {
    private final List<LitQuad> quads = new ArrayList<>();

    @Override
    public void put(float x, float y, float z, BakedQuad quad, QuadInstance lighting) {
        // ModelBlockRenderer reuses its QuadInstance for every face. Copy it now,
        // otherwise every deferred face would inherit the last face's lighting.
        QuadInstance captured = new QuadInstance();
        for (int vertex = 0; vertex < BakedQuad.VERTEX_COUNT; vertex++) {
            captured.setColor(vertex, lighting.getColor(vertex));
            captured.setLightCoords(vertex, lighting.getLightCoords(vertex));
        }
        captured.setOverlayCoords(lighting.overlayCoords());
        BakedQuad positioned = new BakedQuad(
                new Vector3f(quad.position0()).add(x, y, z),
                new Vector3f(quad.position1()).add(x, y, z),
                new Vector3f(quad.position2()).add(x, y, z),
                new Vector3f(quad.position3()).add(x, y, z),
                quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(),
                quad.direction(), quad.materialInfo());
        quads.add(new LitQuad(positioned, captured));
    }

    public Mesh freeze() {
        var groups = new LinkedHashMap<RenderType, List<LitQuad>>();
        for (LitQuad quad : quads) {
            // Match vanilla moving blocks: these passes consume terrain lighting
            // without applying the item renderer's additional directional light.
            RenderType type = switch (quad.quad.materialInfo().layer()) {
                case SOLID -> RenderTypes.solidMovingBlock();
                case CUTOUT -> RenderTypes.cutoutMovingBlock();
                case TRANSLUCENT -> RenderTypes.translucentMovingBlock();
            };
            groups.computeIfAbsent(type, key -> new ArrayList<>()).add(quad);
        }
        var batches = new ArrayList<Batch>();
        groups.forEach((type, faces) -> batches.add(new Batch(type, List.copyOf(faces))));
        return new Mesh(List.copyOf(batches), List.copyOf(quads));
    }

    public record LitQuad(BakedQuad quad, QuadInstance lighting) {}

    public record Batch(RenderType type, List<LitQuad> quads) implements SubmitNodeCollector.CustomGeometryRenderer {
        @Override
        public void render(PoseStack.Pose pose, VertexConsumer vertices) {
            for (LitQuad quad : quads) vertices.putBakedQuad(pose, quad.quad(), quad.lighting());
        }
    }

    public record Mesh(List<Batch> batches, List<LitQuad> quads) {
        public void renderCracks(PoseStack.Pose pose, VertexConsumer vertices) {
            var decal = new SheetedDecalTextureGenerator(vertices, pose, 1.0F);
            QuadInstance crack = new QuadInstance();
            crack.setColor(-1);
            crack.setLightCoords(LightCoordsUtil.FULL_BRIGHT);
            crack.setOverlayCoords(OverlayTexture.NO_OVERLAY);
            for (LitQuad quad : quads) decal.putBakedQuad(pose, quad.quad(), crack);
        }
    }
}
