package com.vividmove.fabric;

import net.minecraft.client.model.geom.ModelPart;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Short render-time transfers between layers. The lower body stays on the travel clock. */
final class UpperBodyMotion {
    private final Joint chest = new Joint();
    private final Joint left = new Joint();
    private final Joint right = new Joint();
    private Object lastAction;
    private double lastTime = Double.NaN;
    private double start;
    private float duration;

    void reset() {
        lastTime = Double.NaN;
        lastAction = null;
    }

    void apply(ModelPart body, ModelPart leftArm, ModelPart rightArm,
               Object action, double time, float transferTicks) {
        double elapsed = time - lastTime;
        boolean continuous = elapsed >= 0 && elapsed <= 1.5;
        boolean change = continuous && !java.util.Objects.equals(action, lastAction);
        if (!continuous) {
            duration = 0;
        } else if (change) {
            start = lastTime;
            duration = transferTicks;
        }
        float progress = duration > 0 ? Math.clamp((float) (time - start) / duration, 0, 1) : 1;
        float dt = continuous ? (float) elapsed : -1;
        chest.transfer(body, change, dt, progress, duration);
        left.transfer(leftArm, change, dt, progress, duration);
        right.transfer(rightArm, change, dt, progress, duration);
        lastAction = action;
        lastTime = time;
    }

    private static final class Joint {
        private final Quaternionf previous = new Quaternionf();
        private final Quaternionf offset = new Quaternionf();
        private final Vector3f velocity = new Vector3f();
        private final Vector3f incoming = new Vector3f();
        private final Quaternionf pose = new Quaternionf();
        private final Quaternionf delta = new Quaternionf();

        void transfer(ModelPart part, boolean change, float dt, float t, float duration) {
            pose.rotationZYX(part.zRot, part.yRot, part.xRot);
            if (change) {
                offset.set(previous).mul(delta.set(pose).conjugate()).normalize();
                incoming.set(velocity);
            }
            if (t < 1) {
                // Decay the outgoing rotation and its tangent in parent space. Both
                // reach zero at the end, before the next strike's contact marker.
                float remaining = 1 - t;
                float weight = remaining * remaining * (1 + 2 * t);
                pose.premul(delta.identity().slerp(offset, weight));
                float carry = t * duration * remaining * remaining;
                pose.premul(delta.rotationXYZ(incoming.x * carry, incoming.y * carry, incoming.z * carry));
                setRotation(part, pose);
            }
            if (dt < 0) {
                velocity.zero();
            } else if (dt > 0.0001F) {
                delta.set(previous).conjugate().premul(pose);
                float scale = Math.copySign(2.0F / dt, delta.w);
                velocity.set(delta.x, delta.y, delta.z).mul(scale);
                if (velocity.lengthSquared() > 0.25F) velocity.normalize(0.5F);
            }
            previous.set(pose);
        }
    }

    static void setRotation(ModelPart part, Quaternionf rotation) {
        Vector3f angles = ModelRotation.angles(rotation, new Vector3f());
        part.xRot = angles.x;
        part.yRot = angles.y;
        part.zRot = angles.z;
    }
}
