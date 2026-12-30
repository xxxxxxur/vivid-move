package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;

public final class VehiclePlacementAnimation {
    private static final Map<Integer, BoatMotion> BOATS = new HashMap<>();
    private static final Map<Integer, MinecartMotion> MINECARTS = new HashMap<>();
    private record VehicleFrame(Entity entity, float partialTick) {}
    private static final Map<Object, VehicleFrame> MODERN_BOAT_STATES =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static final Map<Object, VehicleFrame> MODERN_MINECART_STATES =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private VehiclePlacementAnimation() {}

    public static boolean apply(Entity entity, PoseStack poses, float partialTick) {
        float progress = net.minecraft.util.Mth.clamp((entity.tickCount + partialTick) / 10.0F, 0.0F, 1.0F);
        BoatMotion motion = VividMoveClientConfig.boatTilt()
                && entity instanceof net.minecraft.world.entity.vehicle.Boat
                ? updateBoat(entity) : null;
        MinecartMotion minecartMotion = VividMoveClientConfig.minecartEffects()
                && entity instanceof net.minecraft.world.entity.vehicle.AbstractMinecart minecart
                ? updateMinecart(minecart) : null;
        boolean placing = VividMoveClientConfig.vehiclePlacement() && progress < 1.0F;
        boolean moving = motion != null && (Math.abs(motion.roll) > 0.01F
                || Math.abs(motion.forward) > 0.001F || Math.abs(motion.side) > 0.001F
                || Math.abs(motion.landing) > 0.001F)
                || minecartMotion != null && (Math.abs(minecartMotion.roll) > 0.01F
                || Math.abs(minecartMotion.pitch) > 0.01F);
        if (!placing && !moving && !VehicleImpact.active(entity)) return false;
        poses.pushPose();
        VehicleImpact.apply(entity, poses, partialTick, false);
        if (motion != null) {
            float strength = VividMoveClientConfig.boatTiltStrength();
            float roll = net.minecraft.util.Mth.lerp(partialTick, motion.previousRoll, motion.roll) * strength;
            float forward = net.minecraft.util.Mth.lerp(partialTick, motion.previousForward, motion.forward) * strength;
            float side = net.minecraft.util.Mth.lerp(partialTick, motion.previousSide, motion.side) * strength;
            float waterWeight = net.minecraft.util.Mth.lerp(partialTick,
                    motion.previousWaterWeight, motion.waterWeight);
            float airWeight = net.minecraft.util.Mth.lerp(partialTick,
                    motion.previousAirWeight, motion.airWeight);
            poses.translate(side * 0.055F * waterWeight, 0.0F,
                    forward * 0.045F * waterWeight);
            poses.translate(0.0F, -net.minecraft.util.Mth.lerp(partialTick,
                    motion.previousLanding, motion.landing) * 0.055F, 0.0F);
            float pitchDegrees = airWeight * 16.0F + waterWeight * 7.0F;
            applyBoatPitch(poses, entity.getYRot(), -forward * pitchDegrees);
            applyBoatRoll(poses, entity.getYRot(), roll);
        }
        if (minecartMotion != null) {
            float strength = VividMoveClientConfig.minecartEffectsStrength();
            float roll = net.minecraft.util.Mth.lerp(partialTick,
                    minecartMotion.previousRoll, minecartMotion.roll) * strength;
            float pitch = net.minecraft.util.Mth.lerp(partialTick,
                    minecartMotion.previousPitch, minecartMotion.pitch) * strength;
            poses.mulPose(com.mojang.math.Axis.XP.rotationDegrees(pitch));
            poses.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(roll));
        }
        if (placing) {
            float x = progress - 1.0F;
            float easeOutBack = 1.0F + 2.70158F * x * x * x + 1.70158F * x * x;
            float scale = 0.48F + 0.52F * easeOutBack;
            float downBounce = (float) Math.sin(progress * Math.PI) * (1.0F - progress) * 0.22F;
            float strength = VividMoveClientConfig.vehiclePlacementStrength();
            scale = 1.0F + (scale - 1.0F) * strength;
            poses.translate(0.0F, -downBounce * strength, 0.0F);
            poses.scale(scale, scale, scale);
        }
        return true;
    }

    /** Bridge for 1.21.11's entity-render-state submission pipeline. */
    public static void captureModernBoat(Object entity, Object renderState, float partialTick) {
        if (entity instanceof Entity boat && renderState != null) MODERN_BOAT_STATES.put(renderState, new VehicleFrame(boat, partialTick));
    }

    public static boolean applyModernBoat(Object renderState, PoseStack poses) {
        VehicleFrame boat = MODERN_BOAT_STATES.get(renderState);
        return boat != null && apply(boat.entity(), poses, boat.partialTick());
    }

    /** Bridge for 1.21.11's minecart render-state submission pipeline. */
    public static void captureModernMinecart(Object entity, Object renderState, float partialTick) {
        if (entity instanceof Entity minecart && renderState != null) {
            MODERN_MINECART_STATES.put(renderState, new VehicleFrame(minecart, partialTick));
        }
    }

    public static boolean applyModernMinecart(Object renderState, PoseStack poses) {
        VehicleFrame minecart = MODERN_MINECART_STATES.get(renderState);
        return minecart != null && apply(minecart.entity(), poses, minecart.partialTick());
    }

    /**
     * Keeps a rendered passenger attached to the boat's inertial translation.
     * Rotation deliberately remains boat-only so the rider's authored sitting
     * pose and vanilla head/body facing are not tilted with the hull.
     */
    public static void applyPassengerTranslation(Entity passenger, PoseStack poses, float partialTick) {
        Entity vehicle = passenger.getVehicle();
        if (vehicle != null) VehicleImpact.apply(vehicle, poses, partialTick, true);
        if (vehicle instanceof net.minecraft.world.entity.vehicle.AbstractMinecart minecart) {
            if (!VividMoveClientConfig.minecartEffects()) return;
            MinecartMotion motion = updateMinecart(minecart);
            float strength = VividMoveClientConfig.minecartEffectsStrength();
            float roll = net.minecraft.util.Mth.lerp(partialTick,
                    motion.previousRoll, motion.roll) * strength;
            float pitch = net.minecraft.util.Mth.lerp(partialTick,
                    motion.previousPitch, motion.pitch) * strength;
            poses.mulPose(com.mojang.math.Axis.XP.rotationDegrees(pitch));
            poses.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(roll));
            return;
        }
        if (!VividMoveClientConfig.boatTilt()) return;
        if (!(vehicle instanceof net.minecraft.world.entity.vehicle.Boat)) return;
        BoatMotion motion = updateBoat(vehicle);
        float strength = VividMoveClientConfig.boatTiltStrength();
        float forward = net.minecraft.util.Mth.lerp(partialTick, motion.previousForward, motion.forward) * strength;
        float side = net.minecraft.util.Mth.lerp(partialTick, motion.previousSide, motion.side) * strength;
        float waterWeight = net.minecraft.util.Mth.lerp(partialTick,
                motion.previousWaterWeight, motion.waterWeight);
        poses.translate(side * 0.055F * waterWeight, 0.0F,
                forward * 0.045F * waterWeight);
        poses.translate(0.0F, -net.minecraft.util.Mth.lerp(partialTick,
                motion.previousLanding, motion.landing) * 0.055F, 0.0F);
        // Passengers follow positional inertia and landing compression only.
        // Applying hull rotations at the player renderer root rotates the
        // authored sitting pose around world axes and causes apparent spinning.
    }

    private static BoatMotion updateBoat(Entity boat) {
        BoatMotion state = BOATS.computeIfAbsent(boat.getId(), ignored -> new BoatMotion(boat));
        if (state.lastTick == boat.tickCount) return state;
        state.lastTick = boat.tickCount;
        state.previousRoll = state.roll;
        state.previousForward = state.forward;
        state.previousSide = state.side;
        state.previousLanding = state.landing;
        state.previousWaterWeight = state.waterWeight;
        state.previousAirWeight = state.airWeight;
        float yawDelta = net.minecraft.util.Mth.wrapDegrees(boat.getYRot() - state.lastYaw);
        var velocity = boat.getDeltaMovement();
        var acceleration = velocity.subtract(state.lastVelocity);
        double yaw = Math.toRadians(boat.getYRot());
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        double rightX = Math.cos(yaw), rightZ = Math.sin(yaw);
        state.inWater = boat.isInWater()
                || boat.getFluidHeight(net.minecraft.tags.FluidTags.WATER) > 0.01D;
        state.airborne = !state.inWater && !boat.onGround();
        state.waterWeight += ((state.inWater ? 1.0F : 0.0F) - state.waterWeight) * 0.32F;
        state.airWeight += ((state.airborne ? 1.0F : 0.0F) - state.airWeight) * 0.32F;
        double localForwardSpeed = velocity.x * forwardX + velocity.z * forwardZ;
        double localSideSpeed = velocity.x * rightX + velocity.z * rightZ;
        double localForwardAcceleration = acceleration.x * forwardX + acceleration.z * forwardZ;
        double localSideAcceleration = acceleration.x * rightX + acceleration.z * rightZ;
        float forwardImpulse;
        float sideImpulse;
        if (state.inWater) {
            forwardImpulse = net.minecraft.util.Mth.clamp((float) (
                    localForwardSpeed * 0.85D - localForwardAcceleration * 4.5D),
                    -0.70F, 0.70F);
            sideImpulse = net.minecraft.util.Mth.clamp((float) -localSideAcceleration * 3.0F,
                    -0.32F, 0.32F);
        } else if (state.airborne) {
            double longitudinal = velocity.x * forwardX + velocity.z * forwardZ;
            // Horizontal speed produces a strong nose attitude; vertical
            // velocity adds a readable rise/fall component.
            forwardImpulse = net.minecraft.util.Mth.clamp((float) (
                    -longitudinal * 2.8D + velocity.y * 2.2D), -1.65F, 1.65F);
            sideImpulse = 0.0F;
        } else {
            // Preserve the established land behavior: no physical pitch or
            // lateral-acceleration roll; A/D owns the gentle side lean.
            forwardImpulse = 0.0F;
            sideImpulse = 0.0F;
            state.forward *= 0.35F;
            state.forwardVelocity *= 0.25F;
            state.side *= 0.35F;
            state.sideVelocity *= 0.25F;
        }
        float rollTarget;
        float rollLimit;
        if (state.inWater) {
            // Only water uses the new physical centrifugal calculation.
            float angularVelocity = Math.abs(yawDelta) < 0.18F ? 0.0F : yawDelta;
            float turnRoll = net.minecraft.util.Mth.clamp(
                    angularVelocity * (float) Math.abs(localForwardSpeed) * 1.8F,
                    -3.0F, 3.0F);
            float accelerationRoll = net.minecraft.util.Mth.clamp(sideImpulse * 2.0F,
                    -1.65F, 1.65F);
            rollTarget = net.minecraft.util.Mth.clamp(turnRoll + accelerationRoll, -3.0F, 3.0F);
            rollLimit = 3.0F;
            state.rollVelocity *= 0.86F;
        } else if (state.airborne) {
            // Air keeps its original speed-driven pitch and has no side roll.
            rollTarget = 0.0F;
            rollLimit = 5.0F;
        } else {
            rollTarget = landSteeringInput(boat) * 12.0F;
            rollLimit = 13.0F;
        }
        state.rollVelocity = (state.rollVelocity + (rollTarget - state.roll) * 0.22F) * 0.72F;
        state.roll = net.minecraft.util.Mth.clamp(state.roll + state.rollVelocity, -rollLimit, rollLimit);
        state.forwardVelocity = (state.forwardVelocity + forwardImpulse - state.forward * 0.25F) * 0.68F;
        state.sideVelocity = (state.sideVelocity + sideImpulse - state.side * 0.25F) * 0.68F;
        state.forward = net.minecraft.util.Mth.clamp(state.forward + state.forwardVelocity, -1.65F, 1.65F);
        state.side = net.minecraft.util.Mth.clamp(state.side + state.sideVelocity, -1.2F, 1.2F);
        boolean supported = boat.onGround() || state.inWater;
        if (!state.wasSupported && supported) {
            float impact = net.minecraft.util.Mth.clamp(
                    (float) (-state.lastVelocity.y * 1.7D), 0.45F, 1.35F);
            state.landingVelocity += impact;
        }
        state.landingVelocity = (state.landingVelocity - state.landing * 0.38F) * 0.62F;
        state.landing = net.minecraft.util.Mth.clamp(state.landing + state.landingVelocity, -0.35F, 1.0F);
        if (!state.inWater && boat.onGround() && Math.abs(yawDelta) > 4.5F
                && boat.level().random.nextFloat() < Math.min(1.0F, Math.abs(yawDelta) / 10.0F)) {
            spawnBoatTurnDebris(boat, yawDelta, rightX, rightZ);
        }
        state.wasGrounded = boat.onGround();
        state.wasSupported = supported;
        state.lastYaw = boat.getYRot();
        state.lastVelocity = velocity;
        if (BOATS.size() > 256) BOATS.entrySet().removeIf(entry -> entry.getValue().lastTick < boat.tickCount - 200);
        return state;
    }

    private static float landSteeringInput(Entity boat) {
        if (boat instanceof net.minecraft.world.entity.vehicle.Boat vanillaBoat
                && vanillaBoat.getControllingPassenger() instanceof net.minecraft.client.player.LocalPlayer local) {
            if (local.input.left == local.input.right) return 0.0F;
            return local.input.left ? -1.0F : 1.0F;
        }
        return 0.0F;
    }

    private static void applyBoatRoll(PoseStack poses, float boatYaw, float roll) {
        // This hook runs before BoatRenderer applies hull yaw. Conjugating the
        // roll makes it occur around the boat's front-to-back axis, so A/D is
        // always a pure left/right lean rather than a world-diagonal rotation.
        poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-boatYaw));
        poses.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(roll));
        poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(boatYaw));
    }

    private static void applyBoatPitch(PoseStack poses, float boatYaw, float pitch) {
        // BoatRenderer applies hull yaw after this hook. Convert the pitch
        // axis into boat-local space first; rotating around the raw world X
        // axis made forward motion lean toward one fixed compass direction.
        poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-boatYaw));
        poses.mulPose(com.mojang.math.Axis.XP.rotationDegrees(pitch));
        poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(boatYaw));
    }

    private static void spawnBoatTurnDebris(Entity boat, float yawDelta, double rightX, double rightZ) {
        double lowSide = Math.signum(yawDelta);
        double x = boat.getX() + rightX * lowSide * 0.72D;
        double z = boat.getZ() + rightZ * lowSide * 0.72D;
        var pos = net.minecraft.core.BlockPos.containing(x, boat.getY() - 0.12D, z);
        var block = boat.level().getBlockState(pos);
        if (block.isAir()) return;
        boat.level().addParticle(new net.minecraft.core.particles.BlockParticleOption(
                        net.minecraft.core.particles.ParticleTypes.BLOCK, block),
                x, boat.getY() + 0.04D, z, rightX * lowSide * 0.09D, 0.08D, rightZ * lowSide * 0.09D);
    }

    public static float minecartTrackYaw(net.minecraft.world.entity.vehicle.AbstractMinecart minecart) {
        // getPosOffs was removed in 1.21.11. The actual velocity follows the
        // rail tangent and also avoids two rail-shape lookups per cart/tick.
        var velocity = minecart.getDeltaMovement();
        if (velocity.horizontalDistanceSqr() > 1.0E-5D) {
            return (float) Math.toDegrees(Math.atan2(-velocity.x, velocity.z));
        }
        return minecart.getYRot();
    }

    private static MinecartMotion updateMinecart(net.minecraft.world.entity.vehicle.AbstractMinecart minecart) {
        MinecartMotion state = MINECARTS.computeIfAbsent(minecart.getId(), ignored -> new MinecartMotion(minecart));
        if (state.lastTick == minecart.tickCount) return state;
        state.lastTick = minecart.tickCount;
        state.previousRoll = state.roll;
        state.previousPitch = state.pitch;
        float trackYaw = minecartTrackYaw(minecart);
        float turn = net.minecraft.util.Mth.wrapDegrees(trackYaw - state.lastTrackYaw);
        double speed = minecart.getDeltaMovement().horizontalDistance();
        double acceleration = speed - state.lastSpeed;
        // Centrifugal lean: a left turn throws the cart to the right and vice versa.
        float rollImpulse = net.minecraft.util.Mth.clamp(turn * (float) speed * 3.2F, -20.0F, 20.0F);
        float pitchImpulse = net.minecraft.util.Mth.clamp((float) -acceleration * 55.0F, -10.0F, 10.0F);
        state.rollVelocity = (state.rollVelocity + rollImpulse - state.roll * 0.10F) * 0.82F;
        state.pitchVelocity = (state.pitchVelocity + pitchImpulse - state.pitch * 0.25F) * 0.68F;
        state.roll = net.minecraft.util.Mth.clamp(state.roll + state.rollVelocity, -20.0F, 20.0F);
        state.pitch = net.minecraft.util.Mth.clamp(state.pitch + state.pitchVelocity, -12.0F, 12.0F);
        state.lastTrackYaw = trackYaw;
        state.lastSpeed = speed;
        if (speed > 0.38D && VividMoveClientConfig.minecartEffects()) {
            spawnMinecartSparks(minecart, trackYaw, speed,
                    VividMoveClientConfig.minecartEffectsStrength());
        }
        if (MINECARTS.size() > 256) MINECARTS.entrySet().removeIf(
                entry -> entry.getValue().lastTick < minecart.tickCount - 200);
        return state;
    }

    private static void spawnMinecartSparks(net.minecraft.world.entity.vehicle.AbstractMinecart minecart,
                                            float trackYaw, double speed, float strength) {
        double yaw = Math.toRadians(trackYaw);
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        double rightX = Math.cos(yaw), rightZ = Math.sin(yaw);
        int countPerSide = Math.max(1, Math.round((speed > 0.65D ? 4 : 3) * strength));
        for (int side : new int[]{-1, 1}) {
            for (int i = 0; i < countPerSide; i++) {
                double originSpread = (minecart.level().random.nextDouble() - 0.5D) * 0.22D;
                double x = minecart.getX() + rightX * side * (0.48D + originSpread);
                double z = minecart.getZ() + rightZ * side * (0.48D + originSpread);
                double outward = side * (0.06D + minecart.level().random.nextDouble() * 0.16D);
                double randomX = (minecart.level().random.nextDouble() - 0.5D) * 0.12D;
                double randomZ = (minecart.level().random.nextDouble() - 0.5D) * 0.12D;
                minecart.level().addParticle(com.vividmove.VividMoveParticles.MINECART_SPARK,
                        x, minecart.getY() + 0.08D, z,
                        rightX * outward + randomX,
                        0.07D + minecart.level().random.nextDouble() * 0.09D,
                        rightZ * outward + randomZ);
            }
        }
    }

    private static final class BoatMotion {
        private int lastTick;
        private float lastYaw;
        private net.minecraft.world.phys.Vec3 lastVelocity;
        private float previousRoll, roll, rollVelocity;
        private float previousForward, forward, forwardVelocity;
        private float previousSide, side, sideVelocity;
        private float previousLanding, landing, landingVelocity;
        private float previousWaterWeight, waterWeight;
        private float previousAirWeight, airWeight;
        private boolean inWater, airborne, wasGrounded;
        private boolean wasSupported;

        private BoatMotion(Entity boat) {
            lastTick = boat.tickCount - 1;
            lastYaw = boat.getYRot();
            lastVelocity = boat.getDeltaMovement();
            inWater = boat.isInWater();
            wasGrounded = boat.onGround();
            wasSupported = inWater || wasGrounded;
            waterWeight = previousWaterWeight = inWater ? 1.0F : 0.0F;
            airWeight = previousAirWeight = wasSupported ? 0.0F : 1.0F;
        }
    }

    private static final class MinecartMotion {
        private int lastTick;
        private float lastTrackYaw;
        private double lastSpeed;
        private float previousRoll, roll, rollVelocity;
        private float previousPitch, pitch, pitchVelocity;

        private MinecartMotion(net.minecraft.world.entity.vehicle.AbstractMinecart minecart) {
            lastTick = minecart.tickCount - 1;
            lastTrackYaw = minecartTrackYaw(minecart);
            lastSpeed = minecart.getDeltaMovement().horizontalDistance();
        }
    }
}
