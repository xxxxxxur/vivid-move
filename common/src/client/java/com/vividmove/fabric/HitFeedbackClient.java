package com.vividmove.fabric;

import com.vividmove.combat.AttackType;
import com.vividmove.VividMoveParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/** Chest hit reaction ported from KCC ClientHitReactionState. */
public final class HitFeedbackClient {
    private static final float DURATION_SECONDS = 0.42F;
    private static final float KNOCKBACK_DURATION_SECONDS = 0.38F;
    private static final float SMASH_SQUASH_DURATION_SECONDS = 0.36F;
    private static final float AMPLITUDE_MULTIPLIER = 0.82F;
    private static final float POSITION_MULTIPLIER = 0.42F;
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private static final Map<Integer, ShieldReaction> SHIELDS = new HashMap<>();
    private static final Map<Integer, Reaction> REACTIONS = new HashMap<>();
    private static final Map<Integer, KnockbackReaction> KNOCKBACK_REACTIONS = new HashMap<>();
    private static final Map<Integer, Vec3> PREVIOUS_VELOCITIES = new HashMap<>();
    private static final Map<Integer, Integer> PREVIOUS_HURT_TIMES = new HashMap<>();
    // Hit feedback is a client visual. Driving it from ClientLevel#getGameTime
    // lets a remote server stall, resync or dimension transition freeze a pose.
    private static long clientAnimationTicks;
    private static CameraReaction cameraReaction;
    private static final Map<Integer, PendingHit> PENDING = new HashMap<>();
    private static Object feedbackLevel;
    private static double maceShakeStartedAtTicks = -1000.0D;
    private static float maceShakeStrength;
    private static double spearShakeStartedAtTicks = -1000.0D;
    private static float spearShakeStrength;
    private static double bowShakeStartedAtTicks = -1000.0D;
    private static float bowShakeStrength;
    private static final Map<ModelPart, AppliedPose> APPLIED = new WeakHashMap<>();
    private static final Map<Object, java.util.List<DetectedPose>> DETECTED_APPLIED = new WeakHashMap<>();
    private static final Map<Object, Integer> RENDER_STATE_ENTITIES =
            java.util.Collections.synchronizedMap(new WeakHashMap<>());
    private HitFeedbackClient() {}

