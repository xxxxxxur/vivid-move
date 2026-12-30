package com.vividmove.fabric;

import com.vividmove.network.AttackIntentPayload;
import com.vividmove.network.AttackAnimationPayload;
import com.vividmove.network.ChargeStartPayload;
import com.vividmove.data.VividMoveTags;
import com.vividmove.VividMove;
import com.vividmove.combat.AttackType;
import com.vividmove.network.HitFeedbackPayload;
import com.vividmove.network.CombatConfigPayload;
import com.vividmove.network.ServerConfigUpdatePayload;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

public final class VividMoveClientCore {
    private static int heldAttackTicks;
    private static boolean wasAttackHeld;
    private static boolean reportedAnimations;
    private static boolean attackSequenceActive;
    private static AttackType predictedAttackType;
    private static long attackPressedAtNanos;
    private static boolean nextSweepRight;
    private static long nextAttackGameTick;
    private static final java.util.Map<Integer, Boolean> REMOTE_SWINGING = new java.util.HashMap<>();
    private static final java.util.Map<Integer, Boolean> REMOTE_SWEEP_RIGHT = new java.util.HashMap<>();
    private static final java.util.Map<Integer, Object> REMOTE_PLAYER_IDENTITIES = new java.util.HashMap<>();
    private static final java.util.Map<Integer, net.minecraft.world.phys.Vec3> LOCAL_ATTACK_HITS =
            new java.util.HashMap<>();
    private static boolean specialCombatAvailable;
    private static boolean canEditServerConfig;
    private static net.minecraft.client.KeyMapping configKey;
    private static boolean eyeEditorPromptedThisConnection;
    private static NetworkBridge network;
    private static Object eyeSettingsConnection;
    private static com.vividmove.network.EyeSettingsData sentEyeSettings;

    private static boolean cooldownReady(net.minecraft.client.Minecraft client) {
        return client.level != null;
    }

    private static boolean isAnimatedWeapon(net.minecraft.client.Minecraft client) {
        return client.player != null
                && !VividMoveClientConfig.disablesFullBody(client.player.getMainHandItem())
                && !VividMoveClientConfig.disablesFullBody(client.player.getOffhandItem());
    }

    private static boolean isConfiguredWeapon(net.minecraft.world.item.ItemStack stack) {
        // A vanilla server cannot synchronize Vivid Move's datapack tags. Keep a
        // sword fallback so the client-only visual mode still works there.
        return stack.is(VividMoveTags.RANGE_WEAPONS)
                || AnimationRuleSet.matches("sword", stack)
                || AnimationRuleSet.matches("tool", stack)
                || AnimationRuleSet.matches("mace", stack)
                || AnimationRuleSet.matches("trident", stack);
    }

    private static ChargeStartPayload chargeStart(net.minecraft.client.Minecraft client) {
        var player = client.player;
        AttackType type;
        boolean meleeWeapon = AnimationRuleSet.matches("sword", player.getMainHandItem())
                || AnimationRuleSet.matches("tool", player.getMainHandItem())
                || AnimationRuleSet.matches("mace", player.getMainHandItem())
                || AnimationRuleSet.matches("trident", player.getMainHandItem())
                || isSpear(player.getMainHandItem());
        // A punch keeps its narrow gameplay trace across all visual variants.
        if (!meleeWeapon) type = AttackType.THRUST;
        // Falling begins immediately after leaving the ground; fallDistance is too late for short hops.
        else if (!player.onGround() && player.getDeltaMovement().y < 0.0D) type = AttackType.SMASH;
        else if (player.isCrouching()) type = AttackType.UPPERCUT;
        // Read the actual local forward key: server-side zza commonly arrives after the click packet.
        else if (player.isSprinting() && client.options.keyUp.isDown()) type = AttackType.THRUST;
        else {
            nextSweepRight = !nextSweepRight;
            type = nextSweepRight ? AttackType.SWEEP_RIGHT : AttackType.SWEEP_LEFT;
        }
        VividMove.LOGGER.info("Selected client attack type {}", type);
        return new ChargeStartPayload(type);
    }

