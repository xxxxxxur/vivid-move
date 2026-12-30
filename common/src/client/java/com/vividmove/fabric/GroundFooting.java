package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Horizontal support points for a single player. Only rotate the original rigid leg at its hip. */
public final class GroundFooting {
    private static final float RUN_TOE_OFF = 0.425F;
    private static final float FREE_FOOT_DOWN = 0.46F;
    private static final float SUPPORT_LIFT = 0.54F;
    private final Anchor left = new Anchor();
    private final Anchor right = new Anchor();
    private boolean supportingLeft;
    private boolean stopping;
    private float lastStance;
    private double lastTime = Double.NaN;

    /**
     * Remove the view transform before measuring the final model. Keep the world origin
     * in doubles so a moving camera or a distant spawn cannot drag a planted foot.
     */
    public static final class Frame {
        private final double x, y, z;
        private final Matrix4f modelToWorld;
        private Matrix4f worldToModel;

        public Frame(PoseStack poses, double x, double z) {
            this(poses, x, 0, z);
        }

        public Frame(PoseStack poses, double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
            modelToWorld = new Matrix4f(poses.last().pose()).invert();
        }

        // The same matrix that pins soles includes PAL, crouch, stair tilt
        // and the renderer mirror. Transform directions, not Euler angles.
        Quaternionf aim(float yawDegrees, float pitchDegrees) {
            if (worldToModel == null) return null;
            float yaw = (float) Math.toRadians(yawDegrees);
            float pitch = (float) Math.toRadians(pitchDegrees);
            float sin = (float) Math.sin(yaw), cos = (float) Math.cos(yaw);
            float horizontal = (float) Math.cos(pitch);
            Vector3f back = worldToModel.transformDirection(new Vector3f(
                    sin * horizontal, (float) Math.sin(pitch), -cos * horizontal)).normalize();
            // This lateral axis remains well-defined even when looking straight up.
            Vector3f side = worldToModel.transformDirection(new Vector3f(cos, 0, sin));
            Vector3f down = new Vector3f(back).cross(side).normalize();
            side.set(down).cross(back);
            return new Quaternionf().setFromNormalized(new org.joml.Matrix3f(side, down, back));
        }

        Quaternionf reach(ModelPart arm, net.minecraft.world.phys.Vec3 target) {
            if (worldToModel == null) return null;
            Vector3f point = worldToModel.transformPosition(new Vector3f(
                    (float) (target.x - x), (float) (target.y - y), (float) (target.z - z)));
            point.sub(arm.x / 16, arm.y / 16, arm.z / 16);
            if (point.lengthSquared() < .01F) return null;
            // Use the shortest arc to avoid a half-turn in the wrist when
            // the clicked point passes directly below the shoulder.
            point.z = Math.min(-.015F, point.z);
            return new Quaternionf().rotationTo(new Vector3f(0, 0, -1), point);
        }

        public void finish(PoseStack poses) {
            modelToWorld.mul(poses.last().pose());
            if (modelToWorld.isFinite() && Math.abs(modelToWorld.determinant()) > 1e-7F) {
                worldToModel = new Matrix4f(modelToWorld).invert();
            }
        }
    }

    void reset() {
        left.planted = right.planted = false;
        stopping = false;
        lastTime = Double.NaN;
    }

    void apply(Frame frame, double time, ModelPart leftLeg, ModelPart rightLeg,
               float leftWeight, float rightWeight) {
        if (frame == null || frame.worldToModel == null) {
            reset();
            return;
        }
        if (time < lastTime || time - lastTime > 1.5) reset();
        lastTime = time;
        left.apply(frame, leftLeg, leftWeight);
        right.apply(frame, rightLeg, rightWeight);
    }

    /** Starting halfway through stance puts the loaded foot under the hip, not out in front. */
    static float startPhase(boolean leftFirst, boolean loadLeft) {
        return leftFirst == loadLeft ? 0.24F : 0.74F;
    }

    static float strideLoad(float leftPhase, boolean running) {
        return (float) Math.sin(leftPhase * Math.PI * 2) * (running ? 0.42F : 0.68F);
    }

    void stride(Frame frame, double time, ModelPart leftLeg, ModelPart rightLeg,
                float leftPhase, boolean running) {
        supportingLeft = leftPhase < 0.5F;
        float weight = contactWeight(supportingLeft ? leftPhase : leftPhase - 0.5F, running);
        apply(frame, time, leftLeg, rightLeg, supportingLeft ? weight : 0, supportingLeft ? 0 : weight);
        stopping = false;
    }

    void pivot(Frame frame, double time, ModelPart leftLeg, ModelPart rightLeg, float lift) {
        endStop();
        apply(frame, time, leftLeg, rightLeg, left.turnHold(lift), right.turnHold(-lift));
    }

