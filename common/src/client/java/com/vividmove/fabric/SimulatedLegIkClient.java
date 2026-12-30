package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Render-only foot correction for Minecraft's one-piece player legs.
 *
 * <p>Rotate the entire leg about its hip and offset its pivot for terrain
 * clearance. The leg stays rigid and the entity position and collisions
 * are unaffected.</p>
 */
public final class SimulatedLegIkClient {
    private static final float STEP_BLEND_TICKS = 2.5F; // 0.125 seconds for a half-block rise.
    private static final float STEP_PLAYBACK_SPEED = 7.0F / STEP_BLEND_TICKS;
    private static final float LEG_LENGTH_PIXELS = 12.0F;
    private static final float MODEL_FOOT_BASELINE_PIXELS = 24.0F;
    private static final float MAX_IK_ROTATION = (float) Math.toRadians(15.0D);
    private static final float MAX_UPWARD_LEG_SHIFT_PIXELS = 12.0F;
    private static final float MAX_DOWNWARD_LEG_SHIFT_PIXELS = 2.0F;
    private static final float MAX_LANDING_LEG_SHIFT_PIXELS = 10.2F;
    private static final double MIN_STEP_HEIGHT = 0.35D;
    private static final double GROUND_TOLERANCE = 0.0125D;
    private static final float STEP_PITCH_DEGREES = 3.5F;
    private static final float STEP_ROLL_DEGREES = 2.0F;
    private static final float STEP_YAW_DEGREES = 1.5F;
    // Speed up the existing exponential response by the same factor as the
    // step clock, rather than changing the size of the body/leg corrections.
    private static final float BODY_ROTATION_SMOOTHING = 1.0F
            - (float) Math.pow(1.0F - 0.34F, STEP_PLAYBACK_SPEED);
    private static final float LEG_IK_SMOOTHING = 1.0F
            - (float) Math.pow(1.0F - 0.45F, STEP_PLAYBACK_SPEED);

    private static final Map<Integer, StepState> STEP_STATES = new HashMap<>();
    private static final Map<ModelPart, AppliedLegCorrection> APPLIED_LEG_CORRECTIONS = new WeakHashMap<>();
    private static final Map<ModelPart, Vector3f> APPLIED_FOOT_ROTATIONS = new WeakHashMap<>();
    private static long clientTick;

    private SimulatedLegIkClient() {}

