package com.vividmove.fabric;

import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Collision-top geometry and a render-clocked correction, independent of player/model instances. */
public final class FootSupport {
    private FootSupport() {}

    public record Surface(double minX, double minZ, double maxX, double maxZ, double y) {}
    public record Offset(double x, double z) {
        public static final Offset ZERO = new Offset(0, 0);
    }

    public static boolean supports(Surface surface, double minX, double minZ,
                                   double maxX, double maxZ, double feetY) {
        return Math.abs(surface.y - feetY) <= .08
                && surface.maxX > minX && surface.minX < maxX
                && surface.maxZ > minZ && surface.minZ < maxZ;
    }

    /** A nearby lower floor is a normal step down, not an exposed ledge. */
    public static boolean lowerFloor(Surface surface, double minX, double minZ,
                                     double maxX, double maxZ, double feetY) {
        double drop = feetY - surface.y;
        return drop > .08 && drop <= .5 + 1e-6
                && surface.maxX > minX && surface.minX < maxX
                && surface.maxZ > minZ && surface.minZ < maxZ;
    }

    public static boolean movingOffEdge(List<Surface> surfaces, double x, double z,
                                         double motionX, double motionZ) {
        double speed = Math.hypot(motionX, motionZ);
        if (speed < 3.8 / 20.0) return false;
        double prediction = Math.min(2, .5 / speed);
        Offset now = nearest(surfaces, x, z);
        Offset ahead = nearest(surfaces, x + motionX * prediction, z + motionZ * prediction);
        return ahead.x * ahead.x + ahead.z * ahead.z > now.x * now.x + now.z * now.z + 1e-8;
    }

    public static Offset nearest(List<Surface> surfaces, double x, double z) {
        double best = Double.POSITIVE_INFINITY;
        Offset result = Offset.ZERO;
        for (Surface surface : surfaces) {
            // Keep the foot a little inside the collision top, including narrow modded shapes.
            double insetX = Math.min(.025, (surface.maxX - surface.minX) * .25);
            double insetZ = Math.min(.025, (surface.maxZ - surface.minZ) * .25);
            double dx = Math.max(surface.minX + insetX, Math.min(surface.maxX - insetX, x)) - x;
            double dz = Math.max(surface.minZ + insetZ, Math.min(surface.maxZ - insetZ, z)) - z;
            double distance = dx * dx + dz * dz;
            if (distance < best) {
                best = distance;
                result = new Offset(dx, dz);
            }
        }
        // Never reach across a gap to an unrelated platform or a wildly displaced animation.
        return best <= .75 * .75 ? result : Offset.ZERO;
    }

    /** Leave ordinary edge placement to the legs; move the render at most two model pixels. */
    public static Offset bodyAssist(Offset towardSupport) {
        double distance = Math.hypot(towardSupport.x, towardSupport.z);
        if (distance <= .10) return Offset.ZERO;
        double scale = Math.min(distance - .10, .125) / distance;
        return new Offset(towardSupport.x * scale, towardSupport.z * scale);
    }

    /** Swing around the hip, without translating the pivot, stretching the leg or adding twist. */
    public static Quaternionf rotationToSupport(Vector3fc endpoint, double offsetX, double offsetZ) {
        double lengthSquared = endpoint.lengthSquared();
        if (lengthSquared < 1e-12 || offsetX * offsetX + offsetZ * offsetZ < 1e-12) {
            return new Quaternionf();
        }
        double x = endpoint.x() + offsetX, z = endpoint.z() + offsetZ;
        double horizontalSquared = x * x + z * z;
        if (horizontalSquared > lengthSquared) {
            // Unreachable support must not lengthen or invert the leg.
            double scale = Math.sqrt(lengthSquared / horizontalSquared);
            x *= scale;
            z *= scale;
            horizontalSquared = lengthSquared;
        }
        double y = Math.copySign(Math.sqrt(Math.max(0, lengthSquared - horizontalSquared)), endpoint.y());
        return new Quaternionf().rotationTo(endpoint, new Vector3f((float) x, (float) y, (float) z));
    }

    public static final class Smoother {
        private Offset value = Offset.ZERO;
        private double lastTime = Double.NaN;

        public Offset update(Offset target, double time) {
            if (!Double.isFinite(lastTime) || time < lastTime || time - lastTime > 5) {
                reset();
                lastTime = time;
                return value;
            }
            double weight = 1 - Math.exp(-.45 * (time - lastTime));
            value = new Offset(value.x + (target.x - value.x) * weight,
                    value.z + (target.z - value.z) * weight);
            lastTime = time;
            return value;
        }

        public void reset() { value = Offset.ZERO; lastTime = Double.NaN; }
    }
}