    public static void rawLeftPressed(net.minecraft.client.Minecraft client) {
        // Minecraft#startAttack routes block clicks straight to mining and
        // executes air/entity attacks before this raw callback.
        wasAttackHeld = true;
    }

    public static void rawLeftReleased(net.minecraft.client.Minecraft client) {
        if (attackSequenceActive) finishAttack(client);
    }

    /** Called from Minecraft#startAttack so very short clicks cannot fall between client ticks. */
    public static boolean beginConfiguredAttack(net.minecraft.client.Minecraft client) {
        if (client.player == null || client.screen != null
                || !isAnimatedWeapon(client) || BetterCombatCompat.controlsAttack(client.player)) {
            return false;
        }
        // A block click belongs to vanilla immediately, including instant
        // breaks, containers and client-only servers. Never put it through a
        // tap/hold delay or start a combat pose above the mining animation.
        if (MiningBlockFeedbackClient.isBlockHit(client.hitResult)) return false;
        if (!isConfiguredWeapon(client.player.getMainHandItem())) {
            playClientOnlyAttack(client);
            return false;
        }
        if (!specialCombatAvailable || !network.canSend(ChargeStartPayload.TYPE)) {
            // Visual-only fallback: let Minecraft execute the untouched vanilla
            // attack while playing the matching animation entirely client-side.
            playClientOnlyAttack(client);
            return false;
        }
        // Consume configured-weapon clicks during the fixed cooldown so vanilla
        // startAttack cannot slip through while the custom controller is gated.
        if (!cooldownReady(client)) return true;
        executeImmediateAttack(client);
        return true;
    }

    public static void initialize(NetworkBridge networkBridge, net.minecraft.client.KeyMapping key) {
        network = networkBridge;
        VividMoveClientConfig.load();
        configKey = key;
        VividMoveAnimations.register();
    }

    public static void handle(AttackAnimationPayload payload) {
        var client = net.minecraft.client.Minecraft.getInstance();
        if (client.level != null && client.level.getEntity(payload.playerId()) instanceof AbstractClientPlayer player) {
            if (BetterCombatCompat.controlsAttack(player)
                    || VividMoveClientConfig.disablesFullBody(player.getMainHandItem())
                    || VividMoveClientConfig.disablesFullBody(player.getOffhandItem())) return;
            if (payload.phase() == AttackAnimationPayload.START) {
                VividMoveAnimations.confirmStart(player, attackClip(player, payload.attackType()), payload.freezeTick(),
                        payload.range(), payload.arcDegrees(), payload.maxTargets());
            } else {
                VividMoveAnimations.release(player);
                if (player == client.player) client.player.resetAttackStrengthTicker();
            }
        }
    }

    public static void handle(HitFeedbackPayload payload) {
        var local = net.minecraft.client.Minecraft.getInstance().player;
        if (local != null && local.getId() == payload.attackerId()) {
            var swing = VividMoveAnimations.localAttack(local);
            if (swing != null && LOCAL_ATTACK_HITS.containsKey(payload.targetId())) {
                swing.confirmVanillaEffects(local, payload.targetId());
            }
        }
        HitFeedbackClient.start(payload.attackerId(), payload.targetId(), payload.attackType());
        if (payload.impactWaveMode() > 0) {
            var client = net.minecraft.client.Minecraft.getInstance();
            if (client.level == null) return;
            var attacker = client.level.getEntity(payload.attackerId());
            var target = client.level.getEntity(payload.targetId());
            if (payload.impactWaveMode() == 3 && attacker == client.player) {
                HitFeedbackClient.startMaceShake();
            }
            net.minecraft.world.phys.Vec3 position = attacker == client.player
                    ? LOCAL_ATTACK_HITS.remove(payload.targetId()) : null;
            if (position == null && target != null) {
                if (attacker != null) {
                    var start = attacker.getEyePosition();
                    position = target.getBoundingBox().inflate(0.08D)
                            .clip(start, start.add(attacker.getLookAngle().scale(8.0D)))
                            .orElse(target.getBoundingBox().getCenter());
                } else {
                    position = target.getBoundingBox().getCenter();
                }
            }
            if (position == null) return;
            var normal = payload.impactWaveMode() >= 2
                    ? new net.minecraft.world.phys.Vec3(0.0D, 1.0D, 0.0D)
                    : attacker != null ? attacker.getLookAngle()
                    : client.player != null ? client.player.getLookAngle()
                    : new net.minecraft.world.phys.Vec3(0.0D, 0.0D, 1.0D);
            ImpactWaveClient.spawn(position, normal,
                    payload.impactWaveMode() == 3 ? 1.15F : 0.72F);
        }
    }