    public static void tick(Iterable<? extends Player> players) {
        clientTick++;
        for (Player rawPlayer : players) {
            if (!(rawPlayer instanceof AbstractClientPlayer player)) continue;
            StepState state = STEP_STATES.get(player.getId());
            if (state == null || state.playerIdentity != player || state.levelIdentity != player.level()) {
                state = new StepState(player, player.getX(), player.getY(), player.getZ(), player.onGround());
                STEP_STATES.put(player.getId(), state);
            }
            state.lastSeenTick = clientTick;

            state.previousBodyPitch = state.bodyPitch;
            state.previousBodyRoll = state.bodyRoll;
            state.previousBodyYaw = state.bodyYaw;
            state.previousIkWeight = state.ikWeight;
            state.previousBlendTicksRemaining = state.blendTicksRemaining;
            double deltaY = player.getY() - state.lastY;
            double deltaX = player.getX() - state.lastX;
            double deltaZ = player.getZ() - state.lastZ;
            double horizontalTravel = Math.hypot(deltaX, deltaZ);
            state.motionX = deltaX;
            state.motionZ = deltaZ;
            // Teleports discard support history; ordinary takeoff must release it smoothly.
            boolean discontinuity = horizontalTravel > 2 || Math.abs(deltaY) > 2;
            if (discontinuity) {
                state.leftFoot.reset();
                state.rightFoot.reset();
                state.ledgeBody.reset();
            }
            double maximumAssistedStep = Math.max(0.6D, player.maxUpStep()) + 0.125D;
            boolean terrain = VividMoveClientConfig.ikEnabled() && !discontinuity
                    && !player.isPassenger() && !player.isSwimming() && !player.isFallFlying()
                    && !player.getAbilities().flying && !VividMoveAnimations.isTraversing(player);
            state.leftPreview = state.rightPreview = 0;
            if (terrain && player.onGround() && state.wasOnGround && !player.isInWater()
                    && horizontalTravel > .012D && horizontalTravel < .65D && Math.abs(deltaY) < .08D) {
                previewTreads(player, state, horizontalTravel);
            }
            boolean assistedStep = terrain && deltaY > MIN_STEP_HEIGHT
                    && deltaY <= maximumAssistedStep
                    && horizontalTravel > 0.012D
                    && state.wasOnGround && player.onGround()
                    // A real jump carries positive vertical velocity and must
                    // not be visually held at the floor like a terrain step.
                    && player.getDeltaMovement().y <= 0.08D;

            boolean descending = terrain && deltaY < -.001D && deltaY >= -1.0625D
                    && (VividMoveAnimations.steppingDown(player)
                        || state.wasOnGround && player.onGround() && horizontalTravel > .012D);
            if (!terrain) {
                state.height.clear();
                state.leftStep.reset();
                state.rightStep.reset();
                state.blendTicksRemaining = 0;
                state.previousIkWeight = 0;
                state.previousBodyPitch = state.bodyPitch = 0;
                state.previousBodyRoll = state.bodyRoll = 0;
                state.previousBodyYaw = state.bodyYaw = 0;
            }
            float height = assistedStep || descending ? (float) deltaY : 0;
            float duration = assistedStep ? stepDurationTicks(height) : 2.0F;
            state.height.advance(height, duration);
            if (assistedStep || descending) {
                state.blendDurationTicks = duration;
                state.blendTicksRemaining = duration - 1;
                state.ikWeight = state.blendTicksRemaining / duration;
                float viewYaw = player instanceof net.minecraft.client.player.LocalPlayer
                        ? player.getYRot() : player.yHeadRot;
                double yaw = Math.toRadians(viewYaw);
                float forward = (float) ((-Math.sin(yaw) * deltaX + Math.cos(yaw) * deltaZ)
                        / Math.max(.012D, horizontalTravel));
                float side = (float) ((Math.cos(yaw) * deltaX + Math.sin(yaw) * deltaZ)
                        / Math.max(.012D, horizontalTravel));
                float load = descending ? Math.max(-.65F, height * 2.5F) : 1;
                state.targetBodyPitch = -forward * STEP_PITCH_DEGREES * load;
                state.targetBodyRoll = -side * STEP_ROLL_DEGREES * load;
                state.targetBodyYaw = side * STEP_YAW_DEGREES * load;
            } else if (state.blendTicksRemaining > 0) {
                state.blendTicksRemaining = Math.max(0.0F, state.blendTicksRemaining - 1.0F);
                state.ikWeight = state.blendTicksRemaining / state.blendDurationTicks;
            } else {
                state.ikWeight = 0.0F;
            }

            float stepWeight = state.ikWeight;
            float wantedPitch = state.targetBodyPitch * stepWeight;
            float wantedRoll = state.targetBodyRoll * stepWeight;
            float wantedYaw = state.targetBodyYaw * stepWeight;
            float bodySmoothing = BODY_ROTATION_SMOOTHING;
            state.bodyPitch += (wantedPitch - state.bodyPitch) * bodySmoothing;
            state.bodyRoll += (wantedRoll - state.bodyRoll) * bodySmoothing;
            state.bodyYaw += Mth.wrapDegrees(wantedYaw - state.bodyYaw) * bodySmoothing;
            if (state.blendTicksRemaining == 0) {
                if (Math.abs(state.bodyPitch) < 0.02F) state.bodyPitch = 0.0F;
                if (Math.abs(state.bodyRoll) < 0.02F) state.bodyRoll = 0.0F;
                if (Math.abs(state.bodyYaw) < 0.02F) state.bodyYaw = 0.0F;
            }

            state.lastX = player.getX();
            state.lastY = player.getY();
            state.lastZ = player.getZ();
            state.wasOnGround = player.onGround();
        }
        if (clientTick % 200L == 0L) {
            STEP_STATES.values().removeIf(state -> state.lastSeenTick != clientTick);
        }
    }

