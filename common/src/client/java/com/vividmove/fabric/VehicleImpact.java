package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/** Local contact impulses. Measured travel also works for interpolated remote vehicles. */
final class VehicleImpact {
    private static final Map<Entity, Motion> VEHICLES = new IdentityHashMap<>();
    private static final Map<Long, Integer> CONTACTS = new HashMap<>();

    private VehicleImpact() {}

    private static final class Motion {
        private Vec3 position;
        private Vec3 velocity = Vec3.ZERO;
        private Vec3 previous = Vec3.ZERO;
        private Vec3 offset = Vec3.ZERO;
        private Vec3 lastOffset = Vec3.ZERO;
        private Vec3 spring = Vec3.ZERO;
        private Vec3 transfer = Vec3.ZERO;
        private Vec3 next = Vec3.ZERO;
        private int tick;

        void kick(Vec3 impulse) {
            spring = spring.add(impulse);
            if (impulse.lengthSqr() > next.lengthSqr()) next = impulse;
        }

        void advance() {
            lastOffset = offset;
            spring = spring.subtract(offset.scale(.42)).scale(.61);
            offset = offset.add(spring);
            if (offset.lengthSqr() > 1) offset = offset.normalize();
            if (offset.lengthSqr() + spring.lengthSqr() < 1e-6) offset = spring = Vec3.ZERO;
            transfer = next;
            next = Vec3.ZERO;
        }
    }

    static void clear() {
        VEHICLES.clear();
        CONTACTS.clear();
    }

    static void observe(Entity entity, int tick) {
        if (!(entity instanceof net.minecraft.world.entity.vehicle.Boat || entity instanceof AbstractMinecart)
                || !WorldMotionClient.nearby(entity.position())) return;
        Motion motion = VEHICLES.computeIfAbsent(entity, ignored -> new Motion());
        Vec3 delta = motion.position == null ? Vec3.ZERO : entity.position().subtract(motion.position);
        motion.position = entity.position();
        motion.tick = tick;
        motion.previous = motion.velocity;
        motion.velocity = delta.multiply(1, 0, 1);
        if (delta.lengthSqr() > 4) {
            motion.previous = motion.velocity = motion.offset = motion.lastOffset = Vec3.ZERO;
            motion.spring = motion.transfer = Vec3.ZERO;
        }
    }

    static void tick(ClientLevel world, int tick) {
        VEHICLES.values().removeIf(motion -> motion.tick != tick);
        CONTACTS.values().removeIf(last -> tick - last > 6);
        for (var entry : VEHICLES.entrySet()) {
            Entity a = entry.getKey();
            Motion first = entry.getValue();
            if (first.velocity.lengthSqr() + first.previous.lengthSqr() < .0001
                    && first.transfer.lengthSqr() < .0025) continue;
            for (Entity b : world.getEntities(a, a.getBoundingBox().inflate(.065, 0, .065), VEHICLES::containsKey)) {
                if (a.isPassengerOfSameVehicle(b)) continue;
                Motion second = VEHICLES.get(b);
                Vec3 between = second.position.subtract(first.position).multiply(1, 0, 1);
                if (between.lengthSqr() < .04) continue;
                Vec3 normal = between.normalize();
                double approach = Math.max(first.previous.subtract(second.previous).dot(normal),
                        first.velocity.subtract(second.velocity).dot(normal));
                // A touching line of stationary carts passes the pulse forward
                // one neighbor per tick. A reflected impulse cannot travel back
                // through the same contact during its cooldown.
                double transmitted = first.transfer.dot(normal) * .61;
                double impulse = Math.max(contactStrength(approach), transmitted);
                if (impulse < .055) continue;
                int low = Math.min(a.getId(), b.getId());
                int high = Math.max(a.getId(), b.getId());
                long pair = ((long) low << 32) | (high & 0xffffffffL);
                if (CONTACTS.put(pair, tick) != null) continue;
                if (transmitted < impulse) first.kick(normal.scale(-impulse));
                second.kick(normal.scale(impulse));
            }
        }
        VEHICLES.values().forEach(Motion::advance);
    }

    static double contactStrength(double approach) {
        return Math.clamp((approach - .022) * 2.7, 0, 1);
    }

    static boolean active(Entity entity) {
        Motion motion = VEHICLES.get(entity);
        return motion != null && (motion.offset != Vec3.ZERO || motion.lastOffset != Vec3.ZERO);
    }

    static void apply(Entity entity, PoseStack poses, float partial, boolean passenger) {
        if (!active(entity)) return;
        Motion motion = VEHICLES.get(entity);
        double strength = VividMoveClientConfig.vehicleImpactStrength();
        Vec3 offset = motion.lastOffset.lerp(motion.offset, partial).scale(strength);
        poses.translate(offset.x * .09, -offset.horizontalDistance() * .018, offset.z * .09);
        if (!passenger) {
            poses.mulPose(Axis.XP.rotationDegrees((float) offset.z * 6));
            poses.mulPose(Axis.ZP.rotationDegrees((float) -offset.x * 6));
        }
    }
}
