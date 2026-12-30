package com.vividmove.fabric;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** One camera-relative transform shared by the block model and its breaking overlay. */
public final class MiningBlockTransform {
    private MiningBlockTransform() {}

    public static Matrix4f create(Vec3 relativePosition, Vec3 direction, Vec3 hit,
                                  float amount, float completion, float scaleX, float scaleY) {
        float degrees = (float) (Math.PI / 180.0);
        float scale = Math.max(0.015F, (1.015F + amount * 0.10F) * completion);
        return new Matrix4f()
                .translate((float) relativePosition.x, (float) relativePosition.y, (float) relativePosition.z)
                .translate((float) hit.x, (float) hit.y, (float) hit.z)
                .rotateX((float) direction.z * amount * 5.5F * degrees)
                .rotateZ((float) -direction.x * amount * 5.5F * degrees)
                .rotateY((float) (hit.x - 0.5) * amount * 3.0F * degrees)
                .translate((float) (0.5 - hit.x), (float) (0.5 - hit.y), (float) (0.5 - hit.z))
                .translate((float) direction.x * amount * 0.18F,
                        (float) direction.y * amount * 0.18F, (float) direction.z * amount * 0.18F)
                .scale(scale * scaleX, scale * scaleY, scale * scaleX)
                .translate(-0.5F, -0.5F, -0.5F);
    }
}