    // Sample once per tick in the measured direction of travel. Project the
    // hip spacing onto the lateral axis, so strafing cannot probe through a wall.
    private static void previewTreads(AbstractClientPlayer player, StepState state, double travel) {
        double forwardX = state.motionX / travel;
        double forwardZ = state.motionZ / travel;
        double lookAhead = player.getBbWidth() * .5D + Math.clamp(1.65D * travel, .09D, .46D);
        double x = player.getX() + forwardX * lookAhead;
        double z = player.getZ() + forwardZ * lookAhead;
        double yaw = Math.toRadians(VividMoveAnimations.effectiveRendererBodyYaw(player, 1));
        double spacing = .125D * (Math.cos(yaw) * forwardZ - Math.sin(yaw) * forwardX);
        double sideX = forwardZ * spacing;
        double sideZ = -forwardX * spacing;
        state.leftPreview = treadHeight(player, x + sideX, z + sideZ);
        state.rightPreview = treadHeight(player, x - sideX, z - sideZ);
    }

    private static float treadHeight(AbstractClientPlayer player, double x, double z) {
        double height = collisionSurfaceAt(player, x, z) - player.getY();
        if (!Double.isFinite(height) || Math.abs(height) < .12D
                || height > player.maxUpStep() + .001D || height < -1.0625D) return 0;
        return (float) height;
    }

    static float swingWeight(float phase) {
        if (phase <= .5F || phase >= 1) return 0;
        float t = Math.min((phase - .5F) / .27F, (1 - phase) / .16F);
        t = Math.min(1, t);
        return t * t * (3 - 2 * t);
    }

    /** Check the collision shape, including partial blocks, without looking through a cliff. */
    static boolean hasTreadBelow(AbstractClientPlayer player, double departureY) {
        double bottom = departureY - 1.0625D;
        if (player.getY() <= bottom) return false;
        AABB bounds = player.getBoundingBox();
        AABB below = new AABB(bounds.minX + .001, bottom, bounds.minZ + .001,
                bounds.maxX - .001, player.getY(), bounds.maxZ - .001);
        return player.level().getBlockCollisions(player, below).iterator().hasNext();
    }

    /** Apply before other root effects, independently of the step/slab IK toggle. */
    public static void applyLedgeBodySmoothing(AbstractClientPlayer player, PoseStack poses, float partialTick) {
        var offset = ledgeBodyOffset(player, partialTick);
        translateLedgeBody(poses, offset, VividMoveAnimations.effectiveRendererBodyYaw(player, partialTick));
    }

    static void translateLedgeBody(PoseStack poses, FootSupport.Offset offset, float bodyYaw) {
        double yaw = Math.toRadians(bodyYaw), cos = Math.cos(yaw), sin = Math.sin(yaw);
        // The renderer has already mirrored model X/Y and applied its body yaw.
        poses.translate(cos * offset.x() + sin * offset.z(), 0,
                sin * offset.x() - cos * offset.z());
    }

    private static FootSupport.Offset ledgeBodyOffset(AbstractClientPlayer player, float partialTick) {
        StepState state = STEP_STATES.get(player.getId());
        if (state == null || state.playerIdentity != player) return FootSupport.Offset.ZERO;
        double x = Mth.lerp(partialTick, player.xOld, player.getX());
        double z = Mth.lerp(partialTick, player.zOld, player.getZ());
        // Use the unshifted player centre, not corrected feet: otherwise the
        // body and leg solvers would chase each other on successive frames.
        var target = FootSupport.bodyAssist(FootSupport.nearest(ledgeSupport(player, state), x, z));
        return state.ledgeBody.update(target, player.tickCount + partialTick);
    }

    private static boolean canPlaceLedgeFeet(AbstractClientPlayer player) {
        return player.onGround() && !player.isPassenger() && !player.isSwimming()
                && !player.isFallFlying() && !VividMoveAnimations.isTraversing(player)
                && !VividMoveAnimations.isInventoryPlayerPreview()
                && !VividMoveAnimations.hasHigherPriorityAnimation(player);
    }

    private static java.util.List<FootSupport.Surface> ledgeSupport(AbstractClientPlayer player, StepState state) {
        if (!VividMoveClientConfig.ledgeFootPlacement() || !canPlaceLedgeFeet(player)) {
            return java.util.List.of();
        }
        if (state.supportTick != clientTick) {
            state.support = supportingSurfaces(player);
            state.supportTick = clientTick;
        }
        return FootSupport.movingOffEdge(state.support, player.getX(), player.getZ(),
                state.motionX, state.motionZ) ? java.util.List.of() : state.support;
    }