    public static void handle(CombatConfigPayload payload) {
        specialCombatAvailable = payload.enabled();
        canEditServerConfig = payload.canEdit();
    }

    public static boolean serverCombatEnabled() { return specialCombatAvailable; }
    public static boolean canEditServerConfig() { return canEditServerConfig; }

    public static void updateServerCombat(boolean enabled) {
        if (canEditServerConfig && network.canSend(ServerConfigUpdatePayload.TYPE)) {
            network.send(new ServerConfigUpdatePayload(enabled));
        }
    }

    public static void handle(com.vividmove.network.EyeSettingsPayload payload) {
        PlayerEyeSettingsClient.apply(payload);
    }

    public static void tick(net.minecraft.client.Minecraft client) {
            SwordTrailClient.tick(client);
            FreeLookClient.tick();
            AnimationRuleSet.tick(client);
            ElytraFovClient.tick(client);
            while (configKey.consumeClick()) client.setScreen(new EyeConfigScreen(client.screen));
            if (client.player == null) {
                if (eyeSettingsConnection != null) {
                    eyeSettingsConnection = null;
                    sentEyeSettings = null;
                    PlayerEyeSettingsClient.reset();
                    PlayerEyeAnimation.reset();
                }
                specialCombatAvailable = false;
                eyeEditorPromptedThisConnection = false;
                canEditServerConfig = false;
                heldAttackTicks = 0;
                wasAttackHeld = false;
                attackSequenceActive = false;
                attackPressedAtNanos = 0L;
                LOCAL_ATTACK_HITS.clear();
                REMOTE_SWINGING.clear();
                REMOTE_SWEEP_RIGHT.clear();
                REMOTE_PLAYER_IDENTITIES.clear();
                WorldMotionClient.tick(client);
                BloodVisualState.clear();
                CriticalHitCameraStop.reset();
                HitFeedbackClient.reset();
                return;
            }
            Object connection = client.getConnection();
            if (connection != eyeSettingsConnection) {
                eyeSettingsConnection = connection;
                sentEyeSettings = null;
                PlayerEyeSettingsClient.reset();
                PlayerEyeAnimation.reset();
            }
            if (!eyeEditorPromptedThisConnection && client.level != null && client.screen == null
                    && VividMoveClientConfig.shouldOpenEyeEditor()) {
                eyeEditorPromptedThisConnection = true;
                client.setScreen(new EyeConfigScreen(null));
            }
            var currentEyeSettings = PlayerEyeSettingsClient.localData();
            if (!currentEyeSettings.equals(sentEyeSettings)
                    && network.canSend(com.vividmove.network.EyeSettingsUpdatePayload.TYPE)) {
                network.send(new com.vividmove.network.EyeSettingsUpdatePayload(currentEyeSettings));
                sentEyeSettings = currentEyeSettings;
            }
            // Rendering and animation clocks keep advancing behind inventories,
            // chat and configuration screens. Only combat input is suspended.
            if (client.level != null) {
                VividMoveAnimations.tick(client.level.players());
                EntityTeleportAnimation.tick(client);
                SimulatedLegIkClient.tick(client.level.players());
                PlayerEyeAnimation.tick(client.level.players());
                BloodVisualState.tick(client);
                ImpactWaveClient.tick();
                observeVanillaRemoteSwings(client);
            }
            CriticalHitCameraStop.tick();
            HitFeedbackClient.tick();
            MiningBlockFeedbackClient.tick(client);
            WorldMotionClient.tick(client);
            if (client.screen != null) {
                heldAttackTicks = 0;
                wasAttackHeld = false;
                attackSequenceActive = false;
                attackPressedAtNanos = 0L;
                return;
            }
            if (!reportedAnimations) {
                reportedAnimations = true;
                VividMove.LOGGER.info("PAL registered Vivid Move animations: {}",
                        PlayerAnimResources.getModAnimations(VividMove.MOD_ID).keySet());
            }
            boolean held = org.lwjgl.glfw.GLFW.glfwGetMouseButton(
                    client.getWindow().getWindow(), org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT)
                    == org.lwjgl.glfw.GLFW.GLFW_PRESS;
            wasAttackHeld = held;
    }

