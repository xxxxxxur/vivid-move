package com.vividmove.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Loader-neutral, per-player eye state. Values are in face pixels. */
public final class PlayerEyeAnimation {
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Random RANDOM = new Random();

    private PlayerEyeAnimation() {}

    public static void reset() {
        STATES.clear();
    }

    public static void tick(Iterable<? extends AbstractClientPlayer> players) {
        Minecraft client = Minecraft.getInstance();
        long now = client.level == null ? 0L : client.level.getGameTime();
        for (AbstractClientPlayer player : players) {
            var settings = PlayerEyeSettingsClient.forPlayer(player);
            State state = STATES.computeIfAbsent(player.getUUID(), id ->
                    new State(nextBlink(now, settings)));
            state.lastSeenTick = now;
            var brightnessMode = VividMoveClientConfig.eyeBrightnessMode();
            boolean beneficialEffect = brightnessMode == VividMoveClientConfig.EyeBrightnessMode.POSITIVE_EFFECTS
                    && player.getActiveEffects().stream().anyMatch(effect -> effect.getEffect().value().isBeneficial());
            state.brightness.tick(settings.enabled() && EyeBrightness.enabled(brightnessMode, beneficialEffect));
            float healthRatio = player.getHealth() / Math.max(1.0F, player.getMaxHealth());
            boolean critical = healthRatio < 0.18F;
            boolean stationary = player.onGround()
                    && player.getDeltaMovement().horizontalDistanceSqr() < 0.0004D
                    && !player.isUsingItem();
            state.idleTicks = critical && stationary ? state.idleTicks + 1 : 0;
            float droopTarget = state.idleTicks >= 20 ? 1.0F : 0.0F;
            state.headDroop += (droopTarget - state.headDroop) * 0.10F;
            boolean animateEyes = settings.enabled()
                    && (client.player == null || player == client.player
                    || client.player.distanceToSqr(player) <= 900.0D);
            if (!animateEyes) continue;
            net.minecraft.world.InteractionHand aimingHand = aimingHandForEyeClosure(player);
            net.minecraft.world.entity.HumanoidArm aimingArm = aimingHand == null
                    ? null : actualArm(player, aimingHand);
            float leftAimTarget = aimingArm == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1.0F : 0.0F;
            float rightAimTarget = aimingArm == net.minecraft.world.entity.HumanoidArm.LEFT ? 1.0F : 0.0F;
            state.leftAimLid = approachLid(state.leftAimLid, leftAimTarget);
            state.rightAimLid = approachLid(state.rightAimLid, rightAimTarget);
            if (now >= state.nextBlink && state.blinkTicks == 0) {
                state.blinkTicks = 5;
                int min = settings.blinkMinTicks();
                int max = Math.max(min, settings.blinkMaxTicks());
                state.nextBlink = now + min + (max == min ? 0 : RANDOM.nextInt(max - min + 1));
            }
            if (state.blinkTicks > 0) state.blinkTicks--;
            float targetDamage = player.hurtTime > 0 ? 0.48F : 0.0F;
            state.damageContraction += (targetDamage - state.damageContraction) * 0.38F;
            int light = player.level().getMaxLocalRawBrightness(player.blockPosition());
            if (state.referenceLight < 0) {
                state.referenceLight = light;
            } else if (Math.abs(light - state.referenceLight) >= 6) {
                state.lightPulseTicks = 6;
                state.referenceLight = light;
            }
            if (state.lightPulseTicks > 0) state.lightPulseTicks--;
            float pitch = player.getXRot();
            if (!state.pitchInitialized) {
                state.lastPitch = pitch;
                state.pitchInitialized = true;
            } else {
                float pitchDelta = pitch - state.lastPitch;
                if (Math.abs(pitchDelta) >= 5.0F) {
                    state.verticalLook = net.minecraft.util.Mth.clamp(
                            state.verticalLook + pitchDelta / 24.0F, -1.0F, 1.0F);
                }
                state.lastPitch = pitch;
            }
            state.verticalLook *= 0.88F;
            float headEyeVerticalTarget = VividMoveAnimations.headLimitEyeVertical(player);
            state.headLimitEyeVertical += (headEyeVerticalTarget - state.headLimitEyeVertical) * 0.24F;
            updateHeadTurnGaze(player, state);
            if (critical && RANDOM.nextInt(9) == 0) state.lowHealthTwitch = 0.18F + RANDOM.nextFloat() * 0.20F;
            else state.lowHealthTwitch *= 0.68F;
            float lowLidTarget = critical ? 0.18F : 0.0F;
            state.lowHealthLid += (lowLidTarget - state.lowHealthLid) * 0.16F;
            float fallTarget = player.getDeltaMovement().y < -0.72D ? 0.34F : 0.0F;
            state.fallContraction += (fallTarget - state.fallContraction) * 0.22F;
            float scleraTarget = light <= 4 ? 1.08F : 1.0F;
            state.scleraScale += (scleraTarget - state.scleraScale) * 0.10F;
            updateGaze(player, state);
        }
        // Avoid allocating a UUID set every tick. Stale player state is tiny and
        // can be retired in one low-frequency pass instead.
        if (now % 200L == 0L) STATES.values().removeIf(state -> state.lastSeenTick != now);
    }

