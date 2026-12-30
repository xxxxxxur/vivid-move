package com.vividmove.fabric;

import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** A bounded, time-based ribbon through rendered blade poses in world or player coordinates. */
public final class SwordTrailHistory {
    static final int MAX_SAMPLES = 96;
    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private boolean worldSpace = true;
    private boolean spaceInitialized;

    public void clear() { samples.clear(); }
    public boolean isEmpty() { return samples.isEmpty(); }
    int size() { return samples.size(); }

    public void sample(Matrix4f modelToRoot, Vector3dc origin, double time, SwordTrailStyle style, int color) {
        sample(modelToRoot, origin, time, style, color, true);
    }

    public void sample(Matrix4f modelToRoot, Vector3dc origin, double time, SwordTrailStyle style,
                       int color, boolean worldSpace) {
        selectSpace(worldSpace);
        // Vanilla's generated sword model runs diagonally from the guard to the tip.
        // The caller supplies the FINAL model matrix, including the resource-pack
        // display transform, handedness, item bone, and animation scaling.
        Vector3d base = point(modelToRoot, origin, style.base(), worldSpace);
        Vector3d tip = point(modelToRoot, origin, style.tip(), worldSpace);
        if (!base.isFinite() || !tip.isFinite() || base.distanceSquared(tip) < 1.0E-8) {
            clear(); // A hidden/zero-scale item must not leave a ribbon at the hand.
            return;
        }
        Sample previous = samples.peekLast();
        if (previous != null) {
            if (time < previous.time || time - previous.time > 2.0
                    || base.distanceSquared(previous.base) > 16.0
                    || tip.distanceSquared(previous.tip) > 16.0) {
                clear(); // Teleports, skipped renders, respawns, and clock resets.
            } else if (time == previous.time) {
                return; // Multiple model layers, outline passes, and paused frames.
            }
        }
        samples.addLast(new Sample(base, tip, time, color & 0xFFFFFF));
        while (samples.size() > MAX_SAMPLES) samples.removeFirst();
    }

    private static Vector3d point(Matrix4f matrix, Vector3dc origin, SwordTrailStyle.Point point,
                                  boolean worldSpace) {
        Vector3f local = matrix.transformPosition(new Vector3f(point.x(), point.y(), point.z()));
        // World space adds the origin in double precision. Player space keeps
        // points local to the captured complete player-root matrix.
        return worldSpace ? new Vector3d(origin).add(local.x, local.y, local.z)
                : new Vector3d(local.x, local.y, local.z);
    }

    public List<Vertex> mesh(double time, float strength, Vector3dc origin, SwordTrailStyle style) {
        return mesh(time, strength, origin, style, true);
    }

    public List<Vertex> mesh(double time, float strength, Vector3dc origin, SwordTrailStyle style,
                             boolean worldSpace) {
        selectSpace(worldSpace);
        if (!Float.isFinite(strength) || strength <= 0) {
            clear();
            return List.of();
        }
        double lifetime = lifetimeTicks(style, strength);
        while (!samples.isEmpty() && time - samples.peekFirst().time >= lifetime) samples.removeFirst();
        if (samples.size() < 2) return List.of();
        List<Vertex> vertices = new ArrayList<>((samples.size() - 1) * 8);
        Sample previous = null;
        for (Sample current : samples) {
            if (previous != null) {
                float oldLife = SwordTrailRenderData.lifeU(time - previous.time, lifetime, style.fade());
                float newLife = SwordTrailRenderData.lifeU(time - current.time, lifetime, style.fade());
                vertices.add(vertex(previous, origin, 0, oldLife, 0, worldSpace));
                vertices.add(vertex(previous, origin, 1, oldLife, 1, worldSpace));
                vertices.add(vertex(current, origin, 1, newLife, 1, worldSpace));
                vertices.add(vertex(current, origin, 0, newLife, 0, worldSpace));
                vertices.add(vertex(current, origin, 0, newLife, 0, worldSpace));
                vertices.add(vertex(current, origin, 1, newLife, 1, worldSpace));
                vertices.add(vertex(previous, origin, 1, oldLife, 1, worldSpace));
                vertices.add(vertex(previous, origin, 0, oldLife, 0, worldSpace));
            }
            previous = current;
        }
        return List.copyOf(vertices); // Deferred modern rendering must own an immutable snapshot.
    }

    static double lifetimeTicks(SwordTrailStyle style, float strength) {
        if (!Float.isFinite(strength) || strength <= 0) return 0.0D;
        return style.lifetimeTicks() * Math.min(2.0F, strength);
    }

    private static Vertex vertex(Sample sample, Vector3dc origin, double blade, float life, float across,
                                 boolean worldSpace) {
        Vector3d position = new Vector3d(sample.base).lerp(sample.tip, blade);
        if (worldSpace) position.sub(origin);
        return new Vertex((float) position.x, (float) position.y, (float) position.z,
                0xFF000000 | sample.color, life, across);
    }

    private void selectSpace(boolean worldSpace) {
        if (spaceInitialized && this.worldSpace != worldSpace) samples.clear();
        this.worldSpace = worldSpace;
        spaceInitialized = true;
    }

    private record Sample(Vector3d base, Vector3d tip, double time, int color) {}
    public record Vertex(float x, float y, float z, int color, float life, float across) {}
}
