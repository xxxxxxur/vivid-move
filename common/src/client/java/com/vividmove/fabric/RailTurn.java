package com.vividmove.fabric;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A flat switch is a pair of exits with one fixed approach. Slopes and placement have no pivot. */
final class RailTurn {
    private static final ResourceLocation RAIL = ResourceLocation.withDefaultNamespace("textures/block/rail.png");
    private static final ResourceLocation CORNER = ResourceLocation.withDefaultNamespace("textures/block/rail_corner.png");
    private final Direction approach;
    private final float from;
    private final float to;
    private final int start;
    private final float duration;
    private final RailShape shape;
    private int cartTick = -1;

    private RailTurn(Direction approach, float from, float to, int tick, RailShape shape, float strength) {
        this.approach = approach;
        this.from = from;
        this.to = to;
        this.start = tick;
        this.shape = shape;
        duration = 3 + 4 * strength;
    }

    static RailTurn create(RailShape before, RailShape after, int tick, RailTurn previous, float strength) {
        if (before == after) return null;
        for (Direction shared : Direction.Plane.HORIZONTAL) {
            Direction oldExit = otherExit(before, shared);
            Direction newExit = otherExit(after, shared);
            if (oldExit == null || newExit == null) continue;
            float initial = bend(shared, oldExit);
            if (previous != null && previous.approach == shared) initial = previous.bendAt(tick, strength);
            return new RailTurn(shared, initial, bend(shared, newExit), tick, after, strength);
        }
        return null;
    }

    private static Direction otherExit(RailShape shape, Direction shared) {
        Direction first = switch (shape) {
            case NORTH_SOUTH, NORTH_WEST, NORTH_EAST -> Direction.NORTH;
            case SOUTH_WEST, SOUTH_EAST -> Direction.SOUTH;
            case EAST_WEST -> Direction.WEST;
            default -> null;
        };
        Direction second = switch (shape) {
            case NORTH_SOUTH -> Direction.SOUTH;
            case EAST_WEST, NORTH_EAST, SOUTH_EAST -> Direction.EAST;
            case NORTH_WEST, SOUTH_WEST -> Direction.WEST;
            default -> null;
        };
        if (first == shared) return second;
        return second == shared ? first : null;
    }

    private static float bend(Direction entry, Direction exit) {
        if (exit == entry.getOpposite()) return 0;
        return exit == entry.getOpposite().getClockWise() ? 1 : -1;
    }

    float bendAt(float now, float strength) {
        float t = (now - start) / duration;
        float angle = from + (to - from) * WorldMotionClient.settle(t / .76F);
        float rebound = WorldMotionClient.settle((t - .66F) / .14F)
                * (1 - WorldMotionClient.settle((t - .8F) / .2F));
        return angle - Math.signum(to - from) * .055F * strength * rebound;
    }

    boolean finished(net.minecraft.client.multiplayer.ClientLevel world, BlockPos pos, int tick) {
        if (cartTick < 0 && tick - start < duration + 2) {
            for (var cart : world.getEntitiesOfClass(AbstractMinecart.class, new AABB(pos))) {
                if (cart.getDeltaMovement().horizontalDistanceSqr() > .0004 || cart.position().distanceToSqr(
                        cart.getPosition(0)) > .0004) {
                    cartTick = tick;
                    break;
                }
            }
        }
        return tick - start >= duration && (cartTick < 0 || tick - cartTick >= 4);
    }

    void draw(WorldDetailMesh mesh, BlockPos pos, boolean restoring) {
        float strength = VividMoveClientConfig.railSwitchStrength();
        int light = mesh.light(pos);
        Vec3 center = Vec3.atLowerCornerOf(pos).subtract(mesh.camera).add(.5, .0635, .5);
        if (restoring || strength <= 0 || (mesh.now - start >= duration && cartTick < 0)) {
            settled(mesh, center, light);
            return;
        }
        float angle = bendAt(mesh.now, strength);
        double shake = 0;
        if (cartTick >= 0) {
            double t = Math.clamp((mesh.now - cartTick) / 4, 0, 1);
            shake = Math.sin(t * Math.PI * 3) * (1 - t) * strength * .014;
        }
        Vec3 forward = new Vec3(-approach.getStepX(), 0, -approach.getStepZ());
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        Vec3 entry = center.subtract(forward.scale(.5));
        for (int tie = 0; tie < 4; tie++) {
            double t = (tie + .5) / 4;
            strip(mesh, light, entry, forward, right, angle, t - .0625, t + .0625, -.4375, .4375,
                    shake, 1, 1, 15, 3);
        }
        // Both blades share a radius, so the gauge stays constant even while reversing.
        for (int segment = 0; segment < 12; segment++) {
            double t = segment / 12.0;
            double next = (segment + 1) / 12.0;
            Vec3 raised = entry.add(0, .002, 0);
            strip(mesh, light, raised, forward, right, angle, t, next, -.375, -.25, shake, 2, 0, 4, 4);
            strip(mesh, light, raised, forward, right, angle, t, next, .25, .375, shake, 12, 0, 14, 4);
        }
    }

    private static void strip(WorldDetailMesh mesh, int light, Vec3 entry, Vec3 forward, Vec3 right,
                              float bend, double t0, double t1, double left, double outer,
                              double shake, float u0, float v0, float u1, float v1) {
        mesh.quad(RAIL, light, -1,
                point(entry, forward, right, bend, t0, outer, shake),
                point(entry, forward, right, bend, t1, outer, shake),
                point(entry, forward, right, bend, t1, left, shake),
                point(entry, forward, right, bend, t0, left, shake), u1, v0, u0, v1);
    }

    static Vec3 point(Vec3 entry, Vec3 forward, Vec3 right, float bend, double t, double offset, double shake) {
        double turn = bend * Math.PI / 2;
        double angle = turn * t;
        double x = offset;
        double z = t;
        if (Math.abs(turn) > .00001) {
            double radius = .5 / Math.tan(turn * .5);
            x = radius + (offset - radius) * Math.cos(angle);
            z = (radius - offset) * Math.sin(angle);
        }
        return entry.add(forward.scale(z)).add(right.scale(x + shake * Math.sin(Math.PI * t)));
    }

    private void settled(WorldDetailMesh mesh, Vec3 center, int light) {
        int turns = switch (shape) {
            case EAST_WEST, SOUTH_WEST -> 1;
            case NORTH_WEST -> 2;
            case NORTH_EAST -> 3;
            default -> 0;
        };
        Vec3 x = new Vec3(.5, 0, 0).yRot((float) (-turns * Math.PI / 2));
        Vec3 z = new Vec3(-x.z, 0, x.x);
        mesh.quad(to == 0 ? RAIL : CORNER, light, -1, center.subtract(x).subtract(z), center.subtract(x).add(z),
                center.add(x).add(z), center.add(x).subtract(z), 0, 0, 16, 16);
    }
}