    /** Applies the same signed terrain offset sampled by the camera. */
    public static float applyStepSmoothing(AbstractClientPlayer player, PoseStack poses, float partialTick) {
        if (!VividMoveClientConfig.ikEnabled()) return 0.0F;
        StepState state = STEP_STATES.get(player.getId());
        if (state == null) return 0.0F;
        float renderOffset = visualStepOffset(player, partialTick);
        if (Math.abs(renderOffset) > 0.0001F) {
            // LivingEntityRenderer has already applied scale(-1,-1,1), so
            // positive model Y is visually downward in world space.
            poses.translate(0.0F, renderOffset, 0.0F);
        }
        float bodyPitch = Mth.lerp(partialTick, state.previousBodyPitch, state.bodyPitch);
        float bodyRoll = Mth.lerp(partialTick, state.previousBodyRoll, state.bodyRoll);
        float bodyYaw = Mth.rotLerp(partialTick, state.previousBodyYaw, state.bodyYaw);
        if (bodyYaw != 0.0F) poses.mulPose(Axis.YP.rotationDegrees(bodyYaw));
        if (bodyRoll != 0.0F) poses.mulPose(Axis.ZP.rotationDegrees(bodyRoll));
        if (bodyPitch != 0.0F) poses.mulPose(Axis.XP.rotationDegrees(bodyPitch));
        return renderOffset;
    }

    /** Samples the same delayed step offset without changing a pose stack. */
    public static float visualStepOffset(AbstractClientPlayer player, float partialTick) {
        if (!VividMoveClientConfig.ikEnabled()) return 0.0F;
        StepState state = STEP_STATES.get(player.getId());
        if (state == null || state.playerIdentity != player) return 0;
        return state.height.offset(partialTick);
    }

    static float stepDurationTicks(float height) {
        return STEP_BLEND_TICKS * Math.max(.1F, height) / .5F;
    }

    public static float cameraStepOffset(AbstractClientPlayer player, float partialTick) {
        return VividMoveClientConfig.cameraSmooth() && VividMoveAnimations.playerAnimationsEnabled(player)
                ? visualStepOffset(player, partialTick) : 0.0F;
    }

    static float stepBlendPartialTick(float previousRemaining, float remaining, float partialTick) {
        float elapsed = previousRemaining - remaining;
        // Finish at the exact duration, including a fractional final tick.
        return elapsed > 0.0F && elapsed < 1.0F
                ? Mth.clamp(partialTick / elapsed, 0.0F, 1.0F) : partialTick;
    }

    /** Removes the previous render's additive IK before PAL writes a new pose. */
    public static void resetPose(ModelPart leftLeg, ModelPart rightLeg) {
        resetLeg(leftLeg);
        resetLeg(rightLeg);
    }

