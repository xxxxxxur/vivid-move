package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3d;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Exercises the production deferred queue without requiring a GPU context. */
public final class SwordTrailBufferTest {
    public static void main(String[] args) throws Exception {
        // Legacy RenderType initializes Sheets and therefore game registries.
        // NeoForge requires an active FML loader for that bootstrap, as with
        // the terrain fixture; Fabric exercises this shared renderer directly.
        if (args.length > 0 && args[0].equals("neoforge")) {
            System.out.println("SKIP: legacy RenderType fixture requires an active FML loader; covered on Fabric");
            return;
        }
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var history = new SwordTrailHistory();
        check(LegacyHeadRenderOverride.usesUprightParentOverride(false, false), "upright head uses matrix adapter");
        check(!LegacyHeadRenderOverride.usesUprightParentOverride(true, false), "swimming head keeps local pose under horizontal root");
        check(!LegacyHeadRenderOverride.usesUprightParentOverride(false, true), "elytra head keeps local pose under horizontal root");
        checkCopiedHeadTarget();
        // This mixed-axis pose exposed a large pitch jump only with the 1.21.1 JOML version.
        for (float yaw : new float[]{-0.82F, 0.82F, (float) Math.PI / 2, -(float) Math.PI / 2}) {
            var pose = new Quaternionf().rotateZYX(-0.27F, yaw, -0.34F);
            Vector3f angles = ModelRotation.angles(pose, new Vector3f());
            var restored = new Quaternionf().rotateZYX(angles.z, angles.y, angles.x);
            check(Math.abs(pose.dot(restored)) > 0.999999F, "rigid strafe and head rotations round trip");
        }
        history.sample(new Matrix4f(), new Vector3d(), 0, SwordTrailStyle.DEFAULT, 0xFF327BA8);
        history.sample(new Matrix4f().rotateZ(.4F), new Vector3d(), .25, SwordTrailStyle.DEFAULT, 0xFF327BA8);
        var vertices = history.mesh(.25, 1, new Vector3d(), SwordTrailStyle.DEFAULT);
        var mesh = new SwordTrailClient.Mesh(new Matrix4f(), vertices, 0x00A00040);
        var submit = SwordTrailRenderer.class.getDeclaredMethod("submit", SwordTrailClient.Mesh.class, MultiBufferSource.class);
        submit.setAccessible(true);
        var first = new RecordingBuffers();
        var second = new RecordingBuffers();
        submit.invoke(null, mesh, first);
        submit.invoke(null, mesh, first);
        submit.invoke(null, mesh, second);
        check(first.events.isEmpty() && second.events.isEmpty(), "capturing never flushes or writes over unfinished player layers");
        first.events.add("eyes/skin finished");
        SwordTrailRenderer.flush(first);
        check(first.events.equals(List.of("eyes/skin finished", "trail", "end trail")), "trails draw once, after all layers");
        check(first.vertices == vertices.size() * 2, "multiple trails share one sorted material batch");
        check(second.vertices == 0, "flushing one render source cannot consume another source's trails");
        SwordTrailRenderer.flush(first);
        check(first.events.size() == 3, "completed ribbons cannot leak into later batches");
        SwordTrailRenderer.flush(second);
        check(second.vertices == vertices.size(), "second source retains its own captured ribbon");
        System.out.println("PASS: copied helmet alignment, target cleanup, legacy trail buffering, layer order, source isolation and one-shot flush");
    }

    private static void checkCopiedHeadTarget() throws Exception {
        var head = new net.minecraft.client.model.geom.ModelPart(List.of(), java.util.Map.of());
        var helmet = new net.minecraft.client.model.geom.ModelPart(List.of(), java.util.Map.of());
        var unrelated = new net.minecraft.client.model.geom.ModelPart(List.of(), java.util.Map.of());
        var targetsField = LegacyHeadRenderOverride.class.getDeclaredField("TARGETS");
        targetsField.setAccessible(true);
        @SuppressWarnings("unchecked")
        var targets = ((ThreadLocal<java.util.Map<Object, Object>>) targetsField.get(null)).get();
        var targetClass = Class.forName("com.vividmove.fabric.LegacyHeadRenderOverride$Target");
        var constructor = targetClass.getDeclaredConstructor(float.class, org.joml.Quaternionf.class);
        constructor.setAccessible(true);
        LegacyHeadRenderOverride.begin();
        targets.put(head, constructor.newInstance(35.0F, new org.joml.Quaternionf().rotationXYZ(.3F, -.6F, .1F)));
        LegacyHeadRenderOverride.copyTarget(head, helmet);
        var headPose = new com.mojang.blaze3d.vertex.PoseStack();
        var helmetPose = new com.mojang.blaze3d.vertex.PoseStack();
        headPose.mulPose(new org.joml.Quaternionf().rotationXYZ(.1F, .4F, -.2F));
        helmetPose.mulPose(new org.joml.Quaternionf().rotationXYZ(.1F, .4F, -.2F));
        check(LegacyHeadRenderOverride.applyIfRegistered(head, headPose), "head has final rotation");
        check(LegacyHeadRenderOverride.applyIfRegistered(helmet, helmetPose), "copied helmet inherits final rotation");
        check(headPose.last().pose().equals(helmetPose.last().pose(), .00001F), "helmet and head align under rotated renderer root");
        LegacyHeadRenderOverride.copyTarget(unrelated, helmet);
        check(!LegacyHeadRenderOverride.applyIfRegistered(helmet, helmetPose), "ordinary pose copy clears stale helmet correction");
        LegacyHeadRenderOverride.begin();
        check(!LegacyHeadRenderOverride.applyIfRegistered(head, headPose), "render boundary clears target ownership");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class RecordingBuffers extends MultiBufferSource.BufferSource {
        final List<String> events = new ArrayList<>();
        int vertices;

        RecordingBuffers() { super(null, new LinkedHashMap<>()); }

        @Override public VertexConsumer getBuffer(RenderType type) {
            events.add("trail");
            return (VertexConsumer) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{VertexConsumer.class},
                    (proxy, method, args) -> {
                        if (method.isDefault()) return java.lang.reflect.InvocationHandler.invokeDefault(proxy, method, args);
                        if (method.getName().equals("addVertex")) vertices++;
                        return method.getReturnType() == void.class ? null : proxy;
                    });
        }

        @Override public void endBatch(RenderType type) { events.add("end trail"); }
        @Override public void endBatch() { throw new AssertionError("trail flush must not recursively flush the source"); }
    }
}