    /** On vanilla servers a crosshair intersection alone cannot tell us whether
     * the swing landed. Match a fresh hurt event on that exact entity. */
    static void awaitVanillaHit(net.minecraft.world.entity.LivingEntity target, Vec3 point, AttackType type,
                                boolean critical, boolean mace, boolean thrust) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        PENDING.put(target.getId(), new PendingHit(target, VividMoveAnimations.localAttack(player),
                point.subtract(target.position()), type, critical, mace, thrust, target.hurtTime, clientAnimationTicks));
    }

    // With server combat enabled, ordinary damage is confirmed by HitFeedbackPayload.
    // Only associate the predicted swing with a possible shield block here.
    static void awaitBlock(LivingEntity target, VividMoveAnimations.ActiveAttack swing, AttackType type) {
        if (swing == null || type == null) return;
        PENDING.put(target.getId(), new PendingHit(target, swing, null, type,
                false, false, false, target.hurtTime, clientAnimationTicks));
    }

    static void reset() {
        if (feedbackLevel == null && PENDING.isEmpty()) return;
        feedbackLevel = null;
        PENDING.clear();
        REACTIONS.clear();
        SHIELDS.clear();
        KNOCKBACK_REACTIONS.clear();
        PREVIOUS_VELOCITIES.clear();
        PREVIOUS_HURT_TIMES.clear();
        cameraReaction = null;
        maceShakeStartedAtTicks = spearShakeStartedAtTicks = bowShakeStartedAtTicks = -1000;
        DeathTiltClient.clear();
    }

    private static void confirmVanillaHit(Minecraft client, net.minecraft.world.entity.LivingEntity target) {
        PendingHit hit = PENDING.remove(target.getId());
        if (hit == null || hit.offset == null || hit.target != target || client.player == null) return;
        var source = target.getLastDamageSource();
        if (source != null && source.getEntity() != null && source.getEntity() != client.player) return;
        if (target.hurtTime <= hit.hurtTime - (clientAnimationTicks - hit.started)) return;
        Vec3 point = target.position().add(hit.offset);
        boolean sameSwing = hit.swing == VividMoveAnimations.localAttack(client.player);
        if (sameSwing && hit.critical) VividMoveAnimations.startCriticalFreeze(client.player);
        start(client.player.getId(), target.getId(), hit.type, point, sameSwing);
        if (hit.mace) {
            ImpactWaveClient.spawn(point, new Vec3(0, 1, 0), 1.15F);
            if (sameSwing) startMaceShake();
        } else if (hit.thrust) {
            ImpactWaveClient.spawn(point, client.player.getLookAngle(), 0.72F);
        }
    }

    public static void start(int attackerId, int targetId, AttackType type) {
        start(attackerId, targetId, type, null, true);
    }

    private static void start(int attackerId, int targetId, AttackType type, Vec3 point, boolean sameSwing) {
        if (!VividMoveClientConfig.hitFeedback() || VividMoveClientConfig.hitFeedbackStrength() <= 0.0F) return;
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        Entity attacker = client.level.getEntity(attackerId);
        Entity target = client.level.getEntity(targetId);
        if (attacker == null || target == null) return;
        float suppliedSpeed = switch (type) {
            case THRUST -> 0.92F;
            case SMASH -> 1.16F;
            case UPPERCUT -> 1.04F;
            case SWEEP_LEFT, SWEEP_RIGHT -> 1.0F;
        };
        if (attacker instanceof net.minecraft.world.entity.LivingEntity living && living.getMainHandItem().isEmpty()) {
            suppliedSpeed *= 0.68F;
        }
        boolean heavySmash = type == AttackType.SMASH
                && AnimationRuleSet.matches("mace", attacker instanceof net.minecraft.world.entity.LivingEntity living
                ? living.getMainHandItem() : net.minecraft.world.item.ItemStack.EMPTY);
        REACTIONS.put(targetId, new Reaction(type, suppliedSpeed, animationTicks(), heavySmash,
                target instanceof net.minecraft.world.entity.Mob));
        if (sameSwing && attacker instanceof net.minecraft.client.player.AbstractClientPlayer player) {
            var swing = VividMoveAnimations.localAttack(player);
            float resistance = 1;
            if (target instanceof net.minecraft.world.entity.LivingEntity living) {
                resistance = living.isDeadOrDying() ? .42F : 1 + Math.min(20, living.getArmorValue()) * .021F;
            }
            if (swing != null && swing.contact(type, animationTicks(), false, resistance)
                    && player == client.player) {
                cameraReaction = new CameraReaction(type, suppliedSpeed * resistance, swing.contactTick(), false);
            }
        }

        Vec3 forward = target.position().subtract(attacker.position()).normalize();
        Vec3 lateral = new Vec3(-forward.z, 0.0, forward.x);
        Vec3 direction = switch (type) {
            case THRUST -> forward;
            case UPPERCUT -> new Vec3(forward.x * .25, 1, forward.z * .25).normalize();
            case SMASH -> new Vec3(forward.x * .2, -1, forward.z * .2).normalize();
            case SWEEP_LEFT -> lateral.scale(-1); case SWEEP_RIGHT -> lateral;
        };
        Vec3 eye = attacker.getEyePosition();
        Vec3 center = target.getBoundingBox().getCenter();
        Vec3 origin = point != null ? point : target.getBoundingBox()
                .clip(eye, eye.add(attacker.getLookAngle().scale(8))).orElseGet(() ->
                        target.getBoundingBox().clip(eye, center).orElse(center));
        int count = heavySmash ? 12 : Math.round(suppliedSpeed * 6);
        for (int i = 0; i < count; i++) {
            spawn(origin, direction, .13, .045, VividMoveParticles.WHITE_SMALL, client.level.random);
        }
    }

    public static void onShieldSound(Vec3 position) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        LivingEntity defender = null;
        // Sound packet coordinates are quantized to 1/8 block. Allow some
        // interpolation lag, but never transfer a block to a bystander.
        double nearest = 0.85D * 0.85D;
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living)) continue;
            double distance = living.position().distanceToSqr(position);
            if (distance < nearest && (living.isBlocking() || living.getUseItem().is(net.minecraft.world.item.Items.SHIELD))) {
                nearest = distance;
                defender = living;
            }
        }
        if (defender != null) startBlocked(defender);
    }

    public static void startBlocked(LivingEntity defender) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || defender.level() != client.level) return;
        int id = defender.getId();
        PendingHit pending = PENDING.remove(id);
        if (!VividMoveClientConfig.hitFeedback() || VividMoveClientConfig.hitFeedbackStrength() <= 0) return;
        double now = animationTicks();
        var arm = VividMoveAnimations.physicalArm(defender, defender.getUsedItemHand());
        float side = arm == HumanoidArm.LEFT ? -1 : 1;
        float strength = Math.min(2, VividMoveClientConfig.hitFeedbackStrength());
        SHIELDS.put(id, new ShieldReaction(side, strength, now));
        if (pending != null && pending.target == defender && client.player != null
                && pending.swing != null && pending.swing == VividMoveAnimations.localAttack(client.player)
                && pending.swing.contact(pending.type, now, true)) {
            cameraReaction = new CameraReaction(pending.type, strength, pending.swing.contactTick(), true);
        } else if (defender == client.player) {
            cameraReaction = new CameraReaction(AttackType.THRUST, strength * .72F, now, true);
        }

        // A blocked attack need not update lastDamageSource. Use the current
        // shield face instead, so an earlier hit cannot redirect the sparks.
        Vec3 normal = defender.getLookAngle();
        Vec3 lateral = new Vec3(-normal.z, 0, normal.x).normalize();
        Vec3 point = defender.getEyePosition().add(0, -.36D, 0)
                .add(normal.scale(.54D)).add(lateral.scale(side * .14D));
        ImpactWaveClient.spawn(point, normal, .60F, .75F);
        for (int i = 0; i < Math.round(7 * strength); i++) {
            spawn(point, normal, .075, .055, VividMoveParticles.WHITE_SMALL, client.level.random);
        }
    }

    public static void startMaceShake() {
        if (!VividMoveClientConfig.hitFeedback()
                || VividMoveClientConfig.hitFeedbackStrength() <= 0.0F) return;
        maceShakeStartedAtTicks = animationTicks();
        maceShakeStrength = Math.min(2.0F, VividMoveClientConfig.hitFeedbackStrength());
    }

    public static void startSpearShake() {
        if (!VividMoveClientConfig.hitFeedback()
                || VividMoveClientConfig.hitFeedbackStrength() <= 0.0F) return;
        spearShakeStartedAtTicks = animationTicks();
        spearShakeStrength = Math.min(2.0F, VividMoveClientConfig.hitFeedbackStrength());
    }

    public static void startBowShake() {
        if (!VividMoveClientConfig.hitFeedback()
                || VividMoveClientConfig.hitFeedbackStrength() <= 0.0F) return;
        bowShakeStartedAtTicks = animationTicks();
        bowShakeStrength = Math.min(2.0F, VividMoveClientConfig.hitFeedbackStrength());
    }

    public static void spawnProjectileImpact(Vec3 origin, Vec3 direction) {
        Minecraft client = Minecraft.getInstance();
        if (!VividMoveClientConfig.hitFeedback() || VividMoveClientConfig.hitFeedbackStrength() <= 0.0F
                || client.level == null) return;
        Vec3 normalized = direction.lengthSqr() < 1.0E-6D ? new Vec3(0, 1, 0) : direction.normalize();
        int count = Math.max(1, Math.round(16 * Math.min(2.0F, VividMoveClientConfig.hitFeedbackStrength())));
        for (int i = 0; i < count; i++) {
            spawn(origin, normalized, .20, .08, VividMoveParticles.WHITE_SMALL, client.level.random);
        }
    }

    private static void spawn(Vec3 origin, Vec3 direction, double speed, double spread,
                              net.minecraft.core.particles.SimpleParticleType type, net.minecraft.util.RandomSource random) {
        Vec3 jitter = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(spread);
        Vec3 velocity = direction.scale(speed).add(jitter);
        Minecraft.getInstance().level.addParticle(type, origin.x, origin.y, origin.z,
                velocity.x, velocity.y, velocity.z);
    }

    public static void apply(int entityId, ModelPart body, ModelPart head,
                             ModelPart leftArm, ModelPart rightArm, ModelPart leftLeg, ModelPart rightLeg) {
        apply(entityId, body, head, leftArm, rightArm, leftLeg, rightLeg, false);
    }

    public static void applyPlayer(int entityId, ModelPart body, ModelPart head,
                                   ModelPart leftArm, ModelPart rightArm, ModelPart leftLeg, ModelPart rightLeg) {
        apply(entityId, body, head, leftArm, rightArm, leftLeg, rightLeg,
                VividMoveClientConfig.palHeadCompatibility());
    }

    public static void applyPalHead(int entityId, com.zigythebird.playeranimcore.bones.PlayerAnimBone bone) {
        BoneDelta impulse = add(delta(entityId, .82F), knockbackDelta(entityId, .82F));
        BoneDelta d = add(add(scaled(impulse, .05F, .24F), detail(entityId, BoneRole.HEAD)),
                knockbackDetail(entityId, BoneRole.HEAD));
        bone.setPosX(bone.getPosX() + d.px * POSITION_MULTIPLIER);
        bone.setPosY(bone.getPosY() - d.py * POSITION_MULTIPLIER);
        bone.setPosZ(bone.getPosZ() + d.pz * POSITION_MULTIPLIER);
        bone.addRot(d.rx * DEG_TO_RAD, d.ry * DEG_TO_RAD, d.rz * DEG_TO_RAD);
    }

    private static void apply(int entityId, ModelPart body, ModelPart head,
                              ModelPart leftArm, ModelPart rightArm, ModelPart leftLeg, ModelPart rightLeg,
                              boolean palHead) {
        BoneDelta impulse = add(delta(entityId, .82F), knockbackDelta(entityId, .82F));
        // The detailed root is deliberately restrained. Each bone receives its
        // authored attack detail plus an asymmetric knockback follow-through,
        // so simultaneous hit + velocity feedback cannot read as one rigid body.
        BoneDelta bodyDelta = add(add(scaled(impulse, .34F, .22F), detail(entityId, BoneRole.BODY)),
                knockbackDetail(entityId, BoneRole.BODY));
        BoneDelta headDelta = add(add(scaled(impulse, .05F, .24F), detail(entityId, BoneRole.HEAD)),
                knockbackDetail(entityId, BoneRole.HEAD));
        BoneDelta leftArmDelta = add(add(scaled(impulse, -.10F, .30F), detail(entityId, BoneRole.LEFT_ARM)),
                knockbackDetail(entityId, BoneRole.LEFT_ARM));
        BoneDelta rightArmDelta = add(add(scaled(impulse, -.10F, .30F), detail(entityId, BoneRole.RIGHT_ARM)),
                knockbackDetail(entityId, BoneRole.RIGHT_ARM));
        BoneDelta leftLegDelta = add(add(scaled(impulse, -.12F, -.16F), detail(entityId, BoneRole.LEFT_LEG)),
                knockbackDetail(entityId, BoneRole.LEFT_LEG));
        BoneDelta rightLegDelta = add(add(scaled(impulse, -.12F, -.16F), detail(entityId, BoneRole.RIGHT_LEG)),
                knockbackDetail(entityId, BoneRole.RIGHT_LEG));
        ShieldReaction shield = SHIELDS.get(entityId);
        if (shield != null && VividMoveClientConfig.hitFeedback()) {
            float age = (float) (animationTicks() - shield.startedAtTicks);
            float give = shield.strength * shieldPulse(age);
            float twist = shield.side * give;
            BoneDelta brace = new BoneDelta(0, .45F * give, 3.2F * give, -8 * give, 5 * twist, 3 * twist);
            if (shield.side < 0) leftArmDelta = add(leftArmDelta, brace);
            else rightArmDelta = add(rightArmDelta, brace);
            float absorb = shield.strength * contactPulse(age - .35F, 4.8F);
            bodyDelta = add(bodyDelta, new BoneDelta(0, 0, .7F * absorb,
                    -3 * absorb, 4 * shield.side * absorb, 0));
        }
        if (palHead) headDelta = BoneDelta.ZERO;
        apply(body, bodyDelta); apply(head, headDelta); apply(leftArm, leftArmDelta);
        apply(rightArm, rightArmDelta); apply(leftLeg, leftLegDelta); apply(rightLeg, rightLegDelta);
        APPLIED.put(body, new AppliedPose(bodyDelta, headDelta, leftArmDelta, rightArmDelta, leftLegDelta, rightLegDelta));
    }

    public static void applyQuadruped(int entityId, ModelPart body, ModelPart head,
                                      ModelPart leftFrontLeg, ModelPart rightFrontLeg,
                                      ModelPart leftHindLeg, ModelPart rightHindLeg) {
        apply(entityId, body, head, leftFrontLeg, rightFrontLeg, leftHindLeg, rightHindLeg);
    }

    public static void resetPose(ModelPart body, ModelPart head, ModelPart leftArm, ModelPart rightArm,
                                 ModelPart leftLeg, ModelPart rightLeg) {
        AppliedPose previous = APPLIED.remove(body);
        if (previous == null) return;
        undo(body, previous.body); undo(head, previous.head);
        undo(leftArm, previous.leftArm); undo(rightArm, previous.rightArm);
        undo(leftLeg, previous.leftLeg); undo(rightLeg, previous.rightLeg);
    }

    public static void applyDetected(int entityId, Object model) {
        ModelPartRoleResolver.Parts parts = ModelPartRoleResolver.resolve(model);
        if (!parts.hasDetail()) return;
        BoneDelta impulse = add(delta(entityId, .82F), knockbackDelta(entityId, .82F));
        java.util.ArrayList<DetectedPose> applied = new java.util.ArrayList<>();
        applyDetected(applied, parts.body(), add(add(scaled(impulse, .34F, .22F),
                detail(entityId, BoneRole.BODY)), knockbackDetail(entityId, BoneRole.BODY)));
        applyDetected(applied, parts.head(), add(add(scaled(impulse, .05F, .24F),
                detail(entityId, BoneRole.HEAD)), knockbackDetail(entityId, BoneRole.HEAD)));
        applyDetected(applied, parts.leftArm(), add(add(scaled(impulse, -.10F, .30F),
                detail(entityId, BoneRole.LEFT_ARM)), knockbackDetail(entityId, BoneRole.LEFT_ARM)));
        applyDetected(applied, parts.rightArm(), add(add(scaled(impulse, -.10F, .30F),
                detail(entityId, BoneRole.RIGHT_ARM)), knockbackDetail(entityId, BoneRole.RIGHT_ARM)));
        applyDetected(applied, parts.leftLeg(), add(add(scaled(impulse, -.12F, -.16F),
                detail(entityId, BoneRole.LEFT_LEG)), knockbackDetail(entityId, BoneRole.LEFT_LEG)));
        applyDetected(applied, parts.rightLeg(), add(add(scaled(impulse, -.12F, -.16F),
                detail(entityId, BoneRole.RIGHT_LEG)), knockbackDetail(entityId, BoneRole.RIGHT_LEG)));
        if (!applied.isEmpty()) DETECTED_APPLIED.put(model, applied);
    }

    public static void resetDetected(Object model) {
        java.util.List<DetectedPose> previous = DETECTED_APPLIED.remove(model);
        if (previous != null) for (DetectedPose pose : previous) undo(pose.part, pose.delta);
    }

    /** Associates a deferred render state with its live entity. */
    public static void bindRenderState(Object renderState, int entityId) {
        if (renderState != null) RENDER_STATE_ENTITIES.put(renderState, entityId);
    }

    /** Reapplies limb feedback after the deferred setupAnim call. */
    public static void applyFinalModel(Object renderState, Object model) {
        Integer entityId = RENDER_STATE_ENTITIES.get(renderState);
        if (entityId == null || model == null) return;
        Minecraft client = Minecraft.getInstance();
        if (client.level != null
                && client.level.getEntity(entityId) instanceof net.minecraft.client.player.AbstractClientPlayer) {
            // PlayerModelFinalPoseMixin already owns the final PAL-aware player pose.
            return;
        }
        if (model instanceof net.minecraft.client.model.HumanoidModel<?> humanoid) {
            apply(entityId, humanoid.body, humanoid.head, humanoid.leftArm,
                    humanoid.rightArm, humanoid.leftLeg, humanoid.rightLeg);
        } else if (model instanceof com.vividmove.fabric.mixin.QuadrupedModelAccessor quadruped) {
            applyQuadruped(entityId, quadruped.vividMove$getBody(), quadruped.vividMove$getHead(),
                    quadruped.vividMove$getLeftFrontLeg(), quadruped.vividMove$getRightFrontLeg(),
                    quadruped.vividMove$getLeftHindLeg(), quadruped.vividMove$getRightHindLeg());
        } else {
            applyDetected(entityId, model);
        }
    }

    private static void applyDetected(java.util.List<DetectedPose> applied, ModelPart part, BoneDelta delta) {
        if (part == null || applied.stream().anyMatch(value -> value.part == part)) return;
        apply(part, delta);
        applied.add(new DetectedPose(part, delta));
    }

    /**
     * Applies the shared whole-entity reaction. This renderer-root transform
     * is model-agnostic and must run for every living entity; optional bone
     * feedback is layered on afterward only when compatible parts exist.
     */
    public static void applyWholeBody(int entityId, PoseStack poses) {
        applyRoot(entityId, poses, .72F);
    }

    public static void applyWholeBody(Entity entity, PoseStack poses) {
        if (!REACTIONS.containsKey(entity.getId()) && !KNOCKBACK_REACTIONS.containsKey(entity.getId())) return;
        applyRoot(entity.getId(), poses, .72F, .72F,
                HitReactionTransform.bodyPivotY(poses, entity.getBbHeight()));
    }

    /** Backward-compatible name for older call sites. */
    public static void applyGeneric(int entityId, PoseStack poses) {
        applyWholeBody(entityId, poses);
    }

    /** Applies the main hit impulse to the entity render root, above every model bone. */
    public static void applyRoot(int entityId, PoseStack poses, float influence) {
        applyRoot(entityId, poses, influence, influence);
    }

    /** Root support for models that also receive per-bone feedback. */
    public static void applyDetailedRoot(int entityId, PoseStack poses, float influence) {
        applyRoot(entityId, poses, influence * 0.48F, influence * 0.35F);
    }

    private static void applyRoot(int entityId, PoseStack poses,
                                  float attackInfluence, float knockbackInfluence) {
        if (!REACTIONS.containsKey(entityId) && !KNOCKBACK_REACTIONS.containsKey(entityId)) return;
        var level = Minecraft.getInstance().level;
        Entity entity = level == null ? null : level.getEntity(entityId);
        float pivot = entity == null ? HitReactionTransform.FEET_Y
                : HitReactionTransform.bodyPivotY(poses, entity.getBbHeight());
        applyRoot(entityId, poses, attackInfluence, knockbackInfluence, pivot);
    }

    private static void applyRoot(int entityId, PoseStack poses,
                                  float attackInfluence, float knockbackInfluence, float pivotY) {
        if (!REACTIONS.containsKey(entityId) && !KNOCKBACK_REACTIONS.containsKey(entityId)) return;
        applySmashSquash(entityId, poses);
        BoneDelta d = add(delta(entityId, attackInfluence),
                knockbackDelta(entityId, knockbackInfluence));
        poses.translate(d.px * POSITION_MULTIPLIER / 16.0F,
                -d.py * POSITION_MULTIPLIER / 16.0F,
                d.pz * POSITION_MULTIPLIER / 16.0F);
        HitReactionTransform.rotate(poses, pivotY, d.rx, d.ry, d.rz);
    }

    private static void applySmashSquash(int entityId, PoseStack poses) {
        Reaction reaction = REACTIONS.get(entityId);
        if (reaction == null || reaction.type != AttackType.SMASH) return;
        float age = (float) ((animationTicks() - reaction.startedAtTicks) / 20.0D);
        if (age < 0.0F || age >= SMASH_SQUASH_DURATION_SECONDS) return;
        float progress = age / SMASH_SQUASH_DURATION_SECONDS;
        // The impact starts fully compressed, then overshoots once before
        // settling. Scaling at the renderer root keeps the feet planted and
        // works for humanoids, quadrupeds and custom models alike.
        float remaining = 1.0F - progress;
        float settle = remaining * remaining * (3.0F - 2.0F * remaining);
        float rebound = (float) Math.sin(progress * Math.PI * 2.5D)
                * remaining * 0.16F;
        float amount = (settle + rebound)
                * Math.min(2.0F, VividMoveClientConfig.hitFeedbackStrength());
        // Maces own the exaggerated squash. Other downward attacks retain a
        // small impact compression without turning every target into a pancake.
        float squash = reaction.heavySmash ? 0.28F : 0.055F;
        float wide = Math.max(0.2F, 1.0F + 0.42F * amount * squash);
        float flat = Math.max(0.2F, 1.0F - 0.46F * amount * squash);
        HitReactionTransform.squash(poses, wide, flat);
    }

    private static BoneDelta delta(int id, float influence) {
        Reaction reaction = REACTIONS.get(id);
        if (reaction == null) return BoneDelta.ZERO;
        float age = (float) ((animationTicks() - reaction.startedAtTicks) / 20.0);
        if (age >= DURATION_SECONDS) { REACTIONS.remove(id); return BoneDelta.ZERO; }
        float progress = age / DURATION_SECONDS;
        float curve = reactionCurve(progress, reaction.mob, BoneRole.BODY);
        float amount = curve * influence * reaction.speed * AMPLITUDE_MULTIPLIER
                * VividMoveClientConfig.hitFeedbackStrength();
        return switch (reaction.type) {
            // A thrust compresses the chest straight backwards with almost no lateral twist.
            case THRUST -> new BoneDelta(0, 0.8F * amount, 5.8F * amount,
                    -32F * amount, 0, 2F * amount);
            // A downward chop folds the target forward and slightly drives it down.
            case SMASH -> new BoneDelta(0, 3.6F * amount, -1.8F * amount,
                    38F * amount, -5F * amount, -3F * amount);
            // An uppercut lifts and opens the torso instead of sharing the chop's pose.
            case UPPERCUT -> new BoneDelta(1.2F * amount, -4.8F * amount, 1.0F * amount,
                    -46F * amount, 10F * amount, 9F * amount);
            case SWEEP_LEFT -> new BoneDelta(-5.8F * amount, 0, -1.5F * amount,
                    7F * amount, -55F * amount, -25F * amount);
            case SWEEP_RIGHT -> new BoneDelta(5.8F * amount, 0, -1.5F * amount,
                    7F * amount, 55F * amount, 25F * amount);
        };
    }

    public static void applyCamera(PoseStack poses, float partialTick) {
        if (!VividMoveClientConfig.hitCameraTilt()
                || VividMoveClientConfig.hitCameraTiltStrength() <= 0.0F) return;
        float cameraScale = Math.clamp(VividMoveClientConfig.hitCameraTiltStrength(), 0.0F, 3.0F);
        CameraReaction reaction = cameraReaction;
        if (reaction != null) {
            float ageTicks = (float) (animationTicks() - reaction.startedAtTicks);
            if (ageTicks >= 6.5F) {
                cameraReaction = null;
            } else if (ageTicks >= 0) {
                float recoil = reaction.blocked ? shieldPulse(ageTicks)
                        : contactPulse(ageTicks, 4.25F) - 0.11F * contactPulse(ageTicks - 4.25F, 2.25F);
                float side = switch (reaction.type) {
                    case SWEEP_LEFT -> -1F; case SWEEP_RIGHT -> 1F; case UPPERCUT -> .35F;
                    case SMASH -> -.30F; case THRUST -> 0F;
                };
                float vertical = switch (reaction.type) {
                    case UPPERCUT -> -1F; case SMASH -> 1F; case THRUST -> -.75F;
                    case SWEEP_LEFT, SWEEP_RIGHT -> .28F;
                };
                float strength = Math.min(1.5F, reaction.strength * .70F) * cameraScale;
                poses.translate(-side * .009F * strength * recoil,
                        -vertical * .010F * strength * recoil, -.017F * strength * recoil);
                poses.mulPose(Axis.YP.rotationDegrees(side * 0.65F * strength * recoil));
                poses.mulPose(Axis.XP.rotationDegrees(vertical * 0.95F * strength * recoil));
                poses.mulPose(Axis.ZP.rotationDegrees(side * 1.05F * strength * recoil));
            }
        }
        applyMaceCameraShake(poses, cameraScale);
        applySpearCameraShake(poses, cameraScale);
        applyBowCameraShake(poses, cameraScale);
    }

    private static void applyMaceCameraShake(PoseStack poses, float cameraScale) {
        float ageTicks = (float) (animationTicks() - maceShakeStartedAtTicks);
        if (ageTicks < 0.0F || ageTicks >= 10.0F) return;
        float remaining = 1.0F - ageTicks / 10.0F;
        float envelope = remaining * remaining;
        float phase = ageTicks * 2.85F;
        float horizontal = (float) Math.sin(phase) * envelope * maceShakeStrength * cameraScale;
        float vertical = (float) Math.cos(phase * 1.37F) * envelope * maceShakeStrength * cameraScale;
        poses.translate(horizontal * 0.006F, vertical * 0.004F,
                -envelope * 0.014F * maceShakeStrength * cameraScale);
        poses.mulPose(Axis.YP.rotationDegrees(horizontal * 0.9F));
        poses.mulPose(Axis.XP.rotationDegrees(vertical * 1.25F));
        poses.mulPose(Axis.ZP.rotationDegrees(-horizontal * 0.65F));
    }

    private static void applySpearCameraShake(PoseStack poses, float cameraScale) {
        float ageTicks = (float) (animationTicks() - spearShakeStartedAtTicks);
        if (ageTicks < 0.0F || ageTicks >= 7.0F) return;
        float remaining = 1.0F - ageTicks / 7.0F;
        float envelope = remaining * remaining;
        float phase = ageTicks * 3.65F;
        float horizontal = (float) Math.sin(phase) * envelope * spearShakeStrength * cameraScale;
        float vertical = (float) Math.sin(phase * 1.43F + 0.8F) * envelope * spearShakeStrength * cameraScale;
        poses.translate(horizontal * 0.0035F, vertical * 0.0025F,
                -envelope * 0.010F * spearShakeStrength * cameraScale);
        poses.mulPose(Axis.YP.rotationDegrees(horizontal * 0.52F));
        poses.mulPose(Axis.XP.rotationDegrees(vertical * 0.72F));
        poses.mulPose(Axis.ZP.rotationDegrees(-horizontal * 0.38F));
    }

    private static void applyBowCameraShake(PoseStack poses, float cameraScale) {
        float ageTicks = (float) (animationTicks() - bowShakeStartedAtTicks);
        if (ageTicks < 0.0F || ageTicks >= 6.0F) return;
        float remaining = 1.0F - ageTicks / 6.0F;
        float envelope = remaining * remaining;
        float phase = ageTicks * 4.15F;
        float horizontal = (float) Math.sin(phase) * envelope * bowShakeStrength * cameraScale;
        float vertical = (float) Math.cos(phase * 1.31F) * envelope * bowShakeStrength * cameraScale;
        poses.translate(horizontal * 0.0022F, vertical * 0.0018F,
                -envelope * 0.007F * bowShakeStrength * cameraScale);
        poses.mulPose(Axis.YP.rotationDegrees(horizontal * 0.32F));
        poses.mulPose(Axis.XP.rotationDegrees(vertical * 0.48F));
        poses.mulPose(Axis.ZP.rotationDegrees(-horizontal * 0.22F));
    }

    private static void apply(ModelPart part, BoneDelta d) {
        part.x += d.px * POSITION_MULTIPLIER;
        part.y += d.py * POSITION_MULTIPLIER;
        part.z += d.pz * POSITION_MULTIPLIER;
        part.xRot += d.rx * DEG_TO_RAD; part.yRot += d.ry * DEG_TO_RAD; part.zRot += d.rz * DEG_TO_RAD;
    }
    private static void undo(ModelPart part, BoneDelta d) {
        part.x -= d.px * POSITION_MULTIPLIER;
        part.y -= d.py * POSITION_MULTIPLIER;
        part.z -= d.pz * POSITION_MULTIPLIER;
        part.xRot -= d.rx * DEG_TO_RAD; part.yRot -= d.ry * DEG_TO_RAD; part.zRot -= d.rz * DEG_TO_RAD;
    }
    private static BoneDelta knockbackDelta(int id, float influence) {
        KnockbackReaction reaction = KNOCKBACK_REACTIONS.get(id);
        if (reaction == null) return BoneDelta.ZERO;
        float age = (float) ((animationTicks() - reaction.startedAtTicks) / 20.0);
        if (age >= KNOCKBACK_DURATION_SECONDS) { KNOCKBACK_REACTIONS.remove(id); return BoneDelta.ZERO; }
        float progress = age / KNOCKBACK_DURATION_SECONDS;
        float curve = reactionCurve(progress, reaction.mob, BoneRole.BODY);
        float amount = curve * influence * knockbackStrength(id, reaction)
                * VividMoveClientConfig.knockbackFeedbackStrength();
        return new BoneDelta(reaction.side * 5.2F * amount, 0, -2.8F * amount,
                21F * amount, reaction.side * 44F * amount, reaction.side * 18F * amount);
    }

    private static BoneDelta knockbackDetail(int id, BoneRole bone) {
        KnockbackReaction reaction = KNOCKBACK_REACTIONS.get(id);
        if (reaction == null) return BoneDelta.ZERO;
        float age = (float) ((animationTicks() - reaction.startedAtTicks) / 20.0);
        if (age < 0.0F || age >= KNOCKBACK_DURATION_SECONDS) return BoneDelta.ZERO;
        float a = reactionCurve(age / KNOCKBACK_DURATION_SECONDS, reaction.mob, bone)
                * knockbackStrength(id, reaction)
                * VividMoveClientConfig.knockbackFeedbackStrength() * boneResponse(bone);
        float side = reaction.side;
        return switch (bone) {
            case BODY -> new BoneDelta(side * .30F * a, .12F * a, .42F * a,
                    7F * a, side * 8F * a, side * 5F * a);
            case HEAD -> new BoneDelta(-side * .24F * a, -.18F * a, -.36F * a,
                    -16F * a, -side * 18F * a, -side * 11F * a);
            case LEFT_ARM -> new BoneDelta(-.48F * a, .28F * a, side * .34F * a,
                    (17F + side * 6F) * a, -side * 24F * a, (-19F - side * 7F) * a);
            case RIGHT_ARM -> new BoneDelta(.44F * a, -.20F * a, -side * .30F * a,
                    (-13F + side * 5F) * a, side * 21F * a, (17F - side * 6F) * a);
            case LEFT_LEG -> new BoneDelta(-.24F * a, -.10F * a, -.28F * a,
                    (-12F - side * 4F) * a, side * 8F * a, -7F * a);
            case RIGHT_LEG -> new BoneDelta(.20F * a, .12F * a, .25F * a,
                    (14F - side * 4F) * a, -side * 9F * a, 8F * a);
        };
    }

    private static BoneDelta detail(int id, BoneRole bone) {
        Reaction reaction = REACTIONS.get(id);
        if (reaction == null) return BoneDelta.ZERO;
        float age = (float) ((animationTicks() - reaction.startedAtTicks) / 20.0);
        if (age < 0.0F || age >= DURATION_SECONDS) return BoneDelta.ZERO;
        float a = reactionCurve(age / DURATION_SECONDS, reaction.mob, bone) * reaction.speed * 0.62F
                * VividMoveClientConfig.hitFeedbackStrength() * boneResponse(bone);
        return switch (reaction.type) {
            case SMASH -> switch (bone) {
                case BODY -> new BoneDelta(0, 1.4F*a, .35F*a, 8F*a, 0, 0);
                case HEAD -> new BoneDelta(0, .65F*a, -.35F*a, 32F*a, -2F*a, 0);
                case LEFT_ARM -> new BoneDelta(-.45F*a, .55F*a, .25F*a, 19F*a, -8F*a, -13F*a);
                case RIGHT_ARM -> new BoneDelta(.35F*a, .30F*a, -.20F*a, 25F*a, 9F*a, 11F*a);
                case LEFT_LEG -> new BoneDelta(-.22F*a, .30F*a, .18F*a, -12F*a, 5F*a, -4F*a);
                case RIGHT_LEG -> new BoneDelta(.18F*a, .12F*a, -.16F*a, -7F*a, -5F*a, 5F*a);
            };
            case THRUST -> switch (bone) {
                case BODY -> new BoneDelta(0, .10F*a, 1.0F*a, -14F*a, 0, 0);
                case HEAD -> new BoneDelta(0, .15F*a, -.55F*a, 29F*a, 0, 0);
                case LEFT_ARM -> new BoneDelta(-.30F*a, -.15F*a, .65F*a, 17F*a, -11F*a, -8F*a);
                case RIGHT_ARM -> new BoneDelta(.24F*a, .18F*a, .85F*a, 12F*a, 13F*a, 7F*a);
                case LEFT_LEG -> new BoneDelta(-.15F*a, 0, -.45F*a, -8F*a, 4F*a, -3F*a);
                case RIGHT_LEG -> new BoneDelta(.12F*a, .08F*a, -.28F*a, -13F*a, -4F*a, 3F*a);
            };
            case UPPERCUT -> limbDetail(bone, a, -1.0F, 1.0F);
            case SWEEP_LEFT -> limbDetail(bone, a, -1.0F, 0.25F);
            case SWEEP_RIGHT -> limbDetail(bone, a, 1.0F, 0.25F);
        };
    }

    private static BoneDelta limbDetail(BoneRole bone, float a, float side, float vertical) {
        return switch (bone) {
            case BODY -> new BoneDelta(side*.35F*a, -vertical*.25F*a, .15F*a,
                    -vertical*7F*a, side*7F*a, side*4F*a);
            case HEAD -> new BoneDelta(-side*.16F*a, vertical*.18F*a, -.20F*a,
                    vertical*13F*a, -side*15F*a, -side*9F*a);
            case LEFT_ARM -> new BoneDelta(-.42F*a, vertical*.32F*a, side*.28F*a,
                    16F*a, -side*13F*a, -18F*a);
            case RIGHT_ARM -> new BoneDelta(.31F*a, -vertical*.18F*a, -side*.34F*a,
                    -11F*a, side*18F*a, 15F*a);
            case LEFT_LEG -> new BoneDelta(-.20F*a, vertical*.14F*a, -.18F*a,
                    -9F*a, side*6F*a, -5F*a);
            case RIGHT_LEG -> new BoneDelta(.16F*a, -vertical*.10F*a, .24F*a,
                    12F*a, -side*7F*a, 6F*a);
        };
    }

    private static float boneResponse(BoneRole bone) {
        return switch (bone) {
            case BODY -> 1.18F;
            case HEAD -> 1.35F;
            case LEFT_ARM, RIGHT_ARM -> 1.75F;
            case LEFT_LEG, RIGHT_LEG -> 1.90F;
        };
    }

    private static BoneDelta add(BoneDelta a, BoneDelta b) {
        return new BoneDelta(a.px+b.px,a.py+b.py,a.pz+b.pz,a.rx+b.rx,a.ry+b.ry,a.rz+b.rz);
    }
    private static BoneDelta combine(BoneDelta c, BoneDelta p, float f) {
        return new BoneDelta(c.px+p.px*f,c.py+p.py*f,c.pz+p.pz*f,c.rx+p.rx*f,c.ry+p.ry*f,c.rz+p.rz*f);
    }
    private static BoneDelta rotationOnly(BoneDelta source, float factor) {
        return new BoneDelta(0, 0, 0, source.rx * factor, source.ry * factor, source.rz * factor);
    }
    private static BoneDelta scaled(BoneDelta source, float positionFactor, float rotationFactor) {
        return new BoneDelta(source.px * positionFactor, source.py * positionFactor, source.pz * positionFactor,
                source.rx * rotationFactor, source.ry * rotationFactor, source.rz * rotationFactor);
    }
    private static BoneDelta counterRotation(BoneDelta source, float factor) {
        return new BoneDelta(0, 0, 0, -source.rx * factor, -source.ry * factor, -source.rz * factor);
    }
    static float contactPulse(float age, float duration) {
        if (age <= 0 || age >= duration) return 0;
        float rise = Math.min(0.85F, duration * 0.24F);
        float x = age < rise ? age / rise : (duration - age) / (duration - rise);
        return x * x * (3 - 2 * x);
    }

    static float shieldPulse(float age) {
        return contactPulse(age, 2.5F) - .22F * contactPulse(age - 2.5F, 2.25F);
    }

    private static float reactionCurve(float progress, boolean mob, BoneRole bone) {
        if (!mob) {
            return contactPulse(progress * 8, 5.2F) - 0.105F * contactPulse(progress * 8 - 5.2F, 2.8F);
        }
        // Let the torso take the hit first. Keep the pose readable through the
        // initial knockback, then let the extremities settle before hurtTime ends.
        float lag = switch (bone) {
            case BODY -> 0;
            case HEAD -> 0.06F;
            case LEFT_ARM, RIGHT_ARM -> 0.10F;
            case LEFT_LEG, RIGHT_LEG -> 0.04F;
        };
        float t = (progress - lag) / (1 - lag);
        if (t <= 0 || t >= 1) return 0;
        if (t >= 0.82F) return -0.08F * contactPulse(t - 0.82F, 0.18F);
        float rise = Math.min(1, t / 0.16F);
        float recovery = Math.min(1, (0.82F - t) / 0.48F);
        float weight = Math.min(rise, recovery);
        return weight * weight * (3 - 2 * weight) * (1 - 0.12F * t);
    }

    public static void tick() {
        clientAnimationTicks++;
        Minecraft client = Minecraft.getInstance();
        if (feedbackLevel != client.level) {
            reset();
            feedbackLevel = client.level;
        }
        if (client.level == null) return;
        PENDING.values().removeIf(hit -> clientAnimationTicks - hit.started > 8
                || client.level.getEntity(hit.target.getId()) != hit.target);
        SHIELDS.entrySet().removeIf(entry -> clientAnimationTicks - entry.getValue().startedAtTicks >= 6
                || client.level.getEntity(entry.getKey()) == null);
        Iterator<Map.Entry<Integer, Reaction>> it = REACTIONS.entrySet().iterator();
        while (it.hasNext()) { var e=it.next(); if (client.level==null || client.level.getEntity(e.getKey())==null
                || (animationTicks()-e.getValue().startedAtTicks)/20.0>=DURATION_SECONDS) it.remove(); }
        KNOCKBACK_REACTIONS.entrySet().removeIf(e -> client.level == null
                || client.level.getEntity(e.getKey()) == null
                || (animationTicks() - e.getValue().startedAtTicks) / 20.0
                >= KNOCKBACK_DURATION_SECONDS);
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof net.minecraft.world.entity.LivingEntity living)) continue;
            Vec3 velocity = living.getDeltaMovement();
            Vec3 previous = PREVIOUS_VELOCITIES.put(entity.getId(), velocity);
            Integer previousHurtTime = PREVIOUS_HURT_TIMES.put(entity.getId(), living.hurtTime);
            // Friction changes velocity on every subsequent hurt tick. Treating
            // each change as a new hit repeatedly restarted the return curve.
            boolean newHurt = living.hurtTime > 0
                    && (previousHurtTime == null || living.hurtTime > previousHurtTime);
            DeathTiltClient.observe(living, previous, newHurt);
            if (!newHurt) continue;
            confirmVanillaHit(client, living);
            Vec3 impulse = previous == null ? Vec3.ZERO : velocity.subtract(previous);
            double speed = impulse.length();
            if (speed < 0.075) {
                // Remote servers often deliver the hurt event and motion update
                // on different client ticks. Do not lose the entire reaction
                // when that happens: derive one deterministic fallback impulse
                // from the damage source and still trigger only once per hurt.
                var source = living.getLastDamageSource();
                Entity attacker = source == null ? null : source.getEntity();
                impulse = attacker == null
                        ? living.getLookAngle().scale(-1.0D)
                        : living.position().subtract(attacker.position());
                impulse = new Vec3(impulse.x, 0.0D, impulse.z);
                if (impulse.lengthSqr() < 1.0E-6D) impulse = new Vec3(0.0D, 0.0D, 1.0D);
                impulse = impulse.normalize().scale(0.24D);
                speed = 0.24D;
            }
            Vec3 right = Vec3.directionFromRotation(0.0F, living.getYRot() + 90.0F);
            float side = (float) Math.signum(impulse.dot(right));
            if (side == 0.0F) side = 0.35F;
            float strength = Math.clamp((float) speed * 2.4F, 0.55F, 1.85F);
            // The weapon supplies the hit direction. Keep only a small velocity
            // follow-through when both notifications describe the same impact.
            KNOCKBACK_REACTIONS.put(entity.getId(), new KnockbackReaction(side, strength, animationTicks(),
                    living instanceof net.minecraft.world.entity.Mob));
        }
        java.util.Set<Integer> present = new java.util.HashSet<>();
        for (Entity entity : client.level.entitiesForRendering()) present.add(entity.getId());
        PREVIOUS_VELOCITIES.keySet().removeIf(id -> !present.contains(id));
        PREVIOUS_HURT_TIMES.keySet().removeIf(id -> !present.contains(id));
    }
    private static float knockbackStrength(int id, KnockbackReaction motion) {
        Reaction hit = REACTIONS.get(id);
        boolean sameImpact = hit != null && Math.abs(motion.startedAtTicks - hit.startedAtTicks) <= 3;
        return motion.strength * (sameImpact ? 0.22F : 0.72F);
    }

    static double animationTicks() {
        Minecraft c=Minecraft.getInstance();
        return clientAnimationTicks + (c.level == null ? 0.0D
                : c.getTimer().getGameTimeDeltaPartialTick(false));
    }
    private record PendingHit(net.minecraft.world.entity.LivingEntity target, VividMoveAnimations.ActiveAttack swing,
                              Vec3 offset, AttackType type, boolean critical, boolean mace, boolean thrust,
                              int hurtTime, long started) {}
    private record Reaction(AttackType type, float speed, double startedAtTicks, boolean heavySmash, boolean mob) {}
    private record KnockbackReaction(float side, float strength, double startedAtTicks, boolean mob) {}
    private record BoneDelta(float px,float py,float pz,float rx,float ry,float rz) {
        private static final BoneDelta ZERO=new BoneDelta(0,0,0,0,0,0);
    }
    private record ShieldReaction(float side, float strength, double startedAtTicks) {}
    private record CameraReaction(AttackType type, float strength, double startedAtTicks, boolean blocked) {}
    private enum BoneRole { BODY, HEAD, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG }
    private record AppliedPose(BoneDelta body, BoneDelta head, BoneDelta leftArm, BoneDelta rightArm,
                               BoneDelta leftLeg, BoneDelta rightLeg) {}
    private record DetectedPose(ModelPart part, BoneDelta delta) {}
}