    public static void applyLegIk(AbstractClientPlayer player, ModelPart leftLeg, ModelPart rightLeg,
                                  float visualStepOffset, float partialTick) {
        StepState stepState = STEP_STATES.get(player.getId());
        if (stepState == null || stepState.playerIdentity != player) return;
        if (VividMoveAnimations.isTraversing(player)) {
            stepState.leftFoot.reset();
            stepState.rightFoot.reset();
            stepState.leftStep.reset();
            stepState.rightStep.reset();
            return;
        }
        double renderX = Mth.lerp(partialTick, player.xOld, player.getX());
        double renderY = Mth.lerp(partialTick, player.yOld, player.getY()) - visualStepOffset;
        double renderZ = Mth.lerp(partialTick, player.zOld, player.getZ());
        // Directional movement yaw is already composed into PAL's body bone.
        float bodyYaw = VividMoveAnimations.effectiveRendererBodyYaw(player, partialTick);
        float bodyVerticalOffset = 0.0F;
        var manager = com.zigythebird.playeranim.api.PlayerAnimationAccess.getPlayerAnimManager(player);
        if (manager.isActive()) {
            var animatedBody = manager.get3DTransform(
                    new com.zigythebird.playeranimcore.bones.PlayerAnimBone("body"));
            if (animatedBody != null) {
                bodyYaw += (float) Math.toDegrees(animatedBody.getRotY());
                bodyVerticalOffset = animatedBody.getPosY() / 16.0F;
            }
        }
        if ((!player.onGround() && !VividMoveAnimations.steppingDown(player))
                || player.isPassenger() || player.isSwimming()
                || player.isFallFlying()) {
            stepState.leftStep.reset();
            stepState.rightStep.reset();
            // No new terrain target in the air, but keep applying the decaying
            // correction over the current air pose instead of dropping it in one frame.
            double time = player.tickCount + partialTick;
            applyLedgeFoot(leftLeg, stepState.leftFoot, java.util.List.of(), renderX, renderZ, bodyYaw, time);
            applyLedgeFoot(rightLeg, stepState.rightFoot, java.util.List.of(), renderX, renderZ, bodyYaw, time);
            return;
        }
        float rawIkWeight = !VividMoveClientConfig.ikEnabled() ? 0.0F
                : Mth.clamp(Mth.lerp(stepBlendPartialTick(stepState.previousBlendTicksRemaining,
                        stepState.blendTicksRemaining, partialTick),
                stepState.previousIkWeight, stepState.ikWeight), 0.0F, 1.0F);
        float assistedStepIkWeight = rawIkWeight * rawIkWeight * (3.0F - 2.0F * rawIkWeight);
        double time = player.tickCount + (double) partialTick;
        var bodyOffset = ledgeBodyOffset(player, partialTick);
        renderX += bodyOffset.x();
        renderZ += bodyOffset.z();
        float phase = stepState.leftPreview != 0 || stepState.rightPreview != 0
                ? VividMoveAnimations.stridePhase(player) : -1;
        float leftSwing = swingWeight(phase);
        float rightSwing = phase < 0 ? 0 : swingWeight((phase + .5F) % 1);
        applyLeg(player, leftLeg, renderX, renderY + bodyVerticalOffset, renderZ,
                bodyYaw, assistedStepIkWeight, stepState.leftPreview, leftSwing, stepState.leftStep, time);
        applyLeg(player, rightLeg, renderX, renderY + bodyVerticalOffset, renderZ,
                bodyYaw, assistedStepIkWeight, stepState.rightPreview, rightSwing, stepState.rightStep, time);
        var support = ledgeSupport(player, stepState);
        applyLedgeFoot(leftLeg, stepState.leftFoot, support, renderX, renderZ, bodyYaw, time);
        applyLedgeFoot(rightLeg, stepState.rightFoot, support, renderX, renderZ, bodyYaw, time);
    }