    public static Sample sample(AbstractClientPlayer player) {
        var settings = PlayerEyeSettingsClient.forPlayer(player);
        long now = Minecraft.getInstance().level == null ? 0L : Minecraft.getInstance().level.getGameTime();
        State state = STATES.computeIfAbsent(player.getUUID(), id -> new State(nextBlink(now, settings)));
        float blink = switch (state.blinkTicks) {
            case 4, 1 -> 0.55F;
            case 3, 2 -> 1.0F;
            default -> 0.0F;
        };
        float distressLid = Math.min(0.48F, state.lowHealthLid + state.lowHealthTwitch);
        float leftLid = Math.max(lidCurve(state.leftAimLid), Math.max(blink, distressLid));
        float rightLid = Math.max(lidCurve(state.rightAimLid), Math.max(blink, distressLid));
        if (player.isSleeping()) { leftLid = 1.0F; rightLid = 1.0F; }
        // A large illumination jump fires one brief constriction; it does not leave
        // the selected pupil permanently resized. Frame 5 is the immediate peak.
        float lightContraction = switch (state.lightPulseTicks) {
            case 5 -> 0.30F;
            case 4 -> 0.24F;
            case 3 -> 0.17F;
            case 2 -> 0.10F;
            case 1 -> 0.04F;
            default -> 0.0F;
        };
        float pupilScale = Math.max(0.32F, 1.0F - lightContraction
                - state.damageContraction - state.fallContraction);
        // Head yaw is world/camera-relative, while the front face's local X axis
        // appears mirrored to an observer looking at the player. Negate yaw so
        // the pupil visually follows the direction the view turns.
        float renderedViewYaw = VividMoveAnimations.viewYaw(player, 1.0F);
        float renderedBodyYaw = VividMoveAnimations.effectiveRendererBodyYaw(player, 1.0F);
        float lookX = net.minecraft.util.Mth.clamp(
                -net.minecraft.util.Mth.wrapDegrees(renderedViewYaw - renderedBodyYaw) / 55.0F,
                -1.0F, 1.0F);
        // Idle eyes hold within the head/body yaw offset. During locomotion the
        // eyes instead lead the head's angular motion, then settle back to the
        // center once the turn ends. Explicit interaction targets still win.
        float horizontal = state.hasGazeTarget ? state.gazeX
                : VividMoveAnimations.isIdleMovement(player) ? lookX : state.headTurnGazeX;
        float vertical = state.verticalLook + (state.hasGazeTarget ? state.gazeY : 0.0F);
        boolean aiming = isAiming(player);
        if (aiming || VividMoveAnimations.isAmbientIdleActive(player)) {
            // The face UV's center is straight down the authored aim line.
            // Ambient idles deliberately keep the eyes at their rest position.
            horizontal = 0.0F;
            vertical = 0.0F;
        }
        // Applied after pose-specific centering so both limit responses remain
        // global: pupils look down near +65 degrees and up near -55 degrees.
        vertical += state.headLimitEyeVertical * 0.72F;
        if (player == Minecraft.getInstance().player && FreeLookClient.active()) {
            horizontal -= FreeLookClient.yaw() / 50.0F;
            vertical += FreeLookClient.pitch() / 50.0F;
        }
        return new Sample(leftLid, rightLid, pupilScale,
                horizontal * settings.horizontalMovement(),
                vertical * settings.verticalMovement(), state.scleraScale);
    }