    /** Facing-relative pixels, with toe turn in degrees. Mirror only when placing the feet. */
    record Step(float side, float forward, float lift, float turn) {
        static final Step FRONT = new Step(2, 0, 0, 0);
        static final Step BACK = new Step(-2, 0, 0, 0);
        static final Step FRONT_LEFT = new Step(5.35F, 6.1F, 0, -14);
        static final Step BACK_LEFT = new Step(-2.6F, -3.4F, 0, -5);
        static final Step FRONT_RIGHT = new Step(2.35F, 4.8F, 0, 6);
        static final Step BACK_RIGHT = new Step(-5.3F, -1.1F, 0, 12);
        static final Step BRACE_LEFT = new Step(5.8F, 4.6F, 0, -12);
        static final Step BRACE_RIGHT = new Step(3.6F, 3.8F, 0, 4);
        static final Step SUPPORT_LEFT = new Step(-3.8F, -3.2F, 0, -4);
        static final Step SUPPORT_RIGHT = new Step(-5.8F, -2.4F, 0, 14);
        static final Step REACH_LEFT = new Step(4.4F, 7.3F, 0, -9);
        static final Step REACH_RIGHT = new Step(2.6F, 6.3F, 0, 5);

        Step towards(Step end, float progress, float height) {
            if (progress <= 0) return this;
            if (progress >= 1) return end;
            float t = smooth(progress);
            float arc = 4 * t * (1 - t);
            return new Step(side + (end.side - side) * t, forward + (end.forward - forward) * t,
                    lift * (1 - t) + height * arc, turn + (end.turn - turn) * t);
        }
    }

    /** Keep the targets in the facing frame, not on the rotating hips. */
    void strike(Frame frame, ModelPart leftLeg, ModelPart rightLeg, float yawDegrees,
                boolean leadLeft, float stance, Step front, Step back) {
        reset();
        if (frame.worldToModel == null) return;
        float yaw = (float) Math.toRadians(yawDegrees);
        float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
        float mirror = leadLeft ? 1 : -1;
        left.place(frame, leftLeg, cos, sin, leadLeft ? front : back, mirror, stance);
        right.place(frame, rightLeg, cos, sin, leadLeft ? back : front, mirror, stance);
    }

    void endStop() {
        if (stopping) {
            // Low frame rates may skip the end of the lift. Never pin the collected
            // foot back to its old contact when the idle stance takes over.
            Anchor collected = supportingLeft ? left : right;
            collected.planted = false;
            stopping = false;
        }
    }

    void beginStop(float leftPhase, boolean running) {
        // Prefer the foot actually displayed last, including a partially released toe.
        // A player returning to view may have no rendered contact to carry over.
        if (left.planted != right.planted) {
            supportingLeft = left.planted;
        } else {
            supportingLeft = leftPhase < 0.5F;
            // If braking begins during flight, catch the next landing foot.
            if (running && leftPhase % 0.5F >= RUN_TOE_OFF) supportingLeft = !supportingLeft;
        }
        lastStance = (leftPhase < 0.5F) == supportingLeft ? leftPhase % 0.5F : 0.5F;
        stopping = true;
        left.keepDisplayedPoint();
        right.keepDisplayedPoint();
    }

    /** Reverse the travel through the current stance. A trailing foot is now
     * the leading foot. Leave enough time to swing the other leg before contact. */
    float reversePhase(float leftPhase) {
        left.keepDisplayedPoint();
        right.keepDisplayedPoint();
        float mirrored = Math.clamp(0.5F - leftPhase % 0.5F, 0.08F, 0.30F);
        return leftPhase < 0.5F ? mirrored : mirrored + 0.5F;
    }

    /** A tap during braking may find the old contact already behind the hips.
     * Finish that stance instead of committing to another half-stride on it. */
    float resumePhase(boolean leftFirst, boolean running, float progress) {
        if (progress >= 0.5F) return startPhase(leftFirst, !supportingLeft);
        float stance = Math.clamp(lastStance, 0.24F, running ? 0.33F : 0.40F);
        return leftFirst == supportingLeft ? stance : stance + 0.5F;
    }

    private static float smooth(float progress) {
        float t = Math.clamp(progress, 0, 1);
        return t * t * (3 - 2 * t);
    }

    float stopLoad(float progress, float startLoad) {
        float transfer = smooth((progress - 0.15F) / 0.55F);
        float otherSide = supportingLeft ? -0.52F : 0.52F;
        return (startLoad + (otherSide - startLoad) * transfer) * (1 - smooth((progress - 0.70F) / 0.30F));
    }

    float settlingPose(boolean leftLeg, float progress) {
        return leftLeg == supportingLeft
                ? smooth((progress - SUPPORT_LIFT) / (1 - SUPPORT_LIFT))
                : smooth(progress / FREE_FOOT_DOWN);
    }

