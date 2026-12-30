package com.vividmove.fabric;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;

public final class AttackDebugRenderer {
    private AttackDebugRenderer() {}

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            Minecraft client = Minecraft.getInstance();
            if (client.level == null || !client.getEntityRenderDispatcher().shouldRenderHitBoxes()
                    || context.matrixStack() == null || context.consumers() == null) return;
            var poses = context.matrixStack();
            var camera = context.camera().getPosition();
            poses.pushPose();
            poses.translate(-camera.x, -camera.y, -camera.z);
            var lines = context.consumers().getBuffer(RenderType.lines());
            for (var shape : ClientAttackRaycaster.debugSnapshot().shapes()) {
                if (shape.box() != null) {
                    LevelRenderer.renderLineBox(poses, lines, shape.box(),
                            shape.red(), shape.green(), shape.blue(), 1.0F);
                } else {
                    var from = shape.from();
                    var to = shape.to();
                    var direction = to.subtract(from).normalize();
                    lines.addVertex(poses.last(), (float) from.x, (float) from.y, (float) from.z)
                            .setColor(shape.red(), shape.green(), shape.blue(), 1.0F)
                            .setNormal(poses.last(), (float) direction.x, (float) direction.y, (float) direction.z);
                    lines.addVertex(poses.last(), (float) to.x, (float) to.y, (float) to.z)
                            .setColor(shape.red(), shape.green(), shape.blue(), 1.0F)
                            .setNormal(poses.last(), (float) direction.x, (float) direction.y, (float) direction.z);
                }
            }
            poses.popPose();
        });
    }
}
