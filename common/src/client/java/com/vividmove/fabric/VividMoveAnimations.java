package com.vividmove.fabric;

import com.vividmove.VividMove;
import com.vividmove.fabric.GroundFooting.Step;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.IAnimation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.SpeedModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.bones.AdvancedPlayerAnimBone;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.easing.EasingType;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.LadderBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zigythebird.playeranim.util.RenderUtil;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.HashMap;
import java.util.Map;

public final class VividMoveAnimations {
    private static final int ATTACK_FADE_IN_TICKS = 2;
    private static final int CHAIN_ATTACK_FADE_IN_TICKS = 2;
    private static final int RETURN_CUT_WINDOW_TICKS = 12;
    private static final int SLASH_RECOVERY_TICKS = 4;
    private static final int ATTACK_FADE_OUT_TICKS = 8;
    // The shortest tool clips can advance from more than one tick remaining to
    // STOPPED in one controller update. Begin their recovery with a little
    // more live source left so PAL always has an authored axe pose to snapshot.
    private static final float ATTACK_FADE_SOURCE_LEAD_TICKS = 1.5F;
    private static final float TOOL_ATTACK_FADE_SOURCE_LEAD_TICKS = 2.5F;
    private static final int BOW_RELEASE_FADE_OUT_TICKS = 3;
    private static final EasingType TRANSITION_EASING = EasingType.EASE_IN_OUT_SINE;
    private static final int MOVEMENT_FADE_TICKS = 6;
    // Only item-specific run overlays use this slower replacement. In particular,
    // let the eight-tick landing blend settle before the item pose takes over.
    private static final int ITEM_RUN_FADE_TICKS = 12;
    private static final int SPRINT_FADE_OUT_EXTRA_TICKS = 1;
    // Stopping should feel immediate. Direction changes retain the longer
    // six-tick blend, but carrying a walk/run pose that long after the player
    // has stopped reads as input latency.
    private static final int MOVEMENT_STOP_FADE_TICKS = 4;
    private static final int CROUCH_TRANSITION_TICKS = 5;
    private static final int RUN_INERTIA_HOLD_TICKS = 8;
    private static final int GROUND_AIR_FADE_TICKS = 2;
    private static final int STEP_DOWN_AIR_FADE_TICKS = 6;
    private static final int RUN_AIR_FADE_TICKS = 7;
    private static final int RUN_JUMP_LEG_REBOUND_TICKS = 5;
    private static final int RUN_JUMP_LEG_SPREAD_IN_TICKS = 3;
    private static final int RUN_JUMP_LEG_SPREAD_OUT_TICKS = 4;
    private static final float RUN_JUMP_LEG_DROP_PIXELS = 1.35F;
    private static final int AIR_GROUND_FADE_TICKS = 3;
    private static final int SWIM_FADE_TICKS = 15;
    // Every locomotion replacement gets one more tick to hand its displayed
    // pose to the destination clip. Keep this separate from renderer/body
    // ownership fades, which are not movement-animation transfers.
    private static final int MOVEMENT_TRANSFER_EXTRA_TICKS = 1;
    private static final int AMBIENT_IDLE_FADE_OUT_TICKS = 8;
    // jump is 5 ticks long. Start its 2-tick crossfade while the source clip is
    // still active instead of waiting for PAL to reach its stopped frame.
    private static final int TAKEOFF_SOURCE_TICKS = 3;
    // Sneaking and the vanilla use-item slowdown can combine to leave only
    // about 0.006 blocks/tick of horizontal motion. Ground locomotion needs a
    // smaller hysteresis window than swimming/airborne direction detection.
    private static final double GROUND_MOVEMENT_START_SPEED = 0.004D;
    private static final double GROUND_MOVEMENT_STOP_SPEED = 0.0015D;
    private static final double MOVEMENT_STOP_SPEED = 0.008D;
    // A gentle descent around the jump apex still reads as the rising pose.
    // Hysteresis prevents packet interpolation noise from flipping the clip.
    private static final double AIR_DOWN_ENTER_SPEED = -0.08D;
    private static final double AIR_DOWN_EXIT_SPEED = -0.045D;
    private static final int AIR_DOWN_DELAY_TICKS = 2;
    private static final float MOVING_BODY_FOLLOW = 0.50F;
    // One-pole view following avoids imposing an artificial maximum turn
    // speed. Idle deliberately trails the view longer, while locomotion keeps
    // the existing response so fast movement and aiming remain responsive.
    private static final float HEAD_ROTATION_DELAY_SECONDS = 0.10F;
    private static final float HEAD_ROTATION_FOLLOW = 1.0F - (float) Math.exp(
            -0.05F / HEAD_ROTATION_DELAY_SECONDS);
    private static final float IDLE_HEAD_ROTATION_DELAY_SECONDS = 0.20F;
    private static final float IDLE_HEAD_ROTATION_FOLLOW = 1.0F - (float) Math.exp(
            -0.05F / IDLE_HEAD_ROTATION_DELAY_SECONDS);
    private static final float MAX_HEAD_FORWARD_DEGREES = 65.0F;
    private static final float MAX_HEAD_BACKWARD_DEGREES = -55.0F;
    private static final float HEAD_EYE_DOWN_START_DEGREES = 38.0F;
    private static final float HEAD_EYE_UP_START_DEGREES = -32.0F;
    private static final float AIM_HEAD_FORWARD_DEGREES = 32.0F;
    private static final float AIM_HEAD_BACKWARD_DEGREES = -32.0F;
    // Keep a restrained aiming cant without the exaggerated 40-degree roll.
    private static final float AIM_HEAD_ROLL_DEGREES = 8.0F;
    private static final float LEG_YAW_MAX_SPEED = 3.5F;
    private static final float MAX_AIR_PITCH_DEGREES = 24.0F;
    private static final float MAX_AIR_ROLL_DEGREES = 18.0F;
    private static final float MAX_AIR_TILT_CHANGE_PER_TICK = 5.0F;
    private static final float AIR_TILT_SMOOTHING = 0.30F;
    private static final int LANDING_EFFECT_TICKS = 8;
    private static final int ELYTRA_LANDING_FADE_OUT_TICKS = 4;
    // Keep the original timing for both the hand flick and item-bone motion.
    private static final int ITEM_SWITCH_TICKS = 6;
    // ParCool takes ownership of the authored pose abruptly. Keep Vivid Move's
    // outgoing contribution alive briefly so the handoff reads as a blend
    // instead of a one-frame pose cut, then restore it a little faster.
    private static final int PARCOOL_FADE_OUT_TICKS = 8;
    private static final int PARCOOL_FADE_IN_TICKS = 6;
    private static final double TELEPORT_DISTANCE_SQR = 16.0D;
    private static final float MAX_LANDING_COMPRESSION_PIXELS = 3.4F;
    // Ground clips use measured travel. Water still uses the post-friction velocity sample.
    private static final float NORMAL_WATER_SPEED = 0.12F;
    private static final ResourceLocation CONTROLLER = ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "combat");
    private static final ResourceLocation MOVEMENT_CONTROLLER = ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "movement");
    private static final ResourceLocation ELYTRA_LANDING_CONTROLLER = ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "elytra_landing");
    private static final ResourceLocation ACTION_CONTROLLER = ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "action_overlay");
    private static final ResourceLocation CROSSBOW_HOLD_CONTROLLER = ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "crossbow_hold_overlay");
    private static final ResourceLocation TORCH_HOLD_CONTROLLER = ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "torch_hold_overlay");
    private static final ResourceLocation TORCH_RUN_CONTROLLER = ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "torch_run_overlay");
    // Vivid Move is a base animation set, not an exclusive animation owner.
    // Keep every layer below the conventional non-negative priority range so
    // animations registered by other mods naturally compose on top. The gaps
    // preserve Vivid Move's own locomotion < hold < action < combat ordering.
    private static final int MOVEMENT_PRIORITY = -10_000;
    private static final int ELYTRA_LANDING_PRIORITY = -9_850;
    private static final int TORCH_HOLD_PRIORITY = -9_750;
    private static final int TORCH_RUN_PRIORITY = -9_725;
    private static final int CROSSBOW_HOLD_PRIORITY = -9_700;
    private static final int ACTION_PRIORITY = -9_500;
    private static final int COMBAT_PRIORITY = -9_000;
    private static ResourceLocation NEUTRAL = id("neutral");
    private static final ResourceLocation SIMPLE_ATTACK = id("simple_attack");
    private static ResourceLocation WALK = id("walk"), WALK_BACK = id("walk_back"), WALK_LEFT = id("walk_left"), WALK_RIGHT = id("walk_right");
    private static ResourceLocation RUN = id("run"), RUN_2 = id("run2"), IDLE = id("idle");
    private static ResourceLocation CRAWL = id("crawl"), LADDER = id("ladder");
    private static ResourceLocation SLASH_LEFT = id("slash_1"), SLASH_RIGHT = id("slash_2");
    private static ResourceLocation JUMP = id("jump"), JUMP_FRONT = id("jump_front"), JUMP_LEFT = id("jump_left"), JUMP_RIGHT = id("jump_right"), JUMP_BACK = id("jump_back");
    private static ResourceLocation JUMP_UP = id("jump_up"), JUMP_DOWN = id("jump_down"), JUMP_FRONT_DOWN = id("jump_front_down"), JUMP_LEFT_DOWN = id("jump_left_down"), JUMP_RIGHT_DOWN = id("jump_right_down"), JUMP_BACK_DOWN = id("jump_back_down");
    private static ResourceLocation BOW_QUICK_RELEASE = id("bow_quick_release");
    private static ResourceLocation BLOCK_PRESS = id("block_press"), BLOCK_PULL = id("block_pull"),
            BLOCK_OPEN = id("block_open");
    private static ResourceLocation BOW = id("bow"), BOW_RELEASE = id("bow_relase"),
            CROSS_BOW = id("cross_bow"), CROSSBOW_HOLD = id("crossbow_hold"), CROSSBOW_SHOOT = id("crossbow_shoot");
    private static ResourceLocation SCOPE=id("scope"), HORN=id("horn"), FISHING_USE=id("fishingrod_use"), FISHING_STAY=id("fishingrod_stay"), FISHING_PULL=id("fishingrod_pull");
    private static ResourceLocation SHIELD=id("shield"), THROW=id("throw"),
            TRIDENT_HOLD=id("trident_hold"), TRIDENT_THROW=id("trident_throw"),
            SPEAR=id("spear"), SPEAR_ELEYTRA=id("spear_eleytra"),
            EAT=id("eat"), DRINK=id("drink"), DRAW_SWORD=id("draw_sword"),
            DRAW_SWORD_2=id("draw_sword2"), DRAW_TOOL=id("draw_tool"),
            DRAW_TOOL_2=id("draw_tool2"), DRAW_BOW=id("draw_bow"),
            DRAW_TRIDENT=id("draw_trident"), WEAR=id("wear"),
            DROP=id("drop");
    private static ResourceLocation SIT=id("sit"), BOAT_SIT=id("boat"), BOAT_ROLL=id("boat_roll"),
            MINECART_SIT=id("minecart"), RIDE=id("ride"),
            SPRINT_TOOLS=id("sword_and_tools"), SPRINT_CROSSBOW=id("crossbow"),
            SPRINT_TORCH=id("torch"), SPRINT_TORCH_LEFT=id("torch_left"),
            TORCH_HOLD=id("torch_hold");
    private static ResourceLocation SWIM_FORWARD=id("swin_forward"), SWIM_BACK=id("swin_backward"), SWIM_LEFT=id("swin_left"), SWIM_RIGHT=id("swin_right"), SWIM_SPRINT=id("sprint"), FLOAT=id("float"), FLOAT_UP=id("float_up");
    private static ResourceLocation ELEYTRA=id("eleytra"), ELYTRA_LANDING=id("landing"),
            MINE=id("mine"), HAND_MINE=id("hand"), PLACE=id("place");
    private static ResourceLocation IDLE_HAND=id("idle_hand"), IDLE_ITEM=id("idle_item"),
            IDLE_SWORD_TOOLS=id("idle_sword_and_tools");
    private static final String[] MOVEMENT_POSE_BONES = {
            "body", "right_arm", "left_arm", "right_leg", "left_leg", "item"
    };
    private static final String[] COMBAT_POSE_BONES = {
            "body", "head", "right_arm", "left_arm", "right_leg", "left_leg", "item"
    };
    private static final Map<Integer, ActiveAttack> ACTIVE = new HashMap<>();
    private static final Map<Integer, MovementState> MOVEMENT = new HashMap<>();
    private static long clientTick;

    private VividMoveAnimations() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, path);
    }

    // Match the passing pose and the end of follow-through in the default pack.
    // Gameplay hit detection and charge timing are independent of this visual clock.
    private enum StrikeTiming {
        PUNCH(2, 3.2F, 5.6F, 0.68F),
        CUT(2.5F, 4.4F, 7.6F, 1),
        SWEEP(2.5F, 7, 17, 1.08F),
        HEAVY(3.2F, 5.6F, 9.8F, 1.12F),
        CUSTOM(3.1F, Float.POSITIVE_INFINITY, 0, 0);

        final float contactTick;
        final float returnTick;
        final float guardTick;
        final float stepSize;

        StrikeTiming(float contactTick, float returnTick, float guardTick, float stepSize) {
            this.contactTick = contactTick;
            this.returnTick = returnTick;
            this.guardTick = guardTick;
            this.stepSize = stepSize;
        }

        static StrikeTiming forClip(ResourceLocation animation) {
            if (!VividMove.MOD_ID.equals(animation.getNamespace())) return CUSTOM;
            String path = animation.getPath();
            if (path.equals("slash_1") || path.equals("slash_2")
                    || path.equals("sword_chain_slash_1") || path.equals("sword_chain_slash_2")) return SWEEP;
            if (path.equals("punch") || path.startsWith("punch_")) return PUNCH;
            if (path.startsWith("axe_") || path.startsWith("pickaxe_") || path.startsWith("mace_")) return HEAVY;
            if (isSwordSweep(animation) || path.equals("upper") || path.equals("smash") || path.equals("thrust")
                    || path.startsWith("shovel_") || path.startsWith("hoe_") || path.startsWith("trident_")) return CUT;
            return CUSTOM;
        }
    }

    private static int attackFadeInTicks(ResourceLocation animation, boolean chained) {
        if (chained) return CHAIN_ATTACK_FADE_IN_TICKS;
        // The wind-up is part of the clip; a long crossfade would hide it.
        int baseTicks = 1;
        if (StrikeTiming.forClip(animation) == StrikeTiming.CUSTOM && !isSwordSweep(animation)) {
            baseTicks = animation.getPath().endsWith("upper") ? 4 : ATTACK_FADE_IN_TICKS;
        }
        return baseTicks + VividMoveClientConfig.animationFadeInExtraTicks();
    }

    private static boolean isSwordSweep(ResourceLocation animation) {
        if (SLASH_LEFT.equals(animation) || SLASH_RIGHT.equals(animation)) return true;
        return animation != null && animation.getPath().startsWith("sword_")
                && animation.getPath().contains("_slash_");
    }

    static float chainedAttackIncomingWeight(float elapsedTicks) {
        return sineEase(net.minecraft.util.Mth.clamp(
                elapsedTicks / CHAIN_ATTACK_FADE_IN_TICKS, 0.0F, 1.0F));
    }

    static boolean chainTrailDelayActive(boolean chained, int ageTicks) {
        return chained && ageTicks < CHAIN_ATTACK_FADE_IN_TICKS;
    }

    static float attackFadeSourceLeadTicks(ResourceLocation animation) {
        if (animation == null) return ATTACK_FADE_SOURCE_LEAD_TICKS;
        String path = animation.getPath();
        boolean tool = path.startsWith("axe_") || path.startsWith("pickaxe_")
                || path.startsWith("shovel_") || path.startsWith("hoe_");
        return tool ? TOOL_ATTACK_FADE_SOURCE_LEAD_TICKS : ATTACK_FADE_SOURCE_LEAD_TICKS;
    }

    private static int actionFadeOutTicks(int baseTicks) {
        return baseTicks + VividMoveClientConfig.animationFadeOutExtraTicks();
    }

    private static int actionFadeInTicks(int baseTicks) {
        return baseTicks + VividMoveClientConfig.animationFadeInExtraTicks();
    }

    /** Happy Ghasts were added after 1.21.1, so use the registry id cross-version. */
    private static boolean isHappyGhast(net.minecraft.world.entity.Entity vehicle) {
        if (vehicle == null) return false;
        ResourceLocation type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .getKey(vehicle.getType());
        return type != null && "minecraft".equals(type.getNamespace())
                && "happy_ghast".equals(type.getPath());
    }

    static void applyAnimationMappings(Map<String, ResourceLocation> names) {
        NEUTRAL = names.getOrDefault("neutral", NEUTRAL);
        IDLE = names.getOrDefault("idle", IDLE);
        WALK = names.getOrDefault("walk_forward", WALK); WALK_BACK = names.getOrDefault("walk_backward", WALK_BACK);
        WALK_LEFT = names.getOrDefault("walk_left", WALK_LEFT); WALK_RIGHT = names.getOrDefault("walk_right", WALK_RIGHT);
        CRAWL = n(names, "crawl", CRAWL);
        LADDER = n(names, "ladder", LADDER);
        SLASH_LEFT = n(names, "attack_sword_slash_1", SLASH_LEFT);
        SLASH_RIGHT = n(names, "attack_sword_slash_2", SLASH_RIGHT);
        RUN = names.getOrDefault("run", RUN);
        RUN_2 = names.getOrDefault("run_2", RUN_2);
        BOW_QUICK_RELEASE = n(names, "bow_quick_release", BOW_QUICK_RELEASE);
        BLOCK_PRESS = n(names, "block_press", BLOCK_PRESS);
        BLOCK_PULL = n(names, "block_pull", BLOCK_PULL);
        BLOCK_OPEN = n(names, "block_open", BLOCK_OPEN);
        BOW = names.getOrDefault("bow", BOW);
        BOW_RELEASE = names.getOrDefault("bow_release", BOW_RELEASE);
        CROSS_BOW = names.getOrDefault("crossbow_load", CROSS_BOW);
        CROSSBOW_HOLD = names.getOrDefault("crossbow_hold", CROSSBOW_HOLD);
        CROSSBOW_SHOOT = names.getOrDefault("crossbow_shoot", CROSSBOW_SHOOT);
        SCOPE=n(names,"scope",SCOPE); HORN=n(names,"horn",HORN);
        FISHING_USE=n(names,"fishingrod_use",FISHING_USE); FISHING_STAY=n(names,"fishingrod_stay",FISHING_STAY); FISHING_PULL=n(names,"fishingrod_pull",FISHING_PULL);
        JUMP=n(names,"jump",JUMP); JUMP_FRONT=n(names,"jump_forward",JUMP_FRONT); JUMP_BACK=n(names,"jump_backward",JUMP_BACK);
        JUMP_LEFT=n(names,"jump_left",JUMP_LEFT); JUMP_RIGHT=n(names,"jump_right",JUMP_RIGHT); JUMP_UP=n(names,"jump_up",JUMP_UP); JUMP_DOWN=n(names,"jump_down",JUMP_DOWN);
        JUMP_FRONT_DOWN=n(names,"jump_forward_down",JUMP_FRONT_DOWN); JUMP_BACK_DOWN=n(names,"jump_backward_down",JUMP_BACK_DOWN);
        JUMP_LEFT_DOWN=n(names,"jump_left_down",JUMP_LEFT_DOWN); JUMP_RIGHT_DOWN=n(names,"jump_right_down",JUMP_RIGHT_DOWN);
        SHIELD=n(names,"shield",SHIELD); THROW=n(names,"throw",THROW);
        TRIDENT_HOLD=n(names,"trident_hold",TRIDENT_HOLD);
        TRIDENT_THROW=n(names,"trident_throw",TRIDENT_THROW);
        SPEAR=n(names,"spear",SPEAR);
        SPEAR_ELEYTRA=n(names,"spear_eleytra",SPEAR_ELEYTRA);
        EAT=n(names,"eat",EAT); DRINK=n(names,"drink",DRINK);
        DRAW_SWORD=n(names,"draw_sword",DRAW_SWORD);
        DRAW_SWORD_2=n(names,"draw_sword_2",DRAW_SWORD_2);
        DRAW_TOOL=n(names,"draw_tool",DRAW_TOOL);
        DRAW_TOOL_2=n(names,"draw_tool_2",DRAW_TOOL_2);
        DRAW_BOW=n(names,"draw_bow",DRAW_BOW);
        DRAW_TRIDENT=n(names,"draw_trident",DRAW_TRIDENT);
        WEAR=n(names,"wear",WEAR);
        DROP=n(names,"drop",DROP);
        SIT=n(names,"sit",SIT); BOAT_SIT=n(names,"boat",BOAT_SIT); MINECART_SIT=n(names,"minecart",MINECART_SIT); RIDE=n(names,"ride",RIDE);
        BOAT_ROLL=n(names,"boat_roll",BOAT_ROLL);
        SPRINT_TOOLS=n(names,"sprint_overlay",SPRINT_TOOLS);
        SPRINT_CROSSBOW=n(names,"sprint_crossbow",SPRINT_CROSSBOW);
        SPRINT_TORCH=n(names,"sprint_torch",SPRINT_TORCH);
        SPRINT_TORCH_LEFT=n(names,"sprint_torch_left",SPRINT_TORCH_LEFT);
        TORCH_HOLD=n(names,"torch_hold",TORCH_HOLD);
        SWIM_FORWARD=n(names,"swim_forward",SWIM_FORWARD); SWIM_BACK=n(names,"swim_backward",SWIM_BACK);
        SWIM_LEFT=n(names,"swim_left",SWIM_LEFT); SWIM_RIGHT=n(names,"swim_right",SWIM_RIGHT); SWIM_SPRINT=n(names,"swim_sprint",SWIM_SPRINT);
        FLOAT=n(names,"float",FLOAT); FLOAT_UP=n(names,"float_up",FLOAT_UP); ELEYTRA=n(names,"elytra",ELEYTRA);
        ELYTRA_LANDING=n(names,"elytra_landing",ELYTRA_LANDING);
        MINE=n(names,"mine_tool",MINE); HAND_MINE=n(names,"mine_hand",HAND_MINE); PLACE=n(names,"place",PLACE);
        IDLE_HAND=n(names,"idle_hand",IDLE_HAND); IDLE_ITEM=n(names,"idle_item",IDLE_ITEM);
        IDLE_SWORD_TOOLS=n(names,"idle_sword_and_tools",IDLE_SWORD_TOOLS);
    }

    private static ResourceLocation n(Map<String, ResourceLocation> names, String key, ResourceLocation fallback) {
        return names.getOrDefault(key, fallback);
    }

    /** Entity ids are reused after respawn, dimension changes and reconnects. */
    private static MovementState stateFor(AbstractClientPlayer player) {
        int id = player.getId();
        MovementState state = MOVEMENT.get(id);
        if (state == null || state.playerIdentity != player) {
            // A combat entry belongs to the old PAL controller as well.
            ACTIVE.remove(id);
            state = new MovementState();
            state.playerIdentity = player;
            MOVEMENT.put(id, state);
        }
        return state;
    }

    private static boolean isMiningClip(ResourceLocation animation) {
        return MINE.equals(animation) || HAND_MINE.equals(animation);
    }

    static boolean miningImpact(AbstractClientPlayer player) {
        MovementState state = MOVEMENT.get(player.getId());
        return state != null && isMiningClip(state.actionAnimation) && state.mineCycle.crossesTick(3.0F);
    }

    public static void startMiningGesture(AbstractClientPlayer player) {
        MovementState state = stateFor(player);
        var clip = PlayerAnimResources.getAnimation(isTool(player.getMainHandItem()) ? MINE : HAND_MINE);
        state.mineGestureTicks = clip == null ? 12 : Math.max(1, (int) Math.ceil(clip.length()));
        state.mineRevision++;
    }

    public static void startBlockBrokenGesture(AbstractClientPlayer player) {
        MovementState state = stateFor(player);
        // A broken block no longer holds the tool back.
        state.miningResistance = .23F;
        // Keep an already-running mine loop alive through the block break, but
        // do not revise/retrigger it. Only an instant break (or another break
        // reached while no mining clip is active) gets one supplemental play.
        if (isMiningClip(state.actionAnimation)) {
            // Finish the current stroke without starting a second one after the block is gone.
            state.blockBrokenGestureTicks = state.mineCycle.remainingTicks();
            return;
        }
        startMiningGesture(player);
        state.blockBrokenGestureTicks = state.mineGestureTicks;
    }

    public static void startDropGesture(AbstractClientPlayer player) {
        MovementState state = stateFor(player);
        state.dropTicks = animationFadeStartTicks(DROP, 4);
        state.dropRevision++;
        state.actionHand = net.minecraft.world.InteractionHand.MAIN_HAND;
    }

    public static void startTeleportEffect(AbstractClientPlayer player) {
        if (!VividMoveClientConfig.teleportEffects()
                || VividMoveClientConfig.teleportEffectsStrength() <= 0.0F) return;
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null || !state.positionInitialized || state.levelIdentity != player.level()) return;
        double dx = player.getX() - state.lastX;
        double dy = player.getY() - state.lastY;
        double dz = player.getZ() - state.lastZ;
        double minimumDistance = VividMoveClientConfig.playerTeleportMinimumDistance();
        if (dx * dx + dy * dy + dz * dz < minimumDistance * minimumDistance) return;
        state.teleportTicks = EntityTeleportAnimation.DURATION_TICKS;
        state.lastX = player.getX();
        state.lastY = player.getY();
        state.lastZ = player.getZ();
        ImpactWaveClient.spawn(new net.minecraft.world.phys.Vec3(
                        player.getX(), player.getY() + player.getBbHeight() * 0.5D, player.getZ()),
                new net.minecraft.world.phys.Vec3(0.0D, 1.0D, 0.0D),
                Math.max(1.0F, VividMoveClientConfig.teleportEffectsStrength()),
                0.16F * Math.min(1.0F, VividMoveClientConfig.teleportEffectsStrength()));
    }

    public static void startPlaceGesture(AbstractClientPlayer player,
                                         net.minecraft.world.InteractionHand hand) {
        startBlockGesture(player, hand, PLACE, null);
    }

    public static void startBlockInteraction(AbstractClientPlayer player,
                                             net.minecraft.world.InteractionHand hand,
                                             net.minecraft.world.phys.BlockHitResult hit,
                                             net.minecraft.world.level.block.state.BlockState before,
                                             net.minecraft.world.item.ItemStack usedStack) {
        if (player.isUsingItem() || before == null) return;
        var block = before.getBlock();
        boolean placing = usedStack.getItem() instanceof net.minecraft.world.item.BlockItem;
        ResourceLocation gesture;
        if (placing && player.isSecondaryUseActive()) {
            gesture = PLACE;
        } else if (block instanceof net.minecraft.world.level.block.ButtonBlock) {
            gesture = BLOCK_PRESS;
        } else if (block instanceof net.minecraft.world.level.block.LeverBlock
                || block instanceof net.minecraft.world.level.block.DoorBlock
                || block instanceof net.minecraft.world.level.block.TrapDoorBlock
                || block instanceof net.minecraft.world.level.block.FenceGateBlock) {
            gesture = BLOCK_PULL;
        } else if (before.getMenuProvider(player.level(), hit.getBlockPos()) != null) {
            gesture = BLOCK_OPEN;
        } else if (AnimationRuleSet.matches("fishing_rod", usedStack)
                || usedStack.getItem() instanceof net.minecraft.world.item.ProjectileItem
                || usedStack.is(net.minecraft.world.item.Items.FIREWORK_ROCKET) && player.isFallFlying()) {
            startSuccessfulUseGesture(player, hand, usedStack, false);
            return;
        } else {
            gesture = placing ? PLACE : BLOCK_PRESS;
        }
        startBlockGesture(player, hand, gesture, hit.getLocation());
    }

    private static boolean isBlockGesture(ResourceLocation animation) {
        return PLACE.equals(animation) || BLOCK_PRESS.equals(animation)
                || BLOCK_PULL.equals(animation) || BLOCK_OPEN.equals(animation);
    }

    private static void startBlockGesture(AbstractClientPlayer player, net.minecraft.world.InteractionHand hand,
                                          ResourceLocation gesture, net.minecraft.world.phys.Vec3 target) {
        MovementState state = stateFor(player);
        if (PlayerAnimResources.getAnimation(gesture) == null) gesture = PLACE;
        state.placeAnimation = gesture;
        state.placeHand = hand;
        state.placeTarget = target;
        state.placeTicks = Math.max(3, animationFadeStartTicks(gesture, 7));
        state.placeRevision++;
        state.bowReleaseTicks = 0;
        state.drawTicks = 0;
    }

    private static boolean bowRelease(ResourceLocation animation) {
        return BOW_RELEASE.equals(animation) || BOW_QUICK_RELEASE.equals(animation);
    }

    private static boolean bowPose(ResourceLocation animation) {
        return BOW.equals(animation) || bowRelease(animation);
    }

    // Only releasing the use key fires a local bow. Changing slots, losing
    // the item or opening another screen can also end the observed use state.
    public static void releaseBow(net.minecraft.client.player.LocalPlayer player) {
        if (!player.isUsingItem() || player.getUseItem().getUseAnimation() != net.minecraft.world.item.UseAnim.BOW
                || player.getTicksUsingItem() < 3) return;
        MovementState state = stateFor(player);
        state.bowUseHand = player.getUsedItemHand();
        state.bowItem = player.getUseItem().getItem();
        if (player.getItemInHand(state.bowUseHand).getItem() != state.bowItem) return;
        beginBowRelease(state, player.getTicksUsingItem());
        HitFeedbackClient.startBowShake();
    }

    private static void beginBowRelease(MovementState state, int charge) {
        state.bowReleaseAnimation = charge < 12 ? BOW_QUICK_RELEASE : BOW_RELEASE;
        state.bowReleaseTicks = animationFadeStartTicks(state.bowReleaseAnimation, 4);
        state.placeTicks = 0;
        state.drawTicks = 0;
    }

    public static void startSuccessfulUseGesture(AbstractClientPlayer player,
                                                 net.minecraft.world.InteractionHand hand,
                                                 net.minecraft.world.item.ItemStack usedStack,
                                                 boolean fishingWasCast) {
        MovementState state = stateFor(player);
        if (usedStack != null && usedStack.is(net.minecraft.world.item.Items.FIREWORK_ROCKET)
                && player.isFallFlying()) {
            net.minecraft.world.phys.Vec3 look = player.getLookAngle();
            net.minecraft.world.phys.Vec3 origin = player.position()
                    .add(0.0D, player.getBbHeight() * 0.52D, 0.0D)
                    .subtract(look.scale(0.72D));
            ImpactWaveClient.spawn(origin, look);
            return;
        }
        if (AnimationRuleSet.matches("fishing_rod", usedStack)) {
            state.fishingTicks = animationFadeStartTicks(
                    fishingWasCast ? FISHING_PULL : FISHING_USE, 6);
            state.fishingPull = fishingWasCast;
            state.placeTicks = 0;
            state.actionHand = hand;
            return;
        }
        if (usedStack != null && usedStack.getUseAnimation() == net.minecraft.world.item.UseAnim.BOW) {
            state.placeTicks = 0;
            state.drawTicks = 0;
            state.bowReleaseTicks = 0;
            return;
        }
        if (isTrident(usedStack)) {
            // Charging and release are derived from the player's authoritative
            // use state in tickActionOverlay, not from the initial use click.
            return;
        }
        if (usedStack != null
                && usedStack.getUseAnimation() == net.minecraft.world.item.UseAnim.BLOCK) {
            // Shield use is a held action, never a placement gesture. A
            // successful use callback can arrive before isUsingItem becomes
            // visible to the animation tick; leaving this timer armed caused
            // PLACE to begin as soon as the shield was lowered.
            state.placeTicks = 0;
            state.actionHand = hand;
            return;
        }
        if (usedStack != null && usedStack.getItem() instanceof net.minecraft.world.item.ProjectileItem) {
            state.throwTicks = animationFadeStartTicks(THROW, 4);
            state.throwRevision++;
            state.placeTicks = 0;
            state.actionHand = hand;
            return;
        }
        if (usedStack != null && usedStack.getUseAnimation() != net.minecraft.world.item.UseAnim.NONE) {
            state.placeTicks = 0;
            return;
        }
        startPlaceGesture(player, hand);
    }

    public static void register() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "head_compatibility"), COMBAT_PRIORITY + 1,
                avatar -> avatar instanceof AbstractClientPlayer player ? new PalHeadAnimation(player) : null);
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(CONTROLLER, COMBAT_PRIORITY,
                avatar -> avatar instanceof AbstractClientPlayer player ? createCombatController(player) : null);
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(MOVEMENT_CONTROLLER, MOVEMENT_PRIORITY,
                avatar -> avatar instanceof AbstractClientPlayer player ? createMovementController(player) : null);
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                ELYTRA_LANDING_CONTROLLER, ELYTRA_LANDING_PRIORITY,
                avatar -> avatar instanceof AbstractClientPlayer player ? createElytraLandingController(player) : null);
        // Action clips only own the bones they author. They sit above locomotion
        // but below combat, so movement keeps its clock and attack remains authoritative.
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ACTION_CONTROLLER, ACTION_PRIORITY,
                avatar -> avatar instanceof AbstractClientPlayer player ? createActionController(player) : null);
        // Persistent loaded-crossbow pose: above locomotion (100), below every
        // normal interaction (500) and combat (1000).
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(CROSSBOW_HOLD_CONTROLLER, CROSSBOW_HOLD_PRIORITY,
                avatar -> avatar instanceof AbstractClientPlayer player ? createCrossbowHoldController(player) : null);
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(TORCH_HOLD_CONTROLLER, TORCH_HOLD_PRIORITY,
                avatar -> avatar instanceof AbstractClientPlayer player ? createTorchHoldController(player) : null);
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(TORCH_RUN_CONTROLLER, TORCH_RUN_PRIORITY,
                avatar -> avatar instanceof AbstractClientPlayer player ? createTorchRunController(player) : null);
    }

    private static PlayerAnimationController createController(AbstractClientPlayer player) {
        PlayerAnimationController controller = new PhaseAwarePlayerAnimationController(player);
        controller.registerTopPlayerAnimBone("head");
        controller.registerTopPlayerAnimBone("item");
        return controller;
    }

    private static PlayerAnimationController createCombatController(AbstractClientPlayer player) {
        PlayerAnimationController controller = createController(player);
        // A chained swing starts from the displayed pose, including any incomplete recovery.
        controller.addModifierBefore(new AttackChainBlendModifier(player));
        return controller;
    }

    private static PlayerAnimationController createMovementController(AbstractClientPlayer player) {
        PlayerAnimationController controller = createController(player);
        // One persistent client-side modifier owns both pose blending and the
        // directional offset. No transition modifier is added or removed at
        // runtime, so the animation stack topology stays stable between frames.
        controller.addModifierBefore(new MovementPoseBlendModifier(player));
        // PAL is applied after HumanoidModel's vanilla setup. Disabling the
        // upper-body channels here therefore retains the already calculated
        // vanilla/modded pose instead of writing Vivid Move's locomotion pose
        // over it. Higher PAL layers remain free to animate the same bones.
        controller.addModifierLast(new VanillaUpperBodyPassThroughModifier(player));
        controller.addModifierBefore(new HeldItemAnimationMaskModifier(player));
        controller.addModifierLast(new OtherPlayerAnimationMaskModifier(player));
        return controller;
    }

    private static PlayerAnimationController createActionController(AbstractClientPlayer player) {
        PlayerAnimationController controller = createController(player);
        controller.addModifierBefore(new InteractionMirrorModifier(player, false));
        controller.addModifierBefore(new ItemSwitchModifier(player));
        controller.addModifierBefore(new AimPitchModifier(player));
        controller.addModifierBefore(new HeldItemAnimationMaskModifier(player));
        controller.addModifierLast(new OtherPlayerAnimationMaskModifier(player));
        return controller;
    }

    private static PlayerAnimationController createElytraLandingController(AbstractClientPlayer player) {
        PlayerAnimationController controller = createController(player);
        controller.addModifierBefore(new HeldItemAnimationMaskModifier(player));
        controller.addModifierLast(new OtherPlayerAnimationMaskModifier(player));
        return controller;
    }

    private static PlayerAnimationController createCrossbowHoldController(AbstractClientPlayer player) {
        PlayerAnimationController controller = createController(player);
        controller.addModifierBefore(new CrossbowHoldMirrorModifier(player));
        controller.addModifierBefore(new CrossbowHoldPitchModifier(player));
        controller.addModifierBefore(new HeldItemAnimationMaskModifier(player));
        controller.addModifierLast(new OtherPlayerAnimationMaskModifier(player));
        return controller;
    }

    private static PlayerAnimationController createTorchHoldController(AbstractClientPlayer player) {
        PlayerAnimationController controller = createController(player);
        controller.addModifierBefore(new TorchHoldMirrorModifier(player));
        controller.addModifierBefore(new HeldItemAnimationMaskModifier(player));
        controller.addModifierLast(new OtherPlayerAnimationMaskModifier(player));
        return controller;
    }

    private static PlayerAnimationController createTorchRunController(AbstractClientPlayer player) {
        PlayerAnimationController controller = createController(player);
        controller.addModifierBefore(new HeldItemAnimationMaskModifier(player));
        controller.addModifierLast(new OtherPlayerAnimationMaskModifier(player));
        return controller;
    }

    // Select once at pickup. Server confirmation and changes of stance during
    // the swing must not replace the clip or rewind the hand.
    private static boolean canReturnCut(ActiveAttack previous) {
        // A blocked weapon rebounds towards the initial guard. Only a sweep
        // that travelled through contact can flow into a return cut.
        return previous != null && isSwordSweep(previous.playbackAnimation)
                && !previous.shieldContact && previous.released
                && previous.ageTicks >= 3 && previous.ageTicks <= RETURN_CUT_WINDOW_TICKS;
    }

    private static ResourceLocation attackVariant(AbstractClientPlayer player, MovementState state,
                                                  ResourceLocation base) {
        if (!VividMove.MOD_ID.equals(base.getNamespace())) return base;
        String path = base.getPath();
        boolean unarmed = "punch".equals(path);
        boolean sweep = "slash_1".equals(path) || "slash_2".equals(path);
        boolean compact = isTraversal(state.animation) || player.isPassenger() || player.isInWater()
                || player.isFallFlying() || player.getAbilities().flying;
        String key;
        if (unarmed) {
            ActiveAttack previous = ACTIVE.get(player.getId());
            boolean combination = previous != null && previous.animation.equals(base)
                    && previous.ageTicks >= 2 && previous.ageTicks <= 10
                    && !"punch_hook".equals(previous.playbackAnimation.getPath());
            String style;
            if (compact) style = "compact";
            else if (!player.onGround()) style = player.getDeltaMovement().y < 0 ? "fall" : "rising";
            else if (player.isCrouching()) style = "low";
            else if (player.isSprinting() && state.direction != MovementDirection.NONE) style = "sprint";
            else if (combination) style = "hook";
            else style = switch (state.direction) {
                case BACK, BACK_LEFT, BACK_RIGHT -> "retreat";
                case LEFT, RIGHT -> "hook";
                case NONE -> null;
                default -> "step";
            };
            if (style == null) return base;
            key = "attack_hand_" + style;
        } else if (sweep || compact && ("smash".equals(path) || "upper".equals(path) || "thrust".equals(path))) {
            String style;
            if (compact) style = "compact";
            else if (!player.onGround()) style = "rising";
            else if (canReturnCut(ACTIVE.get(player.getId()))) style = "chain";
            else style = switch (state.direction) {
                case BACK, BACK_LEFT, BACK_RIGHT -> "retreat";
                case LEFT, RIGHT -> "strafe";
                case NONE -> null;
                default -> "step";
            };
            if (style == null) return base;
            key = "attack_sword_" + style + ("slash_2".equals(path) ? "_slash_2" : "_slash_1");
        } else {
            return base;
        }
        ResourceLocation selected = AnimationRuleSet.animation(key, base);
        return PlayerAnimResources.getAnimation(selected) == null ? base : selected;
    }

    public static void start(AbstractClientPlayer player, ResourceLocation animation, int freezeTick,
                             float range, float arcDegrees, int maxTargets) {
        MovementState state = stateFor(player);
        state.placeTicks = 0;
        state.bowReleaseTicks = 0;
        ActiveAttack previous = ACTIVE.get(player.getId());
        boolean chained = previous != null;
        ResourceLocation variant = attackVariant(player, state, animation);
        ActiveAttack active = new ActiveAttack(animation, variant, freezeTick, range, arcDegrees, maxTargets);
        // A chained attack needs enough time for the outgoing authored pose to
        // remain readable. First attacks retain their normal short pickup.
        active.chained = chained;
        if (chained) {
            active.initialUppercutLift = uppercutWeight(previous, state.renderPartialTick);
            active.initialStance = previous.stance;
            active.startFront = previous.front;
            active.startBack = previous.back;
        }
        active.fadeInTicks = attackFadeInTicks(active.playbackAnimation, chained);
        ResourceLocation playbackAnimation = active.playbackAnimation;
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, CONTROLLER);
        if (layer instanceof PlayerAnimationController controller) {
            controller.unpause();
            // Keep any in-progress fade alive. Chained attacks commonly begin
            // before the previous two-tick transfer has finished; clearing the
            // fade here exposed the raw target pose and made a same-layer
            // replacement look instantaneous.
            controller.removeModifierIf(modifier -> modifier instanceof InteractionMirrorModifier
                    || modifier instanceof SpeedModifier
                    || modifier instanceof HeldItemAnimationMaskModifier
                    || modifier instanceof OtherPlayerAnimationMaskModifier);
            boolean started;
            AttackChainBlendModifier chainBlend = attackChainBlend(controller);
            if (chained && chainBlend != null) {
                // Sample after removing hand/mask transforms so the new copies
                // of those modifiers are applied exactly once to both poses.
                // Retain a prior fade while sampling an interrupted transfer,
                // then remove it because this modifier owns the new transfer.
                chainBlend.captureDisplayedPose();
                controller.removeModifierIf(modifier -> modifier instanceof AbstractFadeModifier);
                chainBlend.beginTransfer();
                started = controller.triggerAnimation(playbackAnimation, 0.0F);
            } else {
                started = controller.replaceAnimationWithFade(
                        AbstractFadeModifier.standardFadeIn(active.fadeInTicks, TRANSITION_EASING), playbackAnimation);
            }
            if (!started) {
                VividMove.LOGGER.warn("PAL animation {} was not found", playbackAnimation);
            } else {
                VividMove.LOGGER.info("Started PAL combat animation {} for entity {}", playbackAnimation, player.getId());
            }
        } else {
            VividMove.LOGGER.error("PAL combat controller is missing for entity {}", player.getId());
        }
        if (layer instanceof PlayerAnimationController controller) {
            controller.addModifierBefore(new InteractionMirrorModifier(player, true));
            active.chargeSpeed = new SpeedModifier(1.0F);
            controller.addModifierBefore(active.chargeSpeed);
            controller.addModifierBefore(new HeldItemAnimationMaskModifier(player));
            controller.addModifierLast(new OtherPlayerAnimationMaskModifier(player));
        }
        ACTIVE.put(player.getId(), active);
    }

    /** Confirms prediction without restarting the same animation after a round trip. */
    public static void confirmStart(AbstractClientPlayer player, ResourceLocation animation, int freezeTick,
                                    float range, float arcDegrees, int maxTargets) {
        ActiveAttack active = ACTIVE.get(player.getId());
        if (active != null && active.animation.equals(animation)) {
            active.freezeTick = freezeTick;
            active.range = range;
            active.arcDegrees = arcDegrees;
            active.maxTargets = maxTargets;
            return;
        }
        start(player, animation, freezeTick, range, arcDegrees, maxTargets);
    }

    public static void release(AbstractClientPlayer player) {
        ActiveAttack active = ACTIVE.get(player.getId());
        if (active != null) {
            active.released = true;
            if (active.chargeSpeed != null) active.chargeSpeed.speed = 1.0F;
        }
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, CONTROLLER);
        if (layer instanceof PlayerAnimationController controller) controller.unpause();
    }

    /** Holds the local camera in world space while gameplay and animation continue. */
    public static void startCriticalFreeze(AbstractClientPlayer player) {
        CriticalHitCameraStop.start(player);
    }

    public static void tick(Iterable<? extends net.minecraft.world.entity.player.Player> players) {
        clientTick++;
        for (var player : players) {
            if (player instanceof AbstractClientPlayer clientPlayer) {
                tickMovement(clientPlayer);
                tickActionOverlay(clientPlayer);
            }
            ActiveAttack active = ACTIVE.get(player.getId());
            if (active == null || !(player instanceof AbstractClientPlayer clientPlayer)) continue;
            active.ageTicks++;
            var layer = PlayerAnimationAccess.getPlayerAnimationLayer(clientPlayer, CONTROLLER);
            if (layer instanceof PlayerAnimationController controller) {
                if (!active.fadeOutStarted) active.playbackTick = controller.getAnimationTicks();
                if (!active.released && active.chargeSpeed != null
                        && active.playbackTick >= active.freezeTick) {
                    active.chargeSpeed.speed = 0.0F;
                }
                // Begin fading while the final pose still exists. Adding a fade after STOPPED has no pose to blend.
                var animation = controller.getCurrentAnimationInstance();
                boolean stopped = animation == null || !controller.isActive();
                float remainingTicks = animation == null ? 0.0F
                        : animation.length() - active.playbackTick;
                float fadeSourceLead = attackFadeSourceLeadTicks(active.playbackAnimation);
                if (active.released && !active.fadeOutStarted
                        && (stopped || remainingTicks <= fadeSourceLead)) {
                    // PAL snapshots the current final pose here and blends it into a
                    // real neutral animation. A fade-out modifier on a STOPPED
                    // controller has no source pose and therefore appears instant.
                    if (active.chargeSpeed != null) active.chargeSpeed.speed = 1.0F;
                    boolean transitioned = controller.replaceAnimationWithFade(
                            AbstractFadeModifier.standardFadeIn(active.recoveryTicks, TRANSITION_EASING), NEUTRAL);
                    if (!transitioned) VividMove.LOGGER.warn("PAL neutral animation {} was not found", NEUTRAL);
                    active.fadeOutStarted = true;
                    active.fadeTicksRemaining = active.recoveryTicks;
                } else if (active.fadeOutStarted && --active.fadeTicksRemaining <= 0) {
                    controller.stop();
                    ACTIVE.remove(player.getId());
                }
            }
        }
        if (clientTick % 200L == 0L) {
            MOVEMENT.values().removeIf(state -> state.lastSeenTick != clientTick);
            ACTIVE.keySet().removeIf(id -> !MOVEMENT.containsKey(id));
        }
    }

    private static void tickMovement(AbstractClientPlayer player) {
        MovementState state = stateFor(player);
        state.lastSeenTick = clientTick;
        state.emotePlaying = EmotecraftCompat.isPlayingEmote(player);
        tickParCoolBlend(player, state);
        boolean changedLevel = state.levelIdentity != player.level();
        boolean teleported = false;
        boolean passenger = player.isPassenger();
        boolean ridingTransition = state.positionInitialized && passenger != state.wasPassenger;
        double positionDx = 0.0D;
        double positionDz = 0.0D;
        double positionDy = 0.0D;
        if (changedLevel) {
            state.levelIdentity = player.level();
            state.positionInitialized = false;
            state.teleportTicks = 0;
        } else if (state.positionInitialized) {
            positionDx = player.getX() - state.lastX;
            positionDy = player.getY() - state.lastY;
            positionDz = player.getZ() - state.lastZ;
            teleported = positionDx * positionDx + positionDy * positionDy + positionDz * positionDz
                    >= TELEPORT_DISTANCE_SQR;
            if (teleported && (!ridingTransition || VividMoveClientConfig.ridingTeleportEffects())) {
                startTeleportEffect(player);
            }
        }
        boolean localPlayer = player instanceof net.minecraft.client.player.LocalPlayer;
        boolean localGroundMovementInput = player instanceof net.minecraft.client.player.LocalPlayer local
                && (local.input.up || local.input.down || local.input.left || local.input.right);
        boolean localSneaking = player.isCrouching()
                || player instanceof net.minecraft.client.player.LocalPlayer local && local.input.shiftKeyDown;
        double actualHorizontalSpeed = Math.hypot(positionDx, positionDz);
        boolean activeLocalGroundMovement = localGroundMovementActive(
                localGroundMovementInput, localSneaking, actualHorizontalSpeed);
        boolean resetMotionSample = changedLevel || !state.positionInitialized || teleported || ridingTransition;
        if (resetMotionSample) state.upperBody.reset();
        if (resetMotionSample || !player.onGround()) {
            state.footing.reset();
            state.displayedSupport = 0;
            state.startSupport = 0;
        }
        boolean suddenInputStop = !resetMotionSample && localPlayer && state.hadLocalMovementInput
                && !localGroundMovementInput;
        state.hadLocalMovementInput = localGroundMovementInput;
        double motionX = localPlayer ? player.getDeltaMovement().x : player.getX() - state.lastX;
        double motionY = localPlayer ? player.getDeltaMovement().y : player.getY() - state.lastY;
        double motionZ = localPlayer ? player.getDeltaMovement().z : player.getZ() - state.lastZ;
        if (!state.positionInitialized) {
            motionX = player.getDeltaMovement().x;
            motionY = player.getDeltaMovement().y;
            motionZ = player.getDeltaMovement().z;
            state.positionInitialized = true;
        }
        state.lastX = player.getX();
        state.lastY = player.getY();
        state.lastZ = player.getZ();
        state.wasPassenger = passenger;
        if (!teleported && state.teleportTicks > 0) state.teleportTicks--;
        state.previousElytraInertia = state.elytraInertia;
        state.previousElytraTurn = state.elytraTurn;
        double accelerationX = resetMotionSample ? 0.0D : motionX - state.lastMotionX;
        double accelerationY = resetMotionSample ? 0.0D : motionY - state.lastMotionY;
        double accelerationZ = resetMotionSample ? 0.0D : motionZ - state.lastMotionZ;
        double lateralAcceleration = Math.hypot(accelerationX, accelerationZ);
        float inertiaTarget = player.isFallFlying()
                ? net.minecraft.util.Mth.clamp((float) lateralAcceleration * 16.0F, 0.0F, 1.0F) : 0.0F;
        state.elytraInertia += (inertiaTarget - state.elytraInertia) * 0.28F;
        float elytraYaw = player instanceof net.minecraft.client.player.LocalPlayer
                ? player.getYRot() : player.yHeadRot;
        if (!state.elytraYawInitialized) {
            state.lastElytraYaw = elytraYaw;
            state.elytraYawInitialized = true;
        }
        float turnImpulse = player.isFallFlying() ? net.minecraft.util.Mth.clamp(
                net.minecraft.util.Mth.wrapDegrees(elytraYaw - state.lastElytraYaw) / 10.0F,
                -1.0F, 1.0F) : 0.0F;
        state.elytraTurnVelocity = (state.elytraTurnVelocity + turnImpulse
                - state.elytraTurn * 0.20F) * 0.72F;
        state.elytraTurn = net.minecraft.util.Mth.clamp(
                state.elytraTurn + state.elytraTurnVelocity, -1.25F, 1.25F);
        state.lastElytraYaw = elytraYaw;
        state.lastMotionX = motionX;
        state.lastMotionY = motionY;
        state.lastMotionZ = motionZ;
        updateLeashPull(player, state);
        updateArmorEquip(player, state);
        net.minecraft.world.item.ItemStack heldItem = player.getMainHandItem();
        int selectedSlot = localPlayer ? player.getInventory().selected : -1;
        if (!state.heldItemInitialized) {
            state.lastHeldItem = heldItem.copy();
            state.lastSelectedSlot = selectedSlot;
            state.heldItemInitialized = true;
        } else if ((localPlayer && selectedSlot != state.lastSelectedSlot)
                || (!localPlayer && !net.minecraft.world.item.ItemStack.isSameItem(
                state.lastHeldItem, heldItem))) {
            state.lastHeldItem = heldItem.copy();
            state.lastSelectedSlot = selectedSlot;
            state.itemSwitchTicks = 0;
            state.drawRevision++;
            int drawFallbackTicks = 0;
            if (isTrident(heldItem) || isSpear(heldItem)) {
                state.drawAnimation = DRAW_TRIDENT;
                drawFallbackTicks = 15;
            } else if (isSword(heldItem)) {
                // The longer alternate draw is intentionally uncommon.
                state.drawAnimation = player.getRandom().nextFloat() < 0.20F
                        ? DRAW_SWORD_2 : DRAW_SWORD;
                drawFallbackTicks = state.drawAnimation.equals(DRAW_SWORD_2) ? 22 : 17;
            } else if (isTool(heldItem) || isMace(heldItem)) {
                state.drawAnimation = player.getRandom().nextBoolean()
                        ? DRAW_TOOL_2 : DRAW_TOOL;
                drawFallbackTicks = 12;
            } else if (isBow(heldItem)) {
                state.drawAnimation = DRAW_BOW;
                drawFallbackTicks = 6;
            } else {
                state.drawAnimation = null;
            }
            state.drawTicks = state.drawAnimation == null ? 0
                    : animationFadeStartTicks(state.drawAnimation, drawFallbackTicks);
        } else if (!net.minecraft.world.item.ItemStack.isSameItem(state.lastHeldItem, heldItem)) {
            // Keep the comparison baseline current without treating durability
            // or other component mutations as a hotbar switch.
            state.lastHeldItem = heldItem.copy();
        }
        if (state.itemSwitchTicks < ITEM_SWITCH_TICKS) state.itemSwitchTicks++;
        updateSmoothedHead(player, state);
        double speed = Math.hypot(motionX, motionZ);
        boolean wasMoving = state.direction != MovementDirection.NONE;
        double movementThreshold = wasMoving
                ? GROUND_MOVEMENT_STOP_SPEED : GROUND_MOVEMENT_START_SPEED;
        boolean fallFlying = player.isFallFlying();
        // Vanilla may clear the fall-flying flag a few ticks before collision
        // reports onGround. Remember the edge long enough for the actual ground
        // contact instead of requiring both events on one client tick.
        if (state.wasFallFlying && !fallFlying) state.elytraLandingPendingTicks = 10;
        boolean endedElytraFlightOnGround = shouldStartElytraLanding(
                state.elytraLandingPendingTicks, fallFlying, player.onGround(), player.isPassenger());
        if (endedElytraFlightOnGround) state.elytraLandingPendingTicks = 0;
        else if (state.elytraLandingPendingTicks > 0) state.elytraLandingPendingTicks--;
        state.wasFallFlying = fallFlying;
        tickElytraLanding(player, state, endedElytraFlightOnGround);
        boolean underwater = !player.isPassenger() && !fallFlying && player.isUnderWater();
        WaterMovementState waterState = WaterMovementState.resolve(player);
        boolean waterborne = waterState == WaterMovementState.SWIMMING;
        boolean surfaceAir = waterState == WaterMovementState.SURFACE_AIR;
        boolean crawling = !waterborne && !player.isPassenger() && !fallFlying
                && player.isVisuallyCrawling();
        Direction wall = ladderWall(player, crawling || waterborne || fallFlying);
        boolean traversing = crawling || wall != null;
        if (localPlayer) {
            boolean resetLanding = resetMotionSample || passenger || traversing || fallFlying || player.isInLava()
                    || player.getAbilities().flying || player.isSpectator() || !player.isAlive();
            state.landingCamera.tick(positionDy, player.onGround(), player.isInWater(), resetLanding,
                    VividMoveClientConfig.landingCameraHeight());
        }
        state.crawlExit = !crawling && !waterborne && (CRAWL.equals(state.animation) || state.crawlExit)
                && player.getSwimAmount(1.0F) > 0.0F;
        boolean validBodyState = !player.isPassenger() && !fallFlying && !traversing
                && (!player.isSwimming() || underwater);
        boolean airborne = validBodyState && !underwater && !player.onGround();
        // Both local and remote strides track measured travel. Input release
        // permits a short final stride while ground friction slows the player.
        boolean groundedMovement = validBodyState && !waterborne && player.onGround() && !resetMotionSample
                && (localPlayer ? activeLocalGroundMovement : actualHorizontalSpeed > movementThreshold);
        boolean airborneMovement = airborne && speed > MOVEMENT_STOP_SPEED;
        boolean swimmingMovement = waterborne && speed > MOVEMENT_STOP_SPEED;
        if (resetMotionSample) {
            state.groundAir.delay(false, 0, false);
            state.holdingGroundPose = false;
            state.wasAirborne = false;
            cancelLandingSpring(state);
        }
        if (!state.wasAirborne) state.departureY = resetMotionSample ? player.getY() : player.getY() - positionDy;
        boolean immediateAir = surfaceAir || player.getAbilities().flying;
        boolean nearbyFloor = airborne && !immediateAir && motionY <= 0
                && (!state.wasAirborne || state.holdingGroundPose)
                && SimulatedLegIkClient.hasTreadBelow(player, state.departureY);
        boolean delayAirAnimation = state.groundAir.delay(airborne, motionY, immediateAir, nearbyFloor);
        boolean landedOnTread = state.holdingGroundPose && player.onGround()
                && state.departureY - player.getY() <= 1.0625D && !resetMotionSample;
        state.steppingDown = landedOnTread || delayAirAnimation && nearbyFloor;
        if (delayAirAnimation) {
            groundedMovement = !resetMotionSample && actualHorizontalSpeed > movementThreshold;
            airborneMovement = false;
        }
        state.passiveGroundAirTransition = airborne && !delayAirAnimation
                && state.groundAir.passiveDescent();
        state.holdingGroundPose = delayAirAnimation;
        double forward = 0.0D;
        double side = 0.0D;
        double directionForward = 0.0D;
        double directionSide = 0.0D;
        if (groundedMovement || airborneMovement || swimmingMovement) {
            float viewYaw = player instanceof net.minecraft.client.player.LocalPlayer
                    ? player.getYRot() : player.yHeadRot;
            double radians = Math.toRadians(viewYaw);
            double forwardX = -Math.sin(radians);
            double forwardZ = Math.cos(radians);
            double rightX = Math.cos(radians);
            double rightZ = Math.sin(radians);
            double travelX = groundedMovement ? positionDx : motionX;
            double travelZ = groundedMovement ? positionDz : motionZ;
            forward = travelX * forwardX + travelZ * forwardZ;
            side = travelX * rightX + travelZ * rightZ;
            directionForward = forward;
            directionSide = side;
        }

        state.previousAirPitch = state.airPitch;
        state.previousAirRoll = state.airRoll;
        state.previousAirTiltWeight = state.airTiltWeight;
        boolean startingRunJump = VividMoveClientConfig.runJumpOptimization()
                && !surfaceAir && !state.wasAirborne && airborne && motionY > 0.02D
                && isRunAnimation(state.animation) && isForwardDirection(state.direction);
        boolean runJumpTilt = airborne && !surfaceAir
                && (state.runJumpTicksRemaining > 0 || startingRunJump);
        float airTiltWeightTarget = airborne && !delayAirAnimation ? 1.0F : 0.0F;
        float airTiltBlend = runJumpTilt ? 0.10F : 0.22F;
        state.airTiltWeight += (airTiltWeightTarget - state.airTiltWeight) * airTiltBlend;
        if (Math.abs(airTiltWeightTarget - state.airTiltWeight) < 0.005F) {
            state.airTiltWeight = airTiltWeightTarget;
        }
        float targetAirPitch = 0.0F;
        float targetAirRoll = 0.0F;
        if (airborne) {
            double horizontal = Math.hypot(forward, side);
            if (horizontal > 0.004D) {
                double vertical = motionY;
                float vectorAngle = (float) Math.toDegrees(Math.atan2(Math.abs(vertical), horizontal));
                // Quadratic low-speed response keeps tiny airborne drift from
                // producing an obvious full-body lean.
                float linearMotionWeight = net.minecraft.util.Mth.clamp(
                        (float) (horizontal / 0.14D), 0.0F, 1.0F);
                float motionWeight = linearMotionWeight * linearMotionWeight;
                float signedMagnitude;
                if (player.getAbilities().flying && Math.abs(vertical) < 0.01D) {
                    // Level creative flight still has a strong horizontal
                    // motion vector even though its vertical component is zero.
                    signedMagnitude = 14.0F * motionWeight;
                } else {
                    // Ease through the apex rather than snapping between the
                    // two tilt limits as vertical velocity changes sign.
                    float tilt = player.getAbilities().flying ? Math.min(vectorAngle, MAX_AIR_PITCH_DEGREES)
                            : 13.0F * (float) Math.tanh(vectorAngle / 38.0F);
                    signedMagnitude = Math.copySign(tilt * motionWeight, (float) vertical);
                }
                float directionForwardUnit = (float) (forward / horizontal);
                float directionSideUnit = (float) (side / horizontal);
                targetAirPitch = net.minecraft.util.Mth.clamp(
                        directionForwardUnit * signedMagnitude,
                        -MAX_AIR_PITCH_DEGREES, MAX_AIR_PITCH_DEGREES);
                targetAirRoll = net.minecraft.util.Mth.clamp(
                        directionSideUnit * signedMagnitude,
                        -MAX_AIR_ROLL_DEGREES, MAX_AIR_ROLL_DEGREES);
            }
        }
        targetAirPitch *= state.airTiltWeight;
        targetAirRoll *= state.airTiltWeight;
        state.airPitch = approachLimited(state.airPitch, targetAirPitch,
                runJumpTilt ? 0.16F : AIR_TILT_SMOOTHING,
                runJumpTilt ? 2.0F : MAX_AIR_TILT_CHANGE_PER_TICK);
        state.airRoll = approachLimited(state.airRoll, targetAirRoll,
                runJumpTilt ? 0.16F : AIR_TILT_SMOOTHING,
                runJumpTilt ? 2.0F : MAX_AIR_TILT_CHANGE_PER_TICK);

        boolean leftGroundThisTick = !state.wasAirborne && airborne;
        boolean tookOffThisTick = leftGroundThisTick && motionY > 0.02D;
        if (tookOffThisTick) {
            state.takeoffTicksRemaining = TAKEOFF_SOURCE_TICKS;
            // A new jump owns vertical motion immediately; do not carry the
            // previous landing's compression/rebound into this flight.
            cancelLandingSpring(state);
        }
        if (!VividMoveClientConfig.runJumpOptimization() || surfaceAir || traversing) {
            state.runJumpTicksRemaining = 0;
            state.runJumpTransitionPending = false;
        } else if (tookOffThisTick && isRunAnimation(state.animation)
                && isForwardDirection(state.direction)) {
            int holdTicks = VividMoveClientConfig.runJumpWindowTicks();
            // Passive walk-offs keep their measured ground cadence.
            state.runJumpTicksRemaining = holdTicks;
            state.runJumpTransitionPending = true;
            // Intentional run-jumps get a short downward leg impulse followed
            // by an elastic return. Walking off a ledge must not fake a jump.
            if (tookOffThisTick) state.runJumpLegReboundTicks = 0;
        }
        boolean landedThisTick = state.wasAirborne && !airborne && player.onGround() && !traversing;
        if (landedThisTick) {
            state.runJumpTicksRemaining = 0;
            state.runJumpTransitionPending = false;
            double verticalLoss = Math.max(0.0D,
                    motionY - state.lastAirVerticalVelocity);
            state.landingAmplitude = landedOnTread ? 0 : net.minecraft.util.Mth.clamp(
                    (float) ((verticalLoss - 0.06D) * 5.5D),
                    0.0F, MAX_LANDING_COMPRESSION_PIXELS);
            state.landingTicks = 0;
        }
        if (traversing) {
            cancelLandingSpring(state);
            state.takeoffTicksRemaining = 0;
            state.runJumpLegReboundTicks = -1;
        }
        if (airborne) state.lastAirVerticalVelocity = motionY;
        state.wasAirborne = airborne;

        // Local input is available before the entity's binary crouch pose is
        // committed. Reading it here makes the transition start on the key
        // edge; the entity flag remains authoritative for remote players and
        // when a low ceiling prevents the local player from standing back up.
        boolean immediateLocalCrouch = player instanceof net.minecraft.client.player.LocalPlayer local
                && local.input.shiftKeyDown
                && !local.getAbilities().flying
                && !local.isPassenger()
                && !local.isSwimming()
                && !local.isFallFlying();
        float crouchTarget = !traversing && (player.isCrouching() || immediateLocalCrouch) ? 1.0F : 0.0F;
        int crouchTransitionTicks = VividMoveClientConfig.crouchTransitionTicks();
        if (!VividMoveClientConfig.crouchTransition()) {
            state.previousCrouchWeight = crouchTarget;
            state.crouchWeight = crouchTarget;
            state.crouchFrom = crouchTarget;
            state.crouchTarget = crouchTarget;
            state.crouchBlendTicks = crouchTransitionTicks;
        } else {
            state.previousCrouchWeight = state.crouchWeight;
            if (crouchTarget != state.crouchTarget) {
                state.crouchFrom = state.crouchWeight;
                state.crouchTarget = crouchTarget;
                state.crouchBlendTicks = 0;
            }
            if (state.crouchBlendTicks < crouchTransitionTicks) {
                state.crouchBlendTicks++;
                float progress = state.crouchBlendTicks / (float) crouchTransitionTicks;
                state.crouchWeight = net.minecraft.util.Mth.lerp(
                        sineEase(progress), state.crouchFrom, state.crouchTarget);
            } else {
                state.crouchWeight = state.crouchTarget;
            }
        }

        MovementDirection direction = direction8(groundedMovement || airborneMovement || swimmingMovement,
                directionForward, directionSide);
        if (!airborne) {
            state.airDown = false;
            state.airDownCandidateTicks = 0;
        } else if (motionY >= 0.0D) {
            // The jump apex belongs to the rising pose. Zero vertical velocity
            // must never inherit a previous descending state.
            state.airDown = false;
            state.airDownCandidateTicks = 0;
        } else if (state.airDown) {
            state.airDown = motionY < AIR_DOWN_EXIT_SPEED;
            if (!state.airDown) state.airDownCandidateTicks = 0;
        } else if (motionY < AIR_DOWN_ENTER_SPEED) {
            state.airDownCandidateTicks++;
            if (state.airDownCandidateTicks >= AIR_DOWN_DELAY_TICKS) state.airDown = true;
        } else {
            state.airDownCandidateTicks = 0;
        }
        boolean descending = state.airDown;
        boolean holdRunInAir = airborne && state.runJumpTicksRemaining > 0;
        state.previousRunJumpVerticalSpeed = state.runJumpVerticalSpeed;
        if (airborne) state.runJumpVerticalSpeed = motionY;
        state.previousRunJumpLegSpread = state.runJumpLegSpread;
        state.runJumpLegSpread = holdRunInAir
                ? Math.min(1.0F, state.runJumpLegSpread + 1.0F / RUN_JUMP_LEG_SPREAD_IN_TICKS)
                : Math.max(0.0F, state.runJumpLegSpread - 1.0F / RUN_JUMP_LEG_SPREAD_OUT_TICKS);
        boolean canRun = player.isSprinting() && !player.isCrouching() && !player.isUsingItem();
        state.boatRowing = BoatRowingAnimation.isRowing(player);
        ResourceLocation wanted;
        if (player.isPassenger()) {
            var vehicle = player.getVehicle();
            wanted = vehicle instanceof net.minecraft.world.entity.vehicle.Boat ? (state.boatRowing ? BOAT_ROLL : BOAT_SIT)
                    : vehicle instanceof net.minecraft.world.entity.vehicle.AbstractMinecart ? MINECART_SIT
                    : isHappyGhast(vehicle) ? SIT : RIDE;
        } else if (crawling) {
            wanted = CRAWL;
        } else if (wall != null) {
            wanted = LADDER;
        } else if (waterborne) {
            boolean verticalOnlyUp = speed <= MOVEMENT_STOP_SPEED && motionY > 0.015D;
            if (verticalOnlyUp) wanted = FLOAT_UP;
            else if (speed <= MOVEMENT_STOP_SPEED) wanted = FLOAT;
            else if (player.isSprinting()) wanted = SWIM_SPRINT;
            else wanted = swimAnimation(direction);
        } else if (fallFlying) {
            wanted = ELEYTRA;
        } else if (delayAirAnimation) {
            // Continue resolving direction and sprint state every tick, so
            // descending stairs looks like uninterrupted ground locomotion
            // rather than a frozen snapshot of the previous frame.
            wanted = direction == MovementDirection.NONE ? IDLE
                    : canRun ? selectedRunAnimation() : direction.animation;
        } else if (holdRunInAir) {
            // The optimization deliberately carries the running cycle into
            // the first part of the jump. Once its configured window expires,
            // replaceMovement performs a dedicated long crossfade into air.
            wanted = selectedRunAnimation();
        } else if (airborne) {
            // A vertical jump still has a descent. Only creative hovering
            // should keep the neutral silhouette all the way down.
            boolean noHorizontalMotion = speed <= MOVEMENT_STOP_SPEED;
            wanted = noHorizontalMotion ? airborneAnimation(MovementDirection.NONE,
                    descending && !player.getAbilities().flying)
                    : state.runJumpTransitionPending ? airborneAnimation(direction, descending)
                    : state.takeoffTicksRemaining > 0 ? JUMP : airborneAnimation(direction, descending);
        } else {
            wanted = direction == MovementDirection.NONE ? IDLE
                    : canRun ? selectedRunAnimation() : direction.animation;
        }
        boolean groundCycle = isWalkAnimation(wanted) || isRunAnimation(wanted);
        boolean groundedPose = (groundCycle || IDLE.equals(wanted))
                && (player.onGround() || state.steppingDown)
                && !player.getAbilities().flying && !state.crawlExit && !waterborne && !surfaceAir;
        state.groundMotion.update(groundedPose, resetMotionSample, positionDx, positionDz);
        if (player instanceof net.minecraft.client.player.LocalPlayer local) {
            // An input blocked by a wall or a crouch-safe edge still shifts
            // weight. Never advance the walking clock without actual travel.
            boolean blocked = groundedPose && !resetMotionSample && IDLE.equals(wanted)
                    && localGroundMovementInput && (player.horizontalCollision || localSneaking);
            float push = blocked ? (player.horizontalCollision ? 0.44F : -0.24F) : 0;
            float forwardInput = (local.input.up ? 1 : 0) - (local.input.down ? 1 : 0);
            float leftInput = (local.input.left ? 1 : 0) - (local.input.right ? 1 : 0);
            state.groundMotion.brace(forwardInput, leftInput, push);
        }
        updateMotionInertia(player, state, motionX, motionY, motionZ,
                accelerationX, accelerationY, accelerationZ, suddenInputStop);
        updateRunningTurnTilt(player, state, wanted, resetMotionSample);
        boolean retainIdleFacing = state.ambientIdleActive || preservesIdleFacing(state)
                || ACTIVE.containsKey(player.getId()) || isMiningClip(state.actionAnimation);
        float departingLift = state.idleTurn.lift(1);
        updateIdleBodyFacing(player, state,
                IDLE.equals(wanted) && (!hasUpperBodyAnimation(player, state)
                        || retainIdleFacing), wall, groundCycle && groundedPose);
        float wantedRootYaw = waterborne ? 0.0F : direction.rootYaw;
        if (direction != state.direction || wantedRootYaw != state.yawTarget) {
            state.direction = direction;
            state.yawFrom = state.yaw;
            state.yawTarget = wantedRootYaw;
            state.yawBlendTicks = 0;
        }

        boolean walkingOnIce = isWalkAnimation(wanted)
                && player.onGround() && !player.isPassenger() && !player.isInWater() && !player.isInLava()
                && !fallFlying && !player.getAbilities().flying
                && player.level().getBlockState(player.getOnPos()).is(net.minecraft.tags.BlockTags.ICE);
        float targetPlaybackSpeed = 1.0F;
        if (holdRunInAir) {
            targetPlaybackSpeed = VividMoveClientConfig.runJumpPlaybackSpeed();
        } else if (groundCycle) {
            // Shorter steps still have to cover the same measured distance.
            double strideScale = 1.0D - 0.34D * state.crouchWeight;
            targetPlaybackSpeed = movementPlaybackSpeed(actualHorizontalSpeed / strideScale, wanted, walkingOnIce);
        } else if (localPlayer && waterborne) {
            targetPlaybackSpeed = movementPlaybackSpeed(speed, wanted, false);
        }
        if (VividMoveClientConfig.runInertia() || VividMoveClientConfig.walkInertia()) {
            state.previousRunInertiaWeight = state.runInertiaWeight;
            boolean waterInertia = (waterborne || surfaceAir)
                    && !fallFlying && !player.getAbilities().flying;
            boolean inertiaAllowed = !traversing && movementInertiaAllowed(fallFlying,
                    player.getAbilities().flying, player.onGround(), waterborne, surfaceAir);
            boolean running = inertiaAllowed && (isRunAnimation(wanted)
                    || waterInertia && player.isSprinting());
            if (VividMoveClientConfig.runInertia() && running) {
                state.runInertiaHoldTicks = RUN_INERTIA_HOLD_TICKS;
            } else if (!inertiaAllowed) {
                // A held sprint key must not keep refreshing ground inertia
                // after takeoff or after creative/elytra flight begins.
                state.runInertiaHoldTicks = 0;
            } else if (state.runInertiaHoldTicks > 0) {
                state.runInertiaHoldTicks--;
            }
            // Keep the spring visible for swimming, diving and floating too.
            // Sprint swimming uses running strength; other water movement uses
            // walking strength, including vertical-only motion and its settle.
            float runInertiaTarget = MovementInertia.targetWeight(
                    VividMoveClientConfig.runInertia(), VividMoveClientConfig.walkInertia(),
                    VividMoveClientConfig.runInertiaStrength(), VividMoveClientConfig.walkInertiaStrength(),
                    inertiaAllowed && state.runInertiaHoldTicks > 0,
                    inertiaAllowed && isWalkAnimation(wanted), waterInertia);
            // Activate almost immediately so the first acceleration impulse is
            // visible. Release more slowly so braking momentum survives after
            // the movement layer has already begun blending to idle.
            float response = runInertiaTarget > state.runInertiaWeight ? 0.68F : 0.28F;
            state.runInertiaWeight += (runInertiaTarget - state.runInertiaWeight) * response;
            if (Math.abs(runInertiaTarget - state.runInertiaWeight) < 0.01F) {
                state.runInertiaWeight = runInertiaTarget;
            }
        } else {
            state.previousRunInertiaWeight = 0.0F;
            state.runInertiaWeight = 0.0F;
            state.runInertiaHoldTicks = 0;
        }
        // Filtering actual displacement a second time makes a planted foot drift on acceleration.
        state.playbackSpeed = localPlayer && waterborne
                ? state.playbackSpeed + (targetPlaybackSpeed - state.playbackSpeed) * 0.35F
                : targetPlaybackSpeed;
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, MOVEMENT_CONTROLLER);
        if (layer instanceof PlayerAnimationController controller) {
            if (!state.controllerInitialized) {
                // Idle is a real authored full-body state. The movement layer
                // never falls through to vanilla body animation again.
                controller.triggerAnimation(IDLE, 0.0F);
                state.controllerInitialized = true;
                state.animation = IDLE;
            }
            if (!java.util.Objects.equals(wanted, state.animation)) {
                controller.unpause();
                boolean synchronizePhase = sameAnimationFamily(state.animation, wanted);
                float normalizedPhase = normalizedMovementPhase(controller, synchronizePhase);
                if (groundedPose && groundCycle && IDLE.equals(state.animation)) {
                    // Push off the opposite foot for a side step. If interrupted mid-step,
                    // keep the current support instead of swapping feet on the spot.
                    boolean leftFirst = leftFootFirst(wanted);
                    if (state.finishingStride && state.poseBlendTicks < state.poseBlendDurationTicks) {
                        normalizedPhase = state.footing.resumePhase(leftFirst, isRunAnimation(wanted),
                                groundBlendProgress(state, 1));
                    } else {
                        state.footing.endStop();
                        boolean loadLeft = Math.abs(departingLift) > 0.05F
                                ? departingLift < 0 : side < -GROUND_MOVEMENT_STOP_SPEED;
                        normalizedPhase = GroundFooting.startPhase(leftFirst, loadLeft);
                    }
                } else if (normalizedPhase >= 0 && groundCycle) {
                    float phase = leftPhase(state.animation, normalizedPhase);
                    if (state.groundMotion.reversing()) phase = state.footing.reversePhase(phase);
                    normalizedPhase = leftFootFirst(wanted) ? phase : (phase + 0.5F) % 1.0F;
                }
                if (state.speedModifier != null) {
                    controller.removeModifierIf(modifier -> modifier == state.speedModifier);
                }
                // Every direction change snapshots the currently displayed
                // pose and blends from that pose. It never clears the active
                // pose or passes through neutral between two direction states.
                replaceMovement(controller, wanted, normalizedPhase);
                state.speedModifier = null;
                if (controller instanceof PhaseAwarePlayerAnimationController timed) {
                    timed.cycle = null;
                    if (traversing) {
                        var clip = PlayerAnimResources.getAnimation(wanted);
                        if (clip != null && clip.length() > 0.0F) {
                            double fromY = resetMotionSample ? player.getY() : player.getY() - positionDy;
                            float phase = wall == null ? 0.0F : (float) (fromY - Math.floor(fromY));
                            state.traversalCycle.start(clip.length(), phase);
                            timed.cycle = state.traversalCycle;
                        }
                    }
                }
                if (!traversing) {
                    state.speedModifier = new SpeedModifier(state.playbackSpeed);
                    controller.addModifierLast(state.speedModifier);
                }
                state.animation = wanted;
            } else if (state.speedModifier != null) {
                state.speedModifier.speed = state.playbackSpeed;
            }
            if (traversing) {
                double yaw = Math.toRadians(player instanceof net.minecraft.client.player.LocalPlayer
                        ? player.getYRot() : player.yHeadRot);
                double alongView = -positionDx * Math.sin(yaw) + positionDz * Math.cos(yaw);
                // A full ladder cycle covers one block. A low crawl pulls forward one body length.
                double travel = wall != null ? positionDy
                        : (alongView < -actualHorizontalSpeed * 0.25 ? -actualHorizontalSpeed : actualHorizontalSpeed) / 1.35D;
                state.traversalCycle.travel(resetMotionSample ? 0 : (float) travel);
            }
            updateRunJumpAdvance(controller, state, startingRunJump,
                    holdRunInAir && isRunAnimation(state.animation));
        }
        // Authored idle/ground/air and non-sprint swim states own the body
        // continuously. Sideways swim clips already include the body turn;
        // vanilla movement-facing yaw must not add another turn underneath.
        // Vanilla has special passenger facing rules (living mounts use their
        // body yaw as the reference and clamp the rider's head/body delta to
        // +/-85 degrees). Hand ownership back while mounted instead of making
        // the authored idle turn solver fight that renderer logic.
        boolean minecartPassenger = player.getVehicle() instanceof net.minecraft.world.entity.vehicle.AbstractMinecart;
        updateMinecartFacing(player, state, minecartPassenger);
        float bodyOverrideTarget = minecartPassenger ? 1.0F
                : player.isPassenger() || waterState.usesVanillaBodyYaw(player.isSprinting()) ? 0.0F : 1.0F;
        if (bodyOverrideTarget != state.bodyOverrideTarget) {
            state.bodyOverrideFrom = state.bodyOverrideWeight;
            state.bodyOverrideTarget = bodyOverrideTarget;
            state.bodyOverrideBlendTicks = 0;
        }
        state.previousBodyOverrideWeight = state.bodyOverrideWeight;
        if (state.bodyOverrideBlendTicks < MOVEMENT_FADE_TICKS) {
            state.bodyOverrideBlendTicks++;
            float progress = state.bodyOverrideBlendTicks / (float) MOVEMENT_FADE_TICKS;
            state.bodyOverrideWeight = net.minecraft.util.Mth.lerp(sineEase(progress),
                    state.bodyOverrideFrom, state.bodyOverrideTarget);
        } else {
            state.bodyOverrideWeight = state.bodyOverrideTarget;
        }

        updateStableRelativeHeadYaw(player, state);

        state.previousYaw = state.yaw;
        if (state.yawBlendTicks < MOVEMENT_FADE_TICKS) {
            state.yawBlendTicks++;
            float progress = state.yawBlendTicks / (float) MOVEMENT_FADE_TICKS;
            state.yaw = net.minecraft.util.Mth.wrapDegrees(state.yawFrom
                    + net.minecraft.util.Mth.wrapDegrees(state.yawTarget - state.yawFrom)
                    * sineEase(progress));
        } else {
            state.yaw = state.yawTarget;
        }
        if (state.poseBlendTicks < state.poseBlendDurationTicks) state.poseBlendTicks++;
        // Keep one endpoint tick so the render interpolation reaches the
        // spring envelope's exact zero instead of snapping there early.
        if (state.landingTicks <= LANDING_EFFECT_TICKS) state.landingTicks++;
        if (airborne && state.takeoffTicksRemaining > 0) state.takeoffTicksRemaining--;
        if (!airborne) state.takeoffTicksRemaining = 0;
        if (airborne && state.runJumpTicksRemaining > 0) state.runJumpTicksRemaining--;
        if (!airborne) state.runJumpTicksRemaining = 0;
        if (state.runJumpLegReboundTicks >= 0
                && ++state.runJumpLegReboundTicks > RUN_JUMP_LEG_REBOUND_TICKS) {
            state.runJumpLegReboundTicks = -1;
        }
    }

    static boolean movementInertiaAllowed(boolean fallFlying, boolean abilityFlying,
                                          boolean onGround, boolean waterborne,
                                          boolean surfaceAir) {
        return !fallFlying && !abilityFlying && (onGround || waterborne || surfaceAir);
    }

    private static void tickActionOverlay(AbstractClientPlayer player) {
        MovementState state = stateFor(player);
        if (state.actionTransitionTicks > 0) state.actionTransitionTicks--;
        tickCrossbowHold(player, state);
        tickTorchOverlay(player, state);
        boolean usingTrident = player.isUsingItem() && isTrident(player.getUseItem());
        boolean usingSpear = player.isUsingItem() && isSpear(player.getUseItem());
        boolean usingBow = player.isUsingItem()
                && player.getUseItem().getUseAnimation() == net.minecraft.world.item.UseAnim.BOW;
        if (usingBow) {
            state.bowChargeTicks = Math.max(player.getTicksUsingItem(),
                    state.wasUsingBow ? state.bowChargeTicks + 1 : 1);
            state.bowUseHand = player.getUsedItemHand();
            state.bowItem = player.getUseItem().getItem();
            state.bowReleaseTicks = 0;
            state.drawTicks = 0;
        } else {
            boolean sameBow = state.bowItem != null
                    && player.getItemInHand(state.bowUseHand).getItem() == state.bowItem;
            if (!sameBow || player.isUsingItem() || ACTIVE.containsKey(player.getId())) {
                state.bowReleaseTicks = 0;
            } else if (state.wasUsingBow && state.bowChargeTicks >= 3
                    && !(player instanceof net.minecraft.client.player.LocalPlayer)) {
                // Remote use has no local release callback.
                beginBowRelease(state, state.bowChargeTicks);
            }
            state.bowChargeTicks = 0;
        }
        state.wasUsingBow = usingBow;
        if (usingTrident) {
            if (!state.wasUsingTrident) state.tridentChargeTicks = 0;
            state.tridentChargeTicks++;
            state.tridentUseHand = player.getUsedItemHand();
        } else {
            if (state.wasUsingTrident && state.tridentChargeTicks >= 10) {
                state.tridentThrowTicks = animationFadeStartTicks(TRIDENT_THROW, 7);
                state.actionHand = state.tridentUseHand;
                state.throwTicks = 0;
            }
            state.tridentChargeTicks = 0;
        }
        state.wasUsingTrident = usingTrident;
        boolean swingStarted = player.swinging && !state.wasSwinging;
        state.wasSwinging = player.swinging;
        if (swingStarted && !isTrident(player.getMainHandItem())
                && player.getMainHandItem().getItem() instanceof net.minecraft.world.item.ProjectileItem) {
            // ProjectileItem is the vanilla behavior contract used by eggs,
            // snowballs, and compatible modded throwable items.
            state.throwTicks = animationFadeStartTicks(THROW, 4);
            state.throwRevision++;
            state.actionHand = player.swingingArm;
        }
        ResourceLocation wanted = null;
        boolean synchronizeRun = false;
        // For the local player, isDestroying is the render ownership source of
        // truth. Keeping the fallback gesture timer alive after releasing the
        // mouse made the mining layer survive for several ticks, then switch
        // on an arbitrary animation frame and briefly expose a mismatched pose.
        // Remote players have no client game-mode state, so retain the timer as
        // their packet-independent approximation.
        boolean mining = player instanceof net.minecraft.client.player.LocalPlayer
                ? net.minecraft.client.Minecraft.getInstance().gameMode != null
                && net.minecraft.client.Minecraft.getInstance().gameMode.isDestroying()
                || state.blockBrokenGestureTicks > 0
                : state.mineGestureTicks > 0;
        if (mining || player.isUsingItem()) state.placeTicks = 0;
        if (mining) state.bowReleaseTicks = 0;
        if (player.isUsingItem()) {
            state.actionHand = player.getUsedItemHand();
            var use = player.getUseItem().getUseAnimation();
            if (usingSpear) wanted = player.isFallFlying() ? SPEAR_ELEYTRA : SPEAR;
            else if (usingTrident) wanted = TRIDENT_HOLD;
            else if (use == net.minecraft.world.item.UseAnim.BOW) wanted = BOW;
            else if (use == net.minecraft.world.item.UseAnim.CROSSBOW) wanted = CROSS_BOW;
            else if (use == net.minecraft.world.item.UseAnim.BLOCK) wanted = SHIELD;
            else if (use == net.minecraft.world.item.UseAnim.EAT) wanted = EAT;
            else if (use == net.minecraft.world.item.UseAnim.DRINK) wanted = DRINK;
            else if (use == net.minecraft.world.item.UseAnim.SPYGLASS) wanted = SCOPE;
            else if (use == net.minecraft.world.item.UseAnim.TOOT_HORN) wanted = HORN;
        } else if (state.bowReleaseTicks > 0) {
            state.actionHand = state.bowUseHand;
            wanted = state.bowReleaseAnimation;
        } else if (state.tridentThrowTicks > 0) {
            state.actionHand = state.tridentUseHand;
            wanted = TRIDENT_THROW;
        } else if (state.crossbowShootTicks > 0) {
            state.actionHand = state.crossbowShootHand;
            wanted = CROSSBOW_SHOOT;
        } else if (state.fishingTicks > 0) {
            wanted = state.fishingPull ? FISHING_PULL : FISHING_USE;
        } else if (state.placeTicks > 0) {
            state.actionHand = state.placeHand;
            wanted = state.placeAnimation;
        } else if (player.fishing != null) {
            state.actionHand = net.minecraft.world.InteractionHand.MAIN_HAND;
            wanted = FISHING_STAY;
        } else if (state.wearTicks > 0) {
            wanted = WEAR;
        } else if (state.dropTicks > 0) {
            wanted = DROP;
        } else if (mining) {
            state.actionHand = net.minecraft.world.InteractionHand.MAIN_HAND;
            wanted = isTool(player.getMainHandItem()) ? MINE : HAND_MINE;
        } else if (state.throwTicks > 0) {
            wanted = THROW;
        } else if (state.drawTicks > 0 && !isTraversal(state.animation)) {
            state.actionHand = net.minecraft.world.InteractionHand.MAIN_HAND;
            wanted = state.drawAnimation;
        } else if (state.itemSwitchTicks < ITEM_SWITCH_TICKS) {
            // Keep the action controller alive for the generic item scale/flick
            // modifier without replacing the locomotion clip.
            wanted = NEUTRAL;
        } else if (useItemRunOverlay(state.animation, player.isSprinting(), player.isUsingItem())) {
            if (isSwordOrTool(player.getMainHandItem()) || isSpear(player.getMainHandItem())) {
                state.actionHand = net.minecraft.world.InteractionHand.MAIN_HAND;
                wanted = SPRINT_TOOLS;
                synchronizeRun = true;
            } else {
                net.minecraft.world.InteractionHand crossbowHand = heldCrossbowHand(player);
                if (crossbowHand != null) {
                    // Charged and uncharged crossbows share the authored run
                    // overlay. The item component only controls the stationary
                    // loaded pose, not whether running can use this clip.
                    state.actionHand = crossbowHand;
                    wanted = SPRINT_CROSSBOW;
                    synchronizeRun = true;
                }
            }
        }

        boolean movementInput = player instanceof net.minecraft.client.player.LocalPlayer local
                && (local.input.up || local.input.down || local.input.left || local.input.right
                || local.input.jumping || local.input.shiftKeyDown);
        boolean ambientEligible = wanted == null && !isTraversal(state.animation) && !ACTIVE.containsKey(player.getId())
                && !state.crossbowHolding && !state.torchHolding
                && !player.swinging && player.onGround() && !player.isPassenger()
                && !player.isUsingItem()
                && player.getDeltaMovement().horizontalDistanceSqr() < 0.000064D
                && !movementInput;
        if (!ambientEligible) {
            if (state.ambientIdleActive) state.interruptAmbientIdle = true;
            state.ambientIdleActive = false;
            state.ambientIdleTicks = randomAmbientDelay(player);
        } else if (state.ambientIdleActive) {
            wanted = state.ambientIdleAnimation;
            if (!state.ambientIdleLoop
                    && --state.ambientIdleRemaining <= actionFadeOutTicks(AMBIENT_IDLE_FADE_OUT_TICKS)) {
                state.ambientIdleActive = false;
                state.ambientIdleEnding = true;
                state.ambientIdleTicks = randomAmbientDelay(player);
                wanted = null;
            }
        } else if (--state.ambientIdleTicks <= 0) {
            net.minecraft.world.item.ItemStack held = player.getMainHandItem();
            state.ambientIdleAnimation = held.isEmpty() ? IDLE_HAND
                    : isSwordOrTool(held) ? IDLE_SWORD_TOOLS : IDLE_ITEM;
            state.ambientIdleLoop = IDLE_ITEM.equals(state.ambientIdleAnimation);
            state.ambientIdleRemaining = IDLE_HAND.equals(state.ambientIdleAnimation) ? 43 : 100;
            state.ambientIdleActive = true;
            state.ambientIdleEnding = false;
            wanted = state.ambientIdleAnimation;
        }

        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, ACTION_CONTROLLER);
        if (layer instanceof PlayerAnimationController controller) {
            boolean retriggerPlace = isBlockGesture(wanted)
                    && state.appliedPlaceRevision != state.placeRevision;
            boolean retriggerMine = isMiningClip(wanted) && state.appliedMineRevision != state.mineRevision
                    && player instanceof net.minecraft.client.player.LocalPlayer;
            boolean retriggerThrow = THROW.equals(wanted) && state.appliedThrowRevision != state.throwRevision;
            boolean retriggerWear = WEAR.equals(wanted) && state.appliedWearRevision != state.wearRevision;
            boolean retriggerDrop = DROP.equals(wanted) && state.appliedDropRevision != state.dropRevision;
            if (!java.util.Objects.equals(wanted, state.actionAnimation) || retriggerPlace || retriggerMine
                    || retriggerThrow || retriggerWear || retriggerDrop) {
                controller.unpause();
                // PAL composes a new fade with an in-progress one. Removing the
                // old fade first loses the actually displayed source pose,
                // especially when releasing shield use on the same layer.
                controller.removeModifierIf(modifier -> modifier instanceof SpeedModifier);
                state.actionSpeed = null;
                if (controller instanceof PhaseAwarePlayerAnimationController timed) {
                    timed.cycle = null;
                    if (isMiningClip(wanted)) {
                        var clip = PlayerAnimResources.getAnimation(wanted);
                        if (clip != null && clip.length() > 0) {
                            state.mineCycle.start(clip.length(), 0);
                            timed.cycle = state.mineCycle;
                        }
                    }
                }
                if (wanted == null) {
                    if (state.actionAnimation != null) {
                        state.fadingActionAnimation = state.actionAnimation;
                        if (state.interruptAmbientIdle) {
                            controller.stop();
                            state.actionFadeTicks = 0;
                        } else {
                            boolean leavingBowRelease = bowRelease(state.actionAnimation);
                            boolean leavingItemRun = SPRINT_TOOLS.equals(state.actionAnimation)
                                    || SPRINT_CROSSBOW.equals(state.actionAnimation);
                            int fadeTicks = actionFadeOutTicks(state.ambientIdleEnding
                                    ? AMBIENT_IDLE_FADE_OUT_TICKS
                                    : leavingBowRelease ? BOW_RELEASE_FADE_OUT_TICKS : 3);
                            if (leavingItemRun) fadeTicks = ITEM_RUN_FADE_TICKS;
                            controller.replaceAnimationWithFade(
                                    AbstractFadeModifier.standardFadeIn(fadeTicks, TRANSITION_EASING), NEUTRAL);
                            state.actionFadeTicks = fadeTicks;
                        }
                    }
                } else {
                    state.fadingActionAnimation = null;
                    state.actionFadeTicks = 0;
                    float startTick = 0.0F;
                    if (synchronizeRun) {
                        var movement = PlayerAnimationAccess.getPlayerAnimationLayer(player, MOVEMENT_CONTROLLER);
                        if (movement instanceof PlayerAnimationController movementController) {
                            float phase = normalizedMovementPhase(movementController, true);
                            var target = PlayerAnimResources.getAnimation(wanted);
                            if (phase >= 0.0F && target != null) startTick = phase * target.length();
                        }
                    }
                    if (synchronizeRun) {
                        // Ambient clips may own legs/body too. Release them
                        // immediately, then blend only the item replacement in.
                        if (state.interruptAmbientIdle) controller.stop();
                        replaceItemRunOverlay(controller, wanted, startTick);
                        state.actionTransitionTicks = ITEM_RUN_FADE_TICKS;
                    }
                    else if (state.interruptAmbientIdle) {
                        controller.triggerAnimation(wanted, 0.0F);
                        state.actionTransitionTicks = 0;
                    }
                    else {
                        int baseFade = isMiningClip(wanted) || bowRelease(wanted) || BLOCK_PRESS.equals(wanted) ? 1 : 2;
                        int fadeTicks = actionFadeInTicks(baseFade);
                        controller.replaceAnimationWithFade(
                                AbstractFadeModifier.standardFadeIn(fadeTicks, TRANSITION_EASING), wanted);
                        state.actionTransitionTicks = fadeTicks;
                    }
                    if (synchronizeRun) {
                        state.actionSpeed = new SpeedModifier(state.playbackSpeed);
                        controller.addModifierLast(state.actionSpeed);
                    }
                }
                state.actionAnimation = wanted;
                state.interruptAmbientIdle = false;
                state.ambientIdleEnding = false;
                if (isBlockGesture(wanted)) state.appliedPlaceRevision = state.placeRevision;
                if (isMiningClip(wanted)) {
                    state.appliedMineRevision = state.mineRevision;
                }
                if (THROW.equals(wanted)) state.appliedThrowRevision = state.throwRevision;
                if (WEAR.equals(wanted)) state.appliedWearRevision = state.wearRevision;
                if (DROP.equals(wanted)) state.appliedDropRevision = state.dropRevision;
            } else if (synchronizeRun && state.actionSpeed != null) {
                // Same phase and the same dynamic playback multiplier as run.
                state.actionSpeed.speed = state.playbackSpeed;
            }
            if (isMiningClip(state.actionAnimation)) {
                state.mineCycle.advance(1.0F);
                if (state.mineCycle.crossesTick(3) && state.blockBrokenGestureTicks == 0) {
                    state.miningResistance = MiningBlockFeedbackClient.contactResistance(player);
                }
            }
            if (state.actionAnimation == null && state.actionFadeTicks > 0
                    && --state.actionFadeTicks == 0) {
                controller.stop();
                state.fadingActionAnimation = null;
            }
        }
        if (state.throwTicks > 0) state.throwTicks--;
        if (state.bowReleaseTicks > 0) state.bowReleaseTicks--;
        if (state.tridentThrowTicks > 0) state.tridentThrowTicks--;
        if (state.placeTicks > 0) state.placeTicks--;
        if (state.mineGestureTicks > 0) state.mineGestureTicks--;
        if (state.blockBrokenGestureTicks > 0) state.blockBrokenGestureTicks--;
        if (state.drawTicks > 0) state.drawTicks--;
        if (state.crossbowShootTicks > 0) state.crossbowShootTicks--;
        if (state.fishingTicks > 0) state.fishingTicks--;
        if (state.wearTicks > 0) state.wearTicks--;
        if (state.dropTicks > 0) state.dropTicks--;
        state.previousMiningAimWeight = state.miningAimWeight;
        state.miningAimWeight = isMiningClip(state.actionAnimation)
                ? Math.min(1.0F, state.miningAimWeight + 0.5F)
                : Math.max(0.0F, state.miningAimWeight - 0.33F);
        updateHeadOwnership(player, state);
        state.previousAimHeadTilt = state.aimHeadTilt;
        float tiltTarget = bowPose(state.actionAnimation)
                || state.crossbowHolding ? 1.0F : 0.0F;
        state.aimHeadTilt += (tiltTarget - state.aimHeadTilt) * 0.25F;
    }

    private static void updateHeadOwnership(AbstractClientPlayer player, MovementState state) {
        state.previousHeadViewWeight = state.headViewWeight;
        ActiveAttack attack = ACTIVE.get(player.getId());
        boolean authored = attack != null && ("smash".equals(attack.playbackAnimation.getPath())
                || "axe_smash".equals(attack.playbackAnimation.getPath()))
                || EAT.equals(state.actionAnimation) || DRINK.equals(state.actionAnimation)
                || ELEYTRA.equals(state.animation) || state.elytraLandingTicksRemaining > 0
                || SWIM_SPRINT.equals(state.animation)
                || state.ambientIdleActive;
        float target = authored ? 0.0F : 1.0F;
        state.headViewWeight += (target - state.headViewWeight) * 0.35F;
        if (Math.abs(target - state.headViewWeight) < 0.01F) state.headViewWeight = target;
    }

    private static boolean isSword(net.minecraft.world.item.ItemStack stack) {
        return AnimationRuleSet.matches("sword", stack);
    }

    private static boolean isBow(net.minecraft.world.item.ItemStack stack) {
        return AnimationRuleSet.matches("bow", stack);
    }

    private static boolean isTrident(net.minecraft.world.item.ItemStack stack) {
        return stack != null && AnimationRuleSet.matches("trident", stack);
    }

    private static boolean isMace(net.minecraft.world.item.ItemStack stack) {
        return stack != null && AnimationRuleSet.matches("mace", stack);
    }

    private static boolean isSpear(net.minecraft.world.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return "minecraft".equals(id.getNamespace()) && id.getPath().endsWith("_spear");
    }

    private static void updateArmorEquip(AbstractClientPlayer player, MovementState state) {
        net.minecraft.world.entity.EquipmentSlot[] slots = {
                net.minecraft.world.entity.EquipmentSlot.HEAD,
                net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS,
                net.minecraft.world.entity.EquipmentSlot.FEET
        };
        boolean equipped = false;
        for (int i = 0; i < slots.length; i++) {
            net.minecraft.world.item.Item current = player.getItemBySlot(slots[i]).getItem();
            if (state.armorItems[i] != current) {
                if (state.armorInitialized && !player.getItemBySlot(slots[i]).isEmpty()) equipped = true;
                state.armorItems[i] = current;
            }
        }
        state.armorInitialized = true;
        if (equipped) {
            state.armorEquipTicks = 0;
            state.wearTicks = animationFadeStartTicks(WEAR, 4);
            state.wearRevision++;
        }
        else if (state.armorEquipTicks < 8) state.armorEquipTicks++;
    }

    public static float armorEquipScale(AbstractClientPlayer player, float partialTick) {
        if (!playerAnimationsEnabled(player)) return 1.0F;
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null || state.armorEquipTicks >= 8) return 1.0F;
        float progress = net.minecraft.util.Mth.clamp(
                (state.armorEquipTicks - 1.0F + partialTick) / 8.0F, 0.0F, 1.0F);
        // Starts slightly oversized, contracts past the final size, then settles.
        return 1.0F + (float) Math.sin(progress * Math.PI * 2.0F) * (1.0F - progress) * 0.085F;
    }

    private static boolean isTool(net.minecraft.world.item.ItemStack stack) {
        return AnimationRuleSet.matches("tool", stack);
    }

    private static boolean isSwordOrTool(net.minecraft.world.item.ItemStack stack) {
        return AnimationRuleSet.matches("sprint_overlay", stack);
    }

    private static net.minecraft.world.InteractionHand heldCrossbowHand(AbstractClientPlayer player) {
        if (AnimationRuleSet.matches("crossbow", player.getMainHandItem())) {
            return net.minecraft.world.InteractionHand.MAIN_HAND;
        }
        if (AnimationRuleSet.matches("crossbow", player.getOffhandItem())) {
            return net.minecraft.world.InteractionHand.OFF_HAND;
        }
        return null;
    }

    private static net.minecraft.world.InteractionHand heldTorchHand(AbstractClientPlayer player) {
        if (AnimationRuleSet.matches("torch", player.getMainHandItem())) {
            return net.minecraft.world.InteractionHand.MAIN_HAND;
        }
        if (AnimationRuleSet.matches("torch", player.getOffhandItem())) {
            return net.minecraft.world.InteractionHand.OFF_HAND;
        }
        return null;
    }

    private static int animationFadeStartTicks(ResourceLocation animation, int fallback) {
        var clip = PlayerAnimResources.getAnimation(animation);
        if (clip == null || !Float.isFinite(clip.length()) || clip.length() <= 0.0F) return fallback;
        // Start the configurable action fade while the one-shot is still alive.
        // PAL continues advancing the source clip through the fade, so the
        // authored ending remains visible instead of stopping for one frame.
        return Math.max(1, (int) Math.ceil(clip.length()) - actionFadeOutTicks(3));
    }

    private static int animationDurationTicks(ResourceLocation animation, int fallback) {
        var clip = PlayerAnimResources.getAnimation(animation);
        if (clip == null || !Float.isFinite(clip.length()) || clip.length() <= 0.0F) return fallback;
        return Math.max(1, (int) Math.ceil(clip.length()));
    }

    static boolean shouldStartElytraLanding(int pendingTicks, boolean fallFlying,
                                            boolean onGround, boolean passenger) {
        return pendingTicks > 0 && !fallFlying && onGround && !passenger;
    }

    private static void tickElytraLanding(AbstractClientPlayer player, MovementState state,
                                          boolean landedThisTick) {
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, ELYTRA_LANDING_CONTROLLER);
        if (!(layer instanceof PlayerAnimationController controller)) return;
        if (!VividMoveClientConfig.elytraLandingAnimation()) {
            if (state.elytraLandingTicksRemaining > 0) controller.stop();
            state.elytraLandingTicksRemaining = 0;
            state.elytraLandingFadeStarted = false;
            return;
        }
        if (landedThisTick) {
            controller.unpause();
            controller.removeModifierIf(modifier -> modifier instanceof AbstractFadeModifier);
            // Deliberately start at full weight. This layer sits above all
            // locomotion, so the impact keyframe is never softened by the
            // movement controller's ground transition.
            controller.triggerAnimation(ELYTRA_LANDING, 0.0F);
            state.elytraLandingTicksRemaining = animationDurationTicks(ELYTRA_LANDING, 29);
            state.elytraLandingFadeStarted = false;
            return;
        }
        if (state.elytraLandingTicksRemaining <= 0) {
            if (state.elytraLandingFadeStarted) controller.stop();
            state.elytraLandingFadeStarted = false;
            return;
        }
        state.elytraLandingTicksRemaining--;
        if (!state.elytraLandingFadeStarted
                && state.elytraLandingTicksRemaining <= ELYTRA_LANDING_FADE_OUT_TICKS) {
            controller.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(
                    ELYTRA_LANDING_FADE_OUT_TICKS, TRANSITION_EASING), NEUTRAL);
            state.elytraLandingFadeStarted = true;
        }
    }

    private static void tickCrossbowHold(AbstractClientPlayer player, MovementState state) {
        boolean mainCrossbow = AnimationRuleSet.matches("crossbow", player.getMainHandItem());
        boolean offCrossbow = AnimationRuleSet.matches("crossbow", player.getOffhandItem());
        boolean mainCharged = AnimationRuleSet.matches("crossbow_hold", player.getMainHandItem());
        boolean offCharged = AnimationRuleSet.matches("crossbow_hold", player.getOffhandItem());
        if (state.crossbowChargeInitialized) {
            if (state.mainCrossbowCharged && mainCrossbow && !mainCharged) {
                state.crossbowShootTicks = animationFadeStartTicks(CROSSBOW_SHOOT, 7);
                state.crossbowShootHand = net.minecraft.world.InteractionHand.MAIN_HAND;
            } else if (state.offCrossbowCharged && offCrossbow && !offCharged) {
                state.crossbowShootTicks = animationFadeStartTicks(CROSSBOW_SHOOT, 7);
                state.crossbowShootHand = net.minecraft.world.InteractionHand.OFF_HAND;
            }
        }
        state.mainCrossbowCharged = mainCharged;
        state.offCrossbowCharged = offCharged;
        state.crossbowChargeInitialized = true;
        net.minecraft.world.InteractionHand hand = null;
        if (mainCharged) hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        else if (offCharged) hand = net.minecraft.world.InteractionHand.OFF_HAND;
        // While sprinting, the run-synchronised action overlay owns both arms.
        // Fade the stationary charged pose out so the two layers do not fight.
        boolean sprintingWithCrossbow = useItemRunOverlay(state.animation,
                player.isSprinting(), player.isUsingItem()) && (mainCrossbow || offCrossbow);
        boolean wanted = hand != null && !player.isUsingItem() && !sprintingWithCrossbow
                && !state.boatRowing && !isTraversal(state.animation);
        state.crossbowHolding = wanted;
        if (hand != null) state.crossbowHoldHand = hand;
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, CROSSBOW_HOLD_CONTROLLER);
        if (!(layer instanceof PlayerAnimationController controller) || wanted == state.crossbowHoldPlaying) return;
        controller.unpause();
        if (wanted) controller.replaceAnimationWithFade(
                AbstractFadeModifier.standardFadeIn(actionFadeInTicks(4), TRANSITION_EASING), CROSSBOW_HOLD);
        else controller.replaceAnimationWithFade(
                AbstractFadeModifier.standardFadeIn(actionFadeOutTicks(4), TRANSITION_EASING), NEUTRAL);
        state.crossbowHoldPlaying = wanted;
    }

    private static void tickTorchOverlay(AbstractClientPlayer player, MovementState state) {
        net.minecraft.world.InteractionHand hand = heldTorchHand(player);
        boolean sprintingWithTorch = useItemRunOverlay(state.animation,
                player.isSprinting(), player.isUsingItem()) && hand != null;
        boolean leftArm = hand != null && physicalArm(player, hand)
                == net.minecraft.world.entity.HumanoidArm.LEFT;
        // Let both arms follow the paddles; restore the hold pose when rowing stops.
        boolean holdWanted = hand != null && !player.isUsingItem() && !sprintingWithTorch
                && !state.boatRowing && !isTraversal(state.animation);
        ResourceLocation runWanted = sprintingWithTorch
                ? leftArm ? SPRINT_TORCH_LEFT : SPRINT_TORCH : null;
        state.torchHolding = holdWanted || runWanted != null;
        if (hand != null) state.torchHand = hand;

        var holdLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, TORCH_HOLD_CONTROLLER);
        if (holdLayer instanceof PlayerAnimationController holdController
                && holdWanted != state.torchHoldPlaying) {
            holdController.unpause();
            holdController.replaceAnimationWithFade(
                    AbstractFadeModifier.standardFadeIn(
                            holdWanted ? actionFadeInTicks(4) : actionFadeOutTicks(4), TRANSITION_EASING),
                    holdWanted ? TORCH_HOLD : NEUTRAL);
            state.torchHoldPlaying = holdWanted;
        }

        var runLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, TORCH_RUN_CONTROLLER);
        if (!(runLayer instanceof PlayerAnimationController runController)) return;
        if (!java.util.Objects.equals(runWanted, state.torchRunAnimation)) {
            runController.unpause();
            runController.removeModifierIf(modifier -> modifier instanceof SpeedModifier);
            state.torchRunSpeed = null;
            if (runWanted == null) {
                replaceItemRunOverlay(runController, NEUTRAL, 0.0F);
            } else {
                float startTick = 0.0F;
                var movement = PlayerAnimationAccess.getPlayerAnimationLayer(player, MOVEMENT_CONTROLLER);
                if (movement instanceof PlayerAnimationController movementController) {
                    float phase = normalizedMovementPhase(movementController, true);
                    var target = PlayerAnimResources.getAnimation(runWanted);
                    if (phase >= 0.0F && target != null) startTick = phase * target.length();
                }
                replaceItemRunOverlay(runController, runWanted, startTick);
                state.torchRunSpeed = new SpeedModifier(state.playbackSpeed);
                runController.addModifierLast(state.torchRunSpeed);
            }
            state.torchRunAnimation = runWanted;
        } else if (runWanted != null && state.torchRunSpeed != null) {
            state.torchRunSpeed.speed = state.playbackSpeed;
        }
    }

    static boolean useItemRunOverlay(ResourceLocation movement, boolean sprinting, boolean usingItem) {
        // The selected locomotion clip owns this decision, not ground contact.
        // Run-jump holds and short step-downs keep the run clip alive. Dropping
        // its item overlay at each takeoff restarts the fade and playback clock
        // on every landing, and also briefly enables the stationary hold poses.
        return isRunAnimation(movement) && sprinting && !usingItem;
    }

    private static void replaceItemRunOverlay(PlayerAnimationController controller,
                                              ResourceLocation animation, float startTick) {
        controller.replaceAnimationWithFade(
                AbstractFadeModifier.standardFadeIn(ITEM_RUN_FADE_TICKS, TRANSITION_EASING), animation);
        // Synchronize the destination without retriggering it after installing
        // the fade. Playback speed and the underlying locomotion clock stay intact.
        if (controller instanceof PhaseAwarePlayerAnimationController phaseController) {
            phaseController.startAt(startTick);
        }
    }

    static net.minecraft.world.entity.HumanoidArm physicalArm(
            net.minecraft.world.entity.LivingEntity player, net.minecraft.world.InteractionHand hand) {
        return hand == net.minecraft.world.InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
    }

    /** Shared easing for the persistent client-side pose and direction blends. */
    private static float sineEase(float progress) {
        return 0.5F - 0.5F * (float) Math.cos(Math.PI * progress);
    }

    private static float runJumpLegSpreadRadians(MovementState state, float partialTick) {
        float weight = sineEase(net.minecraft.util.Mth.lerp(partialTick,
                state.previousRunJumpLegSpread, state.runJumpLegSpread));
        double verticalSpeed = net.minecraft.util.Mth.lerp((double) partialTick,
                state.previousRunJumpVerticalSpeed, state.runJumpVerticalSpeed);
        return (float) Math.toRadians(VividMoveClientConfig.runJumpLegSpreadDegrees())
                * weight * runJumpLegSpreadMultiplier(verticalSpeed);
    }

    // Scaling through neutral avoids a two-spread snap when the running leg
    // crosses vertical in midair. Undo exactly the same map when capturing a fade.
    static float runJumpPitch(float pitch, float spread, boolean undo) {
        float neutral = (float) Math.toRadians(10);
        float range = undo ? neutral + spread : neutral;
        float weight = Math.clamp(pitch / range, -1.0F, 1.0F);
        return pitch + (undo ? -spread : spread) * weight;
    }

    static float runJumpLegSpreadMultiplier(double verticalSpeed) {
        // 0.42 blocks/tick is the ordinary jump's launch speed. Use speed
        // magnitude so rising and falling have the same spread response.
        float speedWeight = sineEase(net.minecraft.util.Mth.clamp(
                (float) (Math.abs(verticalSpeed) / 0.42D), 0.0F, 1.0F));
        return net.minecraft.util.Mth.lerp(speedWeight, 1.5F, 0.4F);
    }

    private static void cancelLandingSpring(MovementState state) {
        state.landingAmplitude = 0.0F;
        state.landingTicks = LANDING_EFFECT_TICKS + 1;
    }

    /** Fast start with a small overshoot, then a visible settle onto the target. */
    private static float backEaseOut(float progress) {
        float t = net.minecraft.util.Mth.clamp(progress, 0.0F, 1.0F) - 1.0F;
        float overshoot = 1.35F;
        return 1.0F + (overshoot + 1.0F) * t * t * t + overshoot * t * t;
    }

    private static float approachLimited(float current, float target, float smoothing, float maximumStep) {
        return current + net.minecraft.util.Mth.clamp((target - current) * smoothing,
                -maximumStep, maximumStep);
    }

    private static float approachAngleLimited(float current, float target, float smoothing, float maximumStep) {
        float delta = net.minecraft.util.Mth.wrapDegrees(target - current);
        return net.minecraft.util.Mth.wrapDegrees(current
                + net.minecraft.util.Mth.clamp(delta * smoothing, -maximumStep, maximumStep));
    }

    private static void updateMotionInertia(AbstractClientPlayer player, MovementState state,
                                            double motionX, double motionY, double motionZ,
                                            double accelerationX, double accelerationY, double accelerationZ,
                                            boolean suddenInputStop) {
        state.previousInertiaForward = state.inertiaForward;
        state.previousInertiaSide = state.inertiaSide;
        state.previousInertiaVertical = state.inertiaVertical;
        state.previousSpeedLean = state.speedLean;
        double yaw = Math.toRadians(player.yBodyRot);
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        double rightX = Math.cos(yaw), rightZ = Math.sin(yaw);
        // Acceleration injects momentum in the opposite direction: accelerating
        // makes the pose trail behind, while an abrupt stop carries it forward.
        float forwardImpulse = (float) -(accelerationX * forwardX
                + accelerationZ * forwardZ) * 16.0F;
        float sideImpulse = (float) -(accelerationX * rightX
                + accelerationZ * rightZ) * 16.0F;
        if (state.groundMotion.active()) {
            // GroundMotion owns horizontal travel. Clear the old spring before takeoff
            // so it cannot replay the last ground impulse on the first airborne frame.
            forwardImpulse = sideImpulse = 0;
            state.inertiaForward = state.inertiaSide = 0;
            state.inertiaForwardVelocity = state.inertiaSideVelocity = 0;
            state.limbInertiaForward = state.limbInertiaSide = 0;
        } else if (suddenInputStop) {
            // Vanilla friction removes speed over several ticks, so acceleration
            // alone understates an intentional key-release stop. Add one impulse
            // from the velocity carried into that edge. This branch never runs
            // during an ordinary direction change, preserving turning inertia.
            double previousMotionX = motionX - accelerationX;
            double previousMotionZ = motionZ - accelerationZ;
            forwardImpulse += (float) (previousMotionX * forwardX
                    + previousMotionZ * forwardZ) * 8.0F;
            sideImpulse += (float) (previousMotionX * rightX
                    + previousMotionZ * rightZ) * 8.0F;
        }
        float horizontalImpulseLimit = suddenInputStop ? 3.0F : 2.1F;
        forwardImpulse = net.minecraft.util.Mth.clamp(
                forwardImpulse, -horizontalImpulseLimit, horizontalImpulseLimit);
        sideImpulse = net.minecraft.util.Mth.clamp(
                sideImpulse, -horizontalImpulseLimit, horizontalImpulseLimit);
        float verticalImpulse = net.minecraft.util.Mth.clamp((float) -accelerationY * 9.0F, -1.6F, 1.6F);
        state.inertiaForwardVelocity = MovementInertia.springVelocity(state.inertiaForward,
                state.inertiaForwardVelocity, forwardImpulse, 0.24F, 0.72F,
                MovementInertia.MAX_HORIZONTAL_STEP);
        state.inertiaSideVelocity = MovementInertia.springVelocity(state.inertiaSide,
                state.inertiaSideVelocity, sideImpulse, 0.24F, 0.72F,
                MovementInertia.MAX_HORIZONTAL_STEP);
        state.inertiaVerticalVelocity = MovementInertia.springVelocity(state.inertiaVertical,
                state.inertiaVerticalVelocity, verticalImpulse, 0.24F, 0.72F,
                MovementInertia.MAX_VERTICAL_STEP);
        state.inertiaForward = net.minecraft.util.Mth.clamp(
                state.inertiaForward + state.inertiaForwardVelocity, -2.4F, 2.4F);
        state.inertiaSide = net.minecraft.util.Mth.clamp(
                state.inertiaSide + state.inertiaSideVelocity, -2.4F, 2.4F);
        state.inertiaVertical = net.minecraft.util.Mth.clamp(
                state.inertiaVertical + state.inertiaVerticalVelocity, -1.6F, 1.6F);
        state.previousLimbInertiaForward = state.limbInertiaForward;
        state.previousLimbInertiaSide = state.limbInertiaSide;
        state.previousLimbInertiaVertical = state.limbInertiaVertical;
        // Limbs follow the body's stored momentum a fraction later.
        state.limbInertiaForward += (state.previousInertiaForward - state.limbInertiaForward) * 0.34F;
        state.limbInertiaSide += (state.previousInertiaSide - state.limbInertiaSide) * 0.34F;
        state.limbInertiaVertical += (state.previousInertiaVertical - state.limbInertiaVertical) * 0.34F;
        float speed = (float) Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ);
        float targetLean = net.minecraft.util.Mth.clamp((speed - 0.22F) / 0.95F, 0.0F, 1.0F);
        state.speedLeanVelocity = springVelocity(state.speedLean, state.speedLeanVelocity, targetLean);
        state.speedLean = net.minecraft.util.Mth.clamp(state.speedLean + state.speedLeanVelocity, -0.08F, 1.08F);
    }

    private static float springVelocity(float value, float velocity, float target) {
        return (velocity + (target - value) * 0.24F) * 0.68F;
    }

    private static void updateLeashPull(AbstractClientPlayer player, MovementState state) {
        state.previousLeashForward = state.leashForward;
        state.previousLeashSide = state.leashSide;
        float targetForward = 0.0F;
        float targetSide = 0.0F;
        net.minecraft.world.phys.Vec3 strongest = null;
        double strongestTension = 0.0D;
        net.minecraft.client.multiplayer.ClientLevel level =
                (net.minecraft.client.multiplayer.ClientLevel) player.level();
        for (net.minecraft.world.entity.Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof net.minecraft.world.entity.Leashable leashable)
                    || leashable.getLeashHolder() != player) continue;
            net.minecraft.world.phys.Vec3 delta = entity.position().subtract(player.position());
            double distance = delta.horizontalDistance();
            // A slack lead should not move the player. The response builds
            // smoothly once the mob pulls outside its comfortable radius.
            double tension = net.minecraft.util.Mth.clamp((distance - 3.5D) / 4.5D, 0.0D, 1.0D);
            if (tension > strongestTension && distance > 1.0E-4D) {
                strongestTension = tension;
                strongest = delta.scale(1.0D / distance);
            }
        }
        if (strongest != null) {
            double yaw = Math.toRadians(player.yBodyRot);
            double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
            double rightX = Math.cos(yaw), rightZ = Math.sin(yaw);
            targetForward = (float) ((strongest.x * forwardX + strongest.z * forwardZ) * strongestTension);
            targetSide = (float) ((strongest.x * rightX + strongest.z * rightZ) * strongestTension);
        }
        state.leashForwardVelocity = (state.leashForwardVelocity
                + (targetForward - state.leashForward) * 0.20F) * 0.70F;
        state.leashSideVelocity = (state.leashSideVelocity
                + (targetSide - state.leashSide) * 0.20F) * 0.70F;
        state.leashForward = net.minecraft.util.Mth.clamp(
                state.leashForward + state.leashForwardVelocity, -1.0F, 1.0F);
        state.leashSide = net.minecraft.util.Mth.clamp(
                state.leashSide + state.leashSideVelocity, -1.0F, 1.0F);
    }

    public static void applyLeashPull(AbstractClientPlayer player, PoseStack poses,
                                      ModelPart body, ModelPart leftArm, ModelPart rightArm,
                                      ModelPart leftLeg, ModelPart rightLeg, float partialTick) {
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null) return;
        float forward = net.minecraft.util.Mth.lerp(partialTick,
                state.previousLeashForward, state.leashForward);
        float side = net.minecraft.util.Mth.lerp(partialTick,
                state.previousLeashSide, state.leashSide);
        float amount = (float) Math.hypot(forward, side);
        if (amount < 0.002F) return;
        poses.translate(-side * 0.025F, 0.0F, forward * 0.018F);
        poses.mulPose(Axis.XP.rotationDegrees(-forward * 3.5F));
        poses.mulPose(Axis.ZP.rotationDegrees(side * 4.0F));
        body.xRot -= (float) Math.toRadians(forward * 2.0F);
        body.zRot += (float) Math.toRadians(side * 2.4F);
        // Limbs trail the root by visibly different amounts, which keeps the
        // feedback from reading as a rigid translation of the whole model.
        leftArm.xRot += (float) Math.toRadians(forward * 3.0F);
        rightArm.xRot += (float) Math.toRadians(forward * 4.0F);
        leftArm.zRot -= (float) Math.toRadians(side * 3.2F);
        rightArm.zRot -= (float) Math.toRadians(side * 4.1F);
        leftLeg.xRot += (float) Math.toRadians(forward * 1.8F);
        rightLeg.xRot += (float) Math.toRadians(forward * 2.5F);
        leftLeg.zRot -= (float) Math.toRadians(side * 1.5F);
        rightLeg.zRot -= (float) Math.toRadians(side * 2.1F);
    }

    // Keep the existing configuration keys. A speed cue now rotates the
    // upper body about the waist, so even high velocity cannot change limb length.
    private static float momentumPitch(MovementState state, float partialTick) {
        if (state.teleportTicks > 0) {
            float t = (state.teleportTicks - partialTick) / EntityTeleportAnimation.DURATION_TICKS;
            return 7 * t * (float) Math.sin(t * Math.PI) * VividMoveClientConfig.teleportEffectsStrength();
        }
        if (!VividMoveClientConfig.motionStretch()) return 0;
        float speed = net.minecraft.util.Mth.lerp(partialTick, state.previousSpeedLean, state.speedLean);
        return Math.clamp(speed * 4 * VividMoveClientConfig.motionStretchStrength(), 0, 7);
    }

    public static void applyMotionInertiaRoot(AbstractClientPlayer player,
                                              com.mojang.blaze3d.vertex.PoseStack poses,
                                              float partialTick) {
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null) return;
        if (state.groundMotion.active()) {
            if (isInventoryPlayerPreview() || state.ambientIdleActive || hasHigherPriorityAnimation(player)
                    || SimulatedLegIkClient.stepping(player)) return;
            state.displayedSupport = supportShift(player, state, partialTick);
            groundLoad(state, partialTick).shiftHips(poses, state.displayedSupport);
            return;
        }
        if (!VividMoveClientConfig.runInertia() && !VividMoveClientConfig.walkInertia()) return;
        float runWeight = net.minecraft.util.Mth.lerp(partialTick,
                state.previousRunInertiaWeight, state.runInertiaWeight);
        if (runWeight < 0.002F) return;
        float forward = net.minecraft.util.Mth.lerp(partialTick,
                state.previousInertiaForward, state.inertiaForward) * runWeight;
        float side = net.minecraft.util.Mth.lerp(partialTick,
                state.previousInertiaSide, state.inertiaSide) * runWeight;
        float vertical = net.minecraft.util.Mth.lerp(partialTick,
                state.previousInertiaVertical, state.inertiaVertical) * runWeight;
        poses.translate(-side * 0.038F, vertical * 0.016F, forward * 0.052F);
        poses.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-forward * 8.5F));
        poses.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(side * 7.0F));
    }

    private static void updateRunningTurnTilt(AbstractClientPlayer player, MovementState state,
                                              ResourceLocation wanted, boolean resetSample) {
        if (resetSample) {
            state.runningTurnTilt = 0;
            state.upperBodyTurnYaw = 0;
        }
        state.previousRunningTurnTilt = state.runningTurnTilt;
        float viewYaw = player instanceof net.minecraft.client.player.LocalPlayer
                ? player.getYRot() : player.yHeadRot;
        if (!state.runningTurnYawInitialized || resetSample) {
            state.lastRunningTurnYaw = viewYaw;
            state.runningTurnYawInitialized = true;
        }
        float yawDelta = net.minecraft.util.Mth.wrapDegrees(viewYaw - state.lastRunningTurnYaw);
        state.lastRunningTurnYaw = viewYaw;
        state.previousUpperBodyTurnYaw = state.upperBodyTurnYaw;
        float travelTurn = state.groundMotion.turnDegrees();
        float viewLead = Math.abs(yawDelta) < 90.0F ? yawDelta * 0.40F : 0.0F;
        float upperBodyTurnTarget = net.minecraft.util.Mth.clamp(viewLead + travelTurn * 0.22F, -8, 8);
        float upperBodyTurnResponse = Math.abs(upperBodyTurnTarget) > 0.01F ? 0.55F : 0.30F;
        state.upperBodyTurnYaw += (upperBodyTurnTarget - state.upperBodyTurnYaw)
                * upperBodyTurnResponse;
        if (Math.abs(state.upperBodyTurnYaw) < 0.01F && upperBodyTurnTarget == 0.0F) {
            state.upperBodyTurnYaw = 0.0F;
        }
        boolean runningOnGround = state.groundMotion.active() && isRunAnimation(wanted);
        float maximum = VividMoveClientConfig.runningTiltMaxDegrees();
        float target = VividMoveClientConfig.runningTilt() && runningOnGround
                ? net.minecraft.util.Mth.clamp(travelTurn / 18.0F, -1.0F, 1.0F) * maximum
                : 0.0F;
        float response = Math.abs(target) > Math.abs(state.runningTurnTilt) ? 0.65F : 0.28F;
        state.runningTurnTilt += (target - state.runningTurnTilt) * response;
        state.runningTurnTilt = net.minecraft.util.Mth.clamp(
                state.runningTurnTilt, -maximum, maximum);
        if (Math.abs(state.runningTurnTilt) < 0.02F && target == 0.0F) state.runningTurnTilt = 0.0F;
    }

    public static void applyRunningTurnTilt(AbstractClientPlayer player,
                                            com.mojang.blaze3d.vertex.PoseStack poses,
                                            float partialTick) {
        if (!VividMoveClientConfig.runningTilt() || isInventoryPlayerPreview()) return;
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null || !state.groundMotion.active() || hasHigherPriorityAnimation(player)
                || SimulatedLegIkClient.stepping(player)) return;
        float tilt = net.minecraft.util.Mth.lerp(partialTick,
                state.previousRunningTurnTilt, state.runningTurnTilt);
        if (Math.abs(tilt) < 0.02F) return;
        // Bank about the hips. Rotating around the neck sweeps both soles sideways.
        poses.translate(0, 0.75F, 0);
        poses.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-tilt));
        poses.translate(0, -0.75F, 0);
    }

    private static void updateSmoothedHead(AbstractClientPlayer player, MovementState state) {
        float targetYaw = player instanceof net.minecraft.client.player.LocalPlayer
                ? player.getYRot() : player.yHeadRot;
        float targetPitch = player.getXRot();
        boolean yawDiscontinuity = state.rawViewYawInitialized
                && Math.abs(targetYaw - state.lastRawViewYaw) > 180.0F;
        state.lastRawViewYaw = targetYaw;
        state.rawViewYawInitialized = true;
        if (!state.smoothedHeadInitialized || yawDiscontinuity) {
            // A sampled jump beyond half a turn has no reliable winding: it
            // may be a very fast mouse turn or merely the raw yaw crossing its
            // numeric wrap. Rebase every dependent head state together. If
            // only the final Euler reference is reset, the delayed yaw and
            // anatomical-side latch can still disagree and make the body
            // compensation solve through a downward-facing intermediate.
            state.smoothedViewYaw = targetYaw;
            state.previousSmoothedViewYaw = targetYaw;
            state.smoothedViewPitch = targetPitch;
            state.previousSmoothedViewPitch = targetPitch;
            state.smoothedHeadInitialized = true;
            state.relativeHeadYawInitialized = false;
            state.headRotationInitialized = false;
            return;
        }
        state.previousSmoothedViewYaw = state.smoothedViewYaw;
        state.previousSmoothedViewPitch = state.smoothedViewPitch;
        boolean aiming = bowPose(state.actionAnimation) || player.isUsingItem()
                && player.getUseItem().getUseAnimation() == net.minecraft.world.item.UseAnim.BOW;
        float follow = aiming ? 1 : IDLE.equals(state.animation) ? IDLE_HEAD_ROTATION_FOLLOW : HEAD_ROTATION_FOLLOW;
        state.smoothedViewYaw = net.minecraft.util.Mth.wrapDegrees(
                state.smoothedViewYaw + net.minecraft.util.Mth.wrapDegrees(
                        targetYaw - state.smoothedViewYaw) * follow);
        state.smoothedViewPitch += (targetPitch - state.smoothedViewPitch) * follow;
    }

    private static void updateStableRelativeHeadYaw(AbstractClientPlayer player, MovementState state) {
        state.previousRelativeHeadYaw = state.relativeHeadYaw;
        float bodyYaw = effectiveRendererBodyYaw(player, 1.0F);
        float raw = net.minecraft.util.Mth.wrapDegrees(state.smoothedViewYaw - bodyYaw);
        if (!state.relativeHeadYawInitialized) {
            state.relativeHeadYaw = net.minecraft.util.Mth.clamp(raw, -85.0F, 85.0F);
            state.previousRelativeHeadYaw = state.relativeHeadYaw;
            state.relativeHeadYawInitialized = true;
            return;
        }

        float target;
        if (Math.abs(raw) <= 85.0F) {
            target = raw;
        } else if (Math.abs(state.relativeHeadYaw) >= 70.0F
                && Math.signum(raw) != Math.signum(state.relativeHeadYaw)) {
            // The view crossed directly behind the body. +180 and -180 are
            // the same direction, so retain the side already chosen instead
            // of flashing between the two anatomical yaw limits.
            target = Math.copySign(85.0F, state.relativeHeadYaw);
        } else {
            target = Math.copySign(85.0F, raw);
        }
        // The delayed view sample already supplies the inertia. Do not impose
        // a second maximum turn speed here: that turns large rotations into a
        // constant-rate catch-up instead of the requested longer idle delay.
        state.relativeHeadYaw = target;
    }

    private static boolean hasUpperBodyAnimation(AbstractClientPlayer player, MovementState state) {
        return ACTIVE.containsKey(player.getId())
                || state.crossbowHolding
                || state.actionAnimation != null && !NEUTRAL.equals(state.actionAnimation);
    }

    /** Lightweight item actions must not invoke the fast non-idle body recenter. */
    private static boolean preservesIdleFacing(MovementState state) {
        return state.itemSwitchTicks < ITEM_SWITCH_TICKS
                || EAT.equals(state.actionAnimation) || DRINK.equals(state.actionAnimation)
                || isDrawAnimation(state.actionAnimation);
    }

    private static boolean isDrawAnimation(ResourceLocation animation) {
        return DRAW_SWORD.equals(animation) || DRAW_SWORD_2.equals(animation)
                || DRAW_TOOL.equals(animation) || DRAW_TOOL_2.equals(animation)
                || DRAW_BOW.equals(animation) || DRAW_TRIDENT.equals(animation);
    }

    public static boolean isAmbientIdleActive(AbstractClientPlayer player) {
        MovementState state = MOVEMENT.get(player.getId());
        return state != null && state.ambientIdleActive;
    }

    public static boolean isIdleMovement(AbstractClientPlayer player) {
        MovementState state = MOVEMENT.get(player.getId());
        return state == null || state.animation == null || IDLE.equals(state.animation);
    }

    /**
     * Generic PAL compatibility boundary. Vivid Move occupies only its own
     * negative base priorities; any active layer above combat owns the final
     * authored pose, so renderer-side IK/head corrections must stand down.
     */
    public static boolean hasHigherPriorityAnimation(AbstractClientPlayer player) {
        if (BetterCombatCompat.isAnimationActive(player)
                || ParCoolCompat.isAnimationActive(player)) return true;
        try {
            for (var layer : PlayerAnimationAccess.getPlayerAnimManager(player).getLayers()) {
                if (!(layer.right() instanceof PalHeadAnimation)
                        && layer.left() > COMBAT_PRIORITY && layer.right().isActive()) return true;
            }
        } catch (IllegalArgumentException ignored) {
            // The manager may not exist during the player's first render.
        }
        return false;
    }

    private static int randomAmbientDelay(AbstractClientPlayer player) {
        int minimum = VividMoveClientConfig.idleMinimumSeconds() * 20;
        int maximum = Math.max(minimum, VividMoveClientConfig.idleMaximumSeconds() * 20);
        return minimum + (maximum == minimum ? 0 : player.getRandom().nextInt(maximum - minimum + 1));
    }

    private static void updateMinecartFacing(AbstractClientPlayer player, MovementState state,
                                             boolean minecartPassenger) {
        state.previousMinecartBodyYaw = state.minecartBodyYaw;
        if (!minecartPassenger) { state.minecartFacingInitialized = false; return; }
        float railYaw = VehiclePlacementAnimation.minecartTrackYaw(
                (net.minecraft.world.entity.vehicle.AbstractMinecart) player.getVehicle());
        float reverseYaw = net.minecraft.util.Mth.wrapDegrees(railYaw + 180.0F);
        float view = player instanceof net.minecraft.client.player.LocalPlayer ? player.getYRot() : player.yHeadRot;
        float desired = Math.abs(net.minecraft.util.Mth.wrapDegrees(view - railYaw))
                <= Math.abs(net.minecraft.util.Mth.wrapDegrees(view - reverseYaw)) ? railYaw : reverseYaw;
        if (!state.minecartFacingInitialized) {
            state.minecartBodyYaw = desired;
            state.previousMinecartBodyYaw = desired;
            state.minecartFacingInitialized = true;
        } else {
            state.minecartBodyYaw = approachAngleLimited(state.minecartBodyYaw, desired, 0.24F, 5.0F);
        }
    }

    private static Direction ladderWall(AbstractClientPlayer player, boolean excluded) {
        if (excluded || player.isPassenger() || player.getAbilities().flying || !player.onClimbable()) return null;
        var block = player.level().getBlockState(player.blockPosition());
        if (!(block.getBlock() instanceof LadderBlock)) return null;
        if (player.onGround() && !player.isShiftKeyDown() && player.getDeltaMovement().y <= 0.0D) return null;
        return block.getValue(LadderBlock.FACING).getOpposite();
    }

    static boolean isTraversing(AbstractClientPlayer player) {
        MovementState state = MOVEMENT.get(player.getId());
        return player.isVisuallyCrawling() || state != null && (isTraversal(state.animation) || state.crawlExit);
    }

    private static boolean isTraversal(ResourceLocation animation) {
        return LADDER.equals(animation) || CRAWL.equals(animation);
    }

    private static void updateIdleBodyFacing(AbstractClientPlayer player, MovementState state,
                                             boolean idle, Direction wall, boolean striding) {
        state.previousStrideWeight = state.strideWeight;
        state.strideWeight += ((striding ? 1 : 0) - state.strideWeight) * 0.38F;
        state.previousFocus = state.focus;
        boolean focused = hasUpperBodyAnimation(player, state) && !preservesIdleFacing(state);
        state.focus += ((focused ? 1 : 0) - state.focus) * (focused ? 0.58F : 0.34F);
        float rawYaw = player instanceof net.minecraft.client.player.LocalPlayer
                ? player.getYRot() : player.yHeadRot;
        float viewYaw = state.smoothedHeadInitialized && (idle || striding)
                ? net.minecraft.util.Mth.rotLerp(Math.max(state.strideWeight, state.focus),
                        state.smoothedViewYaw, rawYaw) : rawYaw;
        if (!state.idleFacingInitialized) {
            state.idleBodyYaw = player.yBodyRot;
            state.previousIdleBodyYaw = state.idleBodyYaw;
            state.idleLegYaw = player.yBodyRot;
            state.previousIdleLegYaw = state.idleLegYaw;
            state.idleFacingInitialized = true;
        } else {
            state.previousIdleBodyYaw = state.idleBodyYaw;
            state.previousIdleLegYaw = state.idleLegYaw;
        }

        if ((!idle && !striding) || state.ambientIdleActive) state.pelvisVelocity = 0;
        if (wall != null) {
            float wallYaw = (float) Math.toDegrees(Math.atan2(-wall.getStepX(), wall.getStepZ()));
            state.idleBodyYaw = approachAngleLimited(state.idleBodyYaw, wallYaw, 1.0F, 45.0F);
            state.idleLegYaw = state.idleBodyYaw;
            state.idleTurn.reset();
            return;
        }

        // Ambient idles temporarily own the rendered model's facing. The view
        // and player aim still rotate normally; only the authored model stays
        // aligned with the facing captured when the idle began.
        if (state.ambientIdleActive) {
            state.idleTurn.reset();
            return;
        }

        if (!idle && !striding) {
            state.idleBodyYaw = approachAngleLimited(state.idleBodyYaw, viewYaw, 1, 75);
            state.idleLegYaw = approachAngleLimited(state.idleLegYaw, state.idleBodyYaw, 1, 70);
            state.idleTurn.reset();
            return;
        }

        // Let the gaze lead. As a stride or a strike begins, progressively close
        // the available twist instead of switching to a second facing solver.
        float drive = Math.max(state.strideWeight, state.focus);
        float headDelta = net.minecraft.util.Mth.wrapDegrees(viewYaw - state.idleBodyYaw);
        float follow = GroundMotion.followOutside(headDelta, 31 * (1 - drive));
        float bodySpeed = 5 + 34 * drive;
        state.idleBodyYaw = net.minecraft.util.Mth.wrapDegrees(state.idleBodyYaw
                + Math.clamp(follow * (0.32F + drive * 0.42F), -bodySpeed, bodySpeed));
        float twist = net.minecraft.util.Mth.wrapDegrees(state.idleBodyYaw - state.idleLegYaw);
        float travel = GroundMotion.followOutside(twist, 6 * (1 - drive));
        float limit = striding ? LEG_YAW_MAX_SPEED + state.strideWeight * 29 : LEG_YAW_MAX_SPEED;
        float target = Math.clamp(travel * (0.31F + 0.32F * drive), -limit, limit);
        state.pelvisVelocity += (target - state.pelvisVelocity) * (0.45F + drive * 0.30F);
        float turn = Math.clamp(state.pelvisVelocity, -limit, limit);
        if (Math.abs(turn) > Math.abs(twist)) {
            turn = twist;
            state.pelvisVelocity = 0;
        }
        state.idleLegYaw = net.minecraft.util.Mth.wrapDegrees(state.idleLegYaw + turn);
        if (striding) state.idleTurn.reset();
        else state.idleTurn.advance(turn);
    }

    private static MovementDirection direction8(boolean moving, double forward, double side) {
        if (!moving || Math.hypot(forward, side) < GROUND_MOVEMENT_STOP_SPEED) {
            return MovementDirection.NONE;
        }
        int octant = (int) Math.round(Math.atan2(side, forward) / (Math.PI / 4.0D));
        if (octant < 0) octant += 8;
        return switch (octant & 7) {
            case 0 -> MovementDirection.FORWARD;
            case 1 -> MovementDirection.FRONT_LEFT;
            case 2 -> MovementDirection.LEFT;
            case 3 -> MovementDirection.BACK_LEFT;
            case 4 -> MovementDirection.BACK;
            case 5 -> MovementDirection.BACK_RIGHT;
            case 6 -> MovementDirection.RIGHT;
            default -> MovementDirection.FRONT_RIGHT;
        };
    }

    private static ResourceLocation airborneAnimation(MovementDirection direction, boolean down) {
        return switch (direction) {
            case NONE -> down ? JUMP_DOWN : JUMP_UP;
            case FORWARD, FRONT_LEFT, FRONT_RIGHT -> down ? JUMP_FRONT_DOWN : JUMP_FRONT;
            case LEFT -> down ? JUMP_LEFT_DOWN : JUMP_LEFT;
            case RIGHT -> down ? JUMP_RIGHT_DOWN : JUMP_RIGHT;
            case BACK, BACK_LEFT, BACK_RIGHT -> down ? JUMP_BACK_DOWN : JUMP_BACK;
        };
    }

    private static boolean isForwardDirection(MovementDirection direction) {
        return direction == MovementDirection.FORWARD
                || direction == MovementDirection.FRONT_LEFT
                || direction == MovementDirection.FRONT_RIGHT;
    }

    private static ResourceLocation selectedRunAnimation() {
        return VividMoveClientConfig.runStyle() == VividMoveClientConfig.RunStyle.STYLE_2
                ? RUN_2 : RUN;
    }

    private static boolean isRunAnimation(ResourceLocation animation) {
        return RUN.equals(animation) || RUN_2.equals(animation);
    }

    private static boolean isWalkAnimation(ResourceLocation animation) {
        return WALK.equals(animation) || WALK_BACK.equals(animation)
                || WALK_LEFT.equals(animation) || WALK_RIGHT.equals(animation);
    }

    static boolean localGroundMovementActive(boolean movementInput, boolean sneaking,
                                             double actualHorizontalSpeed) {
        if (movementInput) return actualHorizontalSpeed > GROUND_MOVEMENT_STOP_SPEED;
        // Complete the short braking step, but leave crouch-at-edge and standstill alone.
        return !sneaking && actualHorizontalSpeed > 0.025D;
    }

    private static ResourceLocation swimAnimation(MovementDirection direction) {
        return switch (direction) {
            case NONE -> FLOAT;
            case FORWARD, FRONT_LEFT, FRONT_RIGHT -> SWIM_FORWARD;
            case LEFT -> SWIM_LEFT;
            case RIGHT -> SWIM_RIGHT;
            case BACK, BACK_LEFT, BACK_RIGHT -> SWIM_BACK;
        };
    }

    private static boolean sameAnimationFamily(ResourceLocation current, ResourceLocation next) {
        if (current == null || next == null || IDLE.equals(current) || IDLE.equals(next)) return false;
        if (isTraversal(current) || isTraversal(next)) return false;
        boolean currentAir = isAirAnimation(current);
        boolean nextAir = isAirAnimation(next);
        boolean currentSwim = isSwimAnimation(current);
        boolean nextSwim = isSwimAnimation(next);
        if (currentSwim || nextSwim) return currentSwim && nextSwim;
        return currentAir == nextAir;
    }

    private static boolean isAirAnimation(ResourceLocation animation) {
        return JUMP.equals(animation) || animation != null && animation.getPath().startsWith("jump_");
    }

    private static boolean isSwimAnimation(ResourceLocation animation) {
        return FLOAT.equals(animation) || FLOAT_UP.equals(animation) || SWIM_SPRINT.equals(animation)
                || SWIM_FORWARD.equals(animation) || SWIM_BACK.equals(animation)
                || SWIM_LEFT.equals(animation) || SWIM_RIGHT.equals(animation);
    }

    static float runJumpStartTick(float animationTicks, float length) {
        if (length <= 0.0F) return animationTicks;
        float wrapped = animationTicks % length;
        if (wrapped < 0.0F) wrapped += length;
        // PAL uses ticks (20 per second). Advance to the next requested
        // stride endpoint without rounding the authored 0.5833-second loop.
        if (wrapped < 5.8F) return 5.8F;
        if (wrapped < 11.6F) return 11.6F;
        return wrapped;
    }

    static float runJumpAdvanceSpeed(float remainingTicks, float airborneSpeed) {
        // Shorten only the final step so the animation reaches the endpoint
        // continuously without overshooting it or rewriting its clock.
        return remainingTicks > 0.0001F ? Math.min(1.5F, remainingTicks) : airborneSpeed;
    }

    private static void updateRunJumpAdvance(PlayerAnimationController controller,
                                              MovementState state, boolean starting, boolean holdingRun) {
        var current = controller.getCurrentAnimationInstance();
        if (!holdingRun || current == null || current.length() <= 0.0F) {
            state.runJumpAdvanceRemaining = 0.0F;
            return;
        }
        float length = current.length();
        float phaseTick = controller.getAnimationTicks() % length;
        if (phaseTick < 0.0F) phaseTick += length;
        if (starting) {
            state.runJumpAdvanceRemaining = Math.max(0.0F,
                    runJumpStartTick(phaseTick, length) - phaseTick);
        } else if (state.runJumpAdvanceRemaining > 0.0F) {
            float elapsed = phaseTick - state.runJumpAdvancePreviousTick;
            if (elapsed < 0.0F) elapsed += length;
            state.runJumpAdvanceRemaining = Math.max(0.0F, state.runJumpAdvanceRemaining - elapsed);
        }
        state.runJumpAdvancePreviousTick = phaseTick;
        state.playbackSpeed = runJumpAdvanceSpeed(state.runJumpAdvanceRemaining, state.playbackSpeed);
        if (state.speedModifier != null) state.speedModifier.speed = state.playbackSpeed;
        // Action and torch run overlays consume this same playbackSpeed later
        // in the tick, so they advance together without restarting any fades.
    }

    private static float normalizedMovementPhase(PlayerAnimationController controller, boolean synchronize) {
        if (!synchronize) return -1.0F;
        var current = controller.getCurrentAnimationInstance();
        if (current == null || current.length() <= 0.0F) return -1.0F;
        float length = current.length();
        float ticks = controller.getAnimationTicks();
        float wrapped = ((ticks % length) + length) % length;
        return wrapped / length;
    }

    private static void replaceMovement(PlayerAnimationController controller, ResourceLocation wanted,
                                        float normalizedPhase) {
        ResourceLocation next = wanted == null ? NEUTRAL : wanted;
        var target = PlayerAnimResources.getAnimation(next);
        if (target == null) {
            VividMove.LOGGER.warn("PAL movement animation {} was not found", next);
            return;
        }
        MovementPoseBlendModifier blend = movementBlend(controller);
        if (blend != null) blend.captureDisplayedPose();
        MovementState state = blend == null ? null : MOVEMENT.get(blend.player.getId());
        if (state != null) {
            boolean previousStride = isWalkAnimation(state.animation) || isRunAnimation(state.animation);
            state.startSupport = state.displayedSupport;
            state.finishingStride = previousStride && IDLE.equals(next) && state.groundMotion.active();
            if (state.finishingStride) {
                float phase = normalizedMovementPhase(controller, true);
                state.footing.beginStop(leftPhase(state.animation, Math.max(0, phase)), isRunAnimation(state.animation));
            }
            state.blendGroundLegs = (previousStride || IDLE.equals(state.animation))
                    && (isWalkAnimation(next) || isRunAnimation(next));
            state.reversingStride = previousStride && state.blendGroundLegs && state.groundMotion.reversing();
            boolean currentAir = isAirAnimation(state.animation);
            boolean nextAir = isAirAnimation(next);
            boolean swimTransition = isSwimAnimation(state.animation) || isSwimAnimation(next);
            boolean optimizedRunJump = isRunAnimation(state.animation) && nextAir
                    && state.runJumpTransitionPending;
            if (isTraversal(state.animation) || isTraversal(next)) state.poseBlendDurationTicks = 3;
            else if (swimTransition) state.poseBlendDurationTicks = SWIM_FADE_TICKS;
            else if (optimizedRunJump) state.poseBlendDurationTicks = RUN_AIR_FADE_TICKS;
            else if (currentAir && nextAir) state.poseBlendDurationTicks = 2;
            else if (currentAir) state.poseBlendDurationTicks = AIR_GROUND_FADE_TICKS;
            else if (!currentAir && nextAir) {
                state.poseBlendDurationTicks = state.passiveGroundAirTransition
                        ? STEP_DOWN_AIR_FADE_TICKS : GROUND_AIR_FADE_TICKS;
            } else {
                state.poseBlendDurationTicks = IDLE.equals(next)
                        ? MOVEMENT_STOP_FADE_TICKS : MOVEMENT_FADE_TICKS;
            }
            if (isRunAnimation(state.animation) && !isRunAnimation(next)) {
                state.poseBlendDurationTicks += SPRINT_FADE_OUT_EXTRA_TICKS;
            }
            state.poseBlendDurationTicks += MOVEMENT_TRANSFER_EXTRA_TICKS;
            state.poseBlendTicks = 0;
            if (optimizedRunJump) state.runJumpTransitionPending = false;
        }
        // Remove any fade left by an older runtime. Movement transitions are
        // now handled by the one persistent, render-clocked blend modifier.
        controller.removeModifierIf(modifier -> modifier instanceof AbstractFadeModifier);
        float startTick = normalizedPhase >= 0.0F && target.length() > 0.0F
                ? normalizedPhase * target.length() : 0.0F;
        controller.triggerAnimation(next, startTick);
    }

    private static MovementPoseBlendModifier movementBlend(PlayerAnimationController controller) {
        for (AbstractModifier modifier : controller.getModifiers()) {
            if (modifier instanceof MovementPoseBlendModifier blend) return blend;
        }
        return null;
    }

    private static AttackChainBlendModifier attackChainBlend(PlayerAnimationController controller) {
        for (AbstractModifier modifier : controller.getModifiers()) {
            if (modifier instanceof AttackChainBlendModifier blend) return blend;
        }
        return null;
    }

    private static float movementPlaybackSpeed(double horizontalSpeed, ResourceLocation animation,
                                               boolean walkingOnIce) {
        if (animation == null || IDLE.equals(animation) || isAirAnimation(animation)) {
            return 1.0F;
        }
        if (isWalkAnimation(animation) || isRunAnimation(animation)) {
            // Distance per PAL tick, based on each clip's support-foot sweep and contact duration.
            float distancePerTick = 0.15F;
            if (WALK_BACK.equals(animation)) distancePerTick = 0.135F;
            else if (WALK_LEFT.equals(animation) || WALK_RIGHT.equals(animation)) distancePerTick = 0.14F;
            else if (isRunAnimation(animation)) distancePerTick = 0.28F;
            float maximum = walkingOnIce && isWalkAnimation(animation) ? 1.0F : 2.5F;
            return net.minecraft.util.Mth.clamp((float) horizontalSpeed / distancePerTick, 0.0F, maximum);
        }
        float ratio = (float) horizontalSpeed / NORMAL_WATER_SPEED;
        if (ratio >= 0.88F && ratio <= 1.12F) return 1.0F;
        return net.minecraft.util.Mth.clamp(ratio, 0.35F, 2.5F);
    }

    private static boolean leftFootFirst(ResourceLocation animation) {
        return isRunAnimation(animation) || WALK_LEFT.equals(animation);
    }

    private static float leftPhase(ResourceLocation animation, float phase) {
        return leftFootFirst(animation) ? phase : (phase + 0.5F) % 1.0F;
    }

    private static float groundBlendProgress(MovementState state, float partialTick) {
        return net.minecraft.util.Mth.clamp((state.poseBlendTicks - 1 + partialTick)
                / Math.max(1, state.poseBlendDurationTicks - 1), 0, 1);
    }

    private static GroundMotion.Load groundLoad(MovementState state, float partialTick) {
        float strength = net.minecraft.util.Mth.lerp(partialTick,
                state.previousRunInertiaWeight, state.runInertiaWeight);
        float yaw = net.minecraft.util.Mth.rotLerp(partialTick, state.previousIdleLegYaw, state.idleLegYaw)
                + net.minecraft.util.Mth.rotLerp(partialTick, state.previousYaw, state.yaw);
        return state.groundMotion.sample(partialTick, yaw, strength);
    }

    private static float supportShift(AbstractClientPlayer player, MovementState state, float partialTick) {
        if (IDLE.equals(state.animation)) {
            if (state.finishingStride && state.poseBlendTicks < state.poseBlendDurationTicks) {
                return state.footing.stopLoad(groundBlendProgress(state, partialTick), state.startSupport);
            }
            return -state.idleTurn.lift(partialTick) * 0.66F;
        }
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, MOVEMENT_CONTROLLER);
        if (!(layer instanceof PlayerAnimationController controller)) return 0;
        float phase = normalizedMovementPhase(controller, true);
        if (phase < 0) return 0;
        float load = GroundFooting.strideLoad(leftPhase(state.animation, phase), isRunAnimation(state.animation));
        float elapsed = Math.max(0, state.poseBlendTicks - 1 + partialTick);
        float transfer = sineEase(Math.min(1, elapsed / 1.6F));
        return net.minecraft.util.Mth.lerp(transfer, state.startSupport, load);
    }

    static float stridePhase(AbstractClientPlayer player) {
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null || !isWalkAnimation(state.animation) && !isRunAnimation(state.animation)) return -1;
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, MOVEMENT_CONTROLLER);
        if (!(layer instanceof PlayerAnimationController controller)) return -1;
        float phase = normalizedMovementPhase(controller, true);
        return phase < 0 ? -1 : leftPhase(state.animation, phase);
    }

    public static void plantFeet(AbstractClientPlayer player, GroundFooting.Frame frame,
                                 ModelPart leftLeg, ModelPart rightLeg, float partialTick) {
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null || frame == null || isInventoryPlayerPreview()) return;
        boolean running = isRunAnimation(state.animation);
        boolean walking = isWalkAnimation(state.animation);
        boolean idle = IDLE.equals(state.animation);
        if ((!walking && !running && !idle) || state.ambientIdleActive || player.isPassenger()
                || state.crawlExit || !player.onGround() || player.isFallFlying() || player.isSwimming()
                || !playerAnimationsEnabled(player) || hasHigherPriorityAnimation(player)
                || idle && SimulatedLegIkClient.stepping(player)) {
            state.footing.reset();
            return;
        }
        double time = player.tickCount + (double) partialTick;
        if (idle) {
            ActiveAttack attack = ACTIVE.get(player.getId());
            if (attack != null && attack.timing != StrikeTiming.CUSTOM && !attack.fadeOutStarted
                    && !(state.finishingStride && state.poseBlendTicks < state.poseBlendDurationTicks)
                    && heldItemMask(player) == AnimationMask.NONE) {
                var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, CONTROLLER);
                if (layer instanceof PlayerAnimationController controller && controller.isActive()) {
                    attack.stepIntoStrike(player, state.footing, frame, leftLeg, rightLeg,
                            controller.getAnimationTicks(), partialTick);
                    return;
                }
            }
            // Settle into the authored stance before pinning both feet. Release only
            // the lifted leg when the idle turn solver takes a step.
            if (state.poseBlendTicks < state.poseBlendDurationTicks) {
                if (state.finishingStride) {
                    float progress = groundBlendProgress(state, partialTick);
                    state.footing.finishStride(frame, time, leftLeg, rightLeg, progress);
                } else {
                    state.footing.reset();
                }
                return;
            }
            state.footing.pivot(frame, time, leftLeg, rightLeg, state.idleTurn.lift(partialTick));
            return;
        }
        float phase = stridePhase(player);
        if (phase >= 0) state.footing.stride(frame, time, leftLeg, rightLeg, phase, running);
    }

    public static float movementRootYaw(AbstractClientPlayer player, float partialTick) {
        if (isInventoryPlayerPreview() || heldItemMask(player) == AnimationMask.FULL) return 0.0F;
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null) return 0.0F;
        return net.minecraft.util.Mth.rotLerp(partialTick, state.previousYaw, state.yaw);
    }

    /** GUI previews own their facing through temporary vanilla mouse rotations. */
    public static boolean isInventoryPlayerPreview() {
        var screen = net.minecraft.client.Minecraft.getInstance().screen;
        return screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen
                || screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
    }

    /** Whether Vivid Move may author this player's normal animation pose. */
    public static boolean playerAnimationsEnabled(AbstractClientPlayer player) {
        MovementState state = MOVEMENT.get(player.getId());
        boolean emotePlaying = state != null
                ? state.emotePlaying : EmotecraftCompat.isPlayingEmote(player);
        return !emotePlaying && heldItemMask(player) != AnimationMask.FULL
                && !BetterCombatCompat.isAnimationActive(player)
                && !TakeASeatCompat.isSitting(player)
                && !ParCoolCompat.isAnimationActive(player)
                && (player instanceof net.minecraft.client.player.LocalPlayer
                || VividMoveClientConfig.animateOtherPlayers());
    }

    private static void tickParCoolBlend(AbstractClientPlayer player, MovementState state) {
        boolean active = ParCoolCompat.isAnimationActive(player);
        if (!state.parCoolBlendInitialized) {
            state.parCoolBlendWeight = active ? 0.0F : 1.0F;
            state.previousParCoolBlendWeight = state.parCoolBlendWeight;
            state.parCoolBlendInitialized = true;
            return;
        }
        state.previousParCoolBlendWeight = state.parCoolBlendWeight;
        state.parCoolBlendWeight = parCoolBlendWeightStep(state.parCoolBlendWeight, active);
    }

    /** One client-tick step of Vivid Move's contribution during a ParCool handoff. */
    static float parCoolBlendWeightStep(float current, boolean parCoolActive) {
        float target = parCoolActive ? 0.0F : 1.0F;
        float step = 1.0F / (parCoolActive ? PARCOOL_FADE_OUT_TICKS : PARCOOL_FADE_IN_TICKS);
        if (current < target) return Math.min(target, current + step);
        if (current > target) return Math.max(target, current - step);
        return target;
    }

    /** Weight retained by each Vivid Move PAL layer while another mod owns the pose. */
    private static float playerAnimationLayerWeight(AbstractClientPlayer player) {
        MovementState state = MOVEMENT.get(player.getId());
        boolean emotePlaying = state != null
                ? state.emotePlaying : EmotecraftCompat.isPlayingEmote(player);
        if (emotePlaying || BetterCombatCompat.isAnimationActive(player)
                || TakeASeatCompat.isSitting(player)
                || (!(player instanceof net.minecraft.client.player.LocalPlayer)
                && !VividMoveClientConfig.animateOtherPlayers())) return 0.0F;
        if (state == null || !state.parCoolBlendInitialized) {
            return ParCoolCompat.isAnimationActive(player) ? 0.0F : 1.0F;
        }
        float weight = net.minecraft.util.Mth.lerp(state.renderPartialTick,
                state.previousParCoolBlendWeight, state.parCoolBlendWeight);
        return sineEase(net.minecraft.util.Mth.clamp(weight, 0.0F, 1.0F));
    }

    /** Records the real render clock before PAL's speed modifier rewrites AnimationData. */
    public static void prepareRenderFrame(AbstractClientPlayer player, float partialTick) {
        MovementState state = MOVEMENT.get(player.getId());
        if (state != null) state.renderPartialTick = partialTick;
    }

    static boolean steppingDown(AbstractClientPlayer player) {
        var state = MOVEMENT.get(player.getId());
        return state != null && state.levelIdentity == player.level() && state.steppingDown;
    }

    public static float landingCameraOffset(AbstractClientPlayer player, float partialTick) {
        var client = net.minecraft.client.Minecraft.getInstance();
        if (player != client.player || player != client.getCameraEntity()) return 0;
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null || state.levelIdentity != player.level()) return 0;
        return state.landingCamera.offset(partialTick, VividMoveClientConfig.landingCameraScale(),
                VividMoveClientConfig.waterLandingCameraScale());
    }

    public static float landingCompressionPixels(AbstractClientPlayer player, float partialTick) {
        if (heldItemMask(player) == AnimationMask.FULL) return 0.0F;
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null || state.landingAmplitude <= 0.0F
                || state.landingTicks > LANDING_EFFECT_TICKS) return 0.0F;
        return state.landingAmplitude * VividMoveClientConfig.landingSpringStrength()
                * landingSpringEnvelope(state.landingTicks, partialTick);
    }

    static float landingSpringEnvelope(int landingTicks, float partialTick) {
        if (landingTicks < 1 || landingTicks > LANDING_EFFECT_TICKS) return 0.0F;
        float age = landingTicks - 1.0F + partialTick;
        // Weight arrives quickly, then the hips recover over the next stride.
        float compressionTicks = 2.25F;
        return age < compressionTicks ? sineEase(age / compressionTicks)
                : sineEase((LANDING_EFFECT_TICKS - age) / (LANDING_EFFECT_TICKS - compressionTicks));
    }

    /** Whether the renderer must bypass vanilla's independently lagging body yaw. */
    public static boolean overridesVanillaBodyRotation(AbstractClientPlayer player) {
        if (heldItemMask(player) == AnimationMask.FULL) return false;
        MovementState movement = MOVEMENT.get(player.getId());
        return ACTIVE.containsKey(player.getId())
                || movement != null && movement.bodyOverrideWeight > 0.001F;
    }

    /** Smooth ownership transfer between vanilla body yaw and the authored animation root. */
    public static float bodyRotationOverrideWeight(AbstractClientPlayer player, float partialTick) {
        if (heldItemMask(player) == AnimationMask.FULL) return 0.0F;
        if (ACTIVE.containsKey(player.getId())) return 1.0F;
        MovementState movement = MOVEMENT.get(player.getId());
        if (movement == null) return 0.0F;
        return net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.lerp(partialTick,
                movement.previousBodyOverrideWeight, movement.bodyOverrideWeight), 0.0F, 1.0F);
    }

    /** Authored idle/ground/air states continuously replace vanilla limb swing. */
    public static float vanillaWalkPoseWeight(AbstractClientPlayer player, float partialTick) {
        return 1.0F - bodyRotationOverrideWeight(player, partialTick);
    }

    public static float viewYaw(AbstractClientPlayer player, float partialTick) {
        return player instanceof net.minecraft.client.player.LocalPlayer
                ? net.minecraft.util.Mth.rotLerp(partialTick, player.yRotO, player.getYRot())
                : net.minecraft.util.Mth.rotLerp(partialTick, player.yHeadRotO, player.yHeadRot);
    }

    /** The exact delayed yaw basis consumed by the final quaternion solver. */
    public static float viewFacingHeadYaw(AbstractClientPlayer player, float partialTick) {
        MovementState state = MOVEMENT.get(player.getId());
        if (state != null && state.relativeHeadYawInitialized) {
            return net.minecraft.util.Mth.lerp(partialTick,
                    state.previousRelativeHeadYaw, state.relativeHeadYaw);
        }
        float delayedViewYaw = state != null && state.smoothedHeadInitialized
                ? state.previousSmoothedViewYaw + net.minecraft.util.Mth.wrapDegrees(
                state.smoothedViewYaw - state.previousSmoothedViewYaw) * partialTick
                : viewYaw(player, partialTick);
        return net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(
                delayedViewYaw - effectiveRendererBodyYaw(player, partialTick)), -85.0F, 85.0F);
    }

    /** The exact delayed pitch sample consumed by the final quaternion solver. */
    public static float viewFacingHeadPitch(AbstractClientPlayer player, float partialTick) {
        MovementState state = MOVEMENT.get(player.getId());
        return state != null && state.smoothedHeadInitialized
                ? net.minecraft.util.Mth.lerp(partialTick,
                state.previousSmoothedViewPitch, state.smoothedViewPitch)
                : net.minecraft.util.Mth.lerp(partialTick, player.xRotO, player.getXRot());
    }

    public static boolean needsPoseFrame(AbstractClientPlayer player) {
        MovementState state = MOVEMENT.get(player.getId());
        return player.onGround() || state != null && (bowPose(state.actionAnimation)
                || isBlockGesture(state.actionAnimation));
    }

    // Legacy renderers finish their root after setupAnim. Modern renderers
    // capture it before. Both must aim and transfer from the same final frame.
    public static void finishUpperBody(AbstractClientPlayer player, GroundFooting.Frame frame,
                                       ModelPart body, ModelPart left, ModelPart right, float partialTick) {
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null) return;
        boolean screen = net.minecraft.client.Minecraft.getInstance().screen != null;
        boolean block = isBlockGesture(state.actionAnimation) && state.placeTarget != null;
        boolean bow = bowPose(state.actionAnimation);
        if (!playerAnimationsEnabled(player) || hasHigherPriorityAnimation(player)
                || heldItemMask(player) != AnimationMask.NONE || isInventoryPlayerPreview()
                || player.isPassenger() && !bow && !block || screen && !block) {
            state.upperBody.reset();
            return;
        }
        ActiveAttack attack = ACTIVE.get(player.getId());
        if (frame != null && attack == null && (bow || block)) {
            if (screen || player.isPassenger()) rememberArmPose(state, left, right);
            if (bow) {
                float pitch = net.minecraft.util.Mth.lerp(partialTick, player.xRotO, player.getXRot());
                Quaternionf aim = frame.aim(viewYaw(player, partialTick), pitch);
                if (aim != null) {
                    UpperBodyMotion.setRotation(left, new Quaternionf(aim).mul(state.authoredLeft));
                    UpperBodyMotion.setRotation(right, aim.mul(state.authoredRight));
                }
            } else {
                boolean main = state.placeHand == net.minecraft.world.InteractionHand.MAIN_HAND;
                boolean useLeft = main == (player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT);
                ModelPart arm = useLeft ? left : right;
                Quaternionf aim = frame.reach(arm, state.placeTarget);
                if (aim != null) UpperBodyMotion.setRotation(arm,
                        aim.mul(useLeft ? state.authoredLeft : state.authoredRight));
            }
        }
        Object action = attack != null ? attack : state.actionAnimation;
        float duration = attack != null ? 1.35F : block || bowRelease(state.actionAnimation) ? 1 : 2;
        state.upperBody.apply(body, left, right, action, player.tickCount + (double) partialTick, duration);
    }

    private static void rememberArmPose(MovementState state, ModelPart left, ModelPart right) {
        state.authoredLeft.rotationZYX(left.zRot, left.yRot, left.xRot);
        state.authoredRight.rotationZYX(right.zRot, right.yRot, right.xRot);
    }

    /**
     * Adds restrained view-facing motion after every PAL layer has composed.
     * PlayerModel's torso, head and arms are siblings, so applying it here lets
     * the upper body follow the view without rotating either leg. The regular
     * head solver runs afterward and keeps the face on its exact look target.
     */
    public static void applyUpperBodyViewFollow(AbstractClientPlayer player,
                                                ModelPart body, ModelPart head,
                                                ModelPart leftArm, ModelPart rightArm,
                                                float partialTick) {
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null) return;
        if (bowPose(state.actionAnimation) || isBlockGesture(state.actionAnimation)) {
            rememberArmPose(state, leftArm, rightArm);
        }
        if (LADDER.equals(state.animation)) {
            if (!hasHigherPriorityAnimation(player)) {
                boolean freeArms = state.actionAnimation == null && !ACTIVE.containsKey(player.getId())
                        && heldItemMask(player) == AnimationMask.NONE;
                applyLadderLook(body, leftArm, rightArm, viewFacingHeadYaw(player, partialTick),
                        viewFacingHeadPitch(player, partialTick), freeArms);
            }
            return;
        }
        if (CRAWL.equals(state.animation)) return;
        float pitchDegrees = upperBodyPitchDegrees(viewFacingHeadPitch(player, partialTick))
                + momentumPitch(state, partialTick);
        float look = viewFacingHeadYaw(player, partialTick);
        float yawDegrees = IDLE.equals(state.animation) ? 0.0F : upperBodyYawDegrees(look, 0.0F,
                net.minecraft.util.Mth.lerp(partialTick, state.previousUpperBodyTurnYaw, state.upperBodyTurnYaw));
        if (state.groundMotion.active() && !state.ambientIdleActive && !hasHigherPriorityAnimation(player)
                && heldItemMask(player) == AnimationMask.NONE && !SimulatedLegIkClient.stepping(player)) {
            boolean freeArms = !hasUpperBodyAnimation(player, state) && !player.isUsingItem();
            float torso = net.minecraft.util.Mth.rotLerp(partialTick, state.previousIdleBodyYaw, state.idleBodyYaw);
            float pelvis = net.minecraft.util.Mth.rotLerp(partialTick, state.previousIdleLegYaw, state.idleLegYaw);
            float stride = net.minecraft.util.Mth.lerp(partialTick, state.previousStrideWeight, state.strideWeight);
            float focus = net.minecraft.util.Mth.lerp(partialTick, state.previousFocus, state.focus);
            float twist = net.minecraft.util.Mth.wrapDegrees(torso - pelvis);
            float turn = net.minecraft.util.Mth.lerp(partialTick, state.previousUpperBodyTurnYaw, state.upperBodyTurnYaw);
            yawDegrees = GroundMotion.chestYaw(look, twist, turn, stride, focus);
            ActiveAttack attack = ACTIVE.get(player.getId());
            if (attack != null) {
                yawDegrees += attack.chestTwist;
                pitchDegrees += attack.chestPitch;
            }
            float bank = -turn * 0.16F * (1 - stride) * (1 - focus);
            GroundMotion.moveChest(body, head, leftArm, rightArm, groundLoad(state, partialTick),
                    pitchDegrees, yawDegrees, freeArms, bank);
            return;
        }
        if (Math.abs(pitchDegrees) < 0.01F && Math.abs(yawDegrees) < 0.01F) return;
        float pitch = (float) Math.toRadians(pitchDegrees);
        float yaw = (float) Math.toRadians(yawDegrees);
        applyUpperBodyRotation(body, pitch, yaw);
        if (!VividMoveClientConfig.palHeadCompatibility()) applyUpperBodyRotation(head, pitch, yaw);
        applyUpperBodyRotation(leftArm, pitch, yaw);
        applyUpperBodyRotation(rightArm, pitch, yaw);
    }

    static void applyLadderLook(ModelPart body, ModelPart leftArm, ModelPart rightArm,
                                float look, float viewPitch, boolean freeArms) {
        // Keep the pelvis facing the wall. The viewing shoulder opens while the far arm braces.
        float weight = net.minecraft.util.Mth.clamp((Math.abs(look) - 12.0F) / 63.0F, 0.0F, 1.0F);
        float side = Math.copySign(sineEase(weight), look);
        float pitch = net.minecraft.util.Mth.clamp(viewPitch / 75.0F, -1, 1);
        body.yRot += side * 0.32F;
        body.zRot -= side * 0.085F;
        body.xRot += pitch * 0.10F;
        if (!freeArms) return;
        leftArm.xRot += pitch * 0.045F;
        rightArm.xRot += pitch * 0.045F;
        ModelPart near = side < 0 ? leftArm : rightArm;
        ModelPart far = side < 0 ? rightArm : leftArm;
        near.z += Math.abs(side) * 1.4F;
        near.xRot += Math.abs(side) * 0.16F;
        near.zRot -= side * 0.18F;
        far.z -= Math.abs(side) * 0.65F;
        far.xRot -= Math.abs(side) * 0.06F;
    }

    static float upperBodyPitchDegrees(float viewPitchDegrees) {
        return net.minecraft.util.Mth.clamp(viewPitchDegrees * 0.12F, -6.0F, 8.0F);
    }

    static float upperBodyYawDegrees(float relativeViewYawDegrees,
                                     float idleYawDegrees, float turnYawDegrees) {
        float viewFollow = net.minecraft.util.Mth.clamp(
                relativeViewYawDegrees * 0.12F, -10.0F, 10.0F);
        return net.minecraft.util.Mth.clamp(
                idleYawDegrees + viewFollow + turnYawDegrees, -45.0F, 45.0F);
    }

    private static void applyUpperBodyRotation(ModelPart part, float pitch, float yaw) {
        part.xRot += pitch;
        part.yRot += yaw;
    }

    public static float effectiveRendererBodyYaw(AbstractClientPlayer player, float partialTick) {
        float vanillaBodyYaw = net.minecraft.util.Mth.rotLerp(partialTick,
                player.yBodyRotO, player.yBodyRot);
        if (!playerAnimationsEnabled(player)) return vanillaBodyYaw;
        float viewYaw = viewYaw(player, partialTick);
        MovementState movement = MOVEMENT.get(player.getId());
        if (movement != null && player.getVehicle() instanceof net.minecraft.world.entity.vehicle.AbstractMinecart
                && movement.minecartFacingInitialized) {
            return movement.previousMinecartBodyYaw + net.minecraft.util.Mth.wrapDegrees(
                    movement.minecartBodyYaw - movement.previousMinecartBodyYaw) * partialTick;
        }
        float authoredBodyYaw = viewYaw;
        if (movement != null && movement.idleFacingInitialized) {
            authoredBodyYaw = movement.previousIdleLegYaw
                    + net.minecraft.util.Mth.wrapDegrees(movement.idleLegYaw
                    - movement.previousIdleLegYaw) * partialTick;
        }
        float weight = bodyRotationOverrideWeight(player, partialTick);
        return vanillaBodyYaw
                + net.minecraft.util.Mth.wrapDegrees(authoredBodyYaw - vanillaBodyYaw) * weight;
    }

    /** Points the head at the delayed view after all body/root rotations are known. */
    public static void applyViewFacingHead(AbstractClientPlayer player, ModelPart head, float partialTick) {
        Vector3f rotation = new Vector3f(head.xRot, head.yRot, head.zRot);
        solveViewFacingHead(player, rotation, partialTick);
        head.xRot = rotation.x;
        head.yRot = rotation.y;
        head.zRot = rotation.z;
    }

    private static void solveViewFacingHead(AbstractClientPlayer player, Vector3f head, float partialTick) {
        if (heldItemMask(player) != AnimationMask.NONE) {
            resetHeadSolver(player);
            return;
        }
        if (hasHigherPriorityAnimation(player)) {
            resetHeadSolver(player);
            return;
        }
        var manager = PlayerAnimationAccess.getPlayerAnimManager(player);
        if (!manager.isActive()) {
            resetHeadSolver(player);
            return;
        }
        MovementState state = MOVEMENT.get(player.getId());
        float viewWeight = state == null ? 1.0F : net.minecraft.util.Mth.lerp(partialTick,
                state.previousHeadViewWeight, state.headViewWeight);
        float relativeViewYaw = viewFacingHeadYaw(player, partialTick);
        float viewPitch = viewFacingHeadPitch(player, partialTick);
        float limitedViewPitch = net.minecraft.util.Mth.clamp(
                viewPitch, MAX_HEAD_BACKWARD_DEGREES, MAX_HEAD_FORWARD_DEGREES);
        if (state != null) {
            state.headLimitEyeVertical = headLimitEyeVerticalAmount(limitedViewPitch);
        }

        // Every view-controlled pose uses a final-facing quaternion target.
        // Local Euler components are allowed to look unusual near a rotated
        // body, but they are never used as the definition of the pitch limit.
        boolean aimingHead = state != null && (bowPose(state.actionAnimation) || state.crossbowHolding);
        if (state != null && (CRAWL.equals(state.animation) || state.crawlExit)) {
            // Vanilla rotates the whole dry swimming pose to horizontal. Keep the face forward
            // through that rotation, including the transition back to standing.
            float prone = player.getSwimAmount(partialTick);
            float tilt = net.minecraft.util.Mth.lerp(prone, limitedViewPitch,
                    -73.0F + net.minecraft.util.Mth.clamp(viewPitch * 0.34F, -12.0F, 28.0F));
            Quaternionf target = new Quaternionf().rotateX((float) Math.toRadians(tilt))
                    .rotateY((float) Math.toRadians(relativeViewYaw * (1 - 0.55F * prone)));
            ModelRotation.angles(target, head);
            state.headRotationInitialized = false;
            state.finalHeadRotationInitialized = false;
            return;
        }
        boolean runningHead = state != null && !aimingHead && isRunAnimation(state.animation);
        if (runningHead) {
            // PAL's `body` bone is a renderer-root transform, not the torso
            // ModelPart. Therefore the head must dynamically apply the inverse
            // of the complete composed body quaternion. Subtracting individual
            // Euler axes is invalid and couples run yaw/roll into pitch; simply
            // zeroing the head loses view tracking. Solve parent * local = view
            // instead, then choose the Euler representation closest to the
            // previous frame so crossing a decomposition branch cannot flip it.
            // Use the same delayed view sample as idle, aiming, attacks and
            // every other view-controlled pose. Reading the raw camera here
            // used to bypass the delay only while running.
            float runViewPitch = viewPitch;
            // Minecraft's positive head X is looking down/forward. Limit the
            // final requested facing before solving the body-relative local
            // rotation; limiting a local Euler component cannot constrain the
            // rendered head once the running root has yaw and roll.
            float limitedRunViewPitch = net.minecraft.util.Mth.clamp(
                    runViewPitch, MAX_HEAD_BACKWARD_DEGREES, MAX_HEAD_FORWARD_DEGREES);
            state.headLimitEyeVertical = headLimitEyeVerticalAmount(limitedRunViewPitch);
            var runBody = manager.get3DTransform(
                    new com.zigythebird.playeranimcore.bones.PlayerAnimBone("body"));
            float bodyX = runBody == null ? 0.0F : runBody.getRotX();
            float bodyY = runBody == null ? 0.0F : runBody.getRotY();
            float bodyZ = runBody == null ? 0.0F : runBody.getRotZ();
            Quaternionf parent = new Quaternionf().rotateZYX(bodyZ, bodyY, bodyX);
            Quaternionf desired = new Quaternionf()
                    .rotateY((float) Math.toRadians(relativeViewYaw))
                    .rotateX((float) Math.toRadians(limitedRunViewPitch));
            Quaternionf local = new Quaternionf(parent).conjugate().mul(desired).normalize();
            float weight = net.minecraft.util.Mth.clamp(viewWeight, 0.0F, 1.0F);
            Quaternionf displayed = new Quaternionf().rotateZYX(head.z, head.y, head.x);
            displayed.slerp(local, weight).normalize();
            displayed = constrainFinalHeadForward(parent, displayed);
            storeFinalHeadRotation(state, parent, displayed);
            state.headLimitEyeVertical = headLimitEyeVerticalAmount(
                    finalHeadForwardPitchDegrees(parent, displayed));
            float referenceX = state.headRotationInitialized ? state.renderedHeadX : head.x;
            float referenceY = state.headRotationInitialized ? state.renderedHeadY : head.y;
            float referenceZ = state.headRotationInitialized ? state.renderedHeadZ : head.z;
            Vector3f solved = continuousEulerZYX(displayed, referenceX, referenceY, referenceZ);
            if (Float.isFinite(solved.x) && Float.isFinite(solved.y) && Float.isFinite(solved.z)) {
                head.x = solved.x;
                head.y = solved.y;
                head.z = solved.z;
                state.renderedHeadX = solved.x;
                state.renderedHeadY = solved.y;
                state.renderedHeadZ = solved.z;
                state.headRotationInitialized = true;
            } else {
                state.headLimitEyeVertical = 0.0F;
                state.headRotationInitialized = false;
            }
            return;
        }
        if (aimingHead) {
            var aimBody = manager.get3DTransform(
                    new com.zigythebird.playeranimcore.bones.PlayerAnimBone("body"));
            float bodyX = aimBody == null ? 0.0F : aimBody.getRotX();
            float bodyY = aimBody == null ? 0.0F : aimBody.getRotY();
            float bodyZ = aimBody == null ? 0.0F : aimBody.getRotZ();
            float tilt = net.minecraft.util.Mth.lerp(partialTick,
                    state.previousAimHeadTilt, state.aimHeadTilt);
            float aimingViewPitch = bowPose(state.actionAnimation) ? limitedViewPitch
                    : net.minecraft.util.Mth.clamp(viewPitch, AIM_HEAD_BACKWARD_DEGREES, AIM_HEAD_FORWARD_DEGREES);
            float weight = Math.max(viewWeight, 0.01F);
            Quaternionf parent = new Quaternionf().rotateZYX(bodyZ, bodyY, bodyX);
            Quaternionf desired = new Quaternionf()
                    .rotateY((float) Math.toRadians(relativeViewYaw))
                    .rotateX((float) Math.toRadians(aimingViewPitch))
                    .rotateZ((float) Math.toRadians(-AIM_HEAD_ROLL_DEGREES * tilt));
            Quaternionf local = new Quaternionf(parent).conjugate().mul(desired).normalize();
            Quaternionf displayed = new Quaternionf().rotateZYX(head.z, head.y, head.x);
            displayed.slerp(local, net.minecraft.util.Mth.clamp(weight, 0.0F, 1.0F)).normalize();
            displayed = constrainFinalHeadForward(parent, displayed);
            storeFinalHeadRotation(state, parent, displayed);
            state.headLimitEyeVertical = headLimitEyeVerticalAmount(
                    finalHeadForwardPitchDegrees(parent, displayed));
            float referenceX = state.headRotationInitialized ? state.renderedHeadX : head.x;
            float referenceY = state.headRotationInitialized ? state.renderedHeadY : head.y;
            float referenceZ = state.headRotationInitialized ? state.renderedHeadZ : head.z;
            Vector3f solved = continuousEulerZYX(displayed, referenceX, referenceY, referenceZ);
            if (Float.isFinite(solved.x) && Float.isFinite(solved.y) && Float.isFinite(solved.z)) {
                head.x = solved.x;
                head.y = solved.y;
                head.z = solved.z;
                state.renderedHeadX = solved.x;
                state.renderedHeadY = solved.y;
                state.renderedHeadZ = solved.z;
                state.headRotationInitialized = true;
            } else {
                state.headRotationInitialized = false;
            }
            return;
        }

        // PAL applies its `body` bone before LivingEntityRenderer's
        // scale(-1,-1,1), while the head is rendered afterward. The resulting
        // model-side body angles have the signs exposed by the manager below.
        // Use PAL's combined manager rather than either individual controller:
        // this is the exact blended body transform PlayerRenderer applies while
        // attack and movement layers crossfade.
        float originalX = head.x;
        float originalY = head.y;
        float originalZ = head.z;
        var animatedBody = manager.get3DTransform(
                new com.zigythebird.playeranimcore.bones.PlayerAnimBone("body"));
        float bodyX = animatedBody == null ? 0.0F : animatedBody.getRotX();
        float bodyY = animatedBody == null ? 0.0F : animatedBody.getRotY();
        float bodyZ = animatedBody == null ? 0.0F : animatedBody.getRotZ();
        Quaternionf parent = new Quaternionf().rotateZYX(bodyZ, bodyY, bodyX);
        // All remaining poses use the same final-facing limit as running.
        Quaternionf desired = new Quaternionf()
                .rotateY((float) Math.toRadians(relativeViewYaw))
                .rotateX((float) Math.toRadians(limitedViewPitch));
        Quaternionf localTarget = new Quaternionf(parent).conjugate().mul(desired).normalize();
        Quaternionf displayed = new Quaternionf().rotateZYX(head.z, head.y, head.x);
        displayed.slerp(localTarget,
                net.minecraft.util.Mth.clamp(viewWeight, 0.0F, 1.0F)).normalize();
        displayed = constrainFinalHeadForward(parent, displayed);
        storeFinalHeadRotation(state, parent, displayed);
        if (state != null) {
            state.headLimitEyeVertical = headLimitEyeVerticalAmount(
                    finalHeadForwardPitchDegrees(parent, displayed));
        }
        float referenceX = state != null && state.headRotationInitialized ? state.renderedHeadX : head.x;
        float referenceY = state != null && state.headRotationInitialized ? state.renderedHeadY : head.y;
        float referenceZ = state != null && state.headRotationInitialized ? state.renderedHeadZ : head.z;
        Vector3f solved = continuousEulerZYX(displayed, referenceX, referenceY, referenceZ);
        if (!Float.isFinite(solved.x) || !Float.isFinite(solved.y) || !Float.isFinite(solved.z)) {
            head.x = originalX;
            head.y = originalY;
            head.z = originalZ;
            if (state != null) state.headRotationInitialized = false;
            return;
        }
        head.x = solved.x;
        head.y = solved.y;
        head.z = solved.z;
        if (state != null) {
            state.renderedHeadX = head.x;
            state.renderedHeadY = head.y;
            state.renderedHeadZ = head.z;
            state.headRotationInitialized = true;
        }
    }

    /** Final Vivid Move head pose, visible to every renderer that samples PAL. */
    private static final class PalHeadAnimation implements IAnimation {
        private final AbstractClientPlayer player;

        private PalHeadAnimation(AbstractClientPlayer player) { this.player = player; }

        @Override
        public boolean isActive() {
            return VividMoveClientConfig.palHeadCompatibility()
                    && playerAnimationsEnabled(player)
                    && heldItemMask(player) == AnimationMask.NONE
                    && !hasHigherPriorityAnimation(player);
        }

        @Override
        public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            PlayerAnimBone transformed = bone;
            // Body queries made by the solver pass straight through, avoiding
            // recursive head evaluation and preserving all other PAL channels.
            if (bone == null || !"head".equals(bone.getName()) || !isActive()) return transformed;
            MovementState state = MOVEMENT.get(player.getId());
            float partialTick = state == null ? 0.0F : state.renderPartialTick;
            HitFeedbackClient.applyPalHead(player.getId(), bone);
            Vector3f rotation = new Vector3f(bone.getRotX(), bone.getRotY(), bone.getRotZ());
            if (net.minecraft.client.Minecraft.getInstance().screen == null && !player.isPassenger()) {
                solveViewFacingHead(player, rotation, partialTick);
            } else {
                resetHeadSolver(player);
            }
            rotation.x += (float) Math.toRadians(12.0F) * PlayerEyeAnimation.headDroop(player);
            bone.updateRotation(rotation.x, rotation.y, rotation.z);
            bone.setPosY(bone.getPosY() - 4.2F * vanillaCrouchPoseDelta(player, partialTick));
            if (bone instanceof AdvancedPlayerAnimBone advanced) {
                advanced.setRotEnabled(true);
                advanced.setPositionEnabled(true);
            }
            return transformed;
        }
    }

    public static void resetHeadSolver(AbstractClientPlayer player) {
        MovementState state = MOVEMENT.get(player.getId());
        if (state != null) {
            state.headRotationInitialized = false;
            state.finalHeadRotationInitialized = false;
            state.relativeHeadYawInitialized = false;
            state.headLimitEyeVertical = 0.0F;
        }
    }

    private static void storeFinalHeadRotation(MovementState state,
                                               Quaternionf parent, Quaternionf local) {
        if (state == null) return;
        Quaternionf rotation = new Quaternionf(parent).mul(local).normalize();
        if (!Float.isFinite(rotation.x) || !Float.isFinite(rotation.y)
                || !Float.isFinite(rotation.z) || !Float.isFinite(rotation.w)) {
            state.finalHeadRotationInitialized = false;
            return;
        }
        state.finalHeadRotationX = rotation.x;
        state.finalHeadRotationY = rotation.y;
        state.finalHeadRotationZ = rotation.z;
        state.finalHeadRotationW = rotation.w;
        state.finalHeadRotationInitialized = true;
    }

    /** Final model-space target used by the immediate 1.21.1 matrix adapter. */
    public static Quaternionf viewFacingHeadFinalRotation(AbstractClientPlayer player) {
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null || !state.finalHeadRotationInitialized) return null;
        return new Quaternionf(state.finalHeadRotationX, state.finalHeadRotationY,
                state.finalHeadRotationZ, state.finalHeadRotationW);
    }

    private static float unwrapRadians(float angle, float reference) {
        return reference + (float) Math.atan2(Math.sin(angle - reference), Math.cos(angle - reference));
    }

    /** Stable ZYX decomposition, including the equivalent branch across gimbal boundaries. */
    private static Vector3f continuousEulerZYX(Quaternionf rotation,
                                                float referenceX, float referenceY, float referenceZ) {
        Vector3f base = ModelRotation.angles(rotation, new Vector3f());
        float x1 = unwrapRadians(base.x, referenceX);
        float y1 = unwrapRadians(base.y, referenceY);
        float z1 = unwrapRadians(base.z, referenceZ);

        // ZYX has a second equivalent representation:
        // (x + pi, pi - y, z + pi). Selecting by angular distance prevents
        // the +/-90 degree branch from turning a smooth run into a head flip.
        float x2 = unwrapRadians(base.x + (float) Math.PI, referenceX);
        float y2 = unwrapRadians((float) Math.PI - base.y, referenceY);
        float z2 = unwrapRadians(base.z + (float) Math.PI, referenceZ);
        float pitchDelta1 = Math.abs(x1 - referenceX);
        float pitchDelta2 = Math.abs(x2 - referenceX);
        // Never choose an equivalent branch solely because its yaw is closer
        // when that choice introduces a >90-degree pitch jump. ModelPart can
        // render both representations identically, but PAL later interpolates
        // their Euler components and exposes the intermediate downward flip.
        if (pitchDelta2 > (float) Math.PI * 0.5F
                && pitchDelta1 <= (float) Math.PI * 0.5F) {
            return new Vector3f(x1, y1, z1);
        }
        float distance1 = square(x1 - referenceX) + square(y1 - referenceY) + square(z1 - referenceZ);
        float distance2 = square(x2 - referenceX) + square(y2 - referenceY) + square(z2 - referenceZ);
        return distance2 < distance1 ? new Vector3f(x2, y2, z2) : new Vector3f(x1, y1, z1);
    }

    private static float square(float value) { return value * value; }

    /**
     * Enforces the anatomical forward limit in final renderer/model space.
     * This remains well-defined when diagonal movement puts the body's local
     * Y Euler angle near 90 degrees, where local head X is not a pitch angle.
     */
    private static Quaternionf constrainFinalHeadForward(Quaternionf parent, Quaternionf local) {
        Quaternionf finalRotation = new Quaternionf(parent).mul(local).normalize();
        Vector3f forward = finalRotation.transform(new Vector3f(0.0F, 0.0F, -1.0F));
        float horizontal = (float) Math.hypot(forward.x, forward.z);
        float pitch = (float) Math.atan2(forward.y, horizontal);
        float maximum = (float) Math.toRadians(MAX_HEAD_FORWARD_DEGREES);
        float minimum = (float) Math.toRadians(MAX_HEAD_BACKWARD_DEGREES);
        if ((pitch > maximum || pitch < minimum) && horizontal > 0.000001F) {
            // Horizontal right vector for the current facing. Pre-multiplying
            // rotates in final/model space without changing the body's pose.
            float rightX = -forward.z / horizontal;
            float rightZ = forward.x / horizontal;
            float limitedPitch = net.minecraft.util.Mth.clamp(pitch, minimum, maximum);
            Quaternionf correction = new Quaternionf().rotationAxis(
                    limitedPitch - pitch, rightX, 0.0F, rightZ);
            finalRotation = correction.mul(finalRotation).normalize();
        }
        return new Quaternionf(parent).conjugate().mul(finalRotation).normalize();
    }

    private static float finalHeadForwardPitchDegrees(Quaternionf parent, Quaternionf local) {
        Vector3f forward = new Quaternionf(parent).mul(local).normalize()
                .transform(new Vector3f(0.0F, 0.0F, -1.0F));
        return (float) Math.toDegrees(Math.atan2(
                forward.y, Math.hypot(forward.x, forward.z)));
    }

    /** Signed pupil compensation: positive looks down, negative looks up. */
    private static float headLimitEyeVerticalAmount(float finalPitchDegrees) {
        if (finalPitchDegrees > HEAD_EYE_DOWN_START_DEGREES) {
            return net.minecraft.util.Mth.clamp(
                    (finalPitchDegrees - HEAD_EYE_DOWN_START_DEGREES)
                            / (MAX_HEAD_FORWARD_DEGREES - HEAD_EYE_DOWN_START_DEGREES),
                    0.0F, 1.0F);
        }
        if (finalPitchDegrees < HEAD_EYE_UP_START_DEGREES) {
            return net.minecraft.util.Mth.clamp(
                    (finalPitchDegrees - HEAD_EYE_UP_START_DEGREES)
                            / (HEAD_EYE_UP_START_DEGREES - MAX_HEAD_BACKWARD_DEGREES),
                    -1.0F, 0.0F);
        }
        return 0.0F;
    }

    public static ActiveAttack localAttack(AbstractClientPlayer player) { return ACTIVE.get(player.getId()); }

    public static boolean replacesVanillaSwing(AbstractClientPlayer player) {
        if (!ACTIVE.containsKey(player.getId()) || player.swingingArm == net.minecraft.world.InteractionHand.OFF_HAND
                || !playerAnimationsEnabled(player) || heldItemMask(player) != AnimationMask.NONE
                || hasHigherPriorityAnimation(player)) return false;

        // An attack can be tracked even if a resource pack omitted its clip.
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, CONTROLLER);
        return layer instanceof PlayerAnimationController controller && controller.isActive();
    }

    public static int drawTrailRevision(AbstractClientPlayer player, net.minecraft.world.InteractionHand hand) {
        MovementState state = MOVEMENT.get(player.getId());
        return hand == net.minecraft.world.InteractionHand.MAIN_HAND && !ACTIVE.containsKey(player.getId())
                && state != null && state.drawTicks > 0 && state.drawAnimation != null
                && state.drawAnimation.equals(state.actionAnimation) ? state.drawRevision : -1;
    }
    public static boolean isChainTrailDelayed(AbstractClientPlayer player) {
        ActiveAttack attack = ACTIVE.get(player.getId());
        return attack != null && chainTrailDelayActive(attack.chained, attack.ageTicks);
    }
    public static boolean isTrailTransitioning(AbstractClientPlayer player) {
        MovementState state = MOVEMENT.get(player.getId());
        if (state != null && (state.poseBlendTicks < state.poseBlendDurationTicks
                || state.actionTransitionTicks > 0 || state.actionFadeTicks > 0)) return true;
        ActiveAttack attack = ACTIVE.get(player.getId());
        return attack != null && (attack.ageTicks < attack.fadeInTicks || attack.fadeOutStarted);
    }
    public static ResourceLocation controllerId() { return CONTROLLER; }

    /** -1..1 pupil compensation near either final head-pitch limit. */
    public static float headLimitEyeVertical(AbstractClientPlayer player) {
        if (!playerAnimationsEnabled(player)) return 0.0F;
        MovementState state = MOVEMENT.get(player.getId());
        return state == null ? 0.0F : state.headLimitEyeVertical;
    }

    public static boolean usesItemBoneForArm(AbstractClientPlayer player,
                                             net.minecraft.world.entity.HumanoidArm arm) {
        if (!playerAnimationsEnabled(player)) return false;
        if (ACTIVE.containsKey(player.getId())) return arm == player.getMainArm();
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null || state.actionAnimation == null) return arm == player.getMainArm();
        net.minecraft.world.entity.HumanoidArm interactionArm = state.actionHand
                == net.minecraft.world.InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
        return arm == interactionArm;
    }

    /** Whether the authored spear item bone replaces 1.21.11's kinetic-weapon item transform. */
    public static boolean replacesVanillaSpearItemTransform(AbstractClientPlayer player,
                                                            net.minecraft.world.entity.HumanoidArm arm,
                                                            net.minecraft.world.item.ItemStack stack) {
        if (!playerAnimationsEnabled(player)) return false;
        if (!player.isUsingItem() || !isSpear(stack)) return false;
        MovementState state = MOVEMENT.get(player.getId());
        if (state == null || !(SPEAR.equals(state.actionAnimation)
                || SPEAR_ELEYTRA.equals(state.actionAnimation))) return false;
        return usesItemBoneForArm(player, arm);
    }

    /** Whether the authored shield item bone replaces the binary vanilla block rotation. */
    public static boolean replacesVanillaShieldItemTransform(AbstractClientPlayer player,
                                                             net.minecraft.world.entity.HumanoidArm arm,
                                                             net.minecraft.world.item.ItemStack stack) {
        // The render-state use timer is the authority at the call site. Do not
        // wait for the next animation tick to populate actionAnimation: that
        // one-frame delay is exactly when vanilla snapped the shield matrix.
        return playerAnimationsEnabled(player) && stack != null
                && stack.getUseAnimation() == net.minecraft.world.item.UseAnim.BLOCK;
    }

    /** Whether Vivid Move's eased shield clip replaces vanilla's binary blocking arm pose. */
    public static boolean smoothsVanillaShieldPose(AbstractClientPlayer player) {
        return playerAnimationsEnabled(player) && player.isUsingItem()
                && player.getUseItem().getUseAnimation() == net.minecraft.world.item.UseAnim.BLOCK
                && PlayerAnimResources.getAnimation(SHIELD) != null;
    }

    /** Whether a spear combat/action clip replaces vanilla's STAB item matrix. */
    public static boolean replacesVanillaSpearAttackItemTransform(AbstractClientPlayer player,
                                                                  net.minecraft.world.entity.HumanoidArm arm,
                                                                  net.minecraft.world.item.ItemStack stack) {
        if (!playerAnimationsEnabled(player)) return false;
        if (!isSpear(stack) || !usesItemBoneForArm(player, arm)) return false;
        MovementState state = MOVEMENT.get(player.getId());
        return ACTIVE.containsKey(player.getId()) || state != null
                && (SPEAR.equals(state.actionAnimation) || SPEAR_ELEYTRA.equals(state.actionAnimation));
    }

    /** Difference between the desired smoothed crouch and vanilla's binary pose. */
    public static float vanillaCrouchPoseDelta(AbstractClientPlayer player, float partialTick) {
        if (!playerAnimationsEnabled(player)) return 0.0F;
        float smooth = smoothedCrouchPoseWeight(player, partialTick);
        return smooth - (player.isCrouching() ? 1.0F : 0.0F);
    }

    /** Full crouch weight used by corrections that PAL overwrites completely. */
    public static float smoothedCrouchPoseWeight(AbstractClientPlayer player, float partialTick) {
        if (!playerAnimationsEnabled(player)) return 0.0F;
        MovementState state = MOVEMENT.get(player.getId());
        if (state != null && isTraversal(state.animation)) return 0;
        if (!VividMoveClientConfig.crouchTransition()) return player.isCrouching() ? 1.0F : 0.0F;
        return state == null ? (player.isCrouching() ? 1.0F : 0.0F)
                : crouchPoseWeight(player, state, partialTick);
    }

    private static float crouchPoseWeight(AbstractClientPlayer player, MovementState state, float partialTick) {
        float smooth = net.minecraft.util.Mth.lerp(partialTick,
                state.previousCrouchWeight, state.crouchWeight);
        ActiveAttack attack = ACTIVE.get(player.getId());
        // An uppercut can rise a little without straightening under a low ceiling.
        return smooth * (1.0F - 0.22F * uppercutWeight(attack, partialTick));
    }

    static float uppercutWeight(ActiveAttack attack, float partialTick) {
        if (attack == null) return 0;
        boolean uppercut = attack.playbackAnimation.getPath().endsWith("upper");
        if (!uppercut && attack.initialUppercutLift == 0) return 0;
        float elapsed = Math.max(0, attack.ageTicks - 1 + partialTick);
        // The legs rise more gradually than the weapon, even with a one-tick pickup.
        float fadeIn = sineEase(Math.min(1, elapsed / Math.max(4, attack.fadeInTicks)));
        float remaining = attack.fadeOutStarted
                ? Math.min(1, (attack.fadeTicksRemaining + 1 - partialTick) / attack.recoveryTicks) : 1;
        // A replacement attack starts at the displayed height, even mid-recovery.
        float lift = net.minecraft.util.Mth.lerp(fadeIn, attack.initialUppercutLift, uppercut ? 1.0F : 0.0F);
        return lift * sineEase(Math.max(0, remaining));
    }

    /** PAL supplies the limb pivots, while vanilla still supplies the torso and head.
     * Remove the binary part of that pose before applying a single shared crouch. */
    public static void applyCrouchPose(AbstractClientPlayer player, ModelPart body, ModelPart head,
                                       ModelPart leftArm, ModelPart rightArm, ModelPart leftLeg,
                                       ModelPart rightLeg, float partialTick) {
        float crouch = smoothedCrouchPoseWeight(player, partialTick);
        float vanilla = player.isCrouching() ? 1 : 0;
        if (vanilla == 0 && crouch == 0) return;
        body.xRot += 0.36F * crouch - 0.5F * vanilla;
        body.y += 0.25F * crouch - 3.2F * vanilla;
        body.z -= 1.25F * crouch;
        MovementState state = MOVEMENT.get(player.getId());
        boolean groundPose = state != null && !state.ambientIdleActive
                && (IDLE.equals(state.animation) || isWalkAnimation(state.animation));
        if (groundPose && !hasUpperBodyAnimation(player, state) && isWalkAnimation(state.animation)) {
            // PAL may inherit vanilla's crouched shoulder or supply a walk offset.
            // Seat both shoulders on the same chest before the view rotation.
            leftArm.y = net.minecraft.util.Mth.lerp(crouch, leftArm.y, 2.0F);
            rightArm.y = net.minecraft.util.Mth.lerp(crouch, rightArm.y, 2.0F);
        }
        if (groundPose && (state.actionAnimation == null || NEUTRAL.equals(state.actionAnimation))) {
            // Ground clips leave the neck to vanilla. Its binary offset can disappear
            // when PAL takes over the head during attack pickup or recovery.
            head.y = 0.85F * crouch;
        } else {
            if (!VividMoveClientConfig.palHeadCompatibility()) head.y += 4.2F * (crouch - vanilla);
            head.y -= 3.35F * crouch;
        }
        head.z -= 1.25F * crouch;

        // The renderer already lowers the whole model by two pixels. Bring the
        // hips up inside it, then rotate the straight legs over their contacts.
        leftLeg.y -= 1.65F * crouch;
        rightLeg.y -= 1.65F * crouch;
        leftLeg.z += 2.85F * crouch;
        rightLeg.z += 2.85F * crouch;
        leftArm.y += 0.5F * crouch;
        rightArm.y += 0.5F * crouch;
        leftArm.z -= 0.60F * crouch;
        rightArm.z -= 0.60F * crouch;
        leftArm.zRot -= 0.075F * crouch;
        rightArm.zRot += 0.075F * crouch;
    }

    /** Smooths PlayerRenderer's binary whole-model crouch displacement. */
    public static void applyCrouchRootTransition(AbstractClientPlayer player, PoseStack poses,
                                                  float partialTick) {
        float delta = vanillaCrouchPoseDelta(player, partialTick);
        if (Math.abs(delta) < 0.0001F || hasHigherPriorityAnimation(player)) return;
        // PlayerRenderer applies -0.125 world Y before the model-space Y flip.
        // At this hook positive local Y is downward and the pose stack already
        // contains the entity scale, so this is the exact missing fraction.
        poses.translate(0.0F, delta * 0.125F, 0.0F);
    }

    /** Applies the authored item bone in Minecraft's held-item coordinate system. */
    public static boolean applyThirdPersonItem(AbstractClientPlayer player, PoseStack poses) {
        if (!playerAnimationsEnabled(player)) return false;
        // Item transforms can come from combat or any action overlay (draw,
        // shield, drink...). Sample the final layered pose instead of combat alone.
        var manager = PlayerAnimationAccess.getPlayerAnimManager(player);
        if (!manager.isActive()) return false;
        var item = manager.get3DTransform(new PlayerAnimBone("item"));
        if (item == null) return false;
        // Read the toggle at render time so saving config takes effect without
        // restarting clips or mutating shared animation/keyframe data.
        ItemAnimationTransform.apply(poses, item, VividMoveClientConfig.itemAnimationScaling());
        return true;
    }

    private static com.zigythebird.playeranimcore.bones.PlayerAnimBone posed(
            PlayerAnimationController controller, String name) {
        var bone = controller.getBone(name);
        // Evaluate through the complete modifier chain so charge freezing and
        // fade-in/fade-out are reflected in first-person, without relying on a
        // third-person model render to populate ModelPart state.
        return bone == null ? null : controller.get3DTransform(bone);
    }

    private static void applyWeightedBone(PoseStack poses,
                                           com.zigythebird.playeranimcore.bones.PlayerAnimBone bone,
                                           float weight) {
        poses.translate(bone.getPosX() * weight / 16.0F, bone.getPosY() * weight / 16.0F,
                bone.getPosZ() * weight / 16.0F);
        poses.mulPose(new Quaternionf().rotateZYX(
                bone.getRotZ() * weight, bone.getRotY() * weight, bone.getRotX() * weight));
    }

    private static void applyParentAroundChild(PoseStack poses,
                                                com.zigythebird.playeranimcore.bones.PlayerAnimBone bone,
                                                Vector3f pivotToHand, float weight) {
        Quaternionf rotation = new Quaternionf().rotateZYX(
                bone.getRotZ() * weight, bone.getRotY() * weight, bone.getRotX() * weight);
        Vector3f movedHand = new Vector3f(pivotToHand).rotate(rotation);
        poses.translate((bone.getPosX() * weight + movedHand.x - pivotToHand.x) / 16.0F,
                (bone.getPosY() * weight + movedHand.y - pivotToHand.y) / 16.0F,
                (bone.getPosZ() * weight + movedHand.z - pivotToHand.z) / 16.0F);
        poses.mulPose(rotation);
    }

    private static float activeBlend(AbstractClientPlayer player) {
        ActiveAttack active = ACTIVE.get(player.getId());
        if (active == null) return 0.0F;
        float fadeIn = sineEase(Math.min(1.0F,
                active.ageTicks / (float) active.fadeInTicks));
        float fadeOutProgress = active.fadeOutStarted
                ? Math.max(0.0F, active.fadeTicksRemaining / (float) active.recoveryTicks) : 1.0F;
        return fadeIn * sineEase(fadeOutProgress);
    }

    public static final class ActiveAttack {
        private int freezeTick;
        // Keep the original clip identity for server confirmation even when the rendered clip is replaced.
        private final ResourceLocation animation;
        private final ResourceLocation playbackAnimation;
        private final StrikeTiming timing;
        private float playbackTick;
        private float range;
        private float arcDegrees;
        private int maxTargets;
        private boolean released;
        private SpeedModifier chargeSpeed;
        private boolean fadeOutStarted;
        private final int recoveryTicks;
        private int fadeTicksRemaining;
        private int ageTicks;
        private int fadeInTicks;
        private boolean chained;
        private boolean critical, sweeping, criticalStopPlayed;
        private float chestTwist;
        private float chestPitch;
        private float initialStance, stance;
        private float initialUppercutLift;
        private Step startFront = Step.FRONT, startBack = Step.BACK;
        private Step front = Step.FRONT, back = Step.BACK;
        private double contactTick = Double.NaN;
        private float recoilPitch, recoilRoll;
        private float resistance, contactDuration;
        private boolean shieldContact;
        private BonePose contactPose;

        private void stepIntoStrike(AbstractClientPlayer player, GroundFooting footing, GroundFooting.Frame frame,
                                    ModelPart left, ModelPart right, float tick, float partialTick) {
            float plant = sineEase(Math.clamp(tick / (timing.contactTick * 0.82F), 0, 1));
            float collectTick = timing == StrikeTiming.SWEEP ? RETURN_CUT_WINDOW_TICKS : timing.returnTick;
            float collect = sineEase(Math.clamp((tick - collectTick)
                    / (timing.guardTick - collectTick), 0, 1));
            stance = net.minecraft.util.Mth.lerp(plant, initialStance, timing.stepSize) * (1 - collect);
            String clip = playbackAnimation.getPath();
            boolean cutLeft = clip.endsWith("slash_1");
            boolean toolSweep = (timing == StrikeTiming.HEAVY || timing == StrikeTiming.CUT)
                    && !isSwordSweep(playbackAnimation) && (cutLeft || clip.endsWith("slash_2"));
            if (timing == StrikeTiming.SWEEP || toolSweep) {
                // Step into the cut, then let the unloaded foot catch up. A return cut
                // starts at the displayed contacts, even if the last step was interrupted.
                Step lead = cutLeft ? Step.FRONT_LEFT : Step.FRONT_RIGHT;
                Step rear = cutLeft ? Step.BACK_LEFT : Step.BACK_RIGHT;
                if (clip.startsWith("pickaxe_") || clip.startsWith("mace_")) {
                    // Brace a descending head with a wider, shorter base.
                    lead = cutLeft ? Step.BRACE_LEFT : Step.BRACE_RIGHT;
                    rear = cutLeft ? Step.SUPPORT_LEFT : Step.SUPPORT_RIGHT;
                } else if (clip.startsWith("trident_") || clip.startsWith("shovel_")) {
                    lead = cutLeft ? Step.REACH_LEFT : Step.REACH_RIGHT;
                }
                float plantTick = timing.contactTick * 0.9F;
                float drive = tick / plantTick;
                float follow = (tick - plantTick) / (toolSweep ? timing.returnTick - plantTick : 3);
                front = startFront.towards(lead, cutLeft ? drive : follow, cutLeft ? 1.65F : 1.1F);
                back = startBack.towards(rear, cutLeft ? follow : drive, cutLeft ? 1.1F : 1.45F);
                // Recover one foot at a time, finishing at this clip's guard pose.
                float halfReturn = (timing.guardTick - collectTick) * 0.5F;
                front = front.towards(Step.FRONT, (tick - collectTick) / halfReturn, 1.15F);
                back = back.towards(Step.BACK, (tick - collectTick - halfReturn) / halfReturn, 0.7F);
            } else {
                float lift = 4 * plant * (1 - plant) * Math.max(0, timing.stepSize - initialStance)
                        + 2.6F * collect * (1 - collect);
                float width = 2 + 1.65F * stance;
                front = new Step(width, 6.2F * stance, lift, 0);
                back = new Step(-width, -2.8F * stance, 0, 0);
            }
            boolean leadLeft = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
            footing.strike(frame, left, right, effectiveRendererBodyYaw(player, partialTick), leadLeft, stance, front, back);
        }

        void prepareVanillaEffects(boolean critical, boolean sweeping) {
            this.critical = critical;
            this.sweeping = sweeping;
        }

        void confirmVanillaEffects(net.minecraft.client.player.LocalPlayer player, int targetId) {
            if (critical) {
                var target = player.level().getEntity(targetId);
                if (target != null) player.crit(target);
                if (!criticalStopPlayed) {
                    startCriticalFreeze(player);
                    criticalStopPlayed = true;
                }
            } else if (sweeping) {
                player.sweepAttack();
                sweeping = false;
            }
        }

        // The server can report multiple targets for one slash. Only the first
        // contact checks the weapon and moves the camera.
        boolean contact(com.vividmove.combat.AttackType type, double now, boolean blocked) {
            return contact(type, now, blocked, 1);
        }

        boolean contact(com.vividmove.combat.AttackType type, double now, boolean blocked, float material) {
            if (!Double.isNaN(contactTick) || fadeOutStarted) return false;
            contactTick = now + Math.max(0, timing.contactTick - playbackTick);
            shieldContact = blocked;
            resistance = blocked ? 1.65F : material;
            contactDuration = 2.2F + 1.4F * resistance;
            recoilPitch = switch (type) {
                case SMASH -> -9;
                case UPPERCUT -> 7;
                case THRUST -> -3;
                default -> -4;
            } * resistance;
            recoilRoll = switch (type) {
                case SWEEP_LEFT -> 7;
                case SWEEP_RIGHT -> -7;
                default -> 0;
            } * resistance;
            return true;
        }

        double contactTick() { return contactTick; }

        static float contactHold(float time, float resistance, float strength) {
            float pressure = Math.clamp((resistance - .42F) * .55F * strength, 0, .84F);
            return pressure * HitFeedbackClient.contactPulse(time, .65F + .8F * resistance);
        }

        private void applyRecoil(PlayerAnimBone arm, boolean mirrored) {
            if (Double.isNaN(contactTick) || !VividMoveClientConfig.hitFeedback()) return;
            float time = (float) (HitFeedbackClient.animationTicks() - contactTick);
            // Briefly resist follow-through at the first confirmed contact
            // pose. Leave the PAL clock, sweep timing and attack reach alone.
            if (time >= 0 && time < .85F && contactPose == null) contactPose = BonePose.from(arm);
            if (contactPose != null && time >= 0 && time < 2) {
                float hold = contactHold(time, resistance, VividMoveClientConfig.hitFeedbackStrength());
                if (hold > 0) BonePose.from(arm).lerpTo(contactPose, hold).applyTo(arm);
            }
            float pulse = shieldContact ? HitFeedbackClient.shieldPulse(time)
                    : HitFeedbackClient.contactPulse(time, contactDuration);
            float weight = pulse * VividMoveClientConfig.hitFeedbackStrength();
            if (weight == 0) return;
            arm.setPosZ(arm.getPosZ() + (shieldContact ? 1.25F : .65F * resistance) * weight);
            arm.setRotX(arm.getRotX() + (float) Math.toRadians(recoilPitch * weight));
            arm.setRotZ(arm.getRotZ() + (float) Math.toRadians(recoilRoll * weight * (mirrored ? -1 : 1)));
        }

        private ActiveAttack(ResourceLocation animation, int freezeTick, float range, float arcDegrees,
                             int maxTargets) {
            this(animation, animation, freezeTick, range, arcDegrees, maxTargets);
        }

        private ActiveAttack(ResourceLocation animation, ResourceLocation variant, int freezeTick,
                             float range, float arcDegrees, int maxTargets) {
            this.animation = animation;
            this.playbackAnimation = VividMoveClientConfig.enableSimpleAttackAnimation() ? SIMPLE_ATTACK : variant;
            this.timing = StrikeTiming.forClip(playbackAnimation);
            // Authored clips already return to guard. Only blend the guard into locomotion.
            if (timing != StrikeTiming.CUSTOM) this.recoveryTicks = playbackAnimation.getPath().endsWith("upper") ? 3 : 2;
            else this.recoveryTicks = isSwordSweep(playbackAnimation) ? SLASH_RECOVERY_TICKS : ATTACK_FADE_OUT_TICKS;
            this.freezeTick = freezeTick;
            this.range = range;
            this.arcDegrees = arcDegrees;
            this.maxTargets = maxTargets;
            this.fadeInTicks = attackFadeInTicks(playbackAnimation, false);
        }

        public float range() { return range; }
        public float arcDegrees() { return arcDegrees; }
        public int maxTargets() { return maxTargets; }
        public boolean emitsSwordTrail() {
            if (!released) return false;
            if (timing == StrikeTiming.CUSTOM) {
                return !VividMoveClientConfig.swordTrailTransitionDisable() || !fadeOutStarted;
            }
            return !fadeOutStarted && playbackTick >= timing.contactTick - 1.5F && playbackTick < timing.returnTick;
        }
    }

    private enum MovementDirection {
        NONE(null, 0.0F),
        FORWARD(WALK, 0.0F),
        FRONT_LEFT(WALK, -45.0F),
        LEFT(WALK_LEFT, 0.0F),
        BACK_LEFT(WALK_BACK, 45.0F),
        BACK(WALK_BACK, 0.0F),
        BACK_RIGHT(WALK_BACK, -45.0F),
        RIGHT(WALK_RIGHT, 0.0F),
        FRONT_RIGHT(WALK, 45.0F);

        private final ResourceLocation animation;
        private final float rootYaw;

        MovementDirection(ResourceLocation animation, float rootYaw) {
            this.animation = animation;
            this.rootYaw = rootYaw;
        }
    }

    private static final class MovementState {
        private final UpperBodyMotion upperBody = new UpperBodyMotion();
        private final Quaternionf authoredLeft = new Quaternionf();
        private final Quaternionf authoredRight = new Quaternionf();
        private Object playerIdentity;
        private long lastSeenTick;
        private boolean emotePlaying;
        private boolean parCoolBlendInitialized;
        private float previousParCoolBlendWeight = 1.0F;
        private float parCoolBlendWeight = 1.0F;
        private MovementDirection direction = MovementDirection.NONE;
        private ResourceLocation animation;
        private SpeedModifier speedModifier;
        private float playbackSpeed = 1.0F;
        private float previousBodyOverrideWeight = 1.0F;
        private float bodyOverrideWeight = 1.0F;
        private float bodyOverrideFrom = 1.0F;
        private float bodyOverrideTarget = 1.0F;
        private int bodyOverrideBlendTicks = MOVEMENT_FADE_TICKS;
        private float previousYaw;
        private float yaw;
        private float yawFrom;
        private float yawTarget;
        private int yawBlendTicks = MOVEMENT_FADE_TICKS;
        private boolean controllerInitialized;
        private boolean hadLocalMovementInput;
        private boolean airDown;
        private int airDownCandidateTicks;
        private boolean idleFacingInitialized;
        private float previousStrideWeight, strideWeight;
        private float previousFocus, focus;
        private float pelvisVelocity;
        private float previousIdleBodyYaw;
        private float idleBodyYaw;
        private float previousIdleLegYaw;
        private float idleLegYaw;
        private final IdleTurnAnimation idleTurn = new IdleTurnAnimation();
        private boolean smoothedHeadInitialized;
        private boolean rawViewYawInitialized;
        private float lastRawViewYaw;
        private float previousSmoothedViewYaw;
        private float smoothedViewYaw;
        private float previousSmoothedViewPitch;
        private float smoothedViewPitch;
        private boolean relativeHeadYawInitialized;
        private float previousRelativeHeadYaw;
        private float relativeHeadYaw;
        private float renderPartialTick = 1.0F;
        private boolean finishingStride, blendGroundLegs, reversingStride;
        private float startSupport, displayedSupport;
        private int poseBlendTicks = MOVEMENT_FADE_TICKS;
        private int poseBlendDurationTicks = MOVEMENT_FADE_TICKS;
        private float previousAirPitch;
        private float airPitch;
        private float previousAirRoll;
        private float airRoll;
        private float previousAirTiltWeight;
        private float airTiltWeight;
        private boolean wasAirborne;
        private boolean wasFallFlying;
        private int elytraLandingPendingTicks;
        private int elytraLandingTicksRemaining;
        private boolean elytraLandingFadeStarted;
        private final GroundAirTransition groundAir = new GroundAirTransition();
        private boolean passiveGroundAirTransition;
        private boolean holdingGroundPose;
        private boolean steppingDown;
        private double departureY;
        private int takeoffTicksRemaining;
        private int runJumpTicksRemaining;
        private float runJumpAdvanceRemaining;
        private float runJumpAdvancePreviousTick;
        private boolean runJumpTransitionPending;
        private int runJumpLegReboundTicks = -1;
        private float previousRunJumpLegSpread;
        private float runJumpLegSpread;
        private double previousRunJumpVerticalSpeed;
        private double runJumpVerticalSpeed;
        private double lastAirVerticalVelocity;
        private final LandingCamera landingCamera = new LandingCamera();
        private float landingAmplitude;
        private int landingTicks = LANDING_EFFECT_TICKS + 1;
        private boolean headRotationInitialized;
        private float renderedHeadX;
        private float renderedHeadY;
        private float renderedHeadZ;
        private boolean finalHeadRotationInitialized;
        private float finalHeadRotationX, finalHeadRotationY;
        private float finalHeadRotationZ, finalHeadRotationW = 1.0F;
        private float headLimitEyeVertical;
        private boolean positionInitialized;
        private boolean wasPassenger;
        private Object levelIdentity;
        private int teleportTicks;
        private double lastX;
        private double lastY;
        private double lastZ;
        private double lastMotionX;
        private double lastMotionY;
        private double lastMotionZ;
        private float previousElytraInertia;
        private float elytraInertia;
        private float previousElytraTurn, elytraTurn, elytraTurnVelocity, lastElytraYaw;
        private boolean elytraYawInitialized;
        private final net.minecraft.world.item.Item[] armorItems = new net.minecraft.world.item.Item[4];
        private boolean armorInitialized;
        private int armorEquipTicks = 8;
        private float previousInertiaForward, inertiaForward, inertiaForwardVelocity;
        private float previousInertiaSide, inertiaSide, inertiaSideVelocity;
        private float previousInertiaVertical, inertiaVertical, inertiaVerticalVelocity;
        private float previousLimbInertiaForward, limbInertiaForward;
        private float previousLimbInertiaSide, limbInertiaSide;
        private float previousLimbInertiaVertical, limbInertiaVertical;
        private float previousRunInertiaWeight, runInertiaWeight;
        private int runInertiaHoldTicks;
        private float previousRunningTurnTilt, runningTurnTilt, lastRunningTurnYaw;
        private float previousUpperBodyTurnYaw, upperBodyTurnYaw;
        private boolean runningTurnYawInitialized;
        private float previousSpeedLean, speedLean, speedLeanVelocity;
        private float previousLeashForward, leashForward, leashForwardVelocity;
        private float previousLeashSide, leashSide, leashSideVelocity;
        private float previousCrouchWeight;
        private float crouchWeight;
        private float crouchFrom;
        private float crouchTarget;
        private int crouchBlendTicks = CROUCH_TRANSITION_TICKS;
        private net.minecraft.world.item.ItemStack lastHeldItem = net.minecraft.world.item.ItemStack.EMPTY;
        private boolean heldItemInitialized;
        private int lastSelectedSlot = -1;
        private int itemSwitchTicks = ITEM_SWITCH_TICKS;
        private int drawTicks;
        private int drawRevision;
        private ResourceLocation drawAnimation;
        private int throwTicks;
        private int throwRevision, appliedThrowRevision;
        private int wearTicks, wearRevision, appliedWearRevision;
        private int dropTicks, dropRevision, appliedDropRevision;
        private boolean wasUsingBow;
        private net.minecraft.world.item.Item bowItem;
        private ResourceLocation bowReleaseAnimation = BOW_RELEASE;
        private int bowChargeTicks;
        private int bowReleaseTicks;
        private net.minecraft.world.InteractionHand bowUseHand = net.minecraft.world.InteractionHand.MAIN_HAND;
        private boolean wasUsingTrident;
        private int tridentChargeTicks;
        private int tridentThrowTicks;
        private net.minecraft.world.InteractionHand tridentUseHand = net.minecraft.world.InteractionHand.MAIN_HAND;
        private ResourceLocation placeAnimation = PLACE;
        private net.minecraft.world.phys.Vec3 placeTarget;
        private net.minecraft.world.InteractionHand placeHand = net.minecraft.world.InteractionHand.MAIN_HAND;
        private int placeTicks;
        private int placeRevision;
        private int appliedPlaceRevision;
        private int mineGestureTicks;
        private int blockBrokenGestureTicks;
        private int mineRevision;
        private int appliedMineRevision;
        private float previousMiningAimWeight;
        private float miningAimWeight;
        private final GroundMotion groundMotion = new GroundMotion();
        private final GroundFooting footing = new GroundFooting();
        private final ClipCycle mineCycle = new ClipCycle();
        private float miningResistance;
        private final ClipCycle traversalCycle = new ClipCycle();
        private boolean crawlExit;
        private boolean wasSwinging;
        private ResourceLocation actionAnimation;
        private ResourceLocation fadingActionAnimation;
        private int actionFadeTicks;
        private int actionTransitionTicks;
        private SpeedModifier actionSpeed;
        private net.minecraft.world.InteractionHand actionHand = net.minecraft.world.InteractionHand.MAIN_HAND;
        private float previousHeadViewWeight = 1.0F;
        private float headViewWeight = 1.0F;
        private boolean boatRowing;
        private boolean crossbowHolding;
        private boolean crossbowHoldPlaying;
        private net.minecraft.world.InteractionHand crossbowHoldHand = net.minecraft.world.InteractionHand.MAIN_HAND;
        private boolean torchHolding;
        private boolean torchHoldPlaying;
        private ResourceLocation torchRunAnimation;
        private SpeedModifier torchRunSpeed;
        private net.minecraft.world.InteractionHand torchHand = net.minecraft.world.InteractionHand.MAIN_HAND;
        private float previousAimHeadTilt, aimHeadTilt;
        private boolean crossbowChargeInitialized, mainCrossbowCharged, offCrossbowCharged;
        private int crossbowShootTicks;
        private net.minecraft.world.InteractionHand crossbowShootHand = net.minecraft.world.InteractionHand.MAIN_HAND;
        private int fishingTicks;
        private boolean fishingPull;
        private boolean minecartFacingInitialized;
        private float previousMinecartBodyYaw, minecartBodyYaw;
        private int ambientIdleTicks = 300;
        private boolean ambientIdleActive, ambientIdleLoop, interruptAmbientIdle, ambientIdleEnding;
        private int ambientIdleRemaining;
        private ResourceLocation ambientIdleAnimation;
    }


    private static final class CrossbowHoldMirrorModifier extends MirrorModifier {
        private final AbstractClientPlayer player;
        private CrossbowHoldMirrorModifier(AbstractClientPlayer player) { this.player = player; }
        @Override public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            MovementState state = MOVEMENT.get(player.getId());
            net.minecraft.world.InteractionHand hand = state == null ? net.minecraft.world.InteractionHand.MAIN_HAND : state.crossbowHoldHand;
            net.minecraft.world.entity.HumanoidArm arm = hand == net.minecraft.world.InteractionHand.MAIN_HAND
                    ? player.getMainArm() : player.getMainArm().getOpposite();
            enabled = arm == net.minecraft.world.entity.HumanoidArm.LEFT;
            return super.get3DTransform(bone);
        }
    }

    private static final class CrossbowHoldPitchModifier extends AbstractModifier {
        private final AbstractClientPlayer player;
        private CrossbowHoldPitchModifier(AbstractClientPlayer player) { this.player = player; }
        @Override public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            PlayerAnimBone transformed = super.get3DTransform(bone);
            if (transformed == null) return null;
            MovementState state = MOVEMENT.get(player.getId());
            if (state == null || !state.crossbowHolding) return transformed;
            if ("right_arm".equals(transformed.getName()) || "left_arm".equals(transformed.getName())) {
                float pitch = net.minecraft.util.Mth.clamp(player.getXRot(), -90.0F, 90.0F);
                transformed.addRot((float) Math.toRadians(pitch * (80.0F / 90.0F)), 0.0F, 0.0F);
            }
            return transformed;
        }
    }

    /** Only the stationary hold pose is mirrored; torch_left authors the left run directly. */
    private static final class TorchHoldMirrorModifier extends MirrorModifier {
        private final AbstractClientPlayer player;
        private TorchHoldMirrorModifier(AbstractClientPlayer player) { this.player = player; }
        @Override public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            MovementState state = MOVEMENT.get(player.getId());
            net.minecraft.world.InteractionHand hand = state == null
                    ? net.minecraft.world.InteractionHand.MAIN_HAND : state.torchHand;
            enabled = state != null && physicalArm(player, hand)
                    == net.minecraft.world.entity.HumanoidArm.LEFT;
            return super.get3DTransform(bone);
        }
    }

    /** Exposes PAL's protected start clock without retriggering and cancelling an active fade. */
    private static final class PhaseAwarePlayerAnimationController extends PlayerAnimationController {
        private final AbstractClientPlayer compatibilityPlayer;
        private ClipCycle cycle;

        @Override
        public void process(AnimationData data) {
            // PAL normally advances with time. These loops follow travel (including reverse),
            // or share the exact same clock as the block impact even off camera.
            if (cycle != null) {
                tick = 0;
                startAnimFrom = cycle.sample(data.getPartialTick()) - data.getPartialTick();
            }
            super.process(data);
        }

        private PhaseAwarePlayerAnimationController(AbstractClientPlayer player) {
            super(player, (ignored, data, setter) -> null);
            this.compatibilityPlayer = player;
        }

        @Override
        public boolean isActive() {
            // PAL must not apply even neutral bones/bends over Player Animator.
            // The controller remains installed so locomotion can resume afterward.
            if (compatibilityPlayer == null) return super.isActive();
            return heldItemMask(compatibilityPlayer) != AnimationMask.FULL
                    && !BetterCombatCompat.isAnimationActive(compatibilityPlayer) && super.isActive();
        }

        private void startAt(float animationTick) {
            tick = 0;
            startAnimFrom = Math.max(0.0F, animationTick);
        }
    }

    static float attackRootWeight(String clip, float travel) {
        // These clips turn the whole model through up to 95 degrees. Keep
        // their yaw in the shoulders when the hips have to follow a stride.
        boolean wide = clip.startsWith("mace_") || clip.startsWith("trident_");
        return 1 - travel * (wide ? 0.82F : 0.56F);
    }

    /** Mirrors authored right-handed clips according to the hand that owns the interaction. */
    private static final class InteractionMirrorModifier extends MirrorModifier {
        private final AbstractClientPlayer player;
        private final boolean combatLayer;

        private InteractionMirrorModifier(AbstractClientPlayer player, boolean combatLayer) {
            this.player = player;
            this.combatLayer = combatLayer;
        }

        @Override
        public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            MovementState state = MOVEMENT.get(player.getId());
            if (combatLayer) {
                enabled = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT;
            } else if (state != null && SHIELD.equals(state.actionAnimation != null
                    ? state.actionAnimation : state.fadingActionAnimation)) {
                // The shield clip is authored for the physical left arm. Hand
                // slots alone only work for right-handed players; convert the
                // interaction hand through the player's configured main arm.
                net.minecraft.world.entity.HumanoidArm physicalArm = state.actionHand
                        == net.minecraft.world.InteractionHand.MAIN_HAND
                        ? player.getMainArm() : player.getMainArm().getOpposite();
                enabled = physicalArm == net.minecraft.world.entity.HumanoidArm.RIGHT;
            } else if (state != null) {
                net.minecraft.world.entity.HumanoidArm physicalArm = state.actionHand
                        == net.minecraft.world.InteractionHand.MAIN_HAND
                        ? player.getMainArm() : player.getMainArm().getOpposite();
                enabled = physicalArm == net.minecraft.world.entity.HumanoidArm.LEFT;
            } else {
                enabled = false;
            }
            // The locomotion layer owns the support leg even during a thrust,
            // a chain fade or an attack that lands halfway through its swing.
            String name = bone.getName();
            boolean targeted = !combatLayer && state != null && (bowPose(state.actionAnimation)
                    || isBlockGesture(state.actionAnimation));
            boolean preserveBase = targeted || combatLayer && state != null && (state.groundMotion.active()
                    || isTraversal(state.animation) || player.isPassenger() || player.isInWater()
                    || player.isFallFlying() || player.getAbilities().flying);
            boolean leg = "left_leg".equals(name) || "right_leg".equals(name);
            boolean root = "body".equals(name);
            boolean bracingArm = preserveBase && (combatLayer || !bowPose(state.actionAnimation))
                    && isTraversal(state.animation)
                    && (enabled ? "right_arm" : "left_arm").equals(name);
            BonePose base = preserveBase && (leg || root || bracingArm) ? BonePose.from(bone) : null;
            PlayerAnimBone transformed = super.get3DTransform(bone);
            if (transformed == null) return null;
            if (base != null) {
                if (targeted || leg || bracingArm || !state.groundMotion.active()) {
                    base.applyTo(transformed);
                } else {
                    ActiveAttack attack = ACTIVE.get(player.getId());
                    if (attack != null) {
                        float travel = net.minecraft.util.Mth.lerp(state.renderPartialTick,
                                state.previousStrideWeight, state.strideWeight);
                        float weight = attackRootWeight(attack.playbackAnimation.getPath(), travel);
                        if (attack.playbackAnimation.getPath().endsWith("upper")) {
                            // The crouch curve already lifts the player. Keep the walking
                            // support height instead of stacking a second, faster lift.
                            float crouch = net.minecraft.util.Mth.lerp(state.renderPartialTick,
                                    state.previousCrouchWeight, state.crouchWeight);
                            transformed.setPosY(net.minecraft.util.Mth.lerp(crouch, transformed.getPosY(), base.posY));
                        }
                        float turn = (float) Math.toDegrees(transformed.getRotY() - base.rotY);
                        attack.chestTwist = Math.clamp(net.minecraft.util.Mth.wrapDegrees(turn)
                                * (1 - weight) * 0.58F, -19, 19);
                        attack.chestPitch = 0;
                        if (attack.timing != StrikeTiming.CUSTOM && !SimulatedLegIkClient.stepping(player)) {
                            // Turn around the waist, not the soles. Keep the stride's existing root blend.
                            float planted = 1 - travel;
                            float twist = net.minecraft.util.Mth.wrapDegrees(turn) * planted * 0.62F;
                            float lean = (transformed.getRotX() - base.rotX) * planted * 0.78F;
                            attack.chestTwist += twist * weight;
                            attack.chestPitch = (float) Math.toDegrees(lean) * weight;
                            transformed.setRotY(transformed.getRotY() - (float) Math.toRadians(twist));
                            transformed.setRotX(transformed.getRotX() - lean);
                        }
                        base.lerpTo(BonePose.from(transformed), weight).applyTo(transformed);
                    }
                }
            }
            if (combatLayer && (enabled ? "left_arm" : "right_arm").equals(name)) {
                ActiveAttack attack = ACTIVE.get(player.getId());
                if (attack != null) attack.applyRecoil(transformed, enabled);
            }
            return transformed;
        }
    }

    /** Adds a brief hand flick and item scale curve on top of whichever clip owns the pose. */
    private static final class ItemSwitchModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        private ItemSwitchModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            PlayerAnimBone transformed = super.get3DTransform(bone);
            if (transformed == null) return null;
            MovementState state = MOVEMENT.get(player.getId());
            if (state == null || state.itemSwitchTicks >= ITEM_SWITCH_TICKS) return transformed;
            float progress = net.minecraft.util.Mth.clamp(
                    (state.itemSwitchTicks - 1.0F + state.renderPartialTick) / ITEM_SWITCH_TICKS,
                    0.0F, 1.0F);
            String handBone = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT
                    ? "left_arm" : "right_arm";
            if (handBone.equals(transformed.getName())) {
                float flick = (float) Math.sin(Math.PI * progress);
                // A small forward draw, not the old lateral fan-out.
                transformed.addRot((float) Math.toRadians(-7.0F * flick), 0.0F,
                        (float) Math.toRadians((player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT
                                ? -2.5F : 2.5F) * flick));
            } else if ("item".equals(transformed.getName())) {
                // Only generic switches use Bezier easing. Preserve both the
                // keyframes and the existing overlay of authored draw clips.
                boolean authoredDraw = state.drawAnimation != null;
                float scale = ItemSwitchAnimation.scale(progress, authoredDraw);
                transformed.mulScale(scale, scale, scale);
                float spin = ItemSwitchAnimation.rotation(progress, authoredDraw);
                transformed.addRot((float) Math.toRadians(-spin * 0.35F),
                        (float) Math.toRadians(spin), 0.0F);
            }
            return transformed;
        }
    }

    /** Applies action-specific view pitch offsets on top of the authored PAL pose. */
    private static final class AimPitchModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        private AimPitchModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            PlayerAnimBone transformed = super.get3DTransform(bone);
            if (transformed == null) return null;
            MovementState state = MOVEMENT.get(player.getId());
            if (state == null) return transformed;
            if (isMiningClip(state.actionAnimation)
                    || state.actionAnimation == null && isMiningClip(state.fadingActionAnimation)) {
                float weight = net.minecraft.util.Mth.lerp(state.renderPartialTick,
                        state.previousMiningAimWeight, state.miningAimWeight);
                float aim = net.minecraft.util.Mth.clamp(viewFacingHeadPitch(player, state.renderPartialTick),
                        -76.0F, 78.0F) * weight;
                // Tilt around the shared shoulder axis. A large root pitch would move both feet.
                if ("right_arm".equals(transformed.getName())) {
                    if (isMiningClip(state.actionAnimation) && VividMoveClientConfig.miningFeedback()) {
                        float age = state.mineCycle.sample(state.renderPartialTick) - 3;
                        float resistance = state.miningResistance;
                        float impact = HitFeedbackClient.contactPulse(age, 1.7F + resistance * .8F)
                                * resistance * VividMoveClientConfig.miningFeedbackStrength();
                        float recoil = MINE.equals(state.actionAnimation) ? 7 : 4;
                        transformed.setRotX(transformed.getRotX() - (float) Math.toRadians(recoil * impact));
                        transformed.setPosZ(transformed.getPosZ() + .45F * impact);
                    }
                    applyParentSpacePitch(transformed, (float) Math.toRadians(aim * 0.76F));
                } else if ("left_arm".equals(transformed.getName())) {
                    applyParentSpacePitch(transformed, (float) Math.toRadians(aim * 0.30F));
                }
                return transformed;
            }
            if (!THROW.equals(state.actionAnimation)) return transformed;
            float pitch = net.minecraft.util.Mth.clamp(player.getXRot(), -89.0F, 89.0F);
            // Throwing keeps its existing parent-space distribution.
            float bodyPitch = net.minecraft.util.Mth.clamp(pitch, -8.0F, 8.0F);
            float armPitch = pitch - bodyPitch;
            if ("body".equals(transformed.getName())) {
                applyParentSpacePitch(transformed, (float) Math.toRadians(bodyPitch));
            } else if ("right_arm".equals(transformed.getName())
                    || "left_arm".equals(transformed.getName())) {
                applyParentSpacePitch(transformed, (float) Math.toRadians(armPitch));
            }
            return transformed;
        }

        private static void applyParentSpacePitch(PlayerAnimBone bone, float radians) {
            // Pre-multiplication applies pitch in the player's facing/body
            // coordinate frame. Adding to bone.rotX rotated around each limb's
            // already-authored local X axis and caused divergent arm motion.
            Quaternionf authored = new Quaternionf().rotateZYX(
                    bone.getRotZ(), bone.getRotY(), bone.getRotX());
            Quaternionf aimed = new Quaternionf().rotateX(radians).mul(authored);
            Vector3f solved = ModelRotation.angles(aimed, new Vector3f());
            bone.updateRotation(solved.x, solved.y, solved.z);
        }
    }

    /**
     * Lets HumanoidModel animations (including vanilla animations invoked by
     * another mod) retain the upper body while Vivid Move continues supplying
     * locomotion for the legs. An AdvancedPlayerAnimBone with disabled channels
     * is PAL's pass-through representation: the animation stack leaves the
     * model values calculated before PAL untouched for those channels.
     */
    private static final class VanillaUpperBodyPassThroughModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        private VanillaUpperBodyPassThroughModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            PlayerAnimBone transformed = super.get3DTransform(bone);
            if (transformed instanceof AdvancedPlayerAnimBone advanced
                    && vanillaOwnsUpperBody()
                    && isUpperBodyBone(transformed.getName())) {
                advanced.setEnabled(false);
            }
            return transformed;
        }

        private boolean vanillaOwnsUpperBody() {
            // These are behavior-level flags rather than item checks, so this
            // also covers modded items and mods that deliberately call the
            // corresponding vanilla swing/use animation paths.
            return (player.swinging || player.isUsingItem())
                    && !hasActiveAnimationAboveMovement();
        }

        private boolean hasActiveAnimationAboveMovement() {
            // Never carry disabled channel flags into a later PAL layer. A
            // higher layer already composes correctly by priority and must
            // receive a fully enabled input bone so it can author any subset
            // of the upper body that it chooses.
            try {
                for (var layer : PlayerAnimationAccess.getPlayerAnimManager(player).getLayers()) {
                    if (!(layer.right() instanceof PalHeadAnimation)
                            && layer.left() > MOVEMENT_PRIORITY && layer.right().isActive()) return true;
                }
            } catch (IllegalArgumentException ignored) {
                // The manager may not exist during the player's first render.
            }
            return false;
        }

        private static boolean isUpperBodyBone(String name) {
            return "body".equals(name) || "head".equals(name)
                    || "right_arm".equals(name) || "left_arm".equals(name)
                    || "item".equals(name);
        }
    }

    /** Removes only Vivid Move's contribution for user-selected held items. */
    private static final class HeldItemAnimationMaskModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        private HeldItemAnimationMaskModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            BoneValues incoming = BoneValues.capture(bone);
            PlayerAnimBone transformed = super.get3DTransform(bone);
            if (transformed == null) return null;
            AnimationMask mask = heldItemMask(player);
            if (mask == AnimationMask.FULL
                    || mask == AnimationMask.HEAD_AND_HANDS && isHeadOrHandBone(transformed.getName())) {
                incoming.restore(transformed);
            }
            return transformed;
        }

        private static boolean isHeadOrHandBone(String name) {
            return "head".equals(name) || "left_arm".equals(name)
                    || "right_arm".equals(name) || "item".equals(name);
        }
    }

    /**
     * Restores the pose entering each Vivid Move layer when player animation
     * is disabled by settings, Emotecraft, or Take a Seat. ParCool uses a
     * gradual weight so its pose does not replace Vivid Move in one frame.
     * Hit and knockback reactions are intentionally not part of PAL; the
     * renderer applies them afterward, so they remain visible.
     */
    private static final class OtherPlayerAnimationMaskModifier extends AbstractModifier {
        private final AbstractClientPlayer player;

        private OtherPlayerAnimationMaskModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        @Override
        public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            BoneValues incoming = BoneValues.capture(bone);
            PlayerAnimBone transformed = super.get3DTransform(bone);
            if (transformed != null) {
                float weight = playerAnimationLayerWeight(player);
                if (weight <= 0.0F) {
                    incoming.restore(transformed);
                } else if (weight < 1.0F) {
                    incoming.blendTo(BoneValues.capture(transformed), transformed, weight);
                }
            }
            return transformed;
        }
    }

    private static AnimationMask heldItemMask(AbstractClientPlayer player) {
        var main = player.getMainHandItem();
        var off = player.getOffhandItem();
        if (VividMoveClientConfig.disablesFullBody(main)
                || VividMoveClientConfig.disablesFullBody(off)) return AnimationMask.FULL;
        if (VividMoveClientConfig.disablesHeadAndHands(main)
                || VividMoveClientConfig.disablesHeadAndHands(off)) return AnimationMask.HEAD_AND_HANDS;
        return AnimationMask.NONE;
    }

    private enum AnimationMask { NONE, HEAD_AND_HANDS, FULL }

    private record BoneValues(float posX, float posY, float posZ,
                              float rotX, float rotY, float rotZ,
                              float scaleX, float scaleY, float scaleZ, float bend) {
        private static BoneValues capture(PlayerAnimBone bone) {
            return new BoneValues(bone.getPosX(), bone.getPosY(), bone.getPosZ(),
                    bone.getRotX(), bone.getRotY(), bone.getRotZ(),
                    bone.getScaleX(), bone.getScaleY(), bone.getScaleZ(), bone.getBend());
        }

        private void restore(PlayerAnimBone bone) {
            bone.updatePosition(posX, posY, posZ);
            bone.updateRotation(rotX, rotY, rotZ);
            bone.updateScale(scaleX, scaleY, scaleZ);
            bone.setBend(bend);
        }

        private void blendTo(BoneValues target, PlayerAnimBone bone, float alpha) {
            new BoneValues(
                    net.minecraft.util.Mth.lerp(alpha, posX, target.posX),
                    net.minecraft.util.Mth.lerp(alpha, posY, target.posY),
                    net.minecraft.util.Mth.lerp(alpha, posZ, target.posZ),
                    lerpRadians(rotX, target.rotX, alpha),
                    lerpRadians(rotY, target.rotY, alpha),
                    lerpRadians(rotZ, target.rotZ, alpha),
                    net.minecraft.util.Mth.lerp(alpha, scaleX, target.scaleX),
                    net.minecraft.util.Mth.lerp(alpha, scaleY, target.scaleY),
                    net.minecraft.util.Mth.lerp(alpha, scaleZ, target.scaleZ),
                    net.minecraft.util.Mth.lerp(alpha, bend, target.bend)).restore(bone);
        }

        private static float lerpRadians(float from, float to, float alpha) {
            float delta = (float) Math.atan2(Math.sin(to - from), Math.cos(to - from));
            return from + delta * alpha;
        }
    }

    private static final class MovementPoseBlendModifier extends AbstractModifier {
        private final AbstractClientPlayer player;
        private final Map<String, BonePose> sourcePose = new HashMap<>();

        private MovementPoseBlendModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        private void captureDisplayedPose() {
            // Keep the previous transition source alive while sampling. Clearing
            // it first made a second state change during a fade sample the raw
            // target instead of the actually displayed blended pose.
            Map<String, BonePose> capturedPose = new HashMap<>();
            MovementState state = MOVEMENT.get(player.getId());
            float partialTick = state == null ? 1.0F : state.renderPartialTick;
            float directionalYaw = (float) Math.toRadians(movementRootYaw(player, partialTick));
            for (String boneName : MOVEMENT_POSE_BONES) {
                AdvancedPlayerAnimBone input = new AdvancedPlayerAnimBone(boneName);
                input.setPositionEnabled(true);
                input.setRotEnabled(true);
                PlayerAnimBone displayed = get3DTransform(input);
                if (displayed == null) continue;
                BonePose pose = BonePose.from(displayed);
                if (!isInventoryPlayerPreview() && state != null && pose.rotX != 0.0F
                        && ("left_leg".equals(boneName) || "right_leg".equals(boneName))) {
                    // This procedural offset is applied after the pose crossfade.
                    // Remove it from the captured source so a landing/air transfer
                    // does not apply the spread twice and then fade it twice.
                    pose = new BonePose(pose.posX, pose.posY, pose.posZ,
                            runJumpPitch(pose.rotX, runJumpLegSpreadRadians(state, partialTick), true),
                            pose.rotY, pose.rotZ);
                }
                if ("body".equals(boneName)) {
                    float airPitch = state == null ? 0.0F : net.minecraft.util.Mth.lerp(partialTick,
                            state.previousAirPitch, state.airPitch);
                    float airRoll = state == null ? 0.0F : net.minecraft.util.Mth.lerp(partialTick,
                            state.previousAirRoll, state.airRoll);
                    pose = new BonePose(pose.posX,
                            pose.posY + landingCompressionPixels(player, partialTick), pose.posZ,
                            pose.rotX - (float) Math.toRadians(airPitch), pose.rotY,
                            pose.rotZ - (float) Math.toRadians(airRoll));
                    // Root yaw is reapplied after blending, including the last turn into idle.
                    pose = pose.withRotY(pose.rotY - directionalYaw);
                }
                capturedPose.put(boneName, pose);
            }
            sourcePose.clear();
            sourcePose.putAll(capturedPose);
        }

        @Override
        public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            // A rotation-only walk clip inherits vanilla's binary shoulder drop.
            // Normalize it before sampling so the final pose can lower both arms once.
            if (player.isCrouching() && ("left_arm".equals(bone.getName()) || "right_arm".equals(bone.getName()))
                    && Math.abs(bone.getPosY() + 3.2F) < 0.01F) {
                bone.setPosY(0);
            }
            PlayerAnimBone transformed = super.get3DTransform(bone);
            if (transformed == null) return null;
            MovementState state = MOVEMENT.get(player.getId());
            float partialTick = state == null ? 1.0F : state.renderPartialTick;
            if (state != null && isWalkAnimation(state.animation)) {
                float crouch = crouchPoseWeight(player, state, partialTick);
                if (crouch > 0) {
                    // Keep the support phase and reduce the sweep about each hip.
                    // The free hand stays close to the body while sneaking.
                    switch (transformed.getName()) {
                        case "left_leg", "right_leg" -> {
                            float scale = 1 - 0.34F * crouch;
                            transformed.setRotX(transformed.getRotX() * scale);
                            transformed.setRotZ(transformed.getRotZ() * scale);
                            transformed.setPosZ(transformed.getPosZ() * scale);
                        }
                        case "left_arm", "right_arm" -> {
                            float swing = 1 - 0.54F * crouch;
                            transformed.setRotX(transformed.getRotX() * swing);
                            transformed.setRotY(transformed.getRotY() * swing);
                            transformed.setRotZ(transformed.getRotZ() * swing);
                            transformed.setPosX(transformed.getPosX() * swing);
                            transformed.setPosZ(transformed.getPosZ() * swing);
                        }
                        case "body" -> {
                            transformed.setRotZ(transformed.getRotZ() * (1 - 0.55F * crouch));
                            transformed.setPosY(transformed.getPosY() * (1 - 0.45F * crouch));
                        }
                    }
                }
            }
            float alpha = 1.0F;
            if (state != null && state.poseBlendTicks < state.poseBlendDurationTicks) {
                // A normal upper-body blend spans almost a full fast stride. Let the feet
                // take over earlier so the first contact does not trail the player.
                boolean leg = "left_leg".equals(transformed.getName()) || "right_leg".equals(transformed.getName());
                float elapsed = Math.max(0.0F, state.poseBlendTicks - 1.0F + partialTick);
                if (state.finishingStride) {
                    float progress = groundBlendProgress(state, partialTick);
                    alpha = leg ? state.footing.settlingPose("left_leg".equals(transformed.getName()), progress)
                            : sineEase(progress);
                } else if (state.blendGroundLegs) {
                    // A reversal needs the free foot on the new side by its next landing.
                    float duration = 4.6F;
                    if (leg) duration = state.reversingStride ? 1.6F : 2.6F;
                    else if ("body".equals(transformed.getName())) duration = state.reversingStride ? 2.4F : 3.6F;
                    alpha = sineEase(Math.min(1, elapsed / duration));
                } else {
                    alpha = sineEase(Math.min(1, elapsed / state.poseBlendDurationTicks));
                }
            }
            BonePose source = sourcePose.get(transformed.getName());
            if (source != null && alpha < 1.0F) {
                BonePose target = BonePose.from(transformed);
                source.lerpTo(target, alpha).applyTo(transformed);
            }
            boolean inventoryPreview = isInventoryPlayerPreview();
            if ("body".equals(transformed.getName())) {
                transformed.setRotY(transformed.getRotY()
                        + (float) Math.toRadians(movementRootYaw(player, partialTick)));
                if (state != null) {
                    float airPitch = net.minecraft.util.Mth.lerp(partialTick,
                            state.previousAirPitch, state.airPitch);
                    float airRoll = net.minecraft.util.Mth.lerp(partialTick,
                            state.previousAirRoll, state.airRoll);
                    transformed.setRotX(transformed.getRotX()
                            + (float) Math.toRadians(airPitch));
                    transformed.setRotZ(transformed.getRotZ()
                            + (float) Math.toRadians(airRoll));
                    transformed.setPosY(transformed.getPosY()
                            - landingCompressionPixels(player, partialTick));
                }
            }
            if (state != null && !state.groundMotion.active() && (VividMoveClientConfig.runInertia()
                    || VividMoveClientConfig.walkInertia())) {
                float runWeight = net.minecraft.util.Mth.lerp(partialTick,
                        state.previousRunInertiaWeight, state.runInertiaWeight);
                if (runWeight > 0.002F) {
                    float forward = net.minecraft.util.Mth.lerp(partialTick,
                            state.previousLimbInertiaForward, state.limbInertiaForward) * runWeight;
                    float side = net.minecraft.util.Mth.lerp(partialTick,
                            state.previousLimbInertiaSide, state.limbInertiaSide) * runWeight;
                    float vertical = net.minecraft.util.Mth.lerp(partialTick,
                            state.previousLimbInertiaVertical, state.limbInertiaVertical) * runWeight;
                    // Root displacement uses the immediate spring, whereas the
                    // upper body intentionally follows the delayed limb spring.
                    // Legs compensate against the immediate value so their
                    // contact points do not slide backward with the whole model.
                    float rootForward = net.minecraft.util.Mth.lerp(partialTick,
                            state.previousInertiaForward, state.inertiaForward) * runWeight;
                    float rootSide = net.minecraft.util.Mth.lerp(partialTick,
                            state.previousInertiaSide, state.inertiaSide) * runWeight;
                    switch (transformed.getName()) {
                        case "body" -> {
                            transformed.setRotX(transformed.getRotX()
                                    + (float) Math.toRadians(forward * 6.2F));
                            transformed.setRotZ(transformed.getRotZ()
                                    - (float) Math.toRadians(side * 5.5F));
                            transformed.setPosY(transformed.getPosY() + vertical * 0.52F);
                        }
                        case "head" -> {
                            transformed.setRotX(transformed.getRotX()
                                    - (float) Math.toRadians(forward * 3.2F));
                            transformed.setRotZ(transformed.getRotZ()
                                    + (float) Math.toRadians(side * 2.8F));
                        }
                        case "left_arm" -> {
                            transformed.setRotX(transformed.getRotX()
                                    - (float) Math.toRadians(forward * 9.5F));
                            transformed.setRotZ(transformed.getRotZ()
                                    + (float) Math.toRadians(side * 7.8F));
                        }
                        case "right_arm" -> {
                            transformed.setRotX(transformed.getRotX()
                                    - (float) Math.toRadians(forward * 8.6F));
                            transformed.setRotZ(transformed.getRotZ()
                                    + (float) Math.toRadians(side * 7.0F));
                        }
                        case "left_leg" -> {
                            transformed.setPosX(transformed.getPosX() + rootSide * 0.52F);
                            transformed.setPosZ(transformed.getPosZ() - rootForward * 0.70F);
                            transformed.setRotX(transformed.getRotX()
                                    + (float) Math.toRadians(rootForward * 7.2F + forward * 1.2F));
                            transformed.setRotZ(transformed.getRotZ()
                                    - (float) Math.toRadians(rootSide * 5.8F + side * 0.8F));
                        }
                        case "right_leg" -> {
                            transformed.setPosX(transformed.getPosX() + rootSide * 0.52F);
                            transformed.setPosZ(transformed.getPosZ() - rootForward * 0.70F);
                            transformed.setRotX(transformed.getRotX()
                                    + (float) Math.toRadians(rootForward * 6.8F + forward * 1.0F));
                            transformed.setRotZ(transformed.getRotZ()
                                    - (float) Math.toRadians(rootSide * 5.4F + side * 0.7F));
                        }
                        default -> { }
                    }
                }
            }
            if (!inventoryPreview && state != null && IDLE.equals(state.animation)
                    && ("left_leg".equals(transformed.getName()) || "right_leg".equals(transformed.getName()))) {
                if (!state.finishingStride || state.poseBlendTicks >= state.poseBlendDurationTicks) {
                    float lift = state.idleTurn.lift(partialTick);
                    boolean leftLeg = "left_leg".equals(transformed.getName());
                    if (leftLeg == (lift > 0)) {
                        float direction = state.idleTurn.turnDirection();
                        lift = Math.abs(lift);
                        transformed.setRotX(transformed.getRotX() - (float) Math.toRadians(12.0F * lift));
                        transformed.setRotY(transformed.getRotY() + (float) Math.toRadians(direction * 12.0F * lift));
                        transformed.setPosY(transformed.getPosY() + 1.55F * lift);
                        transformed.setPosZ(transformed.getPosZ() - 0.9F * lift);
                    }
                }
            }
            if (!inventoryPreview && state != null
                    && ("left_leg".equals(transformed.getName())
                    || "right_leg".equals(transformed.getName()))) {
                float spread = runJumpLegSpreadRadians(state, partialTick);
                transformed.setRotX(runJumpPitch(transformed.getRotX(), spread, false));
            }
            if (state != null && state.runJumpLegReboundTicks >= 0
                    && ("left_leg".equals(transformed.getName())
                    || "right_leg".equals(transformed.getName()))) {
                float progress = net.minecraft.util.Mth.clamp(
                        (state.runJumpLegReboundTicks - 1.0F + partialTick)
                                / RUN_JUMP_LEG_REBOUND_TICKS,
                        0.0F, 1.0F);
                float offset;
                if (progress < 0.22F) {
                    // Reach the downstroke in about one tick.
                    offset = -RUN_JUMP_LEG_DROP_PIXELS
                            * sineEase(progress / 0.22F);
                } else if (progress < 0.68F) {
                    // Return through neutral into a small opposite overshoot.
                    float returnProgress = sineEase((progress - 0.22F) / 0.46F);
                    offset = net.minecraft.util.Mth.lerp(returnProgress,
                            -RUN_JUMP_LEG_DROP_PIXELS,
                            RUN_JUMP_LEG_DROP_PIXELS * 0.22F);
                } else {
                    // Settle the rebound without leaving a discontinuity.
                    offset = net.minecraft.util.Mth.lerp(
                            sineEase((progress - 0.68F) / 0.32F),
                            RUN_JUMP_LEG_DROP_PIXELS * 0.22F, 0.0F);
                }
                // PAL position +Y renders upward on a ModelPart, hence a
                // negative offset produces the requested visual downstroke.
                transformed.setPosY(transformed.getPosY() + offset);
            }
            if (state != null && ELEYTRA.equals(state.animation)) {
                float inertia = net.minecraft.util.Mth.lerp(partialTick,
                        state.previousElytraInertia, state.elytraInertia);
                float time = (player.tickCount + partialTick) * 0.72F;
                float flutter = (float) Math.sin(time * 2.7F) * (0.7F + inertia * 1.8F);
                float turn = net.minecraft.util.Mth.lerp(partialTick,
                        state.previousElytraTurn, state.elytraTurn);
                switch (transformed.getName()) {
                    case "body" -> {
                        transformed.setPosY(transformed.getPosY() + (float) Math.sin(time) * 0.12F);
                        transformed.setRotZ(transformed.getRotZ()
                                + (float) Math.toRadians(flutter * 0.45F));
                    }
                    case "left_arm" -> {
                        transformed.setRotX(transformed.getRotX() - (float) Math.toRadians(turn * 16.0F));
                        transformed.setRotZ(transformed.getRotZ()
                                + (float) Math.toRadians(-flutter - turn * 13.0F));
                        transformed.setRotY(transformed.getRotY() - (float) Math.toRadians(turn * 18.0F));
                    }
                    case "right_arm" -> {
                        transformed.setRotX(transformed.getRotX() - (float) Math.toRadians(turn * 16.0F));
                        transformed.setRotZ(transformed.getRotZ()
                                + (float) Math.toRadians(flutter - turn * 13.0F));
                        transformed.setRotY(transformed.getRotY() - (float) Math.toRadians(turn * 18.0F));
                    }
                    case "left_leg" -> {
                        transformed.setPosZ(transformed.getPosZ() + inertia * 0.08F);
                        transformed.setRotX(transformed.getRotX()
                                + (float) Math.toRadians(flutter * 0.55F + turn * 14.0F));
                        transformed.setRotY(transformed.getRotY() - (float) Math.toRadians(turn * 12.0F));
                        transformed.setRotZ(transformed.getRotZ() - (float) Math.toRadians(turn * 7.0F));
                    }
                    case "right_leg" -> {
                        transformed.setPosZ(transformed.getPosZ() - inertia * 0.08F);
                        transformed.setRotX(transformed.getRotX()
                                - (float) Math.toRadians(flutter * 0.55F - turn * 14.0F));
                        transformed.setRotY(transformed.getRotY() - (float) Math.toRadians(turn * 12.0F));
                        transformed.setRotZ(transformed.getRotZ() - (float) Math.toRadians(turn * 7.0F));
                    }
                    default -> { }
                }
            }
            return transformed;
        }

        private static void addBonePosition(PlayerAnimBone bone, float x, float y, float z) {
            bone.setPosX(bone.getPosX() + x);
            bone.setPosY(bone.getPosY() + y);
            bone.setPosZ(bone.getPosZ() + z);
        }
    }

    private static final class AttackChainBlendModifier extends AbstractModifier {
        private final AbstractClientPlayer player;
        private final Map<String, BonePose> sourcePose = new HashMap<>();
        private boolean transferring;

        private AttackChainBlendModifier(AbstractClientPlayer player) {
            this.player = player;
        }

        private void captureDisplayedPose() {
            Map<String, BonePose> captured = new HashMap<>();
            for (String boneName : COMBAT_POSE_BONES) {
                AdvancedPlayerAnimBone bone = new AdvancedPlayerAnimBone(boneName);
                bone.setPositionEnabled(true);
                bone.setRotEnabled(true);
                PlayerAnimBone displayed = get3DTransform(bone);
                if (displayed != null) captured.put(boneName, BonePose.from(displayed));
            }
            sourcePose.clear();
            sourcePose.putAll(captured);
        }

        private void beginTransfer() {
            transferring = !sourcePose.isEmpty();
        }

        @Override
        public PlayerAnimBone get3DTransform(PlayerAnimBone bone) {
            PlayerAnimBone transformed = super.get3DTransform(bone);
            if (transformed == null || !transferring) return transformed;
            ActiveAttack active = ACTIVE.get(player.getId());
            if (active == null || !active.chained) {
                transferring = false;
                sourcePose.clear();
                return transformed;
            }
            MovementState movement = MOVEMENT.get(player.getId());
            float partialTick = movement == null ? 1.0F : movement.renderPartialTick;
            float elapsed = Math.max(0.0F, active.ageTicks - 1.0F + partialTick);
            float incoming = chainedAttackIncomingWeight(elapsed);
            BonePose source = sourcePose.get(transformed.getName());
            if (source != null) {
                BonePose target = BonePose.from(transformed);
                source.lerpTo(target, incoming).applyTo(transformed);
            }
            if (elapsed >= active.fadeInTicks) {
                transferring = false;
                sourcePose.clear();
            }
            return transformed;
        }
    }

    private record BonePose(float posX, float posY, float posZ,
                            float rotX, float rotY, float rotZ) {
        private static BonePose from(PlayerAnimBone bone) {
            return new BonePose(bone.getPosX(), bone.getPosY(), bone.getPosZ(),
                    bone.getRotX(), bone.getRotY(), bone.getRotZ());
        }

        private BonePose withRotY(float value) {
            return new BonePose(posX, posY, posZ, rotX, value, rotZ);
        }

        private BonePose lerpTo(BonePose target, float alpha) {
            return new BonePose(
                    net.minecraft.util.Mth.lerp(alpha, posX, target.posX),
                    net.minecraft.util.Mth.lerp(alpha, posY, target.posY),
                    net.minecraft.util.Mth.lerp(alpha, posZ, target.posZ),
                    lerpRadians(rotX, target.rotX, alpha),
                    lerpRadians(rotY, target.rotY, alpha),
                    lerpRadians(rotZ, target.rotZ, alpha));
        }

        private void applyTo(PlayerAnimBone bone) {
            bone.updatePosition(posX, posY, posZ);
            bone.updateRotation(rotX, rotY, rotZ);
        }

        private static float lerpRadians(float from, float to, float alpha) {
            float delta = (float) Math.atan2(Math.sin(to - from), Math.cos(to - from));
            return from + delta * alpha;
        }
    }

}