    public static int eyeLight(AbstractClientPlayer player, int light, float partialTick) {
        State state = STATES.get(player.getUUID());
        return state == null ? light : state.brightness.light(light, partialTick);
    }

    public static float headDroop(AbstractClientPlayer player) {
        State state = STATES.get(player.getUUID());
        return state == null ? 0.0F : state.headDroop;
    }

    private static net.minecraft.world.InteractionHand actualHand(AbstractClientPlayer player,
                                                                  net.minecraft.world.InteractionHand hand) {
        return hand;
    }

    private static net.minecraft.world.entity.HumanoidArm actualArm(AbstractClientPlayer player,
                                                                    net.minecraft.world.InteractionHand hand) {
        return hand == net.minecraft.world.InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
    }

    private static net.minecraft.world.InteractionHand aimingHandForEyeClosure(AbstractClientPlayer player) {
        if (player.isUsingItem() && player.getUseItem().getItem() instanceof BowItem) {
            return player.getUsedItemHand();
        }
        if (player.isUsingItem() && player.getUseItem().is(Items.SPYGLASS)) {
            return actualHand(player, player.getUsedItemHand());
        }
        if (walkingOrStationaryForChargedCrossbow(player)) {
            if (player.getMainHandItem().getItem() instanceof CrossbowItem
                    && CrossbowItem.isCharged(player.getMainHandItem())) {
                return net.minecraft.world.InteractionHand.MAIN_HAND;
            }
            if (player.getOffhandItem().getItem() instanceof CrossbowItem
                    && CrossbowItem.isCharged(player.getOffhandItem())) {
                return net.minecraft.world.InteractionHand.OFF_HAND;
            }
        }
        return null;
    }

    private static float approachLid(float current, float target) {
        // Advance normalized time at a fixed rate; sample() applies a smooth
        // curve to this progress rather than exposing a linear lid position.
        float step = target > current ? 0.20F : 0.34F;
        if (current < target) return Math.min(target, current + step);
        return Math.max(target, current - step);
    }

    private static float lidCurve(float progress) {
        progress = net.minecraft.util.Mth.clamp(progress, 0.0F, 1.0F);
        return progress * progress * (3.0F - 2.0F * progress);
    }