    /**
     * Vanilla's entity-animation packet updates this swing state on every
     * client. It gives client-only installations a server-independent visual
     * fallback for other players; modded servers can still provide the exact
     * charged animation through AttackAnimationPayload.
     */
    private static void observeVanillaRemoteSwings(net.minecraft.client.Minecraft client) {
        java.util.Set<Integer> present = new java.util.HashSet<>();
        for (var raw : client.level.players()) {
            if (!(raw instanceof AbstractClientPlayer player) || player == client.player) continue;
            int id = player.getId();
            present.add(id);
            if (REMOTE_PLAYER_IDENTITIES.put(id, player) != player) {
                REMOTE_SWINGING.remove(id);
                REMOTE_SWEEP_RIGHT.remove(id);
            }
            boolean swinging = player.swinging;
            boolean wasSwinging = REMOTE_SWINGING.getOrDefault(id, false);
            if (swinging && !wasSwinging && VividMoveAnimations.localAttack(player) == null) {
                net.minecraft.world.InteractionHand hand = player.swingingArm == null
                        ? net.minecraft.world.InteractionHand.MAIN_HAND : player.swingingArm;
                switch (classifyRemoteSwing(player, hand)) {
                    case ATTACK -> {
                        if (BetterCombatCompat.controlsAttack(player)
                                || VividMoveClientConfig.disablesFullBody(player.getMainHandItem())
                                || VividMoveClientConfig.disablesFullBody(player.getOffhandItem())) break;
                        boolean right = !REMOTE_SWEEP_RIGHT.getOrDefault(id, false);
                        REMOTE_SWEEP_RIGHT.put(id, right);
                        predictAnimation(player, selectVisualAttackType(player, right), true);
                    }
                    case MINE -> VividMoveAnimations.startMiningGesture(player);
                    case PLACE -> VividMoveAnimations.startPlaceGesture(player, hand);
                    case OTHER -> { }
                }
            }
            REMOTE_SWINGING.put(id, swinging);
        }
        REMOTE_SWINGING.keySet().removeIf(id -> !present.contains(id));
        REMOTE_SWEEP_RIGHT.keySet().removeIf(id -> !present.contains(id));
        REMOTE_PLAYER_IDENTITIES.keySet().removeIf(id -> !present.contains(id));
    }

