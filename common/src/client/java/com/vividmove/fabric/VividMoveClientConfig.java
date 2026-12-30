package com.vividmove.fabric;

import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.ConfigHolder;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class VividMoveClientConfig {
    private static ConfigHolder<Data> configHolder;
    private static boolean shutdownHookRegistered;
    private static boolean ikEnabled = true;
    private static boolean cameraSmooth = true;
    private static boolean palHeadCompatibility = false;
    private static boolean ledgeFootPlacement = true;
    private static boolean animateOtherPlayers = true;
    private static boolean itemAnimationScaling = true;
    private static boolean enableSimpleAttackAnimation;
    private static boolean criticalFreeze;
    private static int criticalFreezeTicks = 2;
    private static boolean elytraLandingAnimation = true;
    private static float landingSpringStrength = 1.7F;
    private static boolean eyesEnabled;
    private static boolean eyeEditorOpened;
    private static EyeTextureReadMode eyeTextureReadMode = EyeTextureReadMode.AVERAGE;
    private static boolean eyePupilOnlyBrightness = true;
    private static EyeBrightnessMode eyeBrightnessMode = EyeBrightnessMode.OFF;
    // Coordinates are relative to the 8x8 inner-layer front face (skin x=8..15, y=8..15).
    private static EyeRegion sclera = new EyeRegion(1, 3, 6, 2);
    private static EyeRegion pupil = new EyeRegion(2, 3, 4, 2);
    private static float eyeHorizontal = 0.72F, eyeVertical = 0.55F;
    private static int blinkMinTicks = 45, blinkMaxTicks = 165;
    private static boolean miningFeedback = true, vehiclePlacement = true, motionStretch = true;
    private static boolean potShatter = true;
    private static float potShatterStrength = 1.0F;
    private static boolean tripwireTension = true;
    private static float tripwireTensionStrength = 1.0F;
    private static boolean railSwitch = true;
    private static float railSwitchStrength = 1.0F;
    private static boolean copperFlash = true;
    private static float copperFlashStrength = 1.0F;
    private static boolean chestJoin = true;
    private static float chestJoinStrength = 1.0F;
    private static boolean dropPose = true;
    private static float dropPoseStrength = 1.0F;
    private static boolean concreteCuring = true;
    private static float concreteCuringStrength = 1.0F;
    private static boolean anvilCracks = true;
    private static float anvilCracksStrength = 1.0F;
    private static boolean vehicleImpact = true;
    private static float vehicleImpactStrength = 1.0F;
    private static boolean boatTilt = true, minecartEffects = true, teleportEffects = true;
    private static boolean ridingTeleportEffects = true, mobTeleportEffects = true, hitFeedback = true;
    private static boolean landingCamera = true;
    private static float landingCameraStrength = 1.0F;
    private static boolean waterLandingCamera = true;
    private static float waterLandingCameraStrength = 1.0F;
    private static int landingCameraHeight = 3;
    private static boolean hitCameraTilt = true;
    private static boolean impactWave = true;
    private static boolean swordTrailTransitionDisable = false;
    private static boolean swordTrail = true;
    private static boolean firstPersonWeaponTrail;
    private static float swordTrailStrength = 1.0F;
    private static boolean swordTrailEmissive;
    private static TrailSpace swordTrailSpace = TrailSpace.WORLD;
    private static boolean elytraSpeedFov = true;
    private static boolean fishingLineToRod;
    private static boolean projectileRenderDelay = true;
    private static boolean directionalDeathTilt = true;
    private static int idleMinimumSeconds = 15, idleMaximumSeconds = 35;
    private static boolean crouchTransition = true;
    private static int crouchTransitionTicks = 5;
    private static int animationFadeInExtraTicks = 1;
    private static int animationFadeOutExtraTicks = 1;
    private static boolean runInertia = true;
    private static float runInertiaStrength = 0.6F;
    private static boolean runningTilt = true;
    private static float runningTiltMaxDegrees = 10.0F;
    private static boolean walkInertia = true;
    private static float walkInertiaStrength = 0.45F;
    private static boolean runJumpOptimization = true;
    private static int runJumpWindowTicks = 12;
    private static float runJumpPlaybackSpeed = 0.25F;
    private static float runJumpLegSpreadDegrees = 10.0F;
    private static RunStyle runStyle = RunStyle.STYLE_1;
    private static float miningFeedbackStrength = 1.0F, vehiclePlacementStrength = 1.0F;
    private static float motionStretchStrength = 1.0F, boatTiltStrength = 1.0F;
    private static float minecartEffectsStrength = 1.0F, teleportEffectsStrength = 1.0F;
    private static float playerTeleportMinimumDistance = 0.5F;
    private static float hitFeedbackStrength = 1.0F;
    private static float knockbackFeedbackStrength = 1.0F;
    private static float hitCameraTiltStrength = 1.5F;
    private static float impactWaveStrength = 1.0F;
    private static float elytraSpeedFovStrength = 1.0F;
    private static boolean bloodVisuals;
    private static boolean bodyBlood = true, armorBlood = true, entityBlood = true, itemBlood = true;
    private static boolean armorBreaking = true;
    private static float bodyBloodStrength = 1.0F, armorBloodStrength = 1.0F;
    private static float entityBloodStrength = 1.0F, itemBloodStrength = 1.0F;
    private static float armorBreakingStrength = 1.0F;
    private static Set<String> disableFullBodyItems = Set.of();
    private static Set<String> disableHeadAndHandsItems = Set.of();
    private static long settingsRevision;

    private VividMoveClientConfig() {}

    public static synchronized void load() {
        registerShutdownHook();
        boolean alreadyRegistered = configHolder != null;
        ConfigHolder<Data> holder = holder();
        if (alreadyRegistered) holder.load();
        Data data = holder.getConfig();
        if (data != null) {
                    ikEnabled = value(data.ikEnabled, true);
                    cameraSmooth = value(data.cameraSmooth, true);
                    palHeadCompatibility = value(data.palHeadCompatibility, false);
                    ledgeFootPlacement = value(data.ledgeFootPlacement, true);
                    animateOtherPlayers = value(data.animateOtherPlayers, animateOtherPlayers);
                    itemAnimationScaling = value(data.itemAnimationScaling, itemAnimationScaling);
                    enableSimpleAttackAnimation = value(data.enableSimpleAttackAnimation, false);
                    criticalFreeze = value(data.criticalFreeze, false);
                    criticalFreezeTicks = Math.max(1, Math.min(20,
                            value(data.criticalFreezeTicks, 2)));
                    elytraLandingAnimation = value(data.elytraLandingAnimation, true);
                    landingSpringStrength = Math.max(0.0F, Math.min(3.0F,
                            value(data.landingSpringStrength, 1.7F)));
                    eyesEnabled = value(data.eyesEnabled, false);
                    eyeEditorOpened = value(data.eyeEditorOpened, eyeEditorOpened);
                    if (data.eyeTextureReadMode != null) eyeTextureReadMode = data.eyeTextureReadMode;
                    eyePupilOnlyBrightness = value(data.eyePupilOnlyBrightness, true);
                    eyeBrightnessMode = data.eyeBrightnessMode == null ? EyeBrightnessMode.OFF : data.eyeBrightnessMode;
                    if (data.sclera != null) sclera = data.sclera.clamped();
                    if (data.pupil != null) pupil = data.pupil.clamped();
                    eyeHorizontal = value(data.eyeHorizontal, eyeHorizontal);
                    eyeVertical = value(data.eyeVertical, eyeVertical);
                    blinkMinTicks = value(data.blinkMinTicks, blinkMinTicks);
                    blinkMaxTicks = Math.max(blinkMinTicks, value(data.blinkMaxTicks, blinkMaxTicks));
                    miningFeedback = value(data.miningFeedback, miningFeedback);
                    vehiclePlacement = value(data.vehiclePlacement, vehiclePlacement);
                    motionStretch = value(data.motionStretch, motionStretch);
                    boatTilt = value(data.boatTilt, boatTilt);
                    potShatter = value(data.potShatter, potShatter);
                    potShatterStrength = value(data.potShatterStrength, potShatterStrength);
                    tripwireTension = value(data.tripwireTension, tripwireTension);
                    tripwireTensionStrength = value(data.tripwireTensionStrength, tripwireTensionStrength);
                    railSwitch = value(data.railSwitch, railSwitch);
                    railSwitchStrength = value(data.railSwitchStrength, railSwitchStrength);
                    copperFlash = value(data.copperFlash, copperFlash);
                    copperFlashStrength = value(data.copperFlashStrength, copperFlashStrength);
                    chestJoin = value(data.chestJoin, chestJoin);
                    chestJoinStrength = value(data.chestJoinStrength, chestJoinStrength);
                    dropPose = value(data.dropPose, dropPose);
                    dropPoseStrength = value(data.dropPoseStrength, dropPoseStrength);
                    concreteCuring = value(data.concreteCuring, concreteCuring);
                    concreteCuringStrength = value(data.concreteCuringStrength, concreteCuringStrength);
                    anvilCracks = value(data.anvilCracks, anvilCracks);
                    anvilCracksStrength = value(data.anvilCracksStrength, anvilCracksStrength);
                    vehicleImpact = value(data.vehicleImpact, vehicleImpact);
                    vehicleImpactStrength = value(data.vehicleImpactStrength, vehicleImpactStrength);
                    minecartEffects = value(data.minecartEffects, minecartEffects);
                    teleportEffects = value(data.teleportEffects, teleportEffects);
                    ridingTeleportEffects = value(data.ridingTeleportEffects, ridingTeleportEffects);
                    mobTeleportEffects = value(data.mobTeleportEffects, mobTeleportEffects);
                    hitFeedback = value(data.hitFeedback, hitFeedback);
                    landingCamera = value(data.landingCamera, true);
                    landingCameraStrength = strength(data.landingCameraStrength);
                    waterLandingCamera = value(data.waterLandingCamera, true);
                    waterLandingCameraStrength = strength(data.waterLandingCameraStrength);
                    landingCameraHeight = Math.clamp(value(data.landingCameraHeight, 3), 2, 16);
                    hitCameraTilt = value(data.hitCameraTilt, hitCameraTilt);
                    impactWave = value(data.impactWave, impactWave);
                    swordTrailTransitionDisable = value(data.swordTrailTransitionDisable, false);
                    swordTrail = value(data.swordTrail, swordTrail);
                    firstPersonWeaponTrail = value(data.firstPersonWeaponTrail, false);
                    float trailStrength = value(data.swordTrailStrength, 1.0F);
                    swordTrailStrength = Float.isFinite(trailStrength)
                            ? Math.max(0.0F, Math.min(2.0F, trailStrength)) : 1.0F;
                    swordTrailEmissive = value(data.swordTrailEmissive, false);
                    if (data.swordTrailSpace != null) swordTrailSpace = data.swordTrailSpace;
                    elytraSpeedFov = value(data.elytraSpeedFov, elytraSpeedFov);
                    fishingLineToRod = value(data.fishingLineToRod, fishingLineToRod);
                    projectileRenderDelay = value(data.projectileRenderDelay, projectileRenderDelay);
                    directionalDeathTilt = value(data.directionalDeathTilt, directionalDeathTilt);
                    idleMinimumSeconds = value(data.idleMinimumSeconds, idleMinimumSeconds);
                    idleMaximumSeconds = Math.max(idleMinimumSeconds,
                            value(data.idleMaximumSeconds, idleMaximumSeconds));
                    crouchTransition = value(data.crouchTransition, crouchTransition);
                    crouchTransitionTicks = Math.max(1, Math.min(12,
                            value(data.crouchTransitionTicks, crouchTransitionTicks)));
                    animationFadeInExtraTicks = Math.max(0, Math.min(10,
                            value(data.animationFadeInExtraTicks, 1)));
                    animationFadeOutExtraTicks = Math.max(0, Math.min(10,
                            value(data.animationFadeOutExtraTicks, 1)));
                    runInertia = value(data.runInertia, runInertia);
                    runInertiaStrength = Math.max(0.0F, Math.min(2.0F,
                            value(data.runInertiaStrength, runInertiaStrength)));
                    runningTilt = value(data.runningTilt, runningTilt);
                    runningTiltMaxDegrees = Math.max(0.0F, Math.min(30.0F,
                            value(data.runningTiltMaxDegrees, runningTiltMaxDegrees)));
                    walkInertia = value(data.walkInertia, walkInertia);
                    walkInertiaStrength = Math.max(0.0F, Math.min(2.0F,
                            value(data.walkInertiaStrength, walkInertiaStrength)));
                    runJumpLegSpreadDegrees = Math.max(0.0F, Math.min(90.0F,
                            value(data.runJumpLegSpreadDegrees, runJumpLegSpreadDegrees)));
                    runJumpOptimization = value(data.runJumpOptimization, runJumpOptimization);
                    runJumpWindowTicks = Math.max(2, Math.min(60,
                            value(data.runJumpWindowTicks, runJumpWindowTicks)));
                    runJumpPlaybackSpeed = Math.max(0.01F, Math.min(0.60F,
                            value(data.runJumpPlaybackSpeed, runJumpPlaybackSpeed)));
                    if (data.runStyle != null) runStyle = data.runStyle;
                    miningFeedbackStrength = value(data.miningFeedbackStrength, miningFeedbackStrength);
                    vehiclePlacementStrength = value(data.vehiclePlacementStrength, vehiclePlacementStrength);
                    motionStretchStrength = value(data.motionStretchStrength, motionStretchStrength);
                    boatTiltStrength = value(data.boatTiltStrength, boatTiltStrength);
                    minecartEffectsStrength = value(data.minecartEffectsStrength, minecartEffectsStrength);
                    teleportEffectsStrength = value(data.teleportEffectsStrength, teleportEffectsStrength);
                    playerTeleportMinimumDistance = Math.max(0.0F, Math.min(4.0F,
                            value(data.playerTeleportMinimumDistance, playerTeleportMinimumDistance)));
                    hitFeedbackStrength = value(data.hitFeedbackStrength, hitFeedbackStrength);
                    knockbackFeedbackStrength = value(data.knockbackFeedbackStrength, knockbackFeedbackStrength);
                    hitCameraTiltStrength = Math.max(0.0F, Math.min(3.0F,
                            value(data.hitCameraTiltStrength, hitCameraTiltStrength)));
                    impactWaveStrength = value(data.impactWaveStrength, impactWaveStrength);
                    elytraSpeedFovStrength = Math.max(0.0F, Math.min(2.0F,
                            value(data.elytraSpeedFovStrength, elytraSpeedFovStrength)));
                    bloodVisuals = value(data.bloodVisuals, false);
                    bodyBlood = value(data.bodyBlood, true);
                    armorBlood = value(data.armorBlood, true);
                    entityBlood = value(data.entityBlood, true);
                    itemBlood = value(data.itemBlood, true);
                    armorBreaking = value(data.armorBreaking, true);
                    bodyBloodStrength = strength(data.bodyBloodStrength);
                    armorBloodStrength = strength(data.armorBloodStrength);
                    entityBloodStrength = strength(data.entityBloodStrength);
                    itemBloodStrength = strength(data.itemBloodStrength);
                    armorBreakingStrength = strength(data.armorBreakingStrength);
                    disableFullBodyItems = itemIds(data.disableFullBodyItems);
                    disableHeadAndHandsItems = itemIds(data.disableHeadAndHandsItems);
        }
        // AutoConfig owns the config path and serializer. Saving here expands
        // older partial files to the complete current schema after sanitizing.
        save();
    }

    public static boolean ikEnabled() { return ikEnabled; }
    public static boolean ledgeFootPlacement() { return ledgeFootPlacement; }
    public static boolean animateOtherPlayers() { return animateOtherPlayers; }
    public static boolean itemAnimationScaling() { return itemAnimationScaling; }
    public static boolean enableSimpleAttackAnimation() { return enableSimpleAttackAnimation; }
    public static boolean criticalFreeze() { return criticalFreeze; }
    public static int criticalFreezeTicks() { return criticalFreezeTicks; }
    public static boolean elytraLandingAnimation() { return elytraLandingAnimation; }
    public static float landingSpringStrength() { return landingSpringStrength; }
    public static boolean eyesEnabled() { return eyesEnabled; }
    public static boolean shouldOpenEyeEditor() { return !eyeEditorOpened; }
    public static EyeTextureReadMode eyeTextureReadMode() { return eyeTextureReadMode; }
    public static boolean eyePupilOnlyBrightness() { return eyePupilOnlyBrightness; }
    public static EyeBrightnessMode eyeBrightnessMode() { return eyeBrightnessMode; }
    public static EyeRegion sclera() { return sclera; }
    public static EyeRegion pupil() { return pupil; }
    public static float eyeHorizontal() { return eyeHorizontal; }
    public static float eyeVertical() { return eyeVertical; }
    public static int blinkMinTicks() { return blinkMinTicks; }
    public static int blinkMaxTicks() { return blinkMaxTicks; }
    public static boolean miningFeedback() { return miningFeedback; }
    public static float miningFeedbackStrength() { return miningFeedbackStrength; }
    public static boolean vehiclePlacement() { return vehiclePlacement; }
    public static float vehiclePlacementStrength() { return vehiclePlacementStrength; }
    public static boolean motionStretch() { return motionStretch; }
    public static float motionStretchStrength() { return motionStretchStrength; }
    public static boolean boatTilt() { return boatTilt; }
    public static float boatTiltStrength() { return boatTiltStrength; }
    public static float potShatterStrength() {
        return potShatter ? Math.clamp(potShatterStrength, 0, 2) : 0;
    }
    public static float tripwireTensionStrength() {
        return tripwireTension ? Math.clamp(tripwireTensionStrength, 0, 2) : 0;
    }
    public static float railSwitchStrength() {
        return railSwitch ? Math.clamp(railSwitchStrength, 0, 2) : 0;
    }
    public static float copperFlashStrength() {
        return copperFlash ? Math.clamp(copperFlashStrength, 0, 2) : 0;
    }
    public static float chestJoinStrength() {
        return chestJoin ? Math.clamp(chestJoinStrength, 0, 2) : 0;
    }
    public static float dropPoseStrength() {
        return dropPose ? Math.clamp(dropPoseStrength, 0, 2) : 0;
    }
    public static float concreteCuringStrength() {
        return concreteCuring ? Math.clamp(concreteCuringStrength, 0, 2) : 0;
    }
    public static float anvilCracksStrength() {
        return anvilCracks ? Math.clamp(anvilCracksStrength, 0, 2) : 0;
    }
    public static float vehicleImpactStrength() {
        return vehicleImpact ? Math.clamp(vehicleImpactStrength, 0, 2) : 0;
    }
    public static boolean minecartEffects() { return minecartEffects; }
    public static float minecartEffectsStrength() { return minecartEffectsStrength; }
    public static boolean teleportEffects() { return teleportEffects; }
    public static boolean ridingTeleportEffects() { return ridingTeleportEffects; }
    public static boolean mobTeleportEffects() { return mobTeleportEffects; }
    public static float teleportEffectsStrength() { return teleportEffectsStrength; }
    public static float playerTeleportMinimumDistance() { return playerTeleportMinimumDistance; }
    public static boolean hitFeedback() { return hitFeedback; }
    public static float hitFeedbackStrength() { return hitFeedbackStrength; }
    public static float knockbackFeedbackStrength() { return knockbackFeedbackStrength; }
    public static float landingCameraScale() { return landingCamera ? landingCameraStrength : 0; }
    public static float waterLandingCameraScale() { return waterLandingCamera ? waterLandingCameraStrength : 0; }
    public static int landingCameraHeight() { return landingCameraHeight; }
    public static boolean hitCameraTilt() { return hitCameraTilt; }
    public static float hitCameraTiltStrength() { return hitCameraTiltStrength; }
    public static boolean impactWave() { return impactWave; }
    public static float impactWaveStrength() { return impactWaveStrength; }
    public static boolean swordTrailTransitionDisable() { return swordTrailTransitionDisable; }
    public static boolean swordTrail() { return swordTrail; }
    public static boolean firstPersonWeaponTrail() { return firstPersonWeaponTrail; }
    public static float swordTrailStrength() { return swordTrailStrength; }
    public static boolean swordTrailEmissive() { return swordTrailEmissive; }
    public static TrailSpace swordTrailSpace() { return swordTrailSpace; }
    public static boolean palHeadCompatibility() { return palHeadCompatibility; }
    public static boolean cameraSmooth() { return cameraSmooth; }
    public static boolean elytraSpeedFov() { return elytraSpeedFov; }
    public static float elytraSpeedFovStrength() { return elytraSpeedFovStrength; }
    public static boolean fishingLineToRod() { return fishingLineToRod; }
    public static boolean projectileRenderDelay() { return projectileRenderDelay; }
    public static boolean directionalDeathTilt() { return directionalDeathTilt; }
    public static int idleMinimumSeconds() { return idleMinimumSeconds; }
    public static int idleMaximumSeconds() { return idleMaximumSeconds; }
    public static boolean crouchTransition() { return crouchTransition; }
    public static int crouchTransitionTicks() { return crouchTransitionTicks; }
    public static int animationFadeInExtraTicks() { return animationFadeInExtraTicks; }
    public static int animationFadeOutExtraTicks() { return animationFadeOutExtraTicks; }
    public static boolean runInertia() { return runInertia; }
    public static float runInertiaStrength() { return runInertiaStrength; }
    public static boolean runningTilt() { return runningTilt; }
    public static float runningTiltMaxDegrees() { return runningTiltMaxDegrees; }
    public static boolean walkInertia() { return walkInertia; }
    /** Walking amplitude as a fraction of the configured running inertia. */
    public static float walkInertiaStrength() { return walkInertiaStrength; }
    public static boolean runJumpOptimization() { return runJumpOptimization; }
    public static int runJumpWindowTicks() { return runJumpWindowTicks; }
    public static float runJumpPlaybackSpeed() { return runJumpPlaybackSpeed; }
    public static float runJumpLegSpreadDegrees() { return runJumpLegSpreadDegrees; }
    public static RunStyle runStyle() { return runStyle; }
    public static boolean bloodVisuals() { return bloodVisuals; }
    public static boolean bodyBlood() { return bloodVisuals && bodyBlood; }
    public static boolean armorBlood() { return bloodVisuals && armorBlood; }
    public static boolean entityBlood() { return bloodVisuals && entityBlood; }
    public static boolean itemBlood() { return bloodVisuals && itemBlood; }
    public static boolean armorBreaking() { return bloodVisuals && armorBreaking; }
    public static float bodyBloodStrength() { return bodyBloodStrength; }
    public static float armorBloodStrength() { return armorBloodStrength; }
    public static float entityBloodStrength() { return entityBloodStrength; }
    public static float itemBloodStrength() { return itemBloodStrength; }
    public static float armorBreakingStrength() { return armorBreakingStrength; }
    public static int bloodVisualSignature() {
        return java.util.Objects.hash(bloodVisuals, bodyBlood, armorBlood, entityBlood, itemBlood,
                armorBreaking, bodyBloodStrength, armorBloodStrength, entityBloodStrength,
                itemBloodStrength, armorBreakingStrength);
    }
    public static long settingsRevision() { return settingsRevision; }

    public static boolean disablesFullBody(net.minecraft.world.item.ItemStack stack) {
        return matchesConfiguredItem(disableFullBodyItems, stack);
    }

    public static boolean disablesHeadAndHands(net.minecraft.world.item.ItemStack stack) {
        return matchesConfiguredItem(disableHeadAndHandsItems, stack);
    }

    public static void setEyes(boolean enabled, EyeRegion whiteRegion, EyeRegion pupilRegion) {
        eyesEnabled = enabled;
        sclera = whiteRegion.clamped();
        pupil = pupilRegion.clamped();
        save();
    }

    public static void markEyeEditorOpened() {
        if (eyeEditorOpened) return;
        eyeEditorOpened = true;
        save();
    }

    public static Screen screen(Screen parent) {
        boolean[] nextEyesEnabled = {eyesEnabled};
        int[] nextSclera = {sclera.x(), sclera.y(), sclera.width(), sclera.height()};
        int[] nextPupil = {pupil.x(), pupil.y(), pupil.width(), pupil.height()};
        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Component.translatable("config.vivid_move.title"))
                .setDoesConfirmSave(true);
        boolean originalServerCombat = VividMoveClientCore.serverCombatEnabled();
        boolean[] nextServerCombat = {originalServerCombat};
        var server = builder.getOrCreateCategory(Component.translatable("config.vivid_move.server"));
        server.addEntry(builder.entryBuilder().startTextDescription(Component.translatable(
                VividMoveClientCore.canEditServerConfig()
                        ? "config.vivid_move.server.description.admin"
                        : "config.vivid_move.server.description.read_only")).build());
        var combatEntry = builder.entryBuilder().startBooleanToggle(
                        Component.translatable("config.vivid_move.server.combat"), originalServerCombat)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.server.combat.tooltip"))
                .setSaveConsumer(value -> nextServerCombat[0] = value)
                .build();
        combatEntry.setEditable(VividMoveClientCore.canEditServerConfig());
        server.addEntry(combatEntry);
        var animation = builder.getOrCreateCategory(Component.translatable("config.vivid_move.animation"));
        animation.addEntry(builder.entryBuilder()
                        .startTextDescription(Component.translatable("config.vivid_move.animation.description"))
                        .build());
        animation
                .addEntry(builder.entryBuilder()
                        .startBooleanToggle(Component.translatable("config.vivid_move.ik"), ikEnabled)
                        .setDefaultValue(true)
                        .setTooltip(Component.translatable("config.vivid_move.ik.tooltip"))
                        .setSaveConsumer(value -> ikEnabled = value)
                        .build());
        animation.addEntry(builder.entryBuilder()
                .startBooleanToggle(Component.translatable("config.vivid_move.pal_head_compatibility"), palHeadCompatibility)
                .setDefaultValue(false)
                .setTooltip(Component.translatable("config.vivid_move.pal_head_compatibility.tooltip"))
                .setSaveConsumer(value -> palHeadCompatibility = value)
                .build());
        animation.addEntry(builder.entryBuilder()
                .startBooleanToggle(Component.translatable("config.vivid_move.camera_smooth"), cameraSmooth)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.camera_smooth.tooltip"))
                .setSaveConsumer(value -> cameraSmooth = value)
                .build());
        animation.addEntry(builder.entryBuilder()
                .startBooleanToggle(Component.translatable("config.vivid_move.ledge_feet"), ledgeFootPlacement)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.ledge_feet.tooltip"))
                .setSaveConsumer(value -> ledgeFootPlacement = value)
                .build());
        animation.addEntry(builder.entryBuilder()
                .startBooleanToggle(Component.translatable("config.vivid_move.animation.other_players"),
                        animateOtherPlayers)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.animation.other_players.tooltip"))
                .setSaveConsumer(value -> animateOtherPlayers = value)
                .build());
        animation.addEntry(builder.entryBuilder()
                .startBooleanToggle(Component.translatable("config.vivid_move.animation.simple_attack"),
                        enableSimpleAttackAnimation)
                .setDefaultValue(false)
                .setTooltip(Component.translatable("config.vivid_move.animation.simple_attack.tooltip"))
                .setSaveConsumer(value -> enableSimpleAttackAnimation = value)
                .build());
        animation.addEntry(builder.entryBuilder()
                .startBooleanToggle(Component.translatable("config.vivid_move.animation.critical_freeze"),
                        criticalFreeze)
                .setDefaultValue(false)
                .setTooltip(Component.translatable("config.vivid_move.animation.critical_freeze.tooltip"))
                .setSaveConsumer(value -> criticalFreeze = value)
                .build());
        animation.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.animation.critical_freeze.ticks"),
                        criticalFreezeTicks, 1, 20)
                .setDefaultValue(2)
                .setTooltip(Component.translatable(
                        "config.vivid_move.animation.critical_freeze.ticks.tooltip"))
                .setSaveConsumer(value -> criticalFreezeTicks = value)
                .build());
        animation.addEntry(builder.entryBuilder()
                .startBooleanToggle(Component.translatable("config.vivid_move.animation.elytra_landing"),
                        elytraLandingAnimation)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.animation.elytra_landing.tooltip"))
                .setSaveConsumer(value -> elytraLandingAnimation = value)
                .build());
        animation.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.animation.landing_spring.strength"),
                        Math.round(landingSpringStrength * 100.0F), 0, 300)
                .setDefaultValue(170)
                .setTooltip(Component.translatable(
                        "config.vivid_move.animation.landing_spring.strength.tooltip"))
                .setSaveConsumer(value -> landingSpringStrength = value / 100.0F)
                .build());
        animation.addEntry(builder.entryBuilder().startEnumSelector(
                        Component.translatable("config.vivid_move.run_style"), RunStyle.class, runStyle)
                .setDefaultValue(RunStyle.STYLE_1)
                .setEnumNameProvider(value -> Component.translatable(
                        "config.vivid_move.run_style." + value.name().toLowerCase(java.util.Locale.ROOT)))
                .setTooltip(Component.translatable("config.vivid_move.run_style.tooltip"))
                .setSaveConsumer(value -> runStyle = value)
                .build());
        animation.addEntry(builder.entryBuilder()
                .startBooleanToggle(Component.translatable("config.vivid_move.animation.item_scaling"),
                        itemAnimationScaling)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.animation.item_scaling.tooltip"))
                .setSaveConsumer(value -> itemAnimationScaling = value)
                .build());
        animation.addEntry(builder.entryBuilder()
                .startBooleanToggle(Component.translatable("config.vivid_move.crouch_transition"),
                        crouchTransition)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.crouch_transition.tooltip"))
                .setSaveConsumer(value -> crouchTransition = value)
                .build());
        animation.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.crouch_transition.ticks"),
                        crouchTransitionTicks, 1, 12)
                .setDefaultValue(5)
                .setTooltip(Component.translatable("config.vivid_move.crouch_transition.ticks.tooltip"))
                .setSaveConsumer(value -> crouchTransitionTicks = value)
                .build());
        animation.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.animation.fade_in_extra_ticks"),
                        animationFadeInExtraTicks, 0, 10)
                .setDefaultValue(1)
                .setTooltip(Component.translatable(
                        "config.vivid_move.animation.fade_in_extra_ticks.tooltip"))
                .setSaveConsumer(value -> animationFadeInExtraTicks = value)
                .build());
        animation.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.animation.fade_out_extra_ticks"),
                        animationFadeOutExtraTicks, 0, 10)
                .setDefaultValue(1)
                .setTooltip(Component.translatable(
                        "config.vivid_move.animation.fade_out_extra_ticks.tooltip"))
                .setSaveConsumer(value -> animationFadeOutExtraTicks = value)
                .build());
        animation.addEntry(builder.entryBuilder()
                .startBooleanToggle(Component.translatable("config.vivid_move.run_inertia"), runInertia)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.run_inertia.tooltip"))
                .setSaveConsumer(value -> runInertia = value)
                .build());
        animation.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.run_inertia.strength"),
                        Math.round(runInertiaStrength * 100.0F), 0, 200)
                .setDefaultValue(60)
                .setTooltip(Component.translatable("config.vivid_move.run_inertia.strength.tooltip"))
                .setSaveConsumer(value -> runInertiaStrength = value / 100.0F)
                .build());
        animation.addEntry(builder.entryBuilder()
                .startBooleanToggle(Component.translatable("config.vivid_move.running_tilt"), runningTilt)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.running_tilt.tooltip"))
                .setSaveConsumer(value -> runningTilt = value)
                .build());
        animation.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.running_tilt.max_degrees"),
                        Math.round(runningTiltMaxDegrees), 0, 30)
                .setDefaultValue(10)
                .setTooltip(Component.translatable("config.vivid_move.running_tilt.max_degrees.tooltip"))
                .setSaveConsumer(value -> runningTiltMaxDegrees = value)
                .build());
        animation.addEntry(builder.entryBuilder()
                .startBooleanToggle(Component.translatable("config.vivid_move.walk_inertia"), walkInertia)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.walk_inertia.tooltip"))
                .setSaveConsumer(value -> walkInertia = value)
                .build());
        animation.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.walk_inertia.strength"),
                        Math.round(walkInertiaStrength * 100.0F), 0, 200)
                .setDefaultValue(45)
                .setTooltip(Component.translatable("config.vivid_move.walk_inertia.strength.tooltip"))
                .setSaveConsumer(value -> walkInertiaStrength = value / 100.0F)
                .build());
        animation.addEntry(builder.entryBuilder()
                .startBooleanToggle(Component.translatable("config.vivid_move.run_jump"), runJumpOptimization)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.run_jump.tooltip"))
                .setSaveConsumer(value -> runJumpOptimization = value)
                .build());
        animation.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.run_jump.window"), runJumpWindowTicks, 2, 60)
                .setDefaultValue(12)
                .setTooltip(Component.translatable("config.vivid_move.run_jump.window.tooltip"))
                .setSaveConsumer(value -> runJumpWindowTicks = value).build());
        animation.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.run_jump.speed"),
                        Math.round(runJumpPlaybackSpeed * 100.0F), 1, 60)
                .setDefaultValue(25)
                .setTooltip(Component.translatable("config.vivid_move.run_jump.speed.tooltip"))
                .setSaveConsumer(value -> runJumpPlaybackSpeed = value / 100.0F).build());
        animation.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.run_jump.leg_spread"),
                        Math.round(runJumpLegSpreadDegrees), 0, 90)
                .setDefaultValue(10)
                .setTooltip(Component.translatable("config.vivid_move.run_jump.leg_spread.tooltip"))
                .setSaveConsumer(value -> runJumpLegSpreadDegrees = value).build());
        List<String> availableItems = net.minecraft.core.registries.BuiltInRegistries.ITEM.keySet().stream()
                .map(Object::toString).sorted().toList();
        String emptySelection = "";
        String[] addFullBody = {emptySelection};
        String[] addHeadHands = {emptySelection};
        var nextFullBody = new java.util.concurrent.atomic.AtomicReference<List<String>>(
                new ArrayList<>(disableFullBodyItems));
        var nextHeadHands = new java.util.concurrent.atomic.AtomicReference<List<String>>(
                new ArrayList<>(disableHeadAndHandsItems));
        animation.addEntry(builder.entryBuilder().startStringDropdownMenu(
                        Component.translatable("config.vivid_move.animation.disable_full.add"), emptySelection)
                .setSelections(availableItems).setSuggestionMode(true)
                .setTooltip(Component.translatable("config.vivid_move.animation.disable_full.add.tooltip"))
                .setSaveConsumer(value -> addFullBody[0] = value).build());
        animation.addEntry(builder.entryBuilder().startStrList(
                        Component.translatable("config.vivid_move.animation.disable_full.list"), nextFullBody.get())
                .setDefaultValue(List.of()).setExpanded(true).setDeleteButtonEnabled(true)
                .setCellErrorSupplier(VividMoveClientConfig::invalidItemId)
                .setTooltip(Component.translatable("config.vivid_move.animation.disable_full.list.tooltip"))
                .setSaveConsumer(value -> nextFullBody.set(new ArrayList<>(value))).build());
        animation.addEntry(builder.entryBuilder().startStringDropdownMenu(
                        Component.translatable("config.vivid_move.animation.disable_head_hands.add"), emptySelection)
                .setSelections(availableItems).setSuggestionMode(true)
                .setTooltip(Component.translatable("config.vivid_move.animation.disable_head_hands.add.tooltip"))
                .setSaveConsumer(value -> addHeadHands[0] = value).build());
        animation.addEntry(builder.entryBuilder().startStrList(
                        Component.translatable("config.vivid_move.animation.disable_head_hands.list"), nextHeadHands.get())
                .setDefaultValue(List.of()).setExpanded(true).setDeleteButtonEnabled(true)
                .setCellErrorSupplier(VividMoveClientConfig::invalidItemId)
                .setTooltip(Component.translatable("config.vivid_move.animation.disable_head_hands.list.tooltip"))
                .setSaveConsumer(value -> nextHeadHands.set(new ArrayList<>(value))).build());
        var idle = builder.getOrCreateCategory(Component.translatable("config.vivid_move.idle"));
        idle.addEntry(builder.entryBuilder().startTextDescription(
                Component.translatable("config.vivid_move.idle.description")).build());
        idle.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.idle.minimum"), idleMinimumSeconds, 5, 120)
                .setDefaultValue(15).setSaveConsumer(v -> idleMinimumSeconds = v).build());
        idle.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.idle.maximum"), idleMaximumSeconds, 5, 180)
                .setDefaultValue(35).setSaveConsumer(v -> idleMaximumSeconds = v).build());
        var eyes = builder.getOrCreateCategory(Component.translatable("config.vivid_move.eyes"));
        eyes.addEntry(builder.entryBuilder()
                .startTextDescription(Component.translatable("config.vivid_move.eyes.description"))
                .build());
        eyes
                .addEntry(builder.entryBuilder()
                        .startBooleanToggle(Component.translatable("config.vivid_move.eyes.enabled"), eyesEnabled)
                        .setDefaultValue(false)
                        .setTooltip(Component.translatable("config.vivid_move.eyes.editor.tooltip"))
                        .setSaveConsumer(value -> nextEyesEnabled[0] = value)
                        .build());
        eyes.addEntry(builder.entryBuilder().startEnumSelector(
                        Component.translatable("config.vivid_move.eyes.texture_read_mode"),
                        EyeTextureReadMode.class, eyeTextureReadMode)
                .setDefaultValue(EyeTextureReadMode.AVERAGE)
                .setEnumNameProvider(value -> Component.translatable(
                        "config.vivid_move.eyes.texture_read_mode."
                                + value.name().toLowerCase(java.util.Locale.ROOT)))
                .setTooltip(Component.translatable("config.vivid_move.eyes.texture_read_mode.tooltip"))
                .setSaveConsumer(value -> eyeTextureReadMode = value)
                .build());
        eyes.addEntry(builder.entryBuilder().startEnumSelector(
                        Component.translatable("config.vivid_move.eyes.brightness"),
                        EyeBrightnessMode.class, eyeBrightnessMode)
                .setDefaultValue(EyeBrightnessMode.OFF)
                .setEnumNameProvider(value -> Component.translatable(
                        "config.vivid_move.eyes.brightness."
                                + value.name().toLowerCase(java.util.Locale.ROOT)))
                .setTooltip(Component.translatable("config.vivid_move.eyes.brightness.tooltip"))
                .setSaveConsumer(value -> eyeBrightnessMode = value)
                .build());
        addRegionEntries(builder, eyes, "sclera", nextSclera);
        eyes.addEntry(builder.entryBuilder().startBooleanToggle(
                        Component.translatable("config.vivid_move.eyes.pupil_only_brightness"), eyePupilOnlyBrightness)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.eyes.pupil_only_brightness.tooltip"))
                .setSaveConsumer(v -> eyePupilOnlyBrightness = v).build());
        addRegionEntries(builder, eyes, "pupil", nextPupil);
        eyes.addEntry(builder.entryBuilder().startIntSlider(Component.translatable("config.vivid_move.eyes.horizontal"),
                Math.round(eyeHorizontal * 100), 0, 200).setDefaultValue(72)
                .setSaveConsumer(v -> eyeHorizontal = v / 100.0F).build());
        eyes.addEntry(builder.entryBuilder().startIntSlider(Component.translatable("config.vivid_move.eyes.vertical"),
                Math.round(eyeVertical * 100), 0, 200).setDefaultValue(55)
                .setSaveConsumer(v -> eyeVertical = v / 100.0F).build());
        eyes.addEntry(builder.entryBuilder().startIntSlider(Component.translatable("config.vivid_move.eyes.blink_min"),
                blinkMinTicks, 10, 300).setDefaultValue(45).setSaveConsumer(v -> blinkMinTicks = v).build());
        eyes.addEntry(builder.entryBuilder().startIntSlider(Component.translatable("config.vivid_move.eyes.blink_max"),
                blinkMaxTicks, 20, 600).setDefaultValue(165).setSaveConsumer(v -> blinkMaxTicks = v).build());
        eyes.addEntry(builder.entryBuilder()
                .startTextDescription(Component.translatable("config.vivid_move.eyes.pixel_editor_hint"))
                .build());
        builder.setSavingRunnable(() -> {
            eyesEnabled = nextEyesEnabled[0];
            sclera = new EyeRegion(nextSclera[0], nextSclera[1], nextSclera[2], nextSclera[3]).clamped();
            pupil = new EyeRegion(nextPupil[0], nextPupil[1], nextPupil[2], nextPupil[3]).clamped();
            if (!addFullBody[0].isBlank()) nextFullBody.get().add(addFullBody[0]);
            if (!addHeadHands[0].isBlank()) nextHeadHands.get().add(addHeadHands[0]);
            disableFullBodyItems = itemIds(nextFullBody.get());
            disableHeadAndHandsItems = itemIds(nextHeadHands.get());
            save();
            if (nextServerCombat[0] != originalServerCombat) {
                VividMoveClientCore.updateServerCombat(nextServerCombat[0]);
            }
        });
        var visual = builder.getOrCreateCategory(Component.translatable("config.vivid_move.visual"));
        visual.addEntry(builder.entryBuilder().startBooleanToggle(
                        Component.translatable("config.vivid_move.visual.sword_trail.transition_disable"), swordTrailTransitionDisable)
                .setDefaultValue(false)
                .setTooltip(Component.translatable("config.vivid_move.visual.sword_trail.transition_disable.tooltip"))
                .setSaveConsumer(v -> swordTrailTransitionDisable = v).build());
        visual.addEntry(builder.entryBuilder().startTextDescription(Component.translatable("config.vivid_move.visual.description")).build());
        visual.addEntry(builder.entryBuilder().startBooleanToggle(
                        Component.translatable("config.vivid_move.visual.sword_trail"), swordTrail)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.visual.sword_trail.tooltip"))
                .setSaveConsumer(v -> swordTrail = v).build());
        visual.addEntry(builder.entryBuilder().startBooleanToggle(
                        Component.translatable("config.vivid_move.visual.sword_trail.first_person"),
                        firstPersonWeaponTrail)
                .setDefaultValue(false)
                .setTooltip(Component.translatable(
                        "config.vivid_move.visual.sword_trail.first_person.tooltip"))
                .setSaveConsumer(v -> firstPersonWeaponTrail = v).build());
        visual.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.visual.sword_trail.strength"),
                        Math.round(swordTrailStrength * 100), 0, 200)
                .setDefaultValue(100)
                .setTooltip(Component.translatable("config.vivid_move.visual.sword_trail.strength.tooltip"))
                .setSaveConsumer(v -> swordTrailStrength = v / 100.0F).build());
        visual.addEntry(builder.entryBuilder().startBooleanToggle(
                        Component.translatable("config.vivid_move.visual.sword_trail.emissive"), swordTrailEmissive)
                .setDefaultValue(false)
                .setTooltip(Component.translatable("config.vivid_move.visual.sword_trail.emissive.tooltip"))
                .setSaveConsumer(v -> swordTrailEmissive = v).build());
        visual.addEntry(builder.entryBuilder().startEnumSelector(
                        Component.translatable("config.vivid_move.visual.sword_trail.space"),
                        TrailSpace.class, swordTrailSpace)
                .setDefaultValue(TrailSpace.WORLD)
                .setEnumNameProvider(value -> Component.translatable(
                        "config.vivid_move.visual.sword_trail.space."
                                + value.name().toLowerCase(java.util.Locale.ROOT)))
                .setTooltip(Component.translatable("config.vivid_move.visual.sword_trail.space.tooltip"))
                .setSaveConsumer(v -> swordTrailSpace = v).build());
        visual.addEntry(builder.entryBuilder().startBooleanToggle(
                        Component.translatable("config.vivid_move.visual.projectile_render_delay"), projectileRenderDelay)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.visual.projectile_render_delay.tooltip"))
                .setSaveConsumer(v -> projectileRenderDelay = v).build());
        visual.addEntry(builder.entryBuilder().startBooleanToggle(
                        Component.translatable("config.vivid_move.visual.directional_death_tilt"), directionalDeathTilt)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.visual.directional_death_tilt.tooltip"))
                .setSaveConsumer(v -> directionalDeathTilt = v).build());
        addEffect(builder, visual, "mining", miningFeedback, miningFeedbackStrength,
                v -> miningFeedback = v, v -> miningFeedbackStrength = v);
        addEffect(builder, visual, "placement", vehiclePlacement, vehiclePlacementStrength,
                v -> vehiclePlacement = v, v -> vehiclePlacementStrength = v);
        addEffect(builder, visual, "stretch", motionStretch, motionStretchStrength,
                v -> motionStretch = v, v -> motionStretchStrength = v);
        addEffect(builder, visual, "boat_tilt", boatTilt, boatTiltStrength,
                v -> boatTilt = v, v -> boatTiltStrength = v);
        addEffect(builder, visual, "minecart_effects", minecartEffects, minecartEffectsStrength,
                v -> minecartEffects = v, v -> minecartEffectsStrength = v);
        addEffect(builder, visual, "pot_shatter", potShatter, potShatterStrength,
                v -> potShatter = v, v -> potShatterStrength = v);
        addEffect(builder, visual, "tripwire_tension", tripwireTension, tripwireTensionStrength,
                v -> tripwireTension = v, v -> tripwireTensionStrength = v);
        addEffect(builder, visual, "rail_switch", railSwitch, railSwitchStrength,
                v -> railSwitch = v, v -> railSwitchStrength = v);
        addEffect(builder, visual, "copper_flash", copperFlash, copperFlashStrength,
                v -> copperFlash = v, v -> copperFlashStrength = v);
        addEffect(builder, visual, "chest_join", chestJoin, chestJoinStrength,
                v -> chestJoin = v, v -> chestJoinStrength = v);
        addEffect(builder, visual, "drop_pose", dropPose, dropPoseStrength,
                v -> dropPose = v, v -> dropPoseStrength = v);
        addEffect(builder, visual, "concrete_curing", concreteCuring, concreteCuringStrength,
                v -> concreteCuring = v, v -> concreteCuringStrength = v);
        addEffect(builder, visual, "anvil_cracks", anvilCracks, anvilCracksStrength,
                v -> anvilCracks = v, v -> anvilCracksStrength = v);
        addEffect(builder, visual, "vehicle_impact", vehicleImpact, vehicleImpactStrength,
                v -> vehicleImpact = v, v -> vehicleImpactStrength = v);
        addEffect(builder, visual, "teleport_effects", teleportEffects, teleportEffectsStrength,
                v -> teleportEffects = v, v -> teleportEffectsStrength = v);
        visual.addEntry(builder.entryBuilder().startBooleanToggle(
                        Component.translatable("config.vivid_move.visual.riding_teleport_effects"),
                        ridingTeleportEffects)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.visual.riding_teleport_effects.tooltip"))
                .setSaveConsumer(v -> ridingTeleportEffects = v).build());
        visual.addEntry(builder.entryBuilder().startBooleanToggle(
                        Component.translatable("config.vivid_move.visual.mob_teleport_effects"),
                        mobTeleportEffects)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.visual.mob_teleport_effects.tooltip"))
                .setSaveConsumer(v -> mobTeleportEffects = v).build());
        visual.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.visual.player_teleport_minimum_distance"),
                        Math.round(playerTeleportMinimumDistance * 100.0F), 0, 400)
                .setDefaultValue(50)
                .setTooltip(Component.translatable("config.vivid_move.visual.player_teleport_minimum_distance.tooltip"))
                .setSaveConsumer(v -> playerTeleportMinimumDistance = v / 100.0F).build());
        addEffect(builder, visual, "landing_camera", landingCamera, landingCameraStrength,
                v -> landingCamera = v, v -> landingCameraStrength = v);
        addEffect(builder, visual, "water_landing_camera", waterLandingCamera, waterLandingCameraStrength,
                v -> waterLandingCamera = v, v -> waterLandingCameraStrength = v);
        visual.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.visual.landing_height"), landingCameraHeight, 2, 16)
                .setDefaultValue(3)
                .setTooltip(Component.translatable("config.vivid_move.visual.landing_height.tooltip"))
                .setSaveConsumer(v -> landingCameraHeight = v).build());
        addEffect(builder, visual, "hit", hitFeedback, hitFeedbackStrength,
                v -> hitFeedback = v, v -> hitFeedbackStrength = v);
        visual.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.visual.knockback.strength"),
                        Math.round(knockbackFeedbackStrength * 100), 0, 200)
                .setDefaultValue(100)
                .setTooltip(Component.translatable("config.vivid_move.visual.knockback.strength.tooltip"))
                .setSaveConsumer(v -> knockbackFeedbackStrength = v / 100.0F).build());
        visual.addEntry(builder.entryBuilder().startBooleanToggle(
                        Component.translatable("config.vivid_move.visual.hit_camera_tilt"), hitCameraTilt)
                .setDefaultValue(true)
                .setTooltip(Component.translatable("config.vivid_move.visual.hit_camera_tilt.tooltip"))
                .setSaveConsumer(v -> hitCameraTilt = v).build());
        visual.addEntry(builder.entryBuilder().startIntSlider(
                        Component.translatable("config.vivid_move.visual.hit_camera_tilt.strength"),
                        Math.round(hitCameraTiltStrength * 100), 0, 300)
                .setDefaultValue(150)
                .setSaveConsumer(v -> hitCameraTiltStrength = v / 100.0F).build());
        addEffect(builder, visual, "impact_wave", impactWave, impactWaveStrength,
                v -> impactWave = v, v -> impactWaveStrength = v);
        addEffect(builder, visual, "elytra_fov", elytraSpeedFov, elytraSpeedFovStrength,
                v -> elytraSpeedFov = v, v -> elytraSpeedFovStrength = v);
        visual.addEntry(builder.entryBuilder().startBooleanToggle(
                        Component.translatable("config.vivid_move.visual.fishing_line"), fishingLineToRod)
                .setDefaultValue(false)
                .setTooltip(Component.translatable("config.vivid_move.visual.fishing_line.tooltip"))
                .setSaveConsumer(v -> fishingLineToRod = v).build());
        var blood = builder.getOrCreateCategory(Component.translatable("config.vivid_move.blood"));
        blood.addEntry(builder.entryBuilder().startTextDescription(
                Component.translatable("config.vivid_move.blood.description")).build());
        blood.addEntry(builder.entryBuilder().startBooleanToggle(
                        Component.translatable("config.vivid_move.blood.master"), bloodVisuals)
                .setDefaultValue(false)
                .setTooltip(Component.translatable("config.vivid_move.blood.master.tooltip"))
                .setSaveConsumer(v -> bloodVisuals = v).build());
        addBloodEffect(builder, blood, "body", bodyBlood, bodyBloodStrength,
                v -> bodyBlood = v, v -> bodyBloodStrength = v);
        addBloodEffect(builder, blood, "armor", armorBlood, armorBloodStrength,
                v -> armorBlood = v, v -> armorBloodStrength = v);
        addBloodEffect(builder, blood, "entity", entityBlood, entityBloodStrength,
                v -> entityBlood = v, v -> entityBloodStrength = v);
        addBloodEffect(builder, blood, "item", itemBlood, itemBloodStrength,
                v -> itemBlood = v, v -> itemBloodStrength = v);
        addBloodEffect(builder, blood, "armor_breaking", armorBreaking, armorBreakingStrength,
                v -> armorBreaking = v, v -> armorBreakingStrength = v);
        return builder.build();
    }

    private static void addEffect(ConfigBuilder builder, me.shedaniel.clothconfig2.api.ConfigCategory category,
                                  String name, boolean enabled, float strength,
                                  java.util.function.Consumer<Boolean> enabledSave,
                                  java.util.function.Consumer<Float> strengthSave) {
        String key = "config.vivid_move.visual." + name;
        category.addEntry(builder.entryBuilder().startBooleanToggle(Component.translatable(key), enabled)
                .setDefaultValue(true)
                .setTooltip(Component.translatable(key + ".tooltip"))
                .setSaveConsumer(enabledSave).build());
        category.addEntry(builder.entryBuilder().startIntSlider(Component.translatable(key + ".strength"),
                Math.round(strength * 100), 0, 200).setDefaultValue(100)
                .setTooltip(Component.translatable("config.vivid_move.visual.strength.tooltip"))
                .setSaveConsumer(v -> strengthSave.accept(v / 100.0F)).build());
    }

    private static void addBloodEffect(ConfigBuilder builder,
                                       me.shedaniel.clothconfig2.api.ConfigCategory category,
                                       String name, boolean enabled, float strength,
                                       java.util.function.Consumer<Boolean> enabledSave,
                                       java.util.function.Consumer<Float> strengthSave) {
        String key = "config.vivid_move.blood." + name;
        category.addEntry(builder.entryBuilder().startBooleanToggle(Component.translatable(key), enabled)
                .setDefaultValue(true).setTooltip(Component.translatable(key + ".tooltip"))
                .setSaveConsumer(enabledSave).build());
        category.addEntry(builder.entryBuilder().startIntSlider(Component.translatable(key + ".strength"),
                        Math.round(strength * 100), 0, 200)
                .setDefaultValue(100)
                .setTooltip(Component.translatable("config.vivid_move.blood.strength.tooltip"))
                .setSaveConsumer(v -> strengthSave.accept(v / 100.0F)).build());
    }

    private static void addRegionEntries(ConfigBuilder builder,
                                         me.shedaniel.clothconfig2.api.ConfigCategory category,
                                         String name, int[] values) {
        String key = "config.vivid_move.eyes." + name + ".";
        category.addEntry(builder.entryBuilder().startIntSlider(Component.translatable(key + "x"), values[0], 0, 7)
                .setDefaultValue(name.equals("sclera") ? 1 : 2).setSaveConsumer(v -> values[0] = v).build());
        category.addEntry(builder.entryBuilder().startIntSlider(Component.translatable(key + "y"), values[1], 0, 7)
                .setDefaultValue(3).setSaveConsumer(v -> values[1] = v).build());
        category.addEntry(builder.entryBuilder().startIntSlider(Component.translatable(key + "width"), values[2], 1, 8)
                .setDefaultValue(name.equals("sclera") ? 6 : 4).setSaveConsumer(v -> values[2] = v).build());
        category.addEntry(builder.entryBuilder().startIntSlider(Component.translatable(key + "height"), values[3], 1, 8)
                .setDefaultValue(2).setSaveConsumer(v -> values[3] = v).build());
    }

    private static synchronized boolean save() {
        // Gun packs share TACZ gun item types. Keep their registry IDs in the
        // existing list while preserving every user-specified exclusion.
        var excludedItems = new java.util.LinkedHashSet<>(disableFullBodyItems);
        if (TaczCompat.isAvailable()) {
            for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
                if (TaczCompat.isGun(item)) {
                    excludedItems.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString());
                }
            }
        }
        disableFullBodyItems = java.util.Collections.unmodifiableSet(excludedItems);
        Data data = new Data();
        data.ikEnabled = ikEnabled;
        data.cameraSmooth = cameraSmooth;
        data.palHeadCompatibility = palHeadCompatibility;
        data.ledgeFootPlacement = ledgeFootPlacement;
        data.animateOtherPlayers = animateOtherPlayers;
        data.itemAnimationScaling = itemAnimationScaling;
        data.enableSimpleAttackAnimation = enableSimpleAttackAnimation;
        data.criticalFreeze = criticalFreeze;
        data.criticalFreezeTicks = criticalFreezeTicks;
        data.elytraLandingAnimation = elytraLandingAnimation;
        data.landingSpringStrength = landingSpringStrength;
        data.eyesEnabled = eyesEnabled;
        data.eyeEditorOpened = eyeEditorOpened;
        data.eyeTextureReadMode = eyeTextureReadMode;
        data.eyePupilOnlyBrightness = eyePupilOnlyBrightness;
        data.eyeBrightnessMode = eyeBrightnessMode;
        data.sclera = sclera;
        data.pupil = pupil;
        data.eyeHorizontal = eyeHorizontal;
        data.eyeVertical = eyeVertical;
        data.blinkMinTicks = blinkMinTicks;
        data.blinkMaxTicks = blinkMaxTicks;
        data.miningFeedback = miningFeedback;
        data.vehiclePlacement = vehiclePlacement;
        data.motionStretch = motionStretch;
        data.boatTilt = boatTilt;
        data.potShatter = potShatter;
        data.potShatterStrength = potShatterStrength;
        data.tripwireTension = tripwireTension;
        data.tripwireTensionStrength = tripwireTensionStrength;
        data.railSwitch = railSwitch;
        data.railSwitchStrength = railSwitchStrength;
        data.copperFlash = copperFlash;
        data.copperFlashStrength = copperFlashStrength;
        data.chestJoin = chestJoin;
        data.chestJoinStrength = chestJoinStrength;
        data.dropPose = dropPose;
        data.dropPoseStrength = dropPoseStrength;
        data.concreteCuring = concreteCuring;
        data.concreteCuringStrength = concreteCuringStrength;
        data.anvilCracks = anvilCracks;
        data.anvilCracksStrength = anvilCracksStrength;
        data.vehicleImpact = vehicleImpact;
        data.vehicleImpactStrength = vehicleImpactStrength;
        data.minecartEffects = minecartEffects;
        data.teleportEffects = teleportEffects;
        data.ridingTeleportEffects = ridingTeleportEffects;
        data.mobTeleportEffects = mobTeleportEffects;
        data.hitFeedback = hitFeedback;
        data.landingCamera = landingCamera;
        data.landingCameraStrength = landingCameraStrength;
        data.waterLandingCamera = waterLandingCamera;
        data.waterLandingCameraStrength = waterLandingCameraStrength;
        data.landingCameraHeight = landingCameraHeight;
        data.hitCameraTilt = hitCameraTilt;
        data.impactWave = impactWave;
        data.elytraSpeedFov = elytraSpeedFov;
        data.fishingLineToRod = fishingLineToRod;
        data.projectileRenderDelay = projectileRenderDelay;
        data.directionalDeathTilt = directionalDeathTilt;
        data.idleMinimumSeconds = idleMinimumSeconds;
        data.idleMaximumSeconds = idleMaximumSeconds;
        data.crouchTransition = crouchTransition;
        data.crouchTransitionTicks = crouchTransitionTicks;
        data.animationFadeInExtraTicks = animationFadeInExtraTicks;
        data.animationFadeOutExtraTicks = animationFadeOutExtraTicks;
        data.runInertia = runInertia;
        data.runInertiaStrength = runInertiaStrength;
        data.runningTilt = runningTilt;
        data.runningTiltMaxDegrees = runningTiltMaxDegrees;
        data.walkInertia = walkInertia;
        data.walkInertiaStrength = walkInertiaStrength;
        data.runJumpOptimization = runJumpOptimization;
        data.runJumpWindowTicks = runJumpWindowTicks;
        data.runJumpPlaybackSpeed = runJumpPlaybackSpeed;
        data.runJumpLegSpreadDegrees = runJumpLegSpreadDegrees;
        data.runStyle = runStyle;
        data.miningFeedbackStrength = miningFeedbackStrength;
        data.vehiclePlacementStrength = vehiclePlacementStrength;
        data.motionStretchStrength = motionStretchStrength;
        data.boatTiltStrength = boatTiltStrength;
        data.minecartEffectsStrength = minecartEffectsStrength;
        data.teleportEffectsStrength = teleportEffectsStrength;
        data.playerTeleportMinimumDistance = playerTeleportMinimumDistance;
        data.hitFeedbackStrength = hitFeedbackStrength;
        data.knockbackFeedbackStrength = knockbackFeedbackStrength;
        data.hitCameraTiltStrength = hitCameraTiltStrength;
        data.impactWaveStrength = impactWaveStrength;
        data.elytraSpeedFovStrength = elytraSpeedFovStrength;
        data.swordTrailTransitionDisable = swordTrailTransitionDisable;
        data.swordTrail = swordTrail;
        data.firstPersonWeaponTrail = firstPersonWeaponTrail;
        data.swordTrailStrength = swordTrailStrength;
        data.swordTrailEmissive = swordTrailEmissive;
        data.swordTrailSpace = swordTrailSpace;
        data.bloodVisuals = bloodVisuals;
        data.bodyBlood = bodyBlood;
        data.armorBlood = armorBlood;
        data.entityBlood = entityBlood;
        data.itemBlood = itemBlood;
        data.armorBreaking = armorBreaking;
        data.bodyBloodStrength = bodyBloodStrength;
        data.armorBloodStrength = armorBloodStrength;
        data.entityBloodStrength = entityBloodStrength;
        data.itemBloodStrength = itemBloodStrength;
        data.armorBreakingStrength = armorBreakingStrength;
        data.disableFullBodyItems = new ArrayList<>(disableFullBodyItems);
        data.disableHeadAndHandsItems = new ArrayList<>(disableHeadAndHandsItems);
        ConfigHolder<Data> holder = holder();
        holder.setConfig(data);
        holder.save();
        settingsRevision++;
        return true;
    }

    private static ConfigHolder<Data> holder() {
        if (configHolder == null) {
            configHolder = AutoConfig.register(Data.class, GsonConfigSerializer::new);
        }
        return configHolder;
    }

    private static synchronized void registerShutdownHook() {
        if (shutdownHookRegistered) return;
        shutdownHookRegistered = true;
        Runtime.getRuntime().addShutdownHook(new Thread(VividMoveClientConfig::save,
                "Vivid Move client config save"));
    }

    public record EyeRegion(int x, int y, int width, int height) {
        public EyeRegion clamped() {
            int cx = Math.max(0, Math.min(7, x));
            int cy = Math.max(0, Math.min(7, y));
            return new EyeRegion(cx, cy, Math.max(1, Math.min(8 - cx, width)),
                    Math.max(1, Math.min(8 - cy, height)));
        }
    }

    public enum RunStyle { STYLE_1, STYLE_2 }

    public enum EyeTextureReadMode { AVERAGE, CENTER, DOMINANT }

    public enum EyeBrightnessMode { OFF, POSITIVE_EFFECTS, ALWAYS }

    public enum TrailSpace { WORLD, PLAYER }

    private static float value(Float value, float fallback) { return value == null ? fallback : value; }
    private static int value(Integer value, int fallback) { return value == null ? fallback : value; }
    private static boolean value(Boolean value, boolean fallback) { return value == null ? fallback : value; }
    private static float strength(Float value) {
        float strength = value(value, 1.0F);
        return Float.isFinite(strength) ? Math.max(0.0F, Math.min(2.0F, strength)) : 1.0F;
    }

    private static Set<String> itemIds(List<String> values) {
        if (values == null) return Set.of();
        LinkedHashSet<String> valid = new LinkedHashSet<>();
        for (String value : values) {
            if (value != null && invalidItemId(value).isEmpty()) valid.add(value);
        }
        // Cloth Config presents this as an ordered list. Set.copyOf does not
        // preserve insertion order, so a load/save cycle could rewrite the
        // entries in a different order even when the user changed nothing.
        return java.util.Collections.unmodifiableSet(valid);
    }

    private static java.util.Optional<Component> invalidItemId(String value) {
        var id = net.minecraft.resources.ResourceLocation.tryParse(value);
        return id != null && net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(id)
                ? java.util.Optional.empty()
                : java.util.Optional.of(Component.translatable("config.vivid_move.animation.invalid_item"));
    }

    private static boolean matchesConfiguredItem(Set<String> ids, net.minecraft.world.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return ids.contains(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    @Config(name = "vivid_move-client")
    public static final class Data implements ConfigData {
        public Boolean ikEnabled = true;
        public Boolean cameraSmooth = true;
        public Boolean palHeadCompatibility = false;
        public Boolean ledgeFootPlacement = true;
        public Boolean animateOtherPlayers = true;
        public Boolean itemAnimationScaling = true;
        public Boolean enableSimpleAttackAnimation = false;
        public Boolean criticalFreeze = false;
        public Integer criticalFreezeTicks = 2;
        public Boolean elytraLandingAnimation = true;
        public Float landingSpringStrength = 1.7F;
        public Boolean eyesEnabled = false;
        public Boolean eyeEditorOpened = false;
        public EyeTextureReadMode eyeTextureReadMode = EyeTextureReadMode.AVERAGE;
        public Boolean eyePupilOnlyBrightness = true;
        public EyeBrightnessMode eyeBrightnessMode = EyeBrightnessMode.OFF;
        public EyeRegion sclera = new EyeRegion(1, 3, 6, 2);
        public EyeRegion pupil = new EyeRegion(2, 3, 4, 2);
        public Float eyeHorizontal = 0.72F;
        public Float eyeVertical = 0.55F;
        public Integer blinkMinTicks = 45;
        public Integer blinkMaxTicks = 165;
        public Boolean miningFeedback = true;
        public Boolean vehiclePlacement = true;
        public Boolean motionStretch = true;
        public Boolean boatTilt = true;
        public Boolean potShatter = true;
        public Float potShatterStrength = 1.0F;
        public Boolean tripwireTension = true;
        public Float tripwireTensionStrength = 1.0F;
        public Boolean railSwitch = true;
        public Float railSwitchStrength = 1.0F;
        public Boolean copperFlash = true;
        public Float copperFlashStrength = 1.0F;
        public Boolean chestJoin = true;
        public Float chestJoinStrength = 1.0F;
        public Boolean dropPose = true;
        public Float dropPoseStrength = 1.0F;
        public Boolean concreteCuring = true;
        public Float concreteCuringStrength = 1.0F;
        public Boolean anvilCracks = true;
        public Float anvilCracksStrength = 1.0F;
        public Boolean vehicleImpact = true;
        public Float vehicleImpactStrength = 1.0F;
        public Boolean minecartEffects = true;
        public Boolean teleportEffects = true;
        public Boolean ridingTeleportEffects = true;
        public Boolean mobTeleportEffects = true;
        public Boolean hitFeedback = true;
        public Boolean landingCamera = true;
        public Float landingCameraStrength = 1.0F;
        public Boolean waterLandingCamera = true;
        public Float waterLandingCameraStrength = 1.0F;
        public Integer landingCameraHeight = 3;
        public Boolean hitCameraTilt = true;
        public Boolean impactWave = true;
        public Boolean elytraSpeedFov = true;
        public Boolean fishingLineToRod = false;
        public Boolean projectileRenderDelay = true;
        public Boolean directionalDeathTilt = true;
        public Integer idleMinimumSeconds = 15;
        public Integer idleMaximumSeconds = 35;
        public Boolean crouchTransition = true;
        public Integer crouchTransitionTicks = 5;
        public Integer animationFadeInExtraTicks = 1;
        public Integer animationFadeOutExtraTicks = 1;
        public Boolean runInertia = true;
        public Float runInertiaStrength = 0.6F;
        public Boolean runningTilt = true;
        public Float runningTiltMaxDegrees = 10.0F;
        public Boolean walkInertia = true;
        public Float walkInertiaStrength = 0.45F;
        public Boolean runJumpOptimization = true;
        public Integer runJumpWindowTicks = 12;
        public Float runJumpPlaybackSpeed = 0.25F;
        public Float runJumpLegSpreadDegrees = 10.0F;
        public RunStyle runStyle = RunStyle.STYLE_1;
        public Float miningFeedbackStrength = 1.0F;
        public Float vehiclePlacementStrength = 1.0F;
        public Float motionStretchStrength = 1.0F;
        public Float boatTiltStrength = 1.0F;
        public Float minecartEffectsStrength = 1.0F;
        public Float teleportEffectsStrength = 1.0F;
        public Float playerTeleportMinimumDistance = 0.5F;
        public Float hitFeedbackStrength = 1.0F;
        public Float knockbackFeedbackStrength = 1.0F;
        public Float hitCameraTiltStrength = 1.5F;
        public Float impactWaveStrength = 1.0F;
        public Float elytraSpeedFovStrength = 1.0F;
        public Boolean swordTrailTransitionDisable = false;
        public Boolean swordTrail = true;
        public Boolean firstPersonWeaponTrail = false;
        public Float swordTrailStrength = 1.0F;
        public Boolean swordTrailEmissive = false;
        public TrailSpace swordTrailSpace = TrailSpace.WORLD;
        public Boolean bloodVisuals = false;
        public Boolean bodyBlood = true;
        public Boolean armorBlood = true;
        public Boolean entityBlood = true;
        public Boolean itemBlood = true;
        public Boolean armorBreaking = true;
        public Float bodyBloodStrength = 1.0F;
        public Float armorBloodStrength = 1.0F;
        public Float entityBloodStrength = 1.0F;
        public Float itemBloodStrength = 1.0F;
        public Float armorBreakingStrength = 1.0F;
        public List<String> disableFullBodyItems = new ArrayList<>();
        public List<String> disableHeadAndHandsItems = new ArrayList<>();
    }
}