    /** Set down the free foot, transfer weight with both feet planted, then collect the trailing foot. */
    void finishStride(Frame frame, double time, ModelPart leftLeg, ModelPart rightLeg, float progress) {
        if (SimulatedLegIkClient.hasFootCorrection(leftLeg) || SimulatedLegIkClient.hasFootCorrection(rightLeg)) {
            reset();
            return;
        }
        float settle = Math.clamp(progress / FREE_FOOT_DOWN, 0, 1);
        float release = Math.clamp((progress - SUPPORT_LIFT) / (1 - SUPPORT_LIFT), 0, 1);
        ModelPart free = supportingLeft ? rightLeg : leftLeg;
        ModelPart support = supportingLeft ? leftLeg : rightLeg;
        // Raise the entire piece before its horizontal anchor starts to release.
        if (settle > 0 && settle < 1) {
            SimulatedLegIkClient.addVerticalCorrection(free, -1.10F * (float) Math.sin(Math.PI * settle));
        }
        if (release > 0 && release < 1) {
            SimulatedLegIkClient.addVerticalCorrection(support, -1.35F * (float) Math.sin(Math.PI * release));
        }
        float hold = 1 - smooth((release - 0.10F) / 0.72F);
        float planted = settle >= 1 ? 1 : 0;
        apply(frame, time, leftLeg, rightLeg, supportingLeft ? hold : planted, supportingLeft ? planted : hold);
    }

    /** Each foot has one support interval and one free swing per stride. */
    static float contactWeight(float phase, boolean running) {
        float start = running ? 0.065F : 0.0F;
        float end = running ? RUN_TOE_OFF : 0.5F;
        if (phase < start || phase >= end) return 0;
        float release = Math.min(1, (end - phase) / 0.09F);
        return release * release * (3 - 2 * release);
    }

    private static final class Anchor {
        private boolean planted;
        private double x, z;
        private double displayedX, displayedZ;

        float turnHold(float lift) {
            if (lift <= 0.04F) return 1;
            return planted ? 1 - smooth((lift - 0.04F) / 0.32F) : 0;
        }

        void keepDisplayedPoint() {
            x = displayedX;
            z = displayedZ;
        }

        void place(Frame frame, ModelPart leg, float cos, float sin, Step step, float mirror, float stance) {
            if (SimulatedLegIkClient.hasFootCorrection(leg)) return;
            float side = step.side * mirror;
            x = frame.x + (side * cos - step.forward * sin) / 16;
            z = frame.z + (side * sin + step.forward * cos) / 16;
            planted = true;
            apply(frame, leg, Math.min(1, stance * 3), (float) Math.toRadians(step.turn * mirror));
            planted = false;
            if (step.lift > 0) SimulatedLegIkClient.addVerticalCorrection(leg, -step.lift);
        }

        void apply(Frame frame, ModelPart leg, float weight) {
            apply(frame, leg, weight, 0);
        }

        void apply(Frame frame, ModelPart leg, float weight, float turn) {
            if (weight <= 0 || SimulatedLegIkClient.hasFootCorrection(leg)) {
                planted = false;
                return;
            }
            Quaternionf rotation = new Quaternionf().rotateZYX(leg.zRot, leg.yRot, leg.xRot);
            Vector3f local = new Vector3f(0, 0.75F * leg.yScale, 0).rotate(rotation);
            Vector3f sole = new Vector3f(local).add(leg.x / 16, leg.y / 16, leg.z / 16);
            frame.modelToWorld.transformPosition(sole);
            double currentX = frame.x + sole.x;
            double currentZ = frame.z + sole.z;
            displayedX = currentX;
            displayedZ = currentZ;
            if (!planted) {
                x = currentX;
                z = currentZ;
                planted = true;
                return;
            }

            double dx = x - currentX, dz = z - currentZ;
            if (dx * dx + dz * dz < 1e-12 && turn == 0) return;
            // Bound the distance from the hip, not the difference from the authored
            // foot. On a reversal the two poses may be on opposite sides of the hip.
            // Intersect the world vertical with the leg sphere in model space to
            // preserve length even under a non-uniform renderer scale.
            Vector3f down = frame.worldToModel.transformDirection(new Vector3f(0, -1, 0)).normalize();
            if (local.dot(down) < 0.10F) return;
            Vector3f target = frame.worldToModel.transformDirection(
                    new Vector3f((float) dx * weight, 0, (float) dz * weight)).add(local);
            target.fma(-target.dot(down), down);
            float lengthSquared = local.lengthSquared();
            float horizontal = target.lengthSquared();
            boolean outOfReach = horizontal > lengthSquared * 0.94F;
            if (outOfReach) {
                // The target is beyond a natural stride. Preserve a downward component
                // and follow the nearest reachable point without stretching the leg.
                target.mul((float) Math.sqrt(lengthSquared * 0.94F / horizontal));
                horizontal = target.lengthSquared();
            }
            target.fma((float) Math.sqrt(Math.max(0, lengthSquared - horizontal)), down);
            Quaternionf correction = new Quaternionf().rotationTo(local, target);
            Vector3f applied = frame.modelToWorld.transformDirection(target.sub(local));
            displayedX += applied.x;
            displayedZ += applied.z;
            if (outOfReach) keepDisplayedPoint();
            // Twist along the leg after aiming it, without moving its contact point.
            SimulatedLegIkClient.applyFootRotation(leg, correction.mul(rotation).rotateY(turn));
        }
    }
}