    /** Best-effort vanilla-packet interpretation; no Vivid Move server is required. */
    private static RemoteSwingKind classifyRemoteSwing(AbstractClientPlayer player,
                                                        net.minecraft.world.InteractionHand hand) {
        if (player.isUsingItem()) return RemoteSwingKind.OTHER;
        net.minecraft.world.item.ItemStack stack = player.getItemInHand(hand);
        if (stack.getUseAnimation() == net.minecraft.world.item.UseAnim.BLOCK
                || stack.getItem() instanceof net.minecraft.world.item.ProjectileItem
                || AnimationRuleSet.matches("fishing_rod", stack)) {
            return RemoteSwingKind.OTHER;
        }

        double reach = 5.0D;
        net.minecraft.world.phys.Vec3 start = player.getEyePosition();
        net.minecraft.world.phys.Vec3 look = player.getLookAngle();
        net.minecraft.world.phys.Vec3 end = start.add(look.scale(reach));
        net.minecraft.world.phys.HitResult blockHit = player.pick(reach, 1.0F, false);
        double blockDistance = blockHit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                ? start.distanceToSqr(blockHit.getLocation()) : Double.POSITIVE_INFINITY;
        double entityDistance = Double.POSITIVE_INFINITY;
        var search = player.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0D);
        for (net.minecraft.world.entity.Entity candidate : player.level().getEntities(
                player, search, entity -> entity.isPickable() && !entity.isSpectator())) {
            var hit = candidate.getBoundingBox().inflate(0.30D).clip(start, end);
            if (hit.isPresent()) {
                entityDistance = Math.min(entityDistance, start.distanceToSqr(hit.get()));
            }
        }
        if (entityDistance <= blockDistance) return RemoteSwingKind.ATTACK;
        if (blockDistance < Double.POSITIVE_INFINITY) {
            return stack.getItem() instanceof net.minecraft.world.item.BlockItem
                    ? RemoteSwingKind.PLACE : RemoteSwingKind.MINE;
        }
        // Air swings cannot be distinguished further from vanilla state. They
        // are attacks unless the held item already identified a use animation.
        return RemoteSwingKind.ATTACK;
    }

    private enum RemoteSwingKind { ATTACK, MINE, PLACE, OTHER }

    private static AttackType selectVisualAttackType(AbstractClientPlayer player, boolean sweepRight) {
        if (!player.onGround() && player.getDeltaMovement().y < -0.08D) return AttackType.SMASH;
        if (player.isCrouching()) return AttackType.UPPERCUT;
        if (player.isSprinting() && player.getDeltaMovement().horizontalDistanceSqr() > 0.0025D) {
            return AttackType.THRUST;
        }
        return sweepRight ? AttackType.SWEEP_RIGHT : AttackType.SWEEP_LEFT;
    }

    private static void finishAttack(net.minecraft.client.Minecraft client) {
        heldAttackTicks = Math.max(heldAttackTicks, elapsedPressTicks());
        if (client.player == null || !network.canSend(AttackIntentPayload.TYPE)) {
            attackSequenceActive = false;
            heldAttackTicks = 0;
            attackPressedAtNanos = 0L;
            return;
        }
        var active = VividMoveAnimations.localAttack(client.player);
        float rangeMultiplier = active == null ? 1.0F : active.range();
        float range = (float) client.player.entityInteractionRange() * rangeMultiplier;
        float arc = active == null ? 110.0F : active.arcDegrees();
        int maxTargets = active == null ? 8 : active.maxTargets();
        var trace = ClientAttackRaycaster.trace(client, range, arc, maxTargets);
        int[] targets = trace.entityIds();
        LOCAL_ATTACK_HITS.clear();
        for (int index = 0; index < targets.length; index++) {
            int coordinate = index * 3;
            if (coordinate + 2 >= trace.hitPositions().length) break;
            if (client.level.getEntity(targets[index]) instanceof net.minecraft.world.entity.LivingEntity target) {
                HitFeedbackClient.awaitBlock(target, active, predictedAttackType);
            }
            LOCAL_ATTACK_HITS.put(targets[index], new net.minecraft.world.phys.Vec3(
                    trace.hitPositions()[coordinate], trace.hitPositions()[coordinate + 1],
                    trace.hitPositions()[coordinate + 2]));
        }
        VividMove.LOGGER.info("Client attack rays selected {} targets", targets.length);
        float attackStrength = client.player.getAttackStrengthScale(0.5F);
        boolean critical = attackStrength > 0.9F
                && isCriticalAttack(client.player);
        network.send(new AttackIntentPayload(heldAttackTicks, targets, trace.penetrationDepths(),
                attackStrength, critical));
        if (active != null) {
            active.prepareVanillaEffects(critical, attackStrength > 0.9F && client.player.onGround()
                    && !client.player.isSprinting() && client.player.getMainHandItem().is(net.minecraft.tags.ItemTags.SWORDS));
        }
        nextAttackGameTick = client.level == null ? 0L : client.level.getGameTime() + 4L;
        // Release the predicted pose immediately. Server confirmation remains
        // authoritative for the cooldown and gameplay result.
        VividMoveAnimations.release(client.player);
        PunchyCompat.recordAttack(net.minecraft.world.InteractionHand.MAIN_HAND);
        client.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        heldAttackTicks = 0;
        attackSequenceActive = false;
        attackPressedAtNanos = 0L;
    }

    private static void executeImmediateAttack(net.minecraft.client.Minecraft client) {
        if (client.player == null || !cooldownReady(client)) return;
        heldAttackTicks = 0;
        attackPressedAtNanos = 0L;
        attackSequenceActive = true;
        sendPredictedChargeStart(client);
        finishAttack(client);
    }

    private static int elapsedPressTicks() {
        if (attackPressedAtNanos == 0L) return 0;
        long elapsed = Math.max(0L, System.nanoTime() - attackPressedAtNanos);
        return Math.min(200, (int) Math.ceil(elapsed / 50_000_000.0D));
    }

    private static void sendPredictedChargeStart(net.minecraft.client.Minecraft client) {
        ChargeStartPayload payload = chargeStart(client);
        predictedAttackType = payload.attackType();
        predictAnimation(client.player, predictedAttackType, false);
        network.send(payload);
    }

    private static void playClientOnlyAttack(net.minecraft.client.Minecraft client) {
        ChargeStartPayload payload = chargeStart(client);
        predictAnimation(client.player, payload.attackType(), true);
        if (client.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
                && hit.getEntity() instanceof net.minecraft.world.entity.LivingEntity target) {
            var stack = client.player.getMainHandItem();
            boolean critical = client.player.getAttackStrengthScale(0.5F) > 0.9F && isCriticalAttack(client.player);
            boolean mace = AnimationRuleSet.matches("mace", stack) && (client.player.fallDistance > 5.0F
                    || net.minecraft.world.item.MaceItem.canSmashAttack(client.player));
            boolean thrust = isSpear(stack) || payload.attackType() == AttackType.THRUST && isConfiguredWeapon(stack);
            HitFeedbackClient.awaitVanillaHit(target, hit.getLocation(), payload.attackType(), critical, mace, thrust);
        }
    }

    private static void predictAnimation(AbstractClientPlayer player, AttackType type, boolean releaseImmediately) {
        boolean tool = AnimationRuleSet.matches("tool", player.getMainHandItem());
        boolean mace = AnimationRuleSet.matches("mace", player.getMainHandItem());
        boolean trident = AnimationRuleSet.matches("trident", player.getMainHandItem())
                || isSpear(player.getMainHandItem());
        ResourceLocation animation = attackClip(player, type);
        float range;
        float arc;
        int targets;
        switch (type) {
            case THRUST -> { range = 1.2F; arc = 38.0F; targets = 4; }
            case UPPERCUT -> { range = 1.0F; arc = 65.0F; targets = 6; }
            case SMASH -> { range = 1.0F; arc = 100.0F; targets = 10; }
            case SWEEP_RIGHT -> { range = 1.0F; arc = 100.0F; targets = 8; }
            default -> { range = 1.0F; arc = 100.0F; targets = 8; }
        }
        if (mace) {
            range = switch (type) {
                case THRUST -> 1.15F;
                default -> 1.0F;
            };
            arc = switch (type) {
                case THRUST -> 42.0F;
                case UPPERCUT -> 60.0F;
                case SMASH -> 85.0F;
                case SWEEP_LEFT, SWEEP_RIGHT -> 90.0F;
            };
            targets = type == AttackType.SMASH ? 8 : 6;
        }
        else if (trident) {
            range = switch (type) {
                case SMASH -> 1.2F;
                case SWEEP_LEFT, SWEEP_RIGHT -> 1.1F;
                default -> 1.0F;
            };
            arc = switch (type) {
                case THRUST -> 100.0F;
                case UPPERCUT -> 65.0F;
                case SMASH -> 28.0F;
                case SWEEP_LEFT, SWEEP_RIGHT -> 85.0F;
            };
            targets = switch (type) {
                case SMASH -> 3;
                case THRUST -> 8;
                default -> 7;
            };
        }
        else if (tool) {
            arc = switch (type) {
                case THRUST -> 45.0F;
                case UPPERCUT -> 60.0F;
                case SMASH -> 90.0F;
                case SWEEP_LEFT, SWEEP_RIGHT -> 90.0F;
            };
        }
        arc = com.vividmove.combat.CombatEnchantments.effectiveArc(player.getMainHandItem(), arc);
        VividMoveAnimations.start(player, animation, 1, range, arc, targets);
        if (releaseImmediately) VividMoveAnimations.release(player);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, path);
    }

    private static ResourceLocation animationRule(String key, ResourceLocation fallback) {
        return AnimationRuleSet.animation(key, fallback);
    }

    private static boolean isSpear(net.minecraft.world.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return "minecraft".equals(id.getNamespace()) && id.getPath().endsWith("_spear");
    }

    private static ResourceLocation attackClip(AbstractClientPlayer player, AttackType type) {
        var stack = player.getMainHandItem();
        boolean mace = AnimationRuleSet.matches("mace", stack);
        boolean trident = AnimationRuleSet.matches("trident", stack) || isSpear(stack);
        boolean tool = AnimationRuleSet.matches("tool", stack);
        boolean sword = AnimationRuleSet.matches("sword", stack);
        if (!mace && !trident && !tool && !sword) return animationRule("attack_hand", id("punch"));
        String family = mace ? "mace" : trident ? "trident" : tool ? "tool" : "sword";
        String suffix = attackSuffix(type);
        String key = "attack_" + family + "_" + suffix;
        String prefix = switch (family) {
            case "sword" -> "";
            case "tool" -> "axe_";
            default -> family + "_";
        };
        if (trident && type == AttackType.SMASH) suffix = "samsh"; // Original trident asset spelling.
        ResourceLocation base = animationRule(key, id(prefix + suffix));
        if (!"tool".equals(family)) return base;
        // Old resource packs with one shared tool family still resolve to that family.
        for (String kind : TOOL_FAMILIES) {
            if (!AnimationRuleSet.matches(kind, stack)) continue;
            ResourceLocation selected = animationRule("attack_" + kind + "_" + suffix, base);
            return PlayerAnimResources.getAnimation(selected) != null ? selected : base;
        }
        return base;
    }

    private static final String[] TOOL_FAMILIES = {"pickaxe", "shovel", "hoe"};

    private static String attackSuffix(AttackType type) {
        return switch (type) {
            case THRUST -> "thrust";
            case UPPERCUT -> "upper";
            case SMASH -> "smash";
            case SWEEP_RIGHT -> "slash_2";
            case SWEEP_LEFT -> "slash_1";
        };
    }

    private static boolean isCriticalAttack(net.minecraft.client.player.LocalPlayer player) {
        return !player.onGround() && player.getDeltaMovement().y < 0.0D
                && !player.onClimbable() && !player.isInWater()
                && !player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
                && !player.isPassenger() && !player.isSprinting();
    }

    public interface NetworkBridge {
        boolean canSend(CustomPacketPayload.Type<?> type);
        void send(CustomPacketPayload payload);
    }
}
