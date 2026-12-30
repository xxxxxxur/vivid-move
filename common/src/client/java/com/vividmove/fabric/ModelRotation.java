package com.vividmove.fabric;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Inverse of ModelPart's rotateZYX(z, y, x), with the result in x, y, z field order. */
final class ModelRotation {
    private ModelRotation() {}

    static Vector3f angles(Quaternionf rotation, Vector3f result) {
        // JOML 1.10.5's Quaternionf.getEulerAnglesZYX uses the wrong sign for y²
        // in the pitch denominator. The effect is especially visible during strafing.
        Matrix3f matrix = new Matrix3f().set(rotation);
        double horizontal = Math.hypot(matrix.m00, matrix.m01);
        float y = (float) Math.atan2(-matrix.m02, horizontal);
        if (horizontal < 1e-6) {
            // At +/-90 degrees of yaw the other two axes share one degree of freedom.
            return result.set(0, y, (float) Math.atan2(-matrix.m10, matrix.m11));
        }
        return result.set((float) Math.atan2(matrix.m12, matrix.m22), y,
                (float) Math.atan2(matrix.m01, matrix.m00));
    }
}
