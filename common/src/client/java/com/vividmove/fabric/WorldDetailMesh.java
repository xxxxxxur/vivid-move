package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Snapshot geometry on the client thread. No world or entity lookups during deferred drawing. */
public final class WorldDetailMesh {
    private final Map<ResourceLocation, List<Quad>> groups = new LinkedHashMap<>();
    final ClientLevel world;
    final Vec3 camera;
    final float now;

    private WorldDetailMesh(ClientLevel world, Vec3 camera, float partial) {
        this.world = world;
        this.camera = camera;
        now = WorldMotionClient.time(partial);
    }

    public static List<Batch> extract(ClientLevel world, Vec3 camera, float partial) {
        if (world == null || (PotShatter.idle() && WireAndRailMotion.idle() && CopperFlash.idle())) return List.of();
        var mesh = new WorldDetailMesh(world, camera, partial);
        PotShatter.extract(mesh);
        WireAndRailMotion.extract(mesh);
        CopperFlash.extract(mesh);
        List<Batch> result = new ArrayList<>(mesh.groups.size());
        mesh.groups.forEach((texture, quads) -> result.add(new Batch(texture, List.copyOf(quads))));
        return List.copyOf(result);
    }

    int light(BlockPos pos) {
        return world.getBrightness(LightLayer.BLOCK, pos) << 4 | world.getBrightness(LightLayer.SKY, pos) << 20;
    }

    // Positions are camera relative. UVs are in vanilla model units, independent of pack resolution.
    void quad(ResourceLocation texture, int light, int color, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
              float u0, float v0, float u1, float v1) {
        Vec3 normal = b.subtract(a).cross(d.subtract(a)).normalize();
        if (normal.lengthSqr() < .5) return;
        groups.computeIfAbsent(texture, key -> new ArrayList<>()).add(
                new Quad(a, b, c, d, normal, light, color, u0 / 16, v0 / 16, u1 / 16, v1 / 16));
    }

    private record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 normal, int light, int color,
                        float u0, float v0, float u1, float v1) {
        void vertex(PoseStack.Pose pose, VertexConsumer out, Vec3 point, float u, float v) {
            out.addVertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z)
                    .setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
        }
    }

    public record Batch(ResourceLocation texture, List<Quad> quads) {
        public void draw(PoseStack.Pose pose, VertexConsumer out) {
            for (Quad q : quads) {
                q.vertex(pose, out, q.a, q.u0, q.v0);
                q.vertex(pose, out, q.b, q.u0, q.v1);
                q.vertex(pose, out, q.c, q.u1, q.v1);
                q.vertex(pose, out, q.d, q.u1, q.v0);
            }
        }
    }
}
