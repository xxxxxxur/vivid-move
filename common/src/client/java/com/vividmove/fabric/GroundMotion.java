package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Player-local history of horizontal travel, independent of camera turns and render frequency. */
final class GroundMotion {
    private boolean active;
    private double lastX, lastZ;
    private float previousDriveX, previousDriveZ, driveX, driveZ;
    private float previousFollowX, previousFollowZ, followX, followZ;
    private float turn;
    private float previousBraceForward, previousBraceSide, braceForward, braceSide;
    private boolean reversing;

    void update(boolean grounded, boolean reset, double dx, double dz) {
        if (!grounded || !active || reset) {
            driveX = driveZ = previousDriveX = previousDriveZ = 0;
            followX = followZ = previousFollowX = previousFollowZ = 0;
            lastX = reset ? 0 : dx;
            lastZ = reset ? 0 : dz;
            reversing = false;
            turn = 0;
            previousBraceForward = previousBraceSide = braceForward = braceSide = 0;
            active = grounded;
            return;
        }
        // A reversal should brake through neutral. Limit the vector, not each axis,
        // so diagonal starts have exactly the same weight as forward starts.
        double ax = dx - lastX;
        double az = dz - lastZ;
        double gain = 1.0 / Math.max(0.17, Math.hypot(ax, az));
        previousDriveX = driveX;
        previousDriveZ = driveZ;
        driveX = 0.54F * driveX + (float) (ax * gain);
        driveZ = 0.54F * driveZ + (float) (az * gain);
        previousFollowX = followX;
        previousFollowZ = followZ;
        followX += (previousDriveX - followX) * 0.58F;
        followZ += (previousDriveZ - followZ) * 0.58F;

        // The signed change of travel direction also covers a turn made entirely
        // with movement keys. A straight reversal has no preferred banking side.
        double speed = Math.min(Math.hypot(dx, dz), Math.hypot(lastX, lastZ));
        double cross = lastX * dz - lastZ * dx;
        double dot = lastX * dx + lastZ * dz;
        double angle = Math.toDegrees(Math.atan2(cross, dot));
        reversing = speed > 0.001 && Math.abs(angle) >= 120;
        float turnWeight = (float) Math.clamp((speed - 0.012) / 0.12, 0, 1);
        turn = (float) Math.clamp(angle, -35, 35) * turnWeight
                * (float) Math.clamp((165 - Math.abs(angle)) / 55, 0, 1);
        lastX = dx;
        lastZ = dz;
    }

    void brace(float forward, float side, float push) {
        previousBraceForward = braceForward;
        previousBraceSide = braceSide;
        float gain = push / Math.max(1, (float) Math.hypot(forward, side));
        braceForward += (forward * gain - braceForward) * 0.38F;
        braceSide += (side * gain - braceSide) * 0.38F;
    }

    boolean active() { return active; }
    boolean reversing() { return reversing; }
    float turnDegrees() { return turn; }

    /** Project both responses into the same facing so a camera flick cannot reverse the impulse. */
    Load sample(float partialTick, float yawDegrees, float strength) {
        double yaw = Math.toRadians(yawDegrees);
        float c = (float) Math.cos(yaw), s = (float) Math.sin(yaw);
        float x = previousDriveX + (driveX - previousDriveX) * partialTick;
        float z = previousDriveZ + (driveZ - previousDriveZ) * partialTick;
        float trailingX = previousFollowX + (followX - previousFollowX) * partialTick;
        float trailingZ = previousFollowZ + (followZ - previousFollowZ) * partialTick;
        float gain = Math.min(strength, 1.35F);
        float push = previousBraceForward + (braceForward - previousBraceForward) * partialTick;
        float lean = previousBraceSide + (braceSide - previousBraceSide) * partialTick;
        return new Load((z * c - x * s) * gain + push, (x * c + z * s) * gain + lean,
                (trailingZ * c - trailingX * s) * gain + push, (trailingX * c + trailingZ * s) * gain + lean);
    }

    // Model +X points left, +Y down and -Z forward. All translations are in model pixels.
    record Load(float forward, float side, float trailingForward, float trailingSide) {
        void shiftHips(PoseStack poses, float support) {
            float sink = Math.min(0.38F, (float) Math.hypot(forward, side) * 0.32F);
            poses.translate((support + side * 0.68F) / 16, sink / 16, -forward * 0.82F / 16);
        }

        float pitch() { return forward * 2.6F + trailingForward * 5.1F; }
        float roll() { return side * 2.1F + trailingSide * 3.9F; }
    }

    /** A soft boundary lets the player look around without twitching at its edge. */
    static float followOutside(float delta, float allowance) {
        float excess = Math.max(0, Math.abs(delta) - allowance);
        if (excess == 0) return 0;
        return Math.copySign(excess * excess / (excess + allowance * 0.35F), delta);
    }

    static float chestYaw(float gaze, float twist, float turn, float stride, float focus) {
        float reach = 0.21F - 0.1F * stride + 0.09F * focus;
        float lead = turn * (0.30F + 0.42F * stride);
        float yaw = gaze * reach + twist * 0.56F + lead;
        float limit = 23 + 14 * focus;
        return limit * (float) Math.tanh(yaw / limit);
    }

    /** Torso, head and arms are siblings. Move their pivots together about the waist,
     * leaving the final head-facing solver and each arm's own rotation intact. */
    static void moveChest(ModelPart body, ModelPart head, ModelPart leftArm, ModelPart rightArm,
                          Load load, float viewPitch, float yaw, boolean freeArms, float bank) {
        float pitch = load.pitch() + viewPitch;
        float roll = load.roll() + bank;
        if (Math.abs(pitch) + Math.abs(yaw) + Math.abs(roll) < 0.001F) return;
        var rotation = new Quaternionf().rotateZYX((float) Math.toRadians(roll),
                (float) Math.toRadians(yaw), (float) Math.toRadians(pitch));
        var waist = new Vector3f(0, 12, 0).rotate(new Quaternionf()
                .rotateZYX(body.zRot, body.yRot, body.xRot)).add(body.x, body.y, body.z);
        movePivot(head, waist, rotation);
        movePivot(body, waist, rotation);
        rotate(body, rotation);
        movePivot(leftArm, waist, rotation);
        movePivot(rightArm, waist, rotation);
        if (freeArms) {
            // The shoulder sockets follow the chest immediately. Free arms follow
            // the slower response, while an active tool keeps its authored aim.
            rotation.rotationZYX((float) Math.toRadians(load.trailingSide * 4.4F),
                    (float) Math.toRadians(yaw * 0.76F),
                    (float) Math.toRadians(viewPitch + load.trailingForward * 5.6F));
        }
        rotate(leftArm, rotation);
        rotate(rightArm, rotation);
    }

    private static void movePivot(ModelPart part, Vector3f waist, Quaternionf rotation) {
        Vector3f moved = new Vector3f(part.x, part.y, part.z).sub(waist).rotate(rotation).add(waist);
        part.x = moved.x;
        part.y = moved.y;
        part.z = moved.z;
    }

    private static void rotate(ModelPart part, Quaternionf rotation) {
        Quaternionf result = new Quaternionf(rotation).rotateZYX(part.zRot, part.yRot, part.xRot);
        Vector3f angles = ModelRotation.angles(result, new Vector3f());
        part.xRot = angles.x;
        part.yRot = angles.y;
        part.zRot = angles.z;
    }
}