    private static java.util.List<FootSupport.Surface> supportingSurfaces(AbstractClientPlayer player) {
        var bounds = player.getBoundingBox();
        var surfaces = new java.util.ArrayList<FootSupport.Surface>();
        // Only collision tops actually overlapping the player's grounded feet,
        // not a nearby wall, a lower block across a gap, or a decorative outline.
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(bounds.minX), Mth.floor(bounds.minY - 1.5),
                Mth.floor(bounds.minZ), Mth.floor(bounds.maxX), Mth.floor(bounds.minY + .08), Mth.floor(bounds.maxZ))) {
            var shape = player.level().getBlockState(pos).getCollisionShape(player.level(), pos,
                    net.minecraft.world.phys.shapes.CollisionContext.of(player));
            for (AABB box : shape.toAabbs()) {
                var surface = new FootSupport.Surface(pos.getX() + box.minX, pos.getZ() + box.minZ,
                        pos.getX() + box.maxX, pos.getZ() + box.maxZ, pos.getY() + box.maxY);
                if (FootSupport.lowerFloor(surface, bounds.minX, bounds.minZ,
                        bounds.maxX, bounds.maxZ, bounds.minY)) return java.util.List.of();
                if (FootSupport.supports(surface, bounds.minX, bounds.minZ, bounds.maxX, bounds.maxZ, bounds.minY)) {
                    surfaces.add(surface);
                }
            }
        }
        return surfaces;
    }

    private static void applyLedgeFoot(ModelPart leg, FootSupport.Smoother history,
                                       java.util.List<FootSupport.Surface> surfaces,
                                       double renderX, double renderZ, float bodyYaw, double time) {
        double yaw = Math.toRadians(bodyYaw), cos = Math.cos(yaw), sin = Math.sin(yaw);
        Quaternionf authored = new Quaternionf().rotateZYX(leg.zRot, leg.yRot, leg.xRot);
        Vector3f endpoint = new Vector3f(0, LEG_LENGTH_PIXELS * leg.yScale / 16, 0).rotate(authored);
        double localX = leg.x / 16.0 + endpoint.x, localZ = leg.z / 16.0 + endpoint.z;
        var target = FootSupport.nearest(surfaces, renderX + cos * localX + sin * localZ,
                renderZ + sin * localX - cos * localZ);
        var offset = history.update(target, time);
        if (offset.x() * offset.x() + offset.z() * offset.z() < 1e-12 || endpoint.lengthSquared() < 1e-12) return;
        // Convert the smoothed world displacement into a hip rotation in model
        // space. The foot follows a fixed-length arc; the hip never slides.
        Quaternionf swing = FootSupport.rotationToSupport(endpoint,
                cos * offset.x() + sin * offset.z(), sin * offset.x() - cos * offset.z());
        applyFootRotation(leg, swing.mul(authored));
    }

    static boolean stepping(AbstractClientPlayer player) {
        StepState step = STEP_STATES.get(player.getId());
        return step != null && step.playerIdentity == player && step.height.active();
    }

    static boolean hasFootCorrection(ModelPart leg) {
        return APPLIED_FOOT_ROTATIONS.containsKey(leg);
    }

    static void applyFootRotation(ModelPart leg, Quaternionf rotation) {
        Vector3f angles = ModelRotation.angles(rotation.normalize(), new Vector3f());
        Vector3f delta = new Vector3f(angles).sub(leg.xRot, leg.yRot, leg.zRot);
        leg.xRot = angles.x;
        leg.yRot = angles.y;
        leg.zRot = angles.z;
        APPLIED_FOOT_ROTATIONS.put(leg, delta);
    }

    /** Keeps both feet planted while the client-only landing body compression plays. */
    public static void applyLandingIk(ModelPart leftLeg, ModelPart rightLeg, float compressionPixels) {
        if (!VividMoveClientConfig.ikEnabled()) return;
        // ModelPart +Y points visually downward after the renderer mirror. Lift
        // the legs by the same amount that the body compresses downward so the
        // feet remain on the surface instead of entering it.
        float correction = Mth.clamp(-compressionPixels,
                -MAX_LANDING_LEG_SHIFT_PIXELS, MAX_LANDING_LEG_SHIFT_PIXELS);
        if (Math.abs(correction) < 0.001F) return;
        addVerticalCorrection(leftLeg, correction);
        addVerticalCorrection(rightLeg, correction);
    }

    static void addVerticalCorrection(ModelPart leg, float verticalShift) {
        leg.y += verticalShift;
        AppliedLegCorrection previous = APPLIED_LEG_CORRECTIONS.get(leg);
        APPLIED_LEG_CORRECTIONS.put(leg, previous == null
                ? new AppliedLegCorrection(0, verticalShift, 0, 0)
                : new AppliedLegCorrection(previous.sideShift(), previous.verticalShift() + verticalShift,
                        previous.forwardShift(), previous.rotation()));
    }

    private static void applyLeg(AbstractClientPlayer player, ModelPart leg,
                                 double renderX, double renderY, double renderZ,
                                 float bodyYawDegrees, float assistedStepIkWeight,
                                 float preview, float swing, LegResponse response, double time) {
        float anticipation = preview == 0 ? 0 : swing * (1 - assistedStepIkWeight);
        if (assistedStepIkWeight + anticipation <= .0001F) {
            response.apply(leg, 0, 0, time);
            return;
        }
        double yaw = Math.toRadians(bodyYawDegrees);
        // ModelPart uses the same ZYX order. Sampling the animated endpoint,
        // instead of only the hip, lets the leading foot notice a stair before
        // the player's centre has fully crossed onto it.
        Vector3f endpoint = new Vector3f(0.0F, LEG_LENGTH_PIXELS / 16.0F, 0.0F)
                .rotate(new Quaternionf().rotateZYX(leg.zRot, leg.yRot, leg.xRot));
        double localX = leg.x / 16.0D + endpoint.x;
        double localZ = leg.z / 16.0D + endpoint.z;
        // After LivingEntityRenderer's model mirror, +X is player-left while
        // model +Z points backward.
        double sampleX = renderX + Math.cos(yaw) * localX + Math.sin(yaw) * localZ;
        double sampleZ = renderZ + Math.sin(yaw) * localX - Math.cos(yaw) * localZ;

        double groundY = collisionSurfaceAt(player, sampleX, sampleZ);
        if (!Double.isFinite(groundY) || groundY > player.getY() + player.maxUpStep() + .001D) {
            response.apply(leg, 0, 0, time);
            return;
        }

        float cosZ = Math.max(0.15F, Math.abs(Mth.cos(leg.zRot)));
        float currentVerticalLeg = LEG_LENGTH_PIXELS * Mth.cos(leg.xRot) * cosZ;
        float endpointDownPixels = leg.y + endpoint.y * 16.0F;
        double footY = renderY + (MODEL_FOOT_BASELINE_PIXELS - endpointDownPixels) / 16.0D;
        double verticalError = (groundY + GROUND_TOLERANCE - footY) * assistedStepIkWeight;
        if (anticipation > 0) {
            // Clear the lip on the way up. On the way down the toe must
            // actually clear the old support before it can reach lower.
            double target = player.getY() + preview + GROUND_TOLERANCE;
            if (preview > 0) {
                double clearance = Math.clamp(target - footY, 0, preview + .025D);
                verticalError += anticipation * clearance;
            } else if (groundY < player.getY() - .1D) {
                verticalError += anticipation * Math.clamp(Math.max(groundY, target) - footY, -.11D, 0);
            }
        }
        if (Math.abs(verticalError) <= 0.002D) {
            response.apply(leg, 0, 0, time);
            return;
        }

        // Rotate the rigid leg farther from vertical for a higher surface or
        // toward vertical for a lower one. Keep hip rotation within 15 degrees
        // of the authored pose and translate the pivot for any remaining height.
        float desiredVerticalLeg = currentVerticalLeg - (float) verticalError * 16.0F;
        float desiredCosX = Mth.clamp(desiredVerticalLeg / (LEG_LENGTH_PIXELS * cosZ),
                0.0F, 1.0F);
        float desiredAbsAngle = (float) Math.acos(desiredCosX);
        // A supporting leg crossing vertical must not flip from -15 to +15
        // degrees. Its pivot takes up the residual height near neutral.
        float direction = Math.clamp(leg.xRot / .15F, -1.0F, 1.0F);
        float correction = Mth.clamp(direction * desiredAbsAngle - leg.xRot,
                -MAX_IK_ROTATION, MAX_IK_ROTATION);
        // Weight the height request only once. A second blend here would
        // delay clearance until the body has already climbed the step.
        correction *= Math.min(1, (float) Math.abs(verticalError) * 24);

        float correctedVerticalLeg = LEG_LENGTH_PIXELS * Mth.cos(leg.xRot + correction) * cosZ;
        float heightResolvedByRotation = currentVerticalLeg - correctedVerticalLeg;
        float remainingHeightPixels = (float) verticalError * 16.0F
                - heightResolvedByRotation;
        float verticalShift = Mth.clamp(-remainingHeightPixels,
                -MAX_UPWARD_LEG_SHIFT_PIXELS, MAX_DOWNWARD_LEG_SHIFT_PIXELS);
        response.apply(leg, verticalShift, correction, time);
    }

    // Model parts are shared by multiple players and may be drawn more than
    // once in a frame. Keep the response on the player and advance by time.
    private static final class LegResponse {
        private double lastFrame = Double.NaN;
        private float vertical;
        private float rotation;

        void reset() {
            lastFrame = Double.NaN;
            vertical = rotation = 0;
        }

        void apply(ModelPart leg, float targetVertical, float targetRotation, double time) {
            double elapsed = time - lastFrame;
            float blend = !Double.isFinite(elapsed) || elapsed < 0 || elapsed > 2 ? 1
                    : 1 - (float) Math.pow(1 - LEG_IK_SMOOTHING, elapsed * 2);
            lastFrame = time;
            vertical = Mth.lerp(blend, vertical, targetVertical);
            rotation = Mth.lerp(blend, rotation, targetRotation);
            if (Math.abs(vertical) < .0005F && Math.abs(rotation) < .00005F) return;

            // Cancel only the horizontal travel added by the terrain rotation.
            // In ModelPart's ZYX order, yaw and roll can turn it into a side step.
            float pitch = leg.xRot + rotation;
            Vector3f shift = new Vector3f(0,
                    (float) (Math.cos(leg.xRot) - Math.cos(pitch)),
                    (float) (Math.sin(leg.xRot) - Math.sin(pitch)))
                    .mul(LEG_LENGTH_PIXELS).rotateY(leg.yRot).rotateZ(leg.zRot);
            leg.x += shift.x;
            leg.y += vertical;
            leg.z += shift.z;
            leg.xRot = pitch;
            APPLIED_LEG_CORRECTIONS.put(leg, new AppliedLegCorrection(shift.x, vertical, shift.z, rotation));
        }
    }

    private static double collisionSurfaceAt(AbstractClientPlayer player, double worldX, double worldZ) {
        int topBlockY = Mth.floor(player.getY() + 0.25D);
        int bottomBlockY = Mth.floor(player.getY() - 1.35D);
        double best = Double.NEGATIVE_INFINITY;
        for (int blockY = topBlockY; blockY >= bottomBlockY; blockY--) {
            BlockPos pos = BlockPos.containing(worldX, blockY, worldZ);
            VoxelShape shape = player.level().getBlockState(pos).getCollisionShape(player.level(), pos);
            if (shape.isEmpty()) continue;
            double localX = worldX - pos.getX();
            double localZ = worldZ - pos.getZ();
            for (AABB box : shape.toAabbs()) {
                if (localX >= box.minX - 0.035D && localX <= box.maxX + 0.035D
                        && localZ >= box.minZ - 0.035D && localZ <= box.maxZ + 0.035D) {
                    double surface = pos.getY() + box.maxY;
                    // Keep the highest surface. Filtering out a wall here
                    // would expose the floor behind it as a valid foothold.
                    best = Math.max(best, surface);
                }
            }
        }
        return best;
    }

    private static void resetLeg(ModelPart leg) {
        Vector3f ledge = APPLIED_FOOT_ROTATIONS.remove(leg);
        if (ledge != null) {
            leg.xRot -= ledge.x;
            leg.yRot -= ledge.y;
            leg.zRot -= ledge.z;
        }
        AppliedLegCorrection correction = APPLIED_LEG_CORRECTIONS.remove(leg);
        if (correction != null) {
            leg.x -= correction.sideShift();
            leg.y -= correction.verticalShift();
            leg.z -= correction.forwardShift();
            leg.xRot -= correction.rotation();
        }
    }

    private record AppliedLegCorrection(float sideShift, float verticalShift, float forwardShift, float rotation) {}

    private static final class StepState {
        private final Object playerIdentity;
        private final Object levelIdentity;
        private long supportTick = -1;
        private java.util.List<FootSupport.Surface> support = java.util.List.of();
        private long lastSeenTick;
        private double lastX;
        private double lastY;
        private double lastZ;
        private double motionX, motionZ;
        private float leftPreview, rightPreview;
        private boolean wasOnGround;
        private final StepHeight height = new StepHeight();
        private final LegResponse leftStep = new LegResponse();
        private final LegResponse rightStep = new LegResponse();
        private float previousBlendTicksRemaining;
        private float blendTicksRemaining;
        private float blendDurationTicks = STEP_BLEND_TICKS;
        private final FootSupport.Smoother leftFoot = new FootSupport.Smoother();
        private final FootSupport.Smoother rightFoot = new FootSupport.Smoother();
        private final FootSupport.Smoother ledgeBody = new FootSupport.Smoother();
        private float previousIkWeight;
        private float ikWeight;
        private float targetBodyPitch;
        private float targetBodyRoll;
        private float targetBodyYaw;
        private float previousBodyPitch;
        private float previousBodyRoll;
        private float previousBodyYaw;
        private float bodyPitch;
        private float bodyRoll;
        private float bodyYaw;

        private StepState(AbstractClientPlayer playerIdentity, double x, double y, double z, boolean onGround) {
            this.playerIdentity = playerIdentity;
            this.levelIdentity = playerIdentity.level();
            lastX = x;
            lastY = y;
            lastZ = z;
            wasOnGround = onGround;
        }
    }
}