    private static void updateGaze(AbstractClientPlayer player, State state) {
        var client = Minecraft.getInstance();
        net.minecraft.world.phys.Vec3 target = null;
        if (player == client.player && client.hitResult instanceof net.minecraft.world.phys.EntityHitResult entityHit) {
            var entity = entityHit.getEntity();
            target = new net.minecraft.world.phys.Vec3(entity.getX(), entity.getEyeY(), entity.getZ());
        } else if (player == client.player && client.hitResult instanceof net.minecraft.world.phys.BlockHitResult blockHit
                && (client.options.keyUse.isDown() || client.gameMode != null && client.gameMode.isDestroying())) {
            target = blockHit.getLocation();
        }
        state.hasGazeTarget = target != null;
        float targetX = 0.0F, targetY = 0.0F;
        if (target != null) {
            var delta = target.subtract(player.getEyePosition());
            double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
            float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));
            targetX = net.minecraft.util.Mth.clamp(
                    -net.minecraft.util.Mth.wrapDegrees(yaw - player.yHeadRot) / 45.0F, -1, 1);
            targetY = net.minecraft.util.Mth.clamp((pitch - player.getXRot()) / 35.0F, -1, 1);
        }
        state.gazeX += (targetX - state.gazeX) * 0.22F;
        state.gazeY += (targetY - state.gazeY) * 0.22F;
    }

    private static void updateHeadTurnGaze(AbstractClientPlayer player, State state) {
        float renderedHeadYaw = VividMoveAnimations.effectiveRendererBodyYaw(player, 1.0F)
                + VividMoveAnimations.viewFacingHeadYaw(player, 1.0F);
        if (!state.renderedHeadYawInitialized) {
            state.lastRenderedHeadYaw = renderedHeadYaw;
            state.renderedHeadYawInitialized = true;
            return;
        }
        float delta = net.minecraft.util.Mth.wrapDegrees(renderedHeadYaw - state.lastRenderedHeadYaw);
        state.lastRenderedHeadYaw = renderedHeadYaw;
        // Large one-tick jumps are normally spawn/teleport interpolation, not
        // an observable head turn, and must not pin the pupils to an edge.
        float target = !VividMoveAnimations.isIdleMovement(player) && Math.abs(delta) < 90.0F
                ? net.minecraft.util.Mth.clamp(-delta / 12.0F, -1.0F, 1.0F) : 0.0F;
        float response = Math.abs(target) > Math.abs(state.headTurnGazeX) ? 0.65F : 0.28F;
        state.headTurnGazeX += (target - state.headTurnGazeX) * response;
        if (Math.abs(state.headTurnGazeX) < 0.005F && target == 0.0F) state.headTurnGazeX = 0.0F;
    }

    private static boolean isAiming(AbstractClientPlayer player) {
        if (player.isUsingItem()) {
            var use = player.getUseItem().getUseAnimation();
            if (use == net.minecraft.world.item.UseAnim.BOW
                    || use == net.minecraft.world.item.UseAnim.CROSSBOW) return true;
        }
        return player.getMainHandItem().getItem() instanceof CrossbowItem
                && CrossbowItem.isCharged(player.getMainHandItem())
                || player.getOffhandItem().getItem() instanceof CrossbowItem
                && CrossbowItem.isCharged(player.getOffhandItem());
    }

    private static boolean walkingOrStationaryForChargedCrossbow(AbstractClientPlayer player) {
        // Walking retains the stock-side eye closure, while sprinting keeps
        // both eyes open for the authored crossbow run overlay.
        return player.onGround() && !player.isSprinting();
    }

    public record Sample(float leftLid, float rightLid, float pupilScale,
                         float pupilX, float pupilY, float scleraScale) {}

    private static long nextBlink(long now, PlayerEyeSettingsClient.Settings settings) {
        int min = settings.blinkMinTicks();
        int max = Math.max(min, settings.blinkMaxTicks());
        return now + min + (max == min ? 0 : RANDOM.nextInt(max - min + 1));
    }

    private static final class State {
        final EyeBrightness brightness = new EyeBrightness();
        long lastSeenTick;
        long nextBlink;
        int blinkTicks;
        float damageContraction;
        int referenceLight = -1;
        int lightPulseTicks;
        boolean pitchInitialized;
        float lastPitch;
        float verticalLook;
        float lowHealthLid, lowHealthTwitch, fallContraction;
        float leftAimLid, rightAimLid;
        float scleraScale = 1.0F;
        int idleTicks;
        float headDroop;
        float headLimitEyeVertical;
        boolean renderedHeadYawInitialized;
        float lastRenderedHeadYaw;
        float headTurnGazeX;
        boolean hasGazeTarget;
        float gazeX, gazeY;
        State(long nextBlink) { this.nextBlink = nextBlink; }
    }
}
