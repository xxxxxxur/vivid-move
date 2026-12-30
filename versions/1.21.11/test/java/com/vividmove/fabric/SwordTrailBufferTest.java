package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3d;

/** Checks real collector ordering even when eyes/skin are submitted after a trail. */
public final class SwordTrailBufferTest {
    public static void main(String[] args) {
        var history = new SwordTrailHistory();
        history.sample(new Matrix4f(), new Vector3d(), 0, SwordTrailStyle.DEFAULT, 0xFF327BA8);
        history.sample(new Matrix4f().rotateZ(.4F), new Vector3d(), .25, SwordTrailStyle.DEFAULT, 0xFF327BA8);
        var mesh = new SwordTrailClient.Mesh(new Matrix4f(), history.mesh(.25, 1, new Vector3d(), SwordTrailStyle.DEFAULT), 0x00A00040);
        var storage = new SubmitNodeStorage();
        SwordTrailRenderer.submit(mesh, storage);
        var skin = RenderTypes.entityCutoutNoCull(Identifier.fromNamespaceAndPath("vivid_move", "textures/particle/white_square.png"));
        storage.submitCustomGeometry(new PoseStack(), skin, (pose, out) -> {});
        storage.order(1).submitCustomGeometry(new PoseStack(), skin, (pose, out) -> {});
        var orders = storage.getSubmitsPerOrder();
        if (orders.size() != 3 || orders.lastIntKey() != SwordTrailRenderer.TRAIL_ORDER)
            throw new AssertionError("trail must execute after both normal eye/skin orders");
        var material = SwordTrailMaterial.create(Identifier.fromNamespaceAndPath("vivid_move", "textures/particle/white_square.png"));
        if (material.pipeline().getBlendFunction().isPresent() || !material.pipeline().isWriteDepth()
                || material.pipeline().getDepthTestFunction() != com.mojang.blaze3d.platform.DepthTestFunction.LEQUAL_DEPTH_TEST)
            throw new AssertionError("1.21.11 must use opaque cutout writes with conventional depth testing");
        System.out.println("PASS: actual 1.21.11 collector schedules opaque cutout trails after eyes/skin");
    }
}
