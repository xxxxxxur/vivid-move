package com.vividmove.fabric;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.nio.file.Files;
import java.nio.file.Path;

/** Runs with real config, PAL bones and pose matrices in an isolated Gradle working directory. */
public final class ItemAnimationConfigTest {
    private static int checks;
    private static final Path CONFIG = Path.of("config", "vivid_move-client.json");

    public static void main(String[] args) throws Exception {
        initializeLoaderConfigDirectory();
        if (args.length > 0 && args[0].equals("shutdown-save")) {
            VividMoveClientConfig.load();
            var field = VividMoveClientConfig.class.getDeclaredField("swordTrailStrength");
            field.setAccessible(true);
            field.setFloat(null, 1.73F);
            return; // The registered shutdown hook must persist this applied value.
        }
        check(VividMoveClientConfig.itemAnimationScaling(), "new installs retain animated item scaling");
        Files.createDirectories(CONFIG.getParent());
        Files.writeString(CONFIG, "{\"ikEnabled\":true}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.itemAnimationScaling(), "legacy configs missing the option retain scaling");
        check(VividMoveClientConfig.elytraLandingAnimation(),
                "legacy configs enable Elytra landing animation by default");
        check(!VividMoveClientConfig.firstPersonWeaponTrail(),
                "legacy configs keep first-person weapon trails disabled by default");
        check(VividMoveClientConfig.eyeTextureReadMode() == VividMoveClientConfig.EyeTextureReadMode.AVERAGE,
                "legacy configs use the previous region-average eye texture reader");

        check(!VividMoveClientConfig.palHeadCompatibility(), "legacy configs preserve the original head path");
        Files.writeString(CONFIG, "{\"palHeadCompatibility\":true}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.palHeadCompatibility(), "PAL head compatibility can be enabled");
        var headSave = VividMoveClientConfig.class.getDeclaredMethod("save");
        headSave.setAccessible(true);
        headSave.invoke(null);
        check(JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject()
                .get("palHeadCompatibility").getAsBoolean(), "PAL head compatibility persists");
        Files.writeString(CONFIG, "{\"palHeadCompatibility\":false}");
        VividMoveClientConfig.load();
        check(!VividMoveClientConfig.palHeadCompatibility(), "PAL head compatibility can be disabled");

        var item = new PlayerAnimBone("item");
        item.position.set(4, -8, 12);
        item.rotation.set(0.2F, -0.4F, 0.6F);
        item.scale.set(2, 0.5F, 1.5F);
        PoseStack base = basePose();
        PoseStack expectedUnscaled = basePose();
        expectedUnscaled.translate(-0.25F, -0.75F, -0.5F);
        expectedUnscaled.mulPose(Axis.ZP.rotation(0.4F));
        expectedUnscaled.mulPose(Axis.YP.rotation(-0.6F));
        expectedUnscaled.mulPose(Axis.XP.rotation(-0.2F));

        loadSetting(false);
        check(!VividMoveClientConfig.itemAnimationScaling(), "false is loaded from client config");
        PoseStack disabled = basePose();
        ItemAnimationTransform.apply(disabled, item, VividMoveClientConfig.itemAnimationScaling());
        check(disabled.last().pose().equals(expectedUnscaled.last().pose(), 0.00001F),
                "disabled scaling preserves authored position and rotation");
        check(Math.abs(disabled.last().pose().determinant() - base.last().pose().determinant()) < 0.00001F,
                "disabled scaling preserves incoming vanilla/model size");
        check(item.scale.x() == 2 && item.scale.y() == 0.5F && item.scale.z() == 1.5F,
                "rendering does not mutate the shared animation bone");
        var save = VividMoveClientConfig.class.getDeclaredMethod("save");
        save.setAccessible(true);
        save.invoke(null);
        check(!JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject()
                        .get("itemAnimationScaling").getAsBoolean(), "disabled setting persists on save");
        VividMoveClientConfig.load();
        check(!VividMoveClientConfig.itemAnimationScaling(), "saved setting survives reload");

        loadSetting(true);
        PoseStack enabled = basePose();
        ItemAnimationTransform.apply(enabled, item, VividMoveClientConfig.itemAnimationScaling());
        check(enabled.last().pose().equals(new Matrix4f(expectedUnscaled.last().pose()).scale(2, 1.5F, 0.5F), 0.00001F),
                "enabling applies scale on the mapped rotation axes without restarting the animation");
        save.invoke(null);
        check(JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject()
                        .get("itemAnimationScaling").getAsBoolean(), "enabled setting persists on save");

        item.scale.set(0, 0, 0);
        PoseStack hidden = basePose();
        ItemAnimationTransform.apply(hidden, item, true);
        check(hidden.last().pose().determinant() == 0, "enabled zero-scale keyframes retain authored hiding");
        PoseStack visible = basePose();
        ItemAnimationTransform.apply(visible, item, false);
        check(visible.last().pose().equals(expectedUnscaled.last().pose(), 0.00001F),
                "disabled zero-scale keyframes keep normal size and the animated pose");
        verifyScaleAxes();
        verifyHitPivots();
        verifyWalkingInertiaConfig();
        verifyEyeBrightness();
        verifyGroundCadence();
        verifySupportFoot();
        verifyAimingFrame();
        verifyActionTransfer();
        verifyWeightTransfer();
        verifyBrakingContacts();
        verifyClipCycle();
        verifyLadderLook();
        verifyMovementInertiaStatesAndUpperBodyFollow();
        verifyLandingSpringConfig();
        verifyLandingCamera();
        verifyAttackContact();
        verifySimpleAttackConfig();
        verifyAnimationFadeInAndBloodConfig();
        verifyPackOwnedBloodAndLandingRules();
        verifyAnimationFadeOutConfig();
        verifySwordTrailConfig();
        verifyClothConfigPersistence(args.length == 0 || !args[0].equals("neoforge"));
        verifyConfigSchemaRepair();
        verifyShutdownConfigFlush();
        verifyEyeTextureReading();
        verifySwordTrailSubmission();
        verifySwordTrailPixelsAndReload();
        verifyTridentTextureColor();
        verifyItemRunReplacement();
        float runLength = 0.5833F * 20.0F;
        for (float tick : new float[]{0.0F, 1.0F, 5.79F, runLength + 2.0F}) {
            check(Math.abs(VividMoveAnimations.runJumpStartTick(tick, runLength) - 5.8F) < 0.0001F,
                    "first-half running takeoff advances to 0.29 seconds, including looped clocks");
        }
        for (float tick : new float[]{5.8F, 7.0F, 11.59F, runLength + 7.0F}) {
            check(Math.abs(VividMoveAnimations.runJumpStartTick(tick, runLength) - 11.6F) < 0.0001F,
                    "second-half running takeoff advances to 0.58 seconds");
        }
        check(VividMoveAnimations.runJumpStartTick(11.62F, runLength) == 11.62F,
                "authored loop tail does not rewind at takeoff");
        check(VividMoveAnimations.runJumpStartTick(2.0F, 0.0F) == 2.0F,
                "missing animation duration leaves the clock untouched");
        check(Math.abs(VividMoveAnimations.runJumpLegSpreadMultiplier(0.0D) - 1.5F) < .0001F,
                "run-jump leg spread peaks at 1.5 times the setting at the apex");
        for (double speed : new double[]{.01D, .1D, .21D, .42D, 1.0D}) {
            float multiplier = VividMoveAnimations.runJumpLegSpreadMultiplier(speed);
            check(multiplier >= .3999F && multiplier <= 1.5F,
                    "vertical-speed leg spread remains within configured multiplier bounds");
            check(multiplier == VividMoveAnimations.runJumpLegSpreadMultiplier(-speed),
                    "leg spread responds equally to ascent and descent");
        }
        check(Math.abs(VividMoveAnimations.runJumpLegSpreadMultiplier(.42D) - .4F) < .0001F,
                "full launch speed reduces leg spread to 0.4 times the setting");
        check(VividMoveAnimations.runJumpLegSpreadMultiplier(.01D)
                        > VividMoveAnimations.runJumpLegSpreadMultiplier(.21D),
                "leg spread grows as vertical speed approaches the apex");
        var movementStateClass = Class.forName("com.vividmove.fabric.VividMoveAnimations$MovementState");
        var stateConstructor = movementStateClass.getDeclaredConstructor();
        stateConstructor.setAccessible(true);
        var springState = stateConstructor.newInstance();
        var amplitude = movementStateClass.getDeclaredField("landingAmplitude");
        var springTicks = movementStateClass.getDeclaredField("landingTicks");
        amplitude.setAccessible(true);
        springTicks.setAccessible(true);
        amplitude.setFloat(springState, 3.0F);
        springTicks.setInt(springState, 5);
        var cancelSpring = VividMoveAnimations.class.getDeclaredMethod("cancelLandingSpring", movementStateClass);
        cancelSpring.setAccessible(true);
        cancelSpring.invoke(null, springState);
        check(amplitude.getFloat(springState) == 0.0F && springTicks.getInt(springState) > 8,
                "jumping clears the previous landing spring and expires its envelope");
        check(VividMoveAnimations.runJumpAdvanceSpeed(5.8F, .01F) == 1.5F,
                "stride advance overrides the 1 percent airborne setting with 1.5x playback");
        check(VividMoveAnimations.runJumpAdvanceSpeed(.3F, .01F) == .3F,
                "last stride advance step reaches the endpoint without overshoot");
        check(VividMoveAnimations.runJumpAdvanceSpeed(0.0F, .01F) == .01F,
                "reaching the stride endpoint restores the airborne speed");
        float remainingStride = 5.8F;
        int advanceSteps = 0;
        while (remainingStride > .0001F) {
            float step = VividMoveAnimations.runJumpAdvanceSpeed(remainingStride, .01F);
            check(step > 0.0F && step <= 1.5F && step <= remainingStride,
                    "every stride advance step plays forward continuously within 1.5x speed");
            remainingStride = Math.max(0.0F, remainingStride - step);
            advanceSteps++;
        }
        check(advanceSteps == 4, "a full half stride advances across four ticks, without a clock jump");
        verifyRunJumpOverlay();
        verifyLedgeFeet();
        verifyStepTiming();
        verifyTerrainAndJumpTransitions();
        verifyWorldMotion();
        verifyWorldDetails();
        verifyCameraSmooth();
        verifyUppercutBlend();
        verifyParCoolBlend();
        System.out.println("PASS: " + checks + " item animation config/transform assertions");
    }

    private static void verifyMovementInertiaStatesAndUpperBodyFollow() throws Exception {
        check(VividMoveAnimations.movementInertiaAllowed(false, false, true, false, false),
                "ground movement allows inertia");
        check(VividMoveAnimations.movementInertiaAllowed(false, false, false, true, false),
                "actual swimming allows water inertia");
        check(!VividMoveAnimations.movementInertiaAllowed(false, false, false, false, false),
                "jumping blends movement inertia out");
        check(!VividMoveAnimations.movementInertiaAllowed(true, false, false, false, false),
                "elytra flight blends movement inertia out");
        check(!VividMoveAnimations.movementInertiaAllowed(false, true, false, true, true),
                "creative flight never inherits in-water inertia");
        check(Math.abs(VividMoveAnimations.upperBodyPitchDegrees(30.0F) - 3.6F) < .0001F
                        && VividMoveAnimations.upperBodyPitchDegrees(90.0F) == 8.0F
                        && VividMoveAnimations.upperBodyPitchDegrees(-90.0F) == -6.0F,
                "upper-body look pitch stays subtle and bounded");
        check(Math.abs(VividMoveAnimations.upperBodyYawDegrees(40.0F, 0.0F, 2.0F) - 6.8F) < .0001F
                        && VividMoveAnimations.upperBodyYawDegrees(85.0F, 40.0F, 4.0F) == 45.0F,
                "upper-body yaw follows the view and bounded idle turn");
        var transferExtra = VividMoveAnimations.class
                .getDeclaredField("MOVEMENT_TRANSFER_EXTRA_TICKS");
        transferExtra.setAccessible(true);
        check(transferExtra.getInt(null) == 1,
                "every movement animation transfer gains exactly one tick");
    }

    private static void initializeLoaderConfigDirectory() throws Exception {
        Path gameDirectory = Path.of("").toAbsolutePath();
        try {
            Class<?> loaderClass = Class.forName("net.fabricmc.loader.impl.FabricLoaderImpl");
            Object loader = loaderClass.getField("INSTANCE").get(null);
            var setGameDirectory = loaderClass.getDeclaredMethod("setGameDir", Path.class);
            setGameDirectory.setAccessible(true);
            setGameDirectory.invoke(loader, gameDirectory);
        } catch (ClassNotFoundException ignored) {
            Class<?> pathsClass = Class.forName("net.neoforged.fml.loading.FMLPaths");
            pathsClass.getMethod("loadAbsolutePaths", Path.class).invoke(null, gameDirectory);
        }
    }

    private static void verifyParCoolBlend() {
        float weight = 1.0F;
        float first = VividMoveAnimations.parCoolBlendWeightStep(weight, true);
        check(first > 0.0F && first < weight,
                "ParCool activation begins a partial blend instead of cutting Vivid Move instantly");
        weight = first;
        for (int tick = 1; tick < 8; tick++) {
            weight = VividMoveAnimations.parCoolBlendWeightStep(weight, true);
        }
        check(Math.abs(weight) < 0.00001F,
                "ParCool completely owns the pose after the eight-tick blend out");
        for (int tick = 0; tick < 6; tick++) {
            weight = VividMoveAnimations.parCoolBlendWeightStep(weight, false);
        }
        check(Math.abs(weight - 1.0F) < 0.00001F,
                "Vivid Move blends back in after ParCool releases the pose");
    }

    private static void verifyHitPivots() {
        // Small mobs, several slime sizes, babies, and tall mobs share the renderer transform.
        for (float height : new float[]{.3F, .52F, 1.04F, 1.8F, 2.08F, 4F}) {
            for (float scale : new float[]{.5F, 1F, 2F, 4F}) {
                PoseStack poses = new PoseStack();
                poses.translate(3, 4, 5);
                poses.mulPose(Axis.YP.rotationDegrees(37));
                poses.scale(-scale, -scale, scale);
                poses.translate(0, -1.501F, 0);
                float pivotY = HitReactionTransform.bodyPivotY(poses, height);
                var center = poses.last().pose().transformPosition(new Vector3f(0, pivotY, 0));
                check(Math.abs(center.y - (4 + height / 2)) < .00001F,
                        "hit pivot follows the actual body center, including renderer scale");
                HitReactionTransform.rotate(poses, pivotY, 32, -46, 24);
                check(poses.last().pose().transformPosition(new Vector3f(0, pivotY, 0)).equals(center, .00001F),
                        "slime/silverfish-sized bodies rotate in place instead of orbiting the model origin");
                var feet = poses.last().pose().transformPosition(new Vector3f(0, HitReactionTransform.FEET_Y, 0));
                HitReactionTransform.squash(poses, 1.4F, .54F);
                check(poses.last().pose().transformPosition(new Vector3f(0, HitReactionTransform.FEET_Y, 0)).equals(feet, .00001F),
                        "squash stays anchored at the feet for every model size");
            }
        }
        var root = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        record RootOnly(net.minecraft.client.model.geom.ModelPart root) {}
        record Chest(net.minecraft.client.model.geom.ModelPart body) {}
        check(!ModelPartRoleResolver.resolve(new RootOnly(root)).hasDetail(),
                "a structural model root must not be classified as a chest bone");
        check(ModelPartRoleResolver.resolve(new Chest(root)).body() == root,
                "real chest parts retain their bone feedback");
    }

    private static void verifyEyeBrightness() throws Exception {
        var save = VividMoveClientConfig.class.getDeclaredMethod("save");
        save.setAccessible(true);
        Files.writeString(CONFIG, "{}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.eyeBrightnessMode() == VividMoveClientConfig.EyeBrightnessMode.OFF,
                "legacy configs keep eye brightness disabled");
        for (var mode : VividMoveClientConfig.EyeBrightnessMode.values()) {
            Files.writeString(CONFIG, "{\"eyeBrightnessMode\":\"" + mode.name() + "\"}");
            VividMoveClientConfig.load();
            check(VividMoveClientConfig.eyeBrightnessMode() == mode, "eye brightness mode loads");
            save.invoke(null);
            check(JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject()
                    .get("eyeBrightnessMode").getAsString().equals(mode.name()), "eye brightness mode saves");
            VividMoveClientConfig.load();
            check(VividMoveClientConfig.eyeBrightnessMode() == mode, "eye brightness mode survives reload");
        }
        Files.writeString(CONFIG, "{\"eyeBrightnessMode\":null}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.eyeBrightnessMode() == VividMoveClientConfig.EyeBrightnessMode.OFF,
                "null brightness setting safely defaults to off");
        for (boolean beneficial : new boolean[]{false, true}) {
            check(!EyeBrightness.enabled(VividMoveClientConfig.EyeBrightnessMode.OFF, beneficial),
                    "off never enables emissive eyes");
            check(EyeBrightness.enabled(VividMoveClientConfig.EyeBrightnessMode.ALWAYS, beneficial),
                    "always does not require an effect");
            check(EyeBrightness.enabled(VividMoveClientConfig.EyeBrightnessMode.POSITIVE_EFFECTS, beneficial)
                    == beneficial, "positive mode requires a beneficial effect");
        }
        var brightness = new EyeBrightness();
        int sceneLight = 32 | (112 << 16);
        int fullBright = 240 | (240 << 16);
        check(brightness.light(sceneLight, 0.5F) == sceneLight, "disabled preserves exact scene light");
        brightness.tick(true);
        check(brightness.light(sceneLight, 0) == sceneLight, "fade starts continuously");
        check(brightness.light(sceneLight, 0.5F) > sceneLight
                && brightness.light(sceneLight, 0.5F) < brightness.light(sceneLight, 1),
                "fade interpolates between render frames");
        for (int i = 1; i < 5; i++) brightness.tick(true);
        check(brightness.light(sceneLight, 1) == (136 | (176 << 16)),
                "half fade interpolates block and sky channels independently");
        int beforeReverse = brightness.light(sceneLight, 1);
        brightness.tick(false);
        check(brightness.light(sceneLight, 0) == beforeReverse
                && brightness.light(sceneLight, 1) < beforeReverse, "mid-fade removal reverses continuously");
        for (int i = 0; i < 10; i++) brightness.tick(true);
        check(brightness.light(sceneLight, 1) == fullBright, "fade reaches fully emissive light");
        check(brightness.light(fullBright, 1) == fullBright, "bright scenes never overbrighten");
        for (int i = 0; i < 10; i++) brightness.tick(false);
        check(brightness.light(sceneLight, 1) == sceneLight, "effect expiry restores scene light in half a second");
    }

    private static void verifyGroundCadence() throws Exception {
        var playback = VividMoveAnimations.class.getDeclaredMethod("movementPlaybackSpeed",
                double.class, net.minecraft.resources.Identifier.class, boolean.class);
        playback.setAccessible(true);
        for (String name : new String[]{"WALK", "WALK_BACK", "WALK_LEFT", "WALK_RIGHT", "RUN", "RUN_2", "IDLE"}) {
            var field = VividMoveAnimations.class.getDeclaredField(name);
            field.setAccessible(true);
            var animation = field.get(null);
            boolean walking = name.startsWith("WALK");
            float normal = switch (name) {
                case "RUN", "RUN_2" -> 0.28F;
                case "WALK_BACK" -> 0.135F;
                case "WALK_LEFT", "WALK_RIGHT" -> 0.14F;
                default -> 0.15F;
            };
            for (double speed : new double[]{0, 0.04, 0.12, 0.156, 0.24, 0.3, 0.6}) {
                float ratio = (float) speed / normal;
                float expected = name.equals("IDLE") ? 1.0F : Math.min(2.5F, ratio);
                float ordinary = (float) playback.invoke(null, speed, animation, false);
                float ice = (float) playback.invoke(null, speed, animation, true);
                check(ordinary == expected, name + " matches measured displacement at " + speed);
                check(ice == (walking ? Math.min(expected, 1.0F) : expected),
                        name + " only walking is capped on ice at " + speed);
            }
        }
    }

    private static void verifyClipCycle() {
        var cycle = new ClipCycle();
        for (int length : new int[]{10, 11}) {
            cycle.start(length, 0);
            for (int tick = 0; tick < 20 * length; tick++) {
                cycle.advance(1);
                check(cycle.crossesTick(3) == (tick % length == 3),
                        "every mining contact follows its own loop, including off-camera");
            }
            check(cycle.remainingTicks() == 0, "finishing a stroke at the loop seam adds no extra stroke");
        }
        cycle.start(16, 0.0625F);
        cycle.travel(-0.125F);
        check(cycle.sample(0.5F) == 0 && cycle.sample(1) == 15, "descending wraps continuously");
        cycle.travel(0);
        check(cycle.sample(0) == 15 && cycle.sample(1) == 15, "hanging freezes both grips");
        cycle.travel(0.125F);
        check(cycle.sample(1) == 1, "returning up the ladder restores the same pose");
    }

    private static void verifyLadderLook() {
        var torso = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        var left = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        var right = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        VividMoveAnimations.applyLadderLook(torso, left, right, -75, 0, true);
        check(torso.yRot < 0 && left.z > 0 && right.z < 0, "left glance opens the left shoulder");
        float open = left.z;
        left.z = right.z = torso.yRot = 0;
        VividMoveAnimations.applyLadderLook(torso, left, right, 75, 0, true);
        check(torso.yRot > 0 && right.z == open && left.z < 0, "right glance mirrors the support arm");
        float brace = left.z;
        VividMoveAnimations.applyLadderLook(torso, left, right, -75, 55, false);
        check(torso.xRot > 0 && left.z == brace && right.z == open, "item use retains both arm poses");
    }

    private static Block testBlock(String id) {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.withDefaultNamespace(id)).orElseThrow();
    }

    private static void verifyWorldDetails() {
        var front = Direction.SOUTH;
        check(PotShatter.delay(front, front) == 0
                        && PotShatter.delay(front, Direction.EAST) < PotShatter.delay(front, Direction.NORTH),
                "the hit panel leaves before its neighbors and the far side");
        check(PotShatter.pattern(Identifier.withDefaultNamespace("arms_up_pottery_sherd")).getPath()
                        .endsWith("/arms_up_pottery_pattern.png")
                        && PotShatter.pattern(Identifier.withDefaultNamespace("brick")).getPath()
                        .endsWith("/decorated_pot_side.png"),
                "pattern and blank panels use their own textures");

        var snap = WireAndRailMotion.Pulse.SNAP;
        var shears = WireAndRailMotion.Pulse.SHEARS;
        check(WireAndRailMotion.height(snap, -.01, 8) == 0 && WireAndRailMotion.height(snap, 7, 0) == 0,
                "a wire cannot move before arrival or after settling");
        check(WireAndRailMotion.height(snap, 1, 0) > WireAndRailMotion.height(snap, 1, 9)
                        && WireAndRailMotion.height(snap, 1, 0) > WireAndRailMotion.height(shears, 1, 0)
                        && WireAndRailMotion.height(WireAndRailMotion.Pulse.PRESS, 1, 0) < 0,
                "snap attenuates with distance, shearing is softer and contact pushes down");

        var left = RailShape.NORTH_WEST;
        var right = RailShape.NORTH_EAST;
        RailTurn turn = RailTurn.create(left, right, 0, null, 1);
        RailTurn reverse = RailTurn.create(right, left, 3, turn, 1);
        check(turn != null && reverse != null && turn.bendAt(3, 1) == reverse.bendAt(3, 1),
                "fast switching retains the visible angle");
        check(RailTurn.create(left, RailShape.ASCENDING_NORTH, 0, null, 1) == null
                        && RailTurn.create(left, RailShape.SOUTH_EAST, 0, null, 1) == null,
                "a slope or disconnected corner has no shared switch pivot");
        Vec3 forward = new Vec3(0, 0, 1);
        Vec3 lateral = new Vec3(-1, 0, 0);
        for (int frame = 0; frame <= 70; frame++) {
            float bend = turn.bendAt(frame / 10F, 1);
            Vec3 pivot = RailTurn.point(Vec3.ZERO, forward, lateral, bend, 0, 0, 0);
            check(pivot.lengthSqr() < 1e-12, "the approach remains stationary");
            Vec3 a = RailTurn.point(Vec3.ZERO, forward, lateral, bend, .7, -.3125, .01);
            Vec3 b = RailTurn.point(Vec3.ZERO, forward, lateral, bend, .7, .3125, .01);
            check(Math.abs(a.distanceTo(b) - .625) < .00001, "gauge stays fixed during recoil");
        }
        Vec3 end = RailTurn.point(Vec3.ZERO, forward, lateral, turn.bendAt(7, 1), 1, 0, 0);
        check(end.distanceTo(new Vec3(.5, 0, .5)) < .00001, "turn lands on the exact eastern rail");

        var origin = new Vec3(.5, 1, .5);
        check(CopperFlash.arrival(origin, new Vector3f(.5F, 1, .5F), 3) == 0
                        && CopperFlash.arrival(origin, new Vector3f(.5F, 0, .5F), 3) > .45F,
                "deoxidation propagates away from the strike");
        var step = java.util.List.of(new AABB(0, 0, 0, 1, .5, 1), new AABB(0, .5, 0, 1, 1, .5));
        int visible = 0;
        int inner = 0;
        for (var surface : CopperFlash.surfaces(step, origin, 3)) {
            for (byte pixel : surface.arrival()) {
                if (pixel == 0) continue;
                visible++;
                if (surface.depth() > 0) inner++;
            }
        }
        check(visible == 5 * 256 + 128 && inner == 256,
                "stair masks retain both internal faces and omit the missing top half");
    }


    private static void verifyWorldMotion() throws Exception {
        var left = new WorldMotionClient.Join(net.minecraft.world.level.block.state.properties.ChestType.LEFT, 7.5F, 0);
        var right = new WorldMotionClient.Join(net.minecraft.world.level.block.state.properties.ChestType.RIGHT, -7.5F, 0);
        var split = new WorldMotionClient.Join(net.minecraft.world.level.block.state.properties.ChestType.SINGLE, -7.5F, 0);
        for (int frame = 0; frame <= 70; frame++) {
            float t = frame / 10F;
            check(left.offset(t) >= 0 && left.offset(t) == -right.offset(t),
                    "double chest locks stay on opposite sides of the seam");
        }
        check(split.offset(0) == -7.5F && split.offset(5.6F) > 0 && split.offset(7) == 0,
                "separated catch travels from the seam and settles at center");

        int west = 1 << net.minecraft.core.Direction.WEST.ordinal();
        int top = 1 << net.minecraft.core.Direction.UP.ordinal();
        check(BlockSurfaceMotion.distanceToWater(west, .25F, .9F, .8F) == .25F
                        && BlockSurfaceMotion.distanceToWater(west | top, .25F, .9F, .8F) < .11F,
                "curing starts from the closest wetted face");
        for (var face : net.minecraft.core.Direction.values()) {
            var north = net.minecraft.core.Direction.NORTH;
            Vector3f a = BlockSurfaceRenderer.coordinates(new Vector3f(), face, north, 0, 0, 0);
            Vector3f b = BlockSurfaceRenderer.coordinates(new Vector3f(), face, north, 0, 1, 0);
            Vector3f c = BlockSurfaceRenderer.coordinates(new Vector3f(), face, north, 1, 1, 0);
            Vector3f normal = b.sub(a).cross(c.sub(a));
            check(normal.dot(face.getStepX(), face.getStepY(), face.getStepZ()) > .9999F,
                    "surface winding is visible from outside " + face);
        }
        check(BlockSurfaceRenderer.fractureTime(.5F, .5F) < BlockSurfaceRenderer.fractureTime(.45F, .27F)
                        && BlockSurfaceRenderer.fractureTime(.45F, .27F) < BlockSurfaceRenderer.fractureTime(.22F, .03F),
                "anvil reveals its crack texture outward from the impact");
        var source = new org.joml.Quaternionf().rotateXYZ(.27F, -.11F, 1.53F);
        org.joml.Quaternionf last = null;
        for (int i = 0; i <= 80; i++) {
            float elapsed = i * .1F;
            float spin = 2.89F + elapsed / 20;
            float weight = 1 - WorldMotionClient.settle(elapsed / 8);
            var pose = DropPoseClient.rotationOffset(source, spin, elapsed, weight).rotateY(spin);
            if (i == 0) check(Math.abs(pose.dot(source)) > .99999F, "drop starts at the source rotation");
            if (last != null) check(Math.abs(pose.dot(last)) > .997F, "spin crossing 180 degrees retains winding");
            if (i == 80) check(Math.abs(pose.dot(new org.joml.Quaternionf().rotationY(spin))) > .99999F,
                    "inherited pose returns precisely to vanilla spin");
            last = pose;
        }
        PoseStack dropped = new PoseStack();
        var inherited = new DropPoseClient.Pose(new net.minecraft.world.phys.Vec3(1, 2, 3), source, 4, 1);
        inherited.apply(dropped, .14F, .1875F);
        var center = dropped.last().pose().transformPosition(new Vector3f(0, .1875F, 0));
        check(center.equals(new Vector3f(1, 2, 3), .00001F),
                "scaled and rotated drops cancel both model translation and vanilla hover at handoff");
        check(VehicleImpact.contactStrength(-.5) == 0 && VehicleImpact.contactStrength(.02) == 0
                        && VehicleImpact.contactStrength(.3) > VehicleImpact.contactStrength(.1)
                        && VehicleImpact.contactStrength(2) == 1,
                "only closing contacts drive bounded collision impulses");

        String[] settings = {"potShatter", "tripwireTension", "railSwitch", "copperFlash",
                "chestJoin", "dropPose", "concreteCuring", "anvilCracks", "vehicleImpact"};
        for (String key : settings) {
            var strength = VividMoveClientConfig.class.getMethod(key + "Strength");
            var config = new com.google.gson.JsonObject();
            config.addProperty(key, false);
            config.addProperty(key + "Strength", 1.75F);
            Files.writeString(CONFIG, config.toString());
            VividMoveClientConfig.load();
            check((float) strength.invoke(null) == 0, "disabled effect is quiet: " + key);
            var save = VividMoveClientConfig.class.getDeclaredMethod("save");
            save.setAccessible(true);
            save.invoke(null);
            var saved = JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject();
            check(!saved.get(key).getAsBoolean() && saved.get(key + "Strength").getAsFloat() == 1.75F,
                    "disabled effect keeps its configured strength: " + key);
            config.addProperty(key, true);
            Files.writeString(CONFIG, config.toString());
            VividMoveClientConfig.load();
            check((float) strength.invoke(null) == 1.75F, "restored strength: " + key);
        }
        Files.writeString(CONFIG, "{}");
        VividMoveClientConfig.load();
    }

    private static void verifyAimingFrame() {
        PoseStack poses = new PoseStack();
        poses.mulPose(Axis.XP.rotationDegrees(26));
        var frame = new GroundFooting.Frame(poses, 0, 0);
        var model = new Matrix4f().rotateY(1.1F).scale(-.9375F, -.9375F, .9375F)
                .rotateXYZ(.31F, -.29F, .22F);
        poses.last().pose().mul(model);
        frame.finish(poses);
        for (int yaw : new int[]{-181, -90, -32, 0, 32, 90, 179, 181}) {
            for (int pitch : new int[]{-90, -65, -15, 0, 15, 65, 90}) {
                Vector3f arrow = new Vector3f(0, 0, -1).rotate(frame.aim(yaw, pitch));
                model.transformDirection(arrow).normalize();
                double h = Math.toRadians(yaw);
                double v = Math.toRadians(pitch);
                var expected = new Vector3f((float) (-Math.sin(h) * Math.cos(v)), (float) -Math.sin(v),
                        (float) (Math.cos(h) * Math.cos(v)));
                check(arrow.distance(expected) < .00001F, "bow follows view through model yaw, bank and vertical aim");
            }
        }
        var arm = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        arm.x = -5;
        arm.y = 2;
        var point = model.transformPosition(new Vector3f(arm.x / 16 + .3F, arm.y / 16 + .6F, -2));
        var aim = frame.reach(arm, new net.minecraft.world.phys.Vec3(point.x, point.y, point.z));
        check(new Vector3f(0, 0, -1).rotate(aim).distance(new Vector3f(.3F, .6F, -2).normalize()) < .00001F,
                "block interaction points from the selected shoulder to the clicked face");
        for (int i = 0; i <= 100; i++) {
            float phase = i / 200F;
            check(SimulatedLegIkClient.swingWeight(phase) == 0, "terrain preview never lifts the support leg");
        }
        check(SimulatedLegIkClient.swingWeight(.78F) == 1 && SimulatedLegIkClient.swingWeight(1) == 0,
                "terrain clearance settles before foot contact");
    }

    private static void verifyActionTransfer() {
        var motion = new UpperBodyMotion();
        var body = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        var left = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        var right = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        right.xRot = .2F;
        motion.apply(body, left, right, "mine", 0, 2);
        right.xRot = .3F;
        motion.apply(body, left, right, "mine", .25, 2);
        right.xRot = -.1F;
        motion.apply(body, left, right, "shield", .35, 2);
        float carried = right.xRot;
        check(carried > .3F && carried < .35F, "a changed action briefly inherits outgoing angular velocity");
        right.xRot = -.1F;
        motion.apply(body, left, right, "shield", .35, 2);
        check(Math.abs(right.xRot - carried) < .00001F, "deferred rendering cannot integrate twice");
        right.xRot = -.1F;
        motion.apply(body, left, right, "shield", 1.5, 2);
        right.xRot = -.1F;
        motion.apply(body, left, right, "shield", 2.25, 2);
        check(Math.abs(right.xRot + .1F) < .00001F, "the authored target regains full control");
    }

    private static void verifySupportFoot() {
        var footing = new GroundFooting();
        var left = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        var right = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        left.x = 2;
        left.y = 12;
        PoseStack poses = new PoseStack();
        var initial = new GroundFooting.Frame(poses, 10000000, 0);
        poses.scale(-1, -1, 1);
        initial.finish(poses);
        footing.apply(initial, 0, left, right, 1, 0);

        // A moving camera and root yaw must not alter the same world-space anchor.
        poses = new PoseStack();
        poses.translate(5, -2, 7);
        poses.mulPose(Axis.XP.rotationDegrees(25));
        var moved = new GroundFooting.Frame(poses, 10000000.125, 0.08);
        poses.scale(-1, -1, 1);
        poses.mulPose(Axis.YP.rotationDegrees(18));
        moved.finish(poses);
        footing.apply(moved, 0.5, left, right, 1, 0);
        Vector3f leg = new Vector3f(0, 0.75F, 0).rotate(
                new org.joml.Quaternionf().rotateZYX(left.zRot, left.yRot, left.xRot));
        check(Math.abs(leg.length() - 0.75F) < 0.00001F && left.x == 2 && left.y == 12,
                "planting only rotates a rigid leg about its original hip");
        Vector3f sole = leg.add(0.125F, 0.75F, 0).rotateY((float) Math.toRadians(18));
        check(Math.abs(0.125F - sole.x + 0.125F) < 0.00001F && Math.abs(0.08F + sole.z) < 0.00001F,
                "support foot stays in world space after translation and torso turn");
        check(right.xRot == 0 && right.zRot == 0, "the swinging leg is untouched");
        SimulatedLegIkClient.resetPose(left, right);
        footing.apply(moved, 1, left, right, 0, 0);
        footing.apply(moved, 1.5, left, right, 1, 0);
        check(left.xRot == 0 && left.zRot == 0, "a new step releases the previous contact");
        footing.stride(moved, 2, left, right, 0.25F, false);
        footing.finishStride(moved, 2.5, left, right, 0.25F);
        check(left.y == 12 && right.y < 0, "braking lifts the free foot first");
        SimulatedLegIkClient.resetPose(left, right);
        footing.finishStride(moved, 3, left, right, 0.68F);
        check(left.y < 12 && Math.abs(right.y) < 0.00001F, "the support leg settles last");
        SimulatedLegIkClient.resetPose(left, right);
        check(GroundFooting.contactWeight(0.25F, false) == 1 && GroundFooting.contactWeight(0.6F, false) == 0
                        && GroundFooting.contactWeight(0, true) == 0, "walking and running release at toe-off");
    }

    private static void verifyWeightTransfer() {
        var motion = new GroundMotion();
        motion.update(true, true, 0, 0);
        motion.update(true, false, 0, 0.17);
        var drive = motion.sample(1, 0, 1);
        check(drive.forward() > 0 && drive.trailingForward() == 0, "a start loads the hips first");
        motion.update(true, false, 0, 0.17);
        var follow = motion.sample(1, 0, 1);
        check(follow.pitch() > drive.pitch() && follow.forward() < drive.forward(),
                "the chest follows after the initial push");
        check(motion.turnDegrees() == 0 && motion.sample(1, 90, 1).side() > 0,
                "a new camera basis reprojects the impulse without banking");
        motion.update(true, false, -0.17, 0);
        check(motion.turnDegrees() > 0, "turning right banks right");
        motion.update(true, false, 0.17, 0);
        check(motion.reversing() && motion.turnDegrees() == 0, "direct reversal does not pick a random banking side");
        motion.update(true, false, 0, 0);
        check(motion.sample(1, 0, 1).side() < 0, "a stop opposes the previous travel");
        motion.update(true, true, 3, -3);
        check(motion.sample(1, 0, 1).pitch() == 0 && motion.turnDegrees() == 0,
                "teleports clear both responses");
        motion.update(true, false, 0, 0);
        check(motion.sample(1, 0, 1).pitch() == 0 && !motion.reversing(),
                "a teleport cannot produce a delayed braking impulse");
        motion.update(false, false, 0, 0);
        check(!motion.active(), "air and traversal release the ground pose");

        var pivot = new IdleTurnAnimation();
        float leftPeak = 0;
        float rightPeak = 0;
        for (int tick = 0; tick < 200; tick++) {
            pivot.advance(0.25F);
            float lift = pivot.lift(0.5F);
            leftPeak = Math.max(leftPeak, lift);
            rightPeak = Math.max(rightPeak, -lift);
        }
        check(leftPeak > 0.36F && rightPeak > 0.36F, "slow turns must clear both contacts in sequence");
        pivot.reset();
        for (int tick = 0; tick < 100; tick++) {
            pivot.advance(tick % 2 == 0 ? 1 : -1);
            check(pivot.lift(0.5F) == 0, "small back-and-forth turns cannot accumulate into a step");
        }

        var body = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        var head = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        var left = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        var right = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        left.x = 5;
        right.x = -5;
        left.y = right.y = 2;
        right.xRot = -1.6F;
        GroundMotion.moveChest(body, head, left, right, follow, 4, 12, true, 0);
        Vector3f waist = new Vector3f(0, 12, 0).rotate(
                new org.joml.Quaternionf().rotateZYX(body.zRot, body.yRot, body.xRot)).add(body.x, body.y, body.z);
        check(waist.distance(0, 12, 0) < 0.0001F, "upper body turns around the waist");
        check(Math.abs(new Vector3f(left.x, left.y, left.z).distance(right.x, right.y, right.z) - 10) < 0.0001F,
                "shoulder sockets stay the same distance apart");
        check(left.yScale == 1 && right.yScale == 1 && head.xRot == 0 && head.yRot == 0,
                "no limb scaling or second head rotation");
    }

    private static void verifyBrakingContacts() {
        for (boolean supportLeft : new boolean[]{false, true}) {
            float phase = GroundFooting.startPhase(true, supportLeft);
            check((phase < 0.5F) == supportLeft && GroundFooting.contactWeight(phase % 0.5F, true) == 1,
                    "the first sprint step begins over the loaded foot");
            var footing = new GroundFooting();
            float early = footing.reversePhase(supportLeft ? 0.10F : 0.60F);
            float late = footing.reversePhase(supportLeft ? 0.40F : 0.90F);
            check((early < 0.5F) == supportLeft && (late < 0.5F) == supportLeft && late < early,
                    "a reversal mirrors stance while retaining the loaded leg");
            var left = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
            var right = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
            left.x = 1.9F;
            right.x = -1.9F;
            left.y = right.y = 12;
            footing.beginStop(supportLeft ? 0.39F : 0.89F, true);
            float beforeTransfer = footing.resumePhase(true, true, 0.25F);
            float afterTransfer = footing.resumePhase(true, true, 0.75F);
            check((beforeTransfer < 0.5F) == supportLeft && beforeTransfer % 0.5F > 0.30F,
                    "an interrupted stop completes the shortened trailing step");
            check((afterTransfer < 0.5F) != supportLeft, "a restart after transfer uses the new contact");
            Vector3f oldContact = null;
            Vector3f newContact = null;
            for (int i = 0; i <= 40; i++) {
                SimulatedLegIkClient.resetPose(left, right);
                float progress = i / 40.0F;
                float x = progress * 0.08F;
                PoseStack poses = new PoseStack();
                var frame = new GroundFooting.Frame(poses, x, 0);
                poses.scale(-0.94F, -1.04F, 0.94F);
                poses.mulPose(Axis.YP.rotationDegrees(progress * 39));
                poses.mulPose(Axis.ZP.rotationDegrees(progress * 4));
                frame.finish(poses);
                if (i == 0) {
                    footing.stride(frame, 0, left, right, phase, false);
                    footing.beginStop(phase, false);
                } else {
                    footing.finishStride(frame, progress * 4, left, right, progress);
                }
                if (progress <= 0.54F) {
                    Vector3f sole = contactPoint(poses, supportLeft ? left : right, x);
                    if (oldContact == null) oldContact = sole;
                    check(sole.distance(oldContact) < 0.00001F, "loaded foot stays fixed through braking");
                }
                if (progress >= 0.46F) {
                    Vector3f sole = contactPoint(poses, supportLeft ? right : left, x);
                    if (newContact == null) newContact = sole;
                    check(sole.distance(newContact) < 0.00001F, "the other foot holds before the old one lifts");
                }
                if (i == 20) {
                    check(left.y == 12 && right.y == 12 && footing.settlingPose(supportLeft, progress) == 0
                            && footing.settlingPose(!supportLeft, progress) == 1, "both feet support the transfer");
                }
            }
            SimulatedLegIkClient.resetPose(left, right);
            // Skip the end of the lift, as can happen when no frames are drawn.
            var poses = new PoseStack();
            var frame = new GroundFooting.Frame(poses, 0, 0);
            poses.scale(1, -1, 1);
            frame.finish(poses);
            footing.reset();
            footing.stride(frame, 0, left, right, phase, false);
            footing.beginStop(phase, false);
            footing.finishStride(frame, 1, left, right, 0.5F);
            SimulatedLegIkClient.resetPose(left, right);
            poses = new PoseStack();
            var settled = new GroundFooting.Frame(poses, 0.12, 0);
            poses.scale(1, -1, 1);
            settled.finish(poses);
            var collected = supportLeft ? left : right;
            Vector3f resting = contactPoint(poses, collected, 0.12F);
            footing.pivot(settled, 2, left, right, 0);
            check(contactPoint(poses, collected, 0.12F).distance(resting) < 0.00001F,
                    "an unrendered release cannot pull the collected foot back");
            SimulatedLegIkClient.resetPose(left, right);
        }
    }

    private static Vector3f contactPoint(PoseStack poses, net.minecraft.client.model.geom.ModelPart leg, float x) {
        var point = new Vector3f(0, 0.75F, 0).rotate(
                new org.joml.Quaternionf().rotateZYX(leg.zRot, leg.yRot, leg.xRot));
        point.add(leg.x / 16, leg.y / 16, leg.z / 16);
        poses.last().pose().transformPosition(point);
        return new Vector3f(x + point.x, 0, point.z);
    }

    private static void verifyWalkingInertiaConfig() throws Exception {
        check(Math.abs(VividMoveClientConfig.walkInertiaStrength() - .45F) < .00001F,
                "fresh and legacy configs without walking strength default to 45 percent");
        Files.writeString(CONFIG, "{\"walkInertiaStrength\":0.3}");
        VividMoveClientConfig.load();
        check(Math.abs(VividMoveClientConfig.walkInertiaStrength() - .3F) < .00001F,
                "an existing customized walking strength is not overwritten by the new default");
        var save = VividMoveClientConfig.class.getDeclaredMethod("save");
        save.setAccessible(true);
        save.invoke(null);
        check(JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject()
                        .get("walkInertiaStrength").getAsFloat() == .3F,
                "saving preserves the customized walking strength");
    }

    private static void verifyTridentTextureColor() throws Exception {
        var pixels = new java.awt.image.BufferedImage(32, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var encoded = new java.util.concurrent.atomic.AtomicReference<byte[]>();
        var resources = (net.minecraft.server.packs.resources.ResourceManager) java.lang.reflect.Proxy.newProxyInstance(
                ItemAnimationConfigTest.class.getClassLoader(),
                new Class<?>[]{net.minecraft.server.packs.resources.ResourceManager.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getResourceStack")) return java.util.List.of();
                    if (method.getName().equals("open")) return new java.io.ByteArrayInputStream(encoded.get());
                    throw new UnsupportedOperationException(method.getName());
                });
        var texture = net.minecraft.resources.Identifier.fromNamespaceAndPath("test", "trident.png");
        for (int rgb : new int[]{0xFF22CC88, 0xFFBB6644}) {
            pixels.setRGB(1, 2, rgb);
            var output = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(pixels, "PNG", output);
            encoded.set(output.toByteArray());
            SwordTrailResources.reload(resources);
            check(SwordTrailResources.color(texture, WeaponTrailProfile.TRIDENT.style()) == rgb,
                    "trident color comes from the actual entity texture and refreshes after resource reload");
        }
    }

    private static void verifyTerrainAndJumpTransitions() {
        var walkOff = new GroundAirTransition();
        for (int tick = 0; tick < 6; tick++) {
            check(walkOff.delay(true, -.08 * tick, false, true), "one-block descent keeps the walking pose");
        }
        walkOff.delay(false, 0, false);
        check(!walkOff.delay(true, .32, false, true) && !walkOff.delay(true, -.08, false, true),
                "a jump over a low tread never becomes a passive drop at the apex");

        for (float[] terrain : new float[][]{
                {.5F, 0, .5F, 0, .5F, 0, 0, 0},
                {-.078F, -.155F, -.23F, -.304F, -.233F, 0, 0},
                {-.08F, -.16F, -.23F, -.03F, 0, -.08F, -.16F, -.26F, 0, 0}}) {
            StepHeight height = new StepHeight();
            float actual = 0;
            float previous = 0;
            float previousVelocity = 0;
            for (float change : terrain) {
                height.advance(change, change > 0 ? SimulatedLegIkClient.stepDurationTicks(change) : 2);
                for (int frame = 0; frame <= 100; frame++) {
                    float partial = frame / 100F;
                    float displayed = actual + change * partial - height.offset(partial);
                    if (frame == 0) {
                        check(Math.abs(previous - displayed) < .00001F, "no discontinuity at a tick boundary");
                    } else {
                        float velocity = (displayed - previous) * 100;
                        check(velocity * terrain[0] >= -.0001F, "no stair bounce or overshoot");
                        check(Math.abs(velocity - previousVelocity) < .008F, "smooth speed through consecutive steps");
                        previousVelocity = velocity;
                    }
                    previous = displayed;
                }
                actual += change;
            }
            check(Math.abs(previous - actual) < .00001F && !height.active(), "height settles without drift");
        }

        float spread = (float) Math.toRadians(15);
        for (int i = -400; i <= 400; i++) {
            float pitch = i * .001F;
            float result = VividMoveAnimations.runJumpPitch(pitch, spread, false);
            check(Math.abs(result - VividMoveAnimations.runJumpPitch(pitch - .001F, spread, false)) < .003F,
                    "running leg crosses vertical continuously");
            check(Math.abs(VividMoveAnimations.runJumpPitch(result, spread, true) - pitch) < .00001F,
                    "capturing a jump transition removes the spread exactly once");
        }
    }

    private static void verifyStepTiming() throws Exception {
        var durationField = SimulatedLegIkClient.class.getDeclaredField("STEP_BLEND_TICKS");
        durationField.setAccessible(true);
        float duration = durationField.getFloat(null);
        check(duration == 2.5F && SimulatedLegIkClient.stepDurationTicks(.5F) == 2.5F,
                "half-block step lasts exactly 0.125 seconds");
        check(SimulatedLegIkClient.stepDurationTicks(1F) == 5F,
                "full-block rise scales duration with height");
        float remaining = duration;
        for (int tick = 1; tick <= 6; tick++) {
            float previous = remaining;
            remaining = Math.max(0.0F, remaining - 1.0F);
            for (int frame = 0; frame <= 20; frame++) {
                float partial = frame / 20.0F;
                float blend = SimulatedLegIkClient.stepBlendPartialTick(previous, remaining, partial);
                float weight = (previous + (remaining - previous) * blend) / duration;
                float expected = Math.max(0.0F, (duration - (tick - 1 + partial)) / duration);
                check(Math.abs(weight - expected) < .00001F,
                        "step height and IK fade finish at the fractional duration without a rounded-up tail");
            }
        }
        check(SimulatedLegIkClient.stepBlendPartialTick(1.0F, duration, .4F) == .4F,
                "a consecutive step retains its normal interpolation into the new offset");
        for (String field : new String[]{"BODY_ROTATION_SMOOTHING", "LEG_IK_SMOOTHING"}) {
            var smoothing = SimulatedLegIkClient.class.getDeclaredField(field);
            smoothing.setAccessible(true);
            float oldResponse = field.startsWith("BODY") ? .34F : .45F;
            double residual = Math.pow(1.0F - smoothing.getFloat(null), 4);
            check(Math.abs(residual - Math.pow(1.0F - oldResponse, 4 * (7.0F / 2.5F))) < .00001,
                    "body and leg response follow the accelerated step clock without changing amplitude");
        }
    }

    private static void verifyLandingCamera() throws Exception {
        var ground = new LandingCamera();
        var water = new LandingCamera();
        ground.tick(-1.3, true, false, false, 3);
        check(ground.offset(0.5F, 1, 1) == 0, "an ordinary jump does not shake the view");
        ground.tick(-3, false, false, false, 3);
        ground.tick(-2, true, false, true, 3);
        check(ground.offset(0.5F, 1, 1) == 0, "teleport discards a pending fall");
        for (int i = 0; i < 5; i++) {
            ground.tick(-1, false, false, false, 3);
            water.tick(-1, false, false, false, 3);
        }
        ground.tick(-0.4, true, false, false, 3);
        water.tick(-0.4, true, true, false, 3);
        check(ground.offset(0, 1, 1) == 0 && water.offset(0, 1, 1) == 0, "no contact-frame snap");
        check(ground.offset(0.8F, 1, 1) > water.offset(0.8F, 1, 1), "ground compresses faster");
        check(ground.offset(0.8F, 0, 1) == 0 && water.offset(0.8F, 1, 0) == 0, "independent toggles");
        for (int tick = 1; tick <= 12; tick++) {
            ground.tick(0, true, false, false, 3);
            water.tick(-0.2, false, true, false, 3);
            if (tick == 5) {
                check(ground.offset(0, 1, 1) < 0 && water.offset(0, 1, 1) > 0,
                        "a shallow pool uses the long water pulse without a second land impact");
            }
        }
        check(ground.offset(0, 1, 1) == 0 && water.offset(0, 1, 1) == 0, "both views return to baseline");
        Files.writeString(CONFIG, """
                {"landingCamera":false, "waterLandingCameraStrength":0.42, "landingCameraHeight":7}
                """);
        VividMoveClientConfig.load();
        var save = VividMoveClientConfig.class.getDeclaredMethod("save");
        save.setAccessible(true);
        save.invoke(null);
        var json = JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject();
        check(!json.get("landingCamera").getAsBoolean() && json.get("landingCameraHeight").getAsInt() == 7
                        && Math.abs(json.get("waterLandingCameraStrength").getAsFloat() - 0.42F) < 0.0001F,
                "land and water camera configuration survives save");
        Files.writeString(CONFIG, "{}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.landingCameraScale() == 1 && VividMoveClientConfig.waterLandingCameraScale() == 1
                && VividMoveClientConfig.landingCameraHeight() == 3, "defaults for older configurations");
    }

    private static void verifyAttackContact() throws Exception {
        check(GroundMotion.followOutside(25, 31) == 0 && GroundMotion.followOutside(31.1F, 31) < 0.01F,
                "spare head rotation blends progressively into the torso");
        float left = GroundMotion.chestYaw(47, 10, 4, 0.5F, 0);
        float right = GroundMotion.chestYaw(-47, -10, -4, 0.5F, 0);
        check(left > 0 && left == -right, "left and right turn through the same angle");
        var motion = new GroundMotion();
        motion.update(true, true, 0, 0);
        motion.brace(1, 0, 0.44F);
        check(motion.sample(1, 0, 1).forward() > 0 && motion.turnDegrees() == 0,
                "a blocked input gives weight without a turn or stride");
        check(VividMoveAnimations.attackRootWeight("sword_step_slash_1", 0) == 1
                        && VividMoveAnimations.attackRootWeight("mace_thrust", 1) < 0.20F
                        && VividMoveAnimations.attackRootWeight("trident_thrust", 1) < 0.20F,
                "the widest moving attacks leave the hips over the support foot");
        var constructor = VividMoveAnimations.ActiveAttack.class.getDeclaredConstructor(
                net.minecraft.resources.Identifier.class, int.class, float.class, float.class, int.class);
        constructor.setAccessible(true);
        var clip = net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", "slash_1");
        var attack = constructor.newInstance(clip, 1, 1.0F, 80.0F, 3);
        var type = com.vividmove.combat.AttackType.SWEEP_LEFT;
        check(attack.contact(type, 20, false) && attack.contactTick() > 20,
                "a fast server cannot recoil the hand during pickup");
        double contact = attack.contactTick();
        check(!attack.contact(type, 21, false) && attack.contactTick() == contact,
                "a second target cannot restart the same weapon or camera pulse");
        float flesh = VividMoveAnimations.ActiveAttack.contactHold(.45F, 1, 1);
        float armor = VividMoveAnimations.ActiveAttack.contactHold(.45F, 1.42F, 1);
        float shield = VividMoveAnimations.ActiveAttack.contactHold(.45F, 1.65F, 1);
        check(flesh > 0 && flesh < armor && armor < shield && shield < 1,
                "confirmed resistance increases from flesh to armor to shield");
        check(VividMoveAnimations.ActiveAttack.contactHold(.45F, .42F, 1) == 0
                        && VividMoveAnimations.ActiveAttack.contactHold(2, 1.65F, 1) == 0
                        && VividMoveAnimations.ActiveAttack.contactHold(.45F, 1.65F, 0) == 0,
                "a finishing blow, recovered swing or disabled feedback leaves the arm free");
        check(HitFeedbackClient.shieldPulse(0) == 0 && HitFeedbackClient.shieldPulse(.6F) > .99F
                        && HitFeedbackClient.shieldPulse(3) < 0 && HitFeedbackClient.shieldPulse(4.75F) == 0,
                "shield contact checks the weapon, rebounds once and settles");
        check(HitFeedbackClient.contactPulse(0, 4) == 0 && HitFeedbackClient.contactPulse(0.85F, 4) == 1
                        && HitFeedbackClient.contactPulse(4, 4) == 0, "smooth onset and full recovery");
    }

    private static void verifyCameraSmooth() throws Exception {
        for (boolean enabled : new boolean[]{false, true}) {
            Files.writeString(CONFIG, "{\"ikEnabled\":true,\"cameraSmooth\":" + enabled + "}");
            VividMoveClientConfig.load();
            check(VividMoveClientConfig.cameraSmooth() == enabled, "camera smooth toggle loads independently");
            var save = VividMoveClientConfig.class.getDeclaredMethod("save"); save.setAccessible(true); save.invoke(null);
            check(JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject().get("cameraSmooth").getAsBoolean() == enabled,
                    "camera smooth toggle persists");
        }
        Files.writeString(CONFIG, "{\"ikEnabled\":true}"); VividMoveClientConfig.load();
        check(VividMoveClientConfig.cameraSmooth(), "legacy configs enable the new camera smoothing default");
    }

    private static void verifyUppercutBlend() throws Exception {
        var type = VividMoveAnimations.ActiveAttack.class;
        var constructor = type.getDeclaredConstructor(net.minecraft.resources.Identifier.class,
                int.class, float.class, float.class, int.class); constructor.setAccessible(true);
        var attack = constructor.newInstance(net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", "upper"),3,1F,30F,1);
        var age = type.getDeclaredField("ageTicks"); age.setAccessible(true);
        var fading = type.getDeclaredField("fadeOutStarted"); fading.setAccessible(true);
        var remaining = type.getDeclaredField("fadeTicksRemaining"); remaining.setAccessible(true);
        float previous = 0;
        for (int frame = 0; frame <= 100; frame++) {
            age.setInt(attack, 1 + frame / 20);
            float weight = VividMoveAnimations.uppercutWeight(attack, (frame % 20) / 20F);
            check(weight >= previous && weight - previous < .03F, "uppercut crouch suppression fades in continuously");
            previous = weight;
        }
        check(previous == 1, "uppercut reaches the peak of its lift");
        fading.setBoolean(attack, true);
        for (int frame = 0; frame <= 160; frame++) {
            remaining.setInt(attack, 7 - frame / 20);
            float weight = VividMoveAnimations.uppercutWeight(attack, (frame % 20) / 20F);
            check(weight <= previous && previous - weight < .03F, "uppercut recovery blends back into crouch continuously");
            previous = weight;
        }
        check(previous == 0, "uppercut releases the crouch override completely");
    }

    private static void verifySimpleAttackConfig() throws Exception {
        check(!VividMoveClientConfig.enableSimpleAttackAnimation(), "simple attacks default off");
        var simple = net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", "simple_attack");
        var originals = java.util.List.of("slash_1", "slash_2", "thrust", "upper", "smash",
                "axe_slash_1", "axe_slash_2", "axe_thrust", "axe_upper", "axe_smash", "punch",
                "mace_smash", "trident_thrust", "simple_attack").stream()
                .map(path -> net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", path))
                .collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
        originals.add(net.minecraft.resources.Identifier.fromNamespaceAndPath("custom_pack", "custom_attack"));
        var save = VividMoveClientConfig.class.getDeclaredMethod("save");
        save.setAccessible(true);
        var constructor = VividMoveAnimations.ActiveAttack.class.getDeclaredConstructor(
                net.minecraft.resources.Identifier.class, int.class, float.class, float.class, int.class);
        constructor.setAccessible(true);
        var playback = VividMoveAnimations.ActiveAttack.class.getDeclaredField("playbackAnimation");
        playback.setAccessible(true);
        var identity = VividMoveAnimations.ActiveAttack.class.getDeclaredField("animation");
        identity.setAccessible(true);
        var freeze = VividMoveAnimations.ActiveAttack.class.getDeclaredField("freezeTick");
        freeze.setAccessible(true);
        for (boolean enabled : new boolean[]{true, false}) {
            Files.writeString(CONFIG, "{\"enableSimpleAttackAnimation\":" + enabled + "}");
            VividMoveClientConfig.load();
            check(VividMoveClientConfig.enableSimpleAttackAnimation() == enabled, "simple attack toggle loads");
            for (var original : originals) {
                var attack = constructor.newInstance(original, 3, 1.2F, 38F, 4);
                check(playback.get(attack).equals(enabled ? simple : original),
                        "all attack types and custom clips follow the visual toggle");
                check(identity.get(attack).equals(original), "server confirmation retains the original attack identity");
                check(attack.range() == 1.2F && attack.arcDegrees() == 38F && attack.maxTargets() == 4,
                        "visual replacement preserves targeting parameters");
                check(freeze.getInt(attack) == 3, "visual replacement preserves charge freeze timing");
            }
            save.invoke(null);
            check(JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject()
                            .get("enableSimpleAttackAnimation").getAsBoolean() == enabled,
                    "simple attack toggle persists both on and off");
            VividMoveClientConfig.load();
            check(VividMoveClientConfig.enableSimpleAttackAnimation() == enabled, "saved toggle survives reload");
        }
        Files.writeString(CONFIG, "{\"enableSimpleAttackAnimation\":true}");
        VividMoveClientConfig.load();
        Files.writeString(CONFIG, "{\"ikEnabled\":true}");
        VividMoveClientConfig.load();
        check(!VividMoveClientConfig.enableSimpleAttackAnimation(), "legacy configs restore the default attack animations");
    }

    private static void verifyAnimationFadeOutConfig() throws Exception {
        Files.writeString(CONFIG, "{\"ikEnabled\":true}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.animationFadeOutExtraTicks() == 1,
                "legacy configs use the one-tick action fade-out extension");

        Files.writeString(CONFIG, "{\"animationFadeOutExtraTicks\":-1}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.animationFadeOutExtraTicks() == 0,
                "action fade-out extension clamps to zero");

        Files.writeString(CONFIG, "{\"animationFadeOutExtraTicks\":11}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.animationFadeOutExtraTicks() == 10,
                "action fade-out extension clamps to ten ticks");

        Files.writeString(CONFIG, "{\"animationFadeOutExtraTicks\":6}");
        VividMoveClientConfig.load();
        var save = VividMoveClientConfig.class.getDeclaredMethod("save");
        save.setAccessible(true);
        save.invoke(null);
        check(JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject()
                        .get("animationFadeOutExtraTicks").getAsInt() == 6,
                "action fade-out extension persists on save");

        Files.writeString(CONFIG, "{\"animationFadeOutExtraTicks\":1}");
        VividMoveClientConfig.load();
    }

    private static void verifyAnimationFadeInAndBloodConfig() throws Exception {
        Files.writeString(CONFIG, "{\"ikEnabled\":true}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.animationFadeInExtraTicks() == 1,
                "legacy configs use the one-tick action fade-in extension");
        check(!VividMoveClientConfig.bloodVisuals(),
                "legacy and fresh configs keep the overall blood visual system disabled");
        check(!VividMoveClientConfig.bodyBlood() && !VividMoveClientConfig.armorBlood()
                        && !VividMoveClientConfig.entityBlood() && !VividMoveClientConfig.itemBlood()
                        && !VividMoveClientConfig.armorBreaking(),
                "the overall switch gates every blood and armor-breaking renderer");

        Files.writeString(CONFIG, "{\"animationFadeInExtraTicks\":-1}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.animationFadeInExtraTicks() == 0,
                "action fade-in extension clamps to zero");
        Files.writeString(CONFIG, "{\"animationFadeInExtraTicks\":11}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.animationFadeInExtraTicks() == 10,
                "action fade-in extension clamps to ten ticks");

        var attackFade = VividMoveAnimations.class.getDeclaredMethod(
                "attackFadeInTicks", net.minecraft.resources.Identifier.class, boolean.class);
        attackFade.setAccessible(true);
        var slash = net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", "slash_1");
        var upper = net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", "upper");
        Files.writeString(CONFIG, "{\"animationFadeInExtraTicks\":0}");
        VividMoveClientConfig.load();
        check((int) attackFade.invoke(null, slash, false) == 1,
                "a horizontal slash starts with a one-tick pickup before user settings");
        check((int) attackFade.invoke(null, slash, true) == 2,
                "attack-to-attack replacement uses a two-tick transfer");
        check((int) attackFade.invoke(null, upper, true) == 2,
                "uppercut chaining uses the same two-tick transfer");
        check(VividMoveAnimations.chainedAttackIncomingWeight(0.0F) == 0.0F
                        && VividMoveAnimations.chainedAttackIncomingWeight(1.0F) > 0.49F
                        && VividMoveAnimations.chainedAttackIncomingWeight(1.0F) < 0.51F
                        && VividMoveAnimations.chainedAttackIncomingWeight(2.0F) == 1.0F,
                "the incoming chained attack retains its fixed two-tick pickup");
        check(!VividMoveAnimations.localGroundMovementActive(true, false, 0.0D)
                        && VividMoveAnimations.localGroundMovementActive(false, false, 0.05D)
                        && VividMoveAnimations.localGroundMovementActive(true, true, 0.01D)
                        && !VividMoveAnimations.localGroundMovementActive(true, true, 0.0D)
                        && !VividMoveAnimations.localGroundMovementActive(false, true, 0.01D),
                "ledge-blocked sneak input stops locomotion while actual sneak movement still walks");
        check(!VividMoveAnimations.chainTrailDelayActive(false, 0)
                        && VividMoveAnimations.chainTrailDelayActive(true, 0)
                        && VividMoveAnimations.chainTrailDelayActive(true, 1)
                        && !VividMoveAnimations.chainTrailDelayActive(true, 2),
                "only chained attacks delay their trail for the two-tick pose transfer");
        var axe = net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", "axe_slash_1");
        check(VividMoveAnimations.attackFadeSourceLeadTicks(axe) == 2.5F
                        && VividMoveAnimations.attackFadeSourceLeadTicks(slash) == 1.5F,
                "short axe clips begin recovery before PAL can discard their final pose");
        var landingFade = VividMoveAnimations.class.getDeclaredField("ELYTRA_LANDING_FADE_OUT_TICKS");
        landingFade.setAccessible(true);
        var landingPriority = VividMoveAnimations.class.getDeclaredField("ELYTRA_LANDING_PRIORITY");
        landingPriority.setAccessible(true);
        var movementPriority = VividMoveAnimations.class.getDeclaredField("MOVEMENT_PRIORITY");
        movementPriority.setAccessible(true);
        check(landingFade.getInt(null) == 4
                        && landingPriority.getInt(null) > movementPriority.getInt(null),
                "Elytra landing has a four-tick fade-out on a layer above locomotion");
        Files.writeString(CONFIG, "{\"animationFadeInExtraTicks\":6}");
        VividMoveClientConfig.load();
        check((int) attackFade.invoke(null, slash, false) == 7
                        && (int) attackFade.invoke(null, slash, true) == 2,
                "configured fade-in ticks extend first attacks but never chained attacks");

        Files.writeString(CONFIG, "{\"bloodVisuals\":true}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.bodyBlood() && VividMoveClientConfig.armorBlood()
                        && VividMoveClientConfig.entityBlood() && VividMoveClientConfig.itemBlood()
                        && VividMoveClientConfig.armorBreaking(),
                "enabling the master switch enables each effect by default");
        check(VividMoveClientConfig.bodyBloodStrength() == 1.0F
                        && VividMoveClientConfig.armorBreakingStrength() == 1.0F,
                "blood and armor-breaking strengths default to full strength");

        Files.writeString(CONFIG, "{\"animationFadeInExtraTicks\":7,\"bloodVisuals\":true,"
                + "\"bodyBlood\":true,\"armorBlood\":false,\"entityBlood\":true,"
                + "\"itemBlood\":false,\"armorBreaking\":true,\"bodyBloodStrength\":-1,"
                + "\"armorBloodStrength\":3,\"entityBloodStrength\":1.25,"
                + "\"itemBloodStrength\":0.4,\"armorBreakingStrength\":1.6}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.bodyBlood() && !VividMoveClientConfig.armorBlood()
                        && VividMoveClientConfig.entityBlood() && !VividMoveClientConfig.itemBlood()
                        && VividMoveClientConfig.armorBreaking(),
                "each visual effect can be enabled independently");
        check(VividMoveClientConfig.bodyBloodStrength() == 0.0F
                        && VividMoveClientConfig.armorBloodStrength() == 2.0F
                        && VividMoveClientConfig.entityBloodStrength() == 1.25F
                        && VividMoveClientConfig.itemBloodStrength() == 0.4F
                        && VividMoveClientConfig.armorBreakingStrength() == 1.6F,
                "visual strengths load independently and clamp to the zero-to-two range");
        var save = VividMoveClientConfig.class.getDeclaredMethod("save");
        save.setAccessible(true);
        save.invoke(null);
        var saved = JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject();
        check(saved.get("animationFadeInExtraTicks").getAsInt() == 7
                        && saved.get("bloodVisuals").getAsBoolean()
                        && !saved.get("armorBlood").getAsBoolean()
                        && saved.get("armorBreakingStrength").getAsFloat() == 1.6F,
                "fade-in and blood visual settings persist together");

        Files.writeString(CONFIG, "{\"animationFadeInExtraTicks\":1,\"animationFadeOutExtraTicks\":1}");
        VividMoveClientConfig.load();
    }

    private static void verifyPackOwnedBloodAndLandingRules() throws Exception {
        String root = "/resourcepacks/vivid_move_default/assets/vivid_move/";
        String rulesJson;
        try (var stream = ItemAnimationConfigTest.class.getResourceAsStream(root + "animation_rules.json")) {
            check(stream != null, "the built-in resource pack contains animation and blood rules");
            rulesJson = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        var load = AnimationRuleSet.class.getDeclaredMethod("load", String.class);
        load.setAccessible(true);
        load.invoke(null, rulesJson);
        for (String mob : new String[]{"skeleton", "stray", "wither_skeleton", "bogged",
                "skeleton_horse", "iron_golem", "snow_golem", "blaze", "slime", "magma_cube"}) {
            check(AnimationRuleSet.bloodSplashSourceExcluded(
                            net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", mob)),
                    mob + " is excluded as a client blood-splash source by the resource pack");
        }
        check(!AnimationRuleSet.bloodSplashSourceExcluded(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "zombie")),
                "blood-capable mobs remain allowed unless a pack rule excludes them");

        try (var stream = ItemAnimationConfigTest.class.getResourceAsStream(
                root + "player_animations/landing.json")) {
            check(stream != null, "the AM2 Elytra landing animation is packaged in the built-in resource pack");
            var landing = JsonParser.parseReader(new java.io.InputStreamReader(
                    stream, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonObject("animations").getAsJsonObject("landing");
            check(landing != null && Math.abs(landing.get("animation_length").getAsFloat() - 1.6667F) < .0001F,
                    "the packaged landing clip retains the AM2 animation and duration");
        }
        check(VividMoveAnimations.shouldStartElytraLanding(6, false, true, false),
                "ground contact consumes a recently-ended Elytra-flight latch");
        check(!VividMoveAnimations.shouldStartElytraLanding(0, false, true, false)
                        && !VividMoveAnimations.shouldStartElytraLanding(6, false, false, false),
                "ordinary landings and airborne flight endings do not play the Elytra landing clip");
    }

    private static void verifyLedgeFeet() throws Exception {
        Files.writeString(CONFIG, "{\"ikEnabled\":false}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.ledgeFootPlacement(), "old configs enable ledge placement independently of step IK");
        Files.writeString(CONFIG, "{\"ikEnabled\":true,\"ledgeFootPlacement\":false}");
        VividMoveClientConfig.load();
        check(!VividMoveClientConfig.ledgeFootPlacement() && VividMoveClientConfig.ikEnabled(), "ledge placement can be disabled independently");
        var save = VividMoveClientConfig.class.getDeclaredMethod("save"); save.setAccessible(true); save.invoke(null);
        check(!JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject().get("ledgeFootPlacement").getAsBoolean(),
                "ledge toggle persists on save");
        var leg = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        var other = new net.minecraft.client.model.geom.ModelPart(java.util.List.of(), java.util.Map.of());
        var history = new FootSupport.Smoother();
        var surfaces = java.util.List.of(new FootSupport.Surface(0, 0, 1, 1, 1));
        var apply = SimulatedLegIkClient.class.getDeclaredMethod("applyLedgeFoot",
                net.minecraft.client.model.geom.ModelPart.class, FootSupport.Smoother.class, java.util.List.class,
                double.class, double.class, float.class, double.class);
        apply.setAccessible(true);
        leg.y = 12; leg.xRot = .2F;
        float previousX = 0;
        for (int frame = 0; frame <= 18; frame++) {
            SimulatedLegIkClient.resetPose(leg, other);
            check(Math.abs(leg.xRot - .2F) < .00001F && Math.abs(leg.yRot) < .00001F
                    && Math.abs(leg.zRot) < .00001F, "previous hip rotation is removed before the next authored pose");
            apply.invoke(null, leg, history, surfaces, 1.2, .5, 0F, frame / 3.0);
            Vector3f foot = ledgeEndpoint(leg);
            check(leg.x == 0 && leg.y == 12 && leg.z == 0, "ledge effect leaves all hip pivot coordinates unchanged");
            check(foot.x <= previousX + .00001F && foot.x > -.225F, "hip swing approaches the supporting block smoothly without overshoot");
            check(Math.abs(foot.length() - .75F) < .00001F, "hip swing preserves the leg length");
            previousX = foot.x;
        }
        check(ledgeEndpoint(leg).x < -.2F && leg.zRot > .2F, "real model rotates toward the nearest block instead of sliding its pivot");
        SimulatedLegIkClient.resetPose(leg, other);
        history.reset(); leg.xRot = 0;
        apply.invoke(null, leg, history, surfaces, .5, 1.2, 90F, 0.0);
        SimulatedLegIkClient.resetPose(leg, other);
        apply.invoke(null, leg, history, surfaces, .5, 1.2, 90F, 3.0);
        check(ledgeEndpoint(leg).x < 0 && Math.abs(ledgeEndpoint(leg).z) < .00001F,
                "world edge correction rotates correctly with player facing");
        float correctedX = ledgeEndpoint(leg).x;
        for (int frame = 4; frame <= 24; frame++) {
            SimulatedLegIkClient.resetPose(leg, other);
            apply.invoke(null, leg, history, java.util.List.of(), .5, 1.2, 90F, (double) frame);
            float x = ledgeEndpoint(leg).x;
            check(x >= correctedX - .00001F && x <= .00001F, "disabling ledge support smoothly releases hip rotation");
            correctedX = x;
        }
        SimulatedLegIkClient.resetPose(leg, other);
        check(Math.abs(leg.xRot) < .00001F && Math.abs(leg.yRot) < .00001F && Math.abs(leg.zRot) < .00001F,
                "repeated rotation and reset does not accumulate corrections");
        for (float yaw : new float[]{0, 45, 90, 180, 270}) {
            var poses = new PoseStack();
            poses.mulPose(Axis.YP.rotationDegrees(180 - yaw));
            poses.scale(-1, -1, 1);
            SimulatedLegIkClient.translateLedgeBody(poses, new FootSupport.Offset(-.1, .05), yaw);
            var position = poses.last().pose().transformPosition(new Vector3f());
            check(Math.abs(position.x + .1F) < .00001F && Math.abs(position.y) < .00001F
                            && Math.abs(position.z - .05F) < .00001F,
                    "whole-body render shift points toward support at every facing angle");
        }
    }

    private static Vector3f ledgeEndpoint(net.minecraft.client.model.geom.ModelPart leg) {
        return new Vector3f(0, .75F * leg.yScale, 0)
                .rotate(new org.joml.Quaternionf().rotateZYX(leg.zRot, leg.yRot, leg.xRot));
    }

    private static void verifyItemRunReplacement() throws Exception {
        var controllerType = Class.forName("com.vividmove.fabric.VividMoveAnimations$PhaseAwarePlayerAnimationController");
        var constructor = controllerType.getDeclaredConstructor(net.minecraft.client.player.AbstractClientPlayer.class);
        constructor.setAccessible(true);
        var replace = VividMoveAnimations.class.getDeclaredMethod("replaceItemRunOverlay",
                com.zigythebird.playeranim.animation.PlayerAnimationController.class,
                net.minecraft.resources.Identifier.class, float.class);
        replace.setAccessible(true);
        var clock = com.zigythebird.playeranimcore.animation.AnimationController.class.getDeclaredField("startAnimFrom");
        clock.setAccessible(true);
        var resources = com.zigythebird.playeranim.animation.PlayerAnimResources.class.getDeclaredField("ANIMATIONS");
        resources.setAccessible(true);
        @SuppressWarnings("unchecked")
        var animations = (java.util.Map<net.minecraft.resources.Identifier, com.zigythebird.playeranimcore.animation.Animation>) resources.get(null);
        var animation = new com.zigythebird.playeranimcore.animation.Animation(
                new com.zigythebird.playeranimcore.animation.ExtraAnimationData(), 20,
                com.zigythebird.playeranimcore.animation.Animation.LoopType.LOOP, java.util.Map.of(),
                new com.zigythebird.playeranimcore.animation.Animation.Keyframes(
                        new com.zigythebird.playeranimcore.animation.keyframe.event.data.SoundKeyframeData[0],
                        new com.zigythebird.playeranimcore.animation.keyframe.event.data.ParticleKeyframeData[0],
                        new com.zigythebird.playeranimcore.animation.keyframe.event.data.CustomInstructionKeyframeData[0]),
                java.util.Map.of(), java.util.Map.of());
        for (float phase : new float[]{0, .35F, .9F}) {
            var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", "test_run_replacement");
            var previous = animations.put(id, animation);
            try {
                var controller = (com.zigythebird.playeranim.animation.PlayerAnimationController) constructor.newInstance(new Object[]{null});
                replace.invoke(null, controller, id, phase * animation.length());
                check(clock.getFloat(controller) == phase * animation.length(), "replacement retains the live running cycle's phase");
                var fades = controller.getModifiers().stream()
                        .filter(com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier.class::isInstance).toList();
                check(fades.size() == 1, "phase synchronization keeps exactly one replacement fade");
                var fade = (com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier) fades.getFirst();
                // Drive the real PAL fade against a simple destination arm, independent of world/player setup.
                fade.setAnim((com.zigythebird.playeranimcore.animation.layered.IAnimation) java.lang.reflect.Proxy.newProxyInstance(
                        ItemAnimationConfigTest.class.getClassLoader(),
                        new Class<?>[]{com.zigythebird.playeranimcore.animation.layered.IAnimation.class}, (proxy, method, values) -> {
                            if (method.getName().equals("get3DTransform")) ((PlayerAnimBone) values[0]).rotation.set(2, 0, 0);
                            return method.getReturnType() == boolean.class ? true : null;
                        }));
                var data = new com.zigythebird.playeranimcore.animation.AnimationData(0, 0, false);
                float last = -1;
                for (int tick = 0; tick <= 12; tick++) {
                    var arm = new PlayerAnimBone("right_arm");
                    fade.setupAnim(data);
                    fade.get3DTransform(arm);
                    float rotation = arm.rotation.x();
                    check(rotation >= last && rotation <= 2, "item replacement advances smoothly without overshooting");
                    if (tick == 0) check(rotation == 0, "landing starts from the underlying pose without a snap");
                    if (tick == 6 || tick == 8) check(rotation > 0 && rotation < 2,
                            "item replacement is still blending after normal running and landing transitions");
                    if (tick == 12) check(Math.abs(rotation - 2) < .0001F, "completed blend preserves the authored destination pose");
                    last = rotation;
                    fade.tick(data);
                }
                check(clock.getFloat(controller) == phase * animation.length(), "replacement blend never rewrites the run phase");
            } finally {
                if (previous == null) animations.remove(id); else animations.put(id, previous);
            }
        }
    }

    private static void verifyRunJumpOverlay() {
        // A normal sprint jump fits inside the run-jump hold. Repeated landings
        // must not switch to neutral/hold and restart the item layer's clock.
        for (String name : new String[]{"run", "run2"}) {
            var running = net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", name);
            check(VividMoveAnimations.useItemRunOverlay(running, true, false),
                    "retained run pose keeps its item overlay without requiring ground contact");
            check(!VividMoveAnimations.useItemRunOverlay(running, false, false), "releasing sprint releases the overlay");
            check(!VividMoveAnimations.useItemRunOverlay(running, true, true), "item use still takes priority over running");
        }
        for (String name : new String[]{"jump_front", "jump_front_down", "sprint", "float", "idle", "walk"}) {
            var other = net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", name);
            check(!VividMoveAnimations.useItemRunOverlay(other, true, false),
                    "air, water and idle poses do not inherit the running item layer");
        }
        check(!VividMoveAnimations.useItemRunOverlay(null, true, false), "an uninitialized movement layer cannot run an overlay");
    }

    private static void verifySwordTrailConfig() throws Exception {
        check(VividMoveClientConfig.swordTrail(), "missing trail config defaults on");
        check(VividMoveClientConfig.swordTrailStrength() == 1.0F, "missing strength defaults to 100%");
        check(!VividMoveClientConfig.swordTrailEmissive(), "missing emissive config defaults off");
        check(!VividMoveClientConfig.firstPersonWeaponTrail(), "first-person trails default off");
        check(VividMoveClientConfig.swordTrailSpace() == VividMoveClientConfig.TrailSpace.WORLD,
                "trail coordinate space defaults to the existing world-space behavior");
        Files.writeString(CONFIG, "{\"swordTrail\":false,\"firstPersonWeaponTrail\":true,"
                + "\"swordTrailStrength\":0.65,\"swordTrailEmissive\":true,"
                + "\"swordTrailSpace\":\"PLAYER\"}");
        VividMoveClientConfig.load();
        check(!VividMoveClientConfig.swordTrail(), "trail toggle loads from JSON");
        check(Math.abs(VividMoveClientConfig.swordTrailStrength() - .65F) < .0001F, "strength loads from JSON");
        check(VividMoveClientConfig.swordTrailEmissive(), "emissive toggle loads from JSON");
        check(VividMoveClientConfig.firstPersonWeaponTrail(), "first-person trail toggle loads from JSON");
        check(VividMoveClientConfig.swordTrailSpace() == VividMoveClientConfig.TrailSpace.PLAYER,
                "player-space trail mode loads from JSON");
        check(SwordTrailHistory.lifetimeTicks(SwordTrailStyle.DEFAULT, .5F) == 2.0D
                        && SwordTrailHistory.lifetimeTicks(SwordTrailStyle.DEFAULT, 1.0F) == 4.0D
                        && SwordTrailHistory.lifetimeTicks(SwordTrailStyle.DEFAULT, 2.0F) == 8.0D,
                "trail strength directly halves, preserves, or doubles lifetime around 100%");
        var save = VividMoveClientConfig.class.getDeclaredMethod("save");
        save.setAccessible(true);
        save.invoke(null);
        var saved = JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject();
        check(!saved.get("swordTrail").getAsBoolean(), "disabled trail persists");
        check(saved.get("firstPersonWeaponTrail").getAsBoolean(), "first-person trail toggle persists");
        check(Math.abs(saved.get("swordTrailStrength").getAsFloat() - .65F) < .0001F, "strength persists");
        check(saved.get("swordTrailEmissive").getAsBoolean(), "emissive toggle persists");
        check("PLAYER".equals(saved.get("swordTrailSpace").getAsString()),
                "trail coordinate space persists");
        for (String invalid : new String[]{"-1", "9", "\"NaN\""}) {
            Files.writeString(CONFIG, "{\"swordTrail\":true,\"swordTrailStrength\":" + invalid + "}");
            VividMoveClientConfig.load();
            float strength = VividMoveClientConfig.swordTrailStrength();
            check(Float.isFinite(strength) && strength >= 0 && strength <= 2, "invalid strength is sanitized");
        }
    }

    private static void verifyLandingSpringConfig() throws Exception {
        Files.writeString(CONFIG, "{\"ikEnabled\":true}");
        VividMoveClientConfig.load();
        check(Math.abs(VividMoveClientConfig.landingSpringStrength() - 1.7F) < .0001F,
                "landing body spring defaults to 170 percent");
        Files.writeString(CONFIG, "{\"landingSpringStrength\":2.25}");
        VividMoveClientConfig.load();
        check(Math.abs(VividMoveClientConfig.landingSpringStrength() - 2.25F) < .0001F,
                "landing body spring strength loads from JSON");
        var save = VividMoveClientConfig.class.getDeclaredMethod("save");
        save.setAccessible(true);
        save.invoke(null);
        check(Math.abs(JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject()
                        .get("landingSpringStrength").getAsFloat() - 2.25F) < .0001F,
                "landing body spring strength persists");
        Files.writeString(CONFIG, "{\"landingSpringStrength\":9.0}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.landingSpringStrength() == 3.0F,
                "landing body spring strength clamps to its safe maximum");
        check(VividMoveAnimations.landingSpringEnvelope(1, 0.0F) == 0.0F
                        && VividMoveAnimations.landingSpringEnvelope(3, .25F) == 1.0F
                        && VividMoveAnimations.landingSpringEnvelope(8, 1.0F) < 0.0001F
                        && VividMoveAnimations.landingSpringEnvelope(9, 0.0F) == 0.0F,
                "landing spring begins and ends at exact zero without a recovery-frame jump");
    }

    private static void verifyEyeTextureReading() throws Exception {
        int[] pixels = new int[64];
        java.util.Arrays.fill(pixels, 0xFF102030);
        pixels[0] = 0xFF000000;
        pixels[1] = 0xFFFFFFFF;
        pixels[8] = 0xFFFFFFFF;
        pixels[9] = 0xFF204060;
        var region = new VividMoveClientConfig.EyeRegion(0, 0, 2, 2);
        check(SkinPixelSampler.sample(pixels, region, null,
                        VividMoveClientConfig.EyeTextureReadMode.AVERAGE, 0) == 0xFF878F97,
                "average eye reader preserves region averaging");
        check(SkinPixelSampler.sample(pixels, region, null,
                        VividMoveClientConfig.EyeTextureReadMode.CENTER, 0) == 0xFF000000,
                "center eye reader deterministically selects the nearest center pixel");
        check(SkinPixelSampler.sample(pixels, region, null,
                        VividMoveClientConfig.EyeTextureReadMode.DOMINANT, 0) == 0xFFFFFFFF,
                "dominant eye reader selects the most frequent visible color");
        Files.writeString(CONFIG, "{\"eyeTextureReadMode\":\"DOMINANT\"}");
        VividMoveClientConfig.load();
        check(VividMoveClientConfig.eyeTextureReadMode() == VividMoveClientConfig.EyeTextureReadMode.DOMINANT,
                "eye texture read mode loads from JSON");
        var save = VividMoveClientConfig.class.getDeclaredMethod("save");
        save.setAccessible(true);
        save.invoke(null);
        check(JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject()
                        .get("eyeTextureReadMode").getAsString().equals("DOMINANT"),
                "eye texture read mode persists");
    }

    private static void verifyClothConfigPersistence(boolean canBootstrapRegistries) throws Exception {
        // Resolving held-item IDs initializes registries. Like the terrain fixture,
        // run that part on Fabric; standalone NeoForge has no active FML loader.
        if (canBootstrapRegistries) {
            net.minecraft.SharedConstants.tryDetectVersion();
            net.minecraft.server.Bootstrap.bootStrap();
            check(CopperFlash.cleaned(testBlock("oxidized_copper"), testBlock("copper_block"))
                            && CopperFlash.cleaned(testBlock("weathered_cut_copper_stairs"), testBlock("exposed_cut_copper_stairs"))
                            && !CopperFlash.cleaned(testBlock("copper_block"), testBlock("weathered_copper"))
                            && !CopperFlash.cleaned(testBlock("waxed_copper_block"), testBlock("copper_block"))
                            && !CopperFlash.cleaned(testBlock("oxidized_copper"), testBlock("cut_copper")),
                    "only oxidation loss within the same copper family can start a flash");
            Files.writeString(CONFIG, """
                    {"disableFullBodyItems":["minecraft:bow","minecraft:shield","minecraft:trident"],
                     "disableHeadAndHandsItems":["minecraft:crossbow","minecraft:fishing_rod"]}
                    """);
            VividMoveClientConfig.load();
            var listSaved = JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject();
            check(listSaved.getAsJsonArray("disableFullBodyItems").toString()
                            .equals("[\"minecraft:bow\",\"minecraft:shield\",\"minecraft:trident\"]"),
                    "client config preserves the full-body held-item list and its displayed order");
            check(listSaved.getAsJsonArray("disableHeadAndHandsItems").toString()
                            .equals("[\"minecraft:crossbow\",\"minecraft:fishing_rod\"]"),
                    "client config preserves the head-and-hands held-item list and its displayed order");
        } else {
            System.out.println("SKIP: held-item registry persistence requires an active FML loader; covered on Fabric");
        }

        var field = VividMoveClientConfig.class.getDeclaredField("swordTrailStrength");
        field.setAccessible(true);
        field.setFloat(null, 1.37F);
        var save = VividMoveClientConfig.class.getDeclaredMethod("save");
        save.setAccessible(true);
        save.invoke(null);
        var saved = JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject();
        check(Math.abs(saved.get("swordTrailStrength").getAsFloat() - 1.37F) < .0001F,
                "client config save persists edited settings");
        field.setFloat(null, 1.0F);
        VividMoveClientConfig.load();
        check(Math.abs(VividMoveClientConfig.swordTrailStrength() - 1.37F) < .0001F,
                "saved client value survives a simulated game restart");
    }

    private static void verifyShutdownConfigFlush() throws Exception {
        Files.writeString(CONFIG, "{\"swordTrailStrength\":1.0}");
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Process process = new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"),
                ItemAnimationConfigTest.class.getName(), "shutdown-save")
                .directory(Path.of("").toAbsolutePath().toFile())
                .inheritIO()
                .start();
        check(process.waitFor() == 0, "config shutdown-flush fixture exits normally");
        var saved = JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject();
        check(Math.abs(saved.get("swordTrailStrength").getAsFloat() - 1.73F) < .0001F,
                "game shutdown flush persists the latest applied client setting");
    }

    private static void verifyConfigSchemaRepair() throws Exception {
        Files.writeString(CONFIG, "{\"swordTrailStrength\":1.42}");
        VividMoveClientConfig.load();
        var normalized = JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject();
        check(Math.abs(normalized.get("swordTrailStrength").getAsFloat() - 1.42F) < .0001F,
                "normalizing a partial client config preserves its supplied values");
        check(normalized.has("ikEnabled") && normalized.has("bloodVisuals")
                        && normalized.has("disableHeadAndHandsItems"),
                "a partial client config is expanded to the complete current schema");

        Files.writeString(CONFIG, "{");
        VividMoveClientConfig.load();
        var repaired = JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject();
        check(repaired.has("ikEnabled") && repaired.has("swordTrail") && repaired.has("bloodVisuals"),
                "a malformed client config is regenerated as valid complete JSON");
    }

    private static void verifySwordTrailSubmission() throws Exception {
        Files.writeString(CONFIG, "{\"firstPersonWeaponTrail\":true}");
        VividMoveClientConfig.load();
        check(SwordTrailClient.visibleInView(true, true, true),
                "enabled first-person weapon trails draw for the held item");
        check(SwordTrailClient.visibleInView(false, true, true),
                "first-person body mods honor the enabled camera-player trail setting");
        check(SwordTrailClient.visibleInView(false, false, true), "other players' third-person trails remain visible");
        check(SwordTrailClient.visibleInView(false, true, false), "local third-person trail remains visible");
        Files.writeString(CONFIG, "{\"firstPersonWeaponTrail\":false}");
        VividMoveClientConfig.load();
        check(!SwordTrailClient.visibleInView(true, true, true),
                "disabled first-person trails suppress vanilla held-item rendering");
        check(!SwordTrailClient.visibleInView(false, true, true),
                "disabled first-person trails suppress replacement body renderers");
        var history = new SwordTrailHistory();
        var origin = new org.joml.Vector3d();
        history.sample(new Matrix4f(), origin, 0, SwordTrailStyle.DEFAULT, 0x80327BA8);
        history.sample(new Matrix4f().rotateZ(.4F), origin, .25, SwordTrailStyle.DEFAULT, 0x80327BA8);
        var vertices = history.mesh(.25, 1, origin, SwordTrailStyle.DEFAULT);
        var matrix = new Matrix4f().translate(2, 3, 4).rotateY(.5F);
        int worldLight = 0x00A00040;
        var mesh = new SwordTrailClient.Mesh(matrix, vertices, worldLight);
        var calls = new java.util.ArrayList<Object[]>();
        var collector = (net.minecraft.client.renderer.SubmitNodeCollector) java.lang.reflect.Proxy.newProxyInstance(
                ItemAnimationConfigTest.class.getClassLoader(),
                new Class<?>[]{net.minecraft.client.renderer.SubmitNodeCollector.class}, (proxy, method, values) -> {
                    if (method.getName().equals("order")) {
                        check((int) values[0] == SwordTrailRenderer.TRAIL_ORDER,
                                "trails use a separate final order after eyes and player skin layers");
                        return proxy;
                    }
                    check(method.getName().equals("submitCustomGeometry"), "trail uses deferred custom geometry");
                    calls.add(values);
                    return null;
                });
        SwordTrailRenderer.submit(mesh, collector);
        check(calls.size() == 1, "one ribbon submission per sword render");
        var submitted = (PoseStack) calls.getFirst()[0];
        var renderType = (net.minecraft.client.renderer.rendertype.RenderType) calls.getFirst()[1];
        check(renderType.pipeline().getVertexShader().getPath().equals("core/text"),
                "trail uses world lightmap shading without directional face lighting");
        check(renderType.pipeline().isCull(), "opposite trail windings cannot double-blend the same side");
        check(!renderType.hasBlending() && renderType.pipeline().getDepthStencilState().writeDepth(),
                "trail uses binary alpha clipping with opaque color/depth writes and no blending");
        var depth = renderType.pipeline().getDepthStencilState().depthTest();
        check(depth == com.mojang.blaze3d.platform.CompareOp.GREATER_THAN_OR_EQUAL,
                "reverse-Z trails are visible over clear depth and nearer surfaces, not behind the player");
        var storage = new net.minecraft.client.renderer.SubmitNodeStorage();
        SwordTrailRenderer.submit(mesh, storage);
        // Submit eyes and an outer layer AFTER the trail to catch dependence on
        // capture order. The real game collector must still schedule them first.
        var skin = net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", "textures/particle/white_square.png"));
        storage.submitCustomGeometry(new PoseStack(), skin, (pose, consumer) -> {});
        storage.order(1).submitCustomGeometry(new PoseStack(), skin, (pose, consumer) -> {});
        var last = storage.order(SwordTrailRenderer.TRAIL_ORDER);
        check(!last.solid.isEmpty() && last.translucentCustomGeometry.isEmpty(),
                "alpha-tested trail belongs to the final solid phase, never a translucent phase");
        var phases = new java.util.ArrayList<Object>();
        storage.drainPhases(phases::add);
        check(phases.size() == 3 && phases.getLast() == last.solid,
                "actual game phase order finishes both skin/eye layers before the trail cutout");
        check(submitted.last().pose().equals(matrix), "exact captured root matrix is submitted");
        var expectedMatrix = new Matrix4f(matrix);
        matrix.identity();
        history.clear();
        check(submitted.last().pose().equals(expectedMatrix), "submitted pose survives later frame mutation");
        var drawn = new java.util.ArrayList<Vector3f>();
        var colors = new java.util.ArrayList<Integer>();
        var lights = new java.util.ArrayList<Integer>();
        var out = (com.mojang.blaze3d.vertex.VertexConsumer) java.lang.reflect.Proxy.newProxyInstance(
                ItemAnimationConfigTest.class.getClassLoader(),
                new Class<?>[]{com.mojang.blaze3d.vertex.VertexConsumer.class}, (proxy, method, values) -> {
                    if (method.isDefault()) return java.lang.reflect.InvocationHandler.invokeDefault(proxy, method, values);
                    if (method.getName().equals("addVertex") && values.length == 3) {
                        drawn.add(new Vector3f((float) values[0], (float) values[1], (float) values[2]));
                    } else if (method.getName().equals("setUv2") || method.getName().equals("setLight")) {
                        lights.add(values.length == 1 ? (int) values[0] : (int) values[0] | (int) values[1] << 16);
                    } else if (method.getName().equals("setNormal")) {
                        throw new AssertionError("trails must not submit face normals");
                    } else if (method.getName().equals("setColor")) {
                        colors.add(values.length == 1 ? (int) values[0]
                                : (int) values[3] << 24 | (int) values[0] << 16 | (int) values[1] << 8 | (int) values[2]);
                    }
                    return method.getReturnType() == void.class ? null : proxy;
                });
        var renderer = (net.minecraft.client.renderer.SubmitNodeCollector.CustomGeometryRenderer) calls.getFirst()[2];
        renderer.render(submitted.last(), out);
        check(vertices.stream().allMatch(v -> (v.color() & 0xFFFFFF) == 0x327BA8), "ribbon keeps exact sprite RGB on both sides");
        check(vertices.stream().allMatch(v -> (v.color() >>> 24) == 255),
                "trail vertices always submit opaque color instead of fractional alpha");
        check(vertices.stream().allMatch(v -> v.life() >= 0 && v.life() <= 1
                        && v.across() >= 0 && v.across() <= 1),
                "trail lifetime and blade-width texture coordinates remain bounded");
        check(vertices.size() == 8,
                "each retained pose interval submits one two-sided textured ribbon patch");
        check(drawn.size() == vertices.size(), "every sampled ribbon vertex reaches the consumer");
        check(lights.size() == vertices.size() && lights.stream().allMatch(light -> light == worldLight),
                "captured world light reaches every vertex equally on both sides");
        check(SwordTrailRenderData.light(worldLight, false) == worldLight
                        && SwordTrailRenderData.light(worldLight, true) == SwordTrailRenderData.FULL_BRIGHT,
                "emissive config switches between world light and full-bright without changing color");
        var eyeMaterial = PlayerEyeRenderLayer.eyeMaterial(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", "textures/particle/white_square.png"));
        check(PlayerEyeRenderLayer.EYE_ORDER > 0 && !eyeMaterial.hasBlending()
                        && eyeMaterial.pipeline().getDepthStencilState().writeDepth()
                        && PlayerEyeRenderLayer.SCLERA_Z < -4.0F
                        && PlayerEyeRenderLayer.PUPIL_Z < PlayerEyeRenderLayer.SCLERA_Z
                        && PlayerEyeRenderLayer.LID_Z < PlayerEyeRenderLayer.PUPIL_Z,
                "26.2 eyes use a later opaque cutout pass with explicit reverse-Z face separation");
        for (int i = 0; i < vertices.size(); i++) {
            var v = vertices.get(i);
            check(drawn.get(i).equals(expectedMatrix.transformPosition(new Vector3f(v.x(), v.y(), v.z())), .00001F),
                    "deferred vertices use the captured pose, not a later item's pose");
            check(colors.get(i) == v.color(), "exact per-frame RGB and lifetime alpha reach the final consumer");
        }
    }

    private static void verifySwordTrailPixelsAndReload() throws Exception {
        try (var contents = new TrailSpriteContents()) {
            var sprite = new TrailSprite(contents);
            var image = contents.vividMove$originalImage();
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) image.setPixel(x, y, 0x00112233);
            image.setPixel(12, 4, 0x40327BA8);
            check(SwordTrailResources.color(sprite, SwordTrailStyle.DEFAULT) == 0xFF327BA8,
                    "real sprite pixels keep RGB channel order and force 100% alpha");
            image.setPixel(12, 4, 0x8066CC22);
            check(SwordTrailResources.color(sprite, SwordTrailStyle.DEFAULT) == 0xFF327BA8,
                    "edge color is cached rather than scanned every rendered frame");
            var pack = (net.minecraft.server.packs.PackResources) java.lang.reflect.Proxy.newProxyInstance(
                    ItemAnimationConfigTest.class.getClassLoader(), new Class<?>[]{net.minecraft.server.packs.PackResources.class},
                    (proxy, method, values) -> method.getName().equals("packId") ? "trail-test" : null);
            var layers = new java.util.ArrayList<net.minecraft.server.packs.resources.Resource>();
            String low = "{\"defaults\":{\"alpha\":0.6},\"items\":{\"minecraft:diamond_sword\":{\"color\":\"#112233\"}}}";
            String high = "{\"items\":{\"minecraft:diamond_sword\":{\"alpha\":0.4}}}";
            for (String json : new String[]{low, high, "{\"defaults\":{\"alpha\":8}}"}) {
                layers.add(new net.minecraft.server.packs.resources.Resource(pack,
                        () -> new java.io.ByteArrayInputStream(json.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
            }
            var manager = (net.minecraft.server.packs.resources.ResourceManager) java.lang.reflect.Proxy.newProxyInstance(
                    ItemAnimationConfigTest.class.getClassLoader(), new Class<?>[]{net.minecraft.server.packs.resources.ResourceManager.class},
                    (proxy, method, values) -> layers);
            SwordTrailResources.reload(manager);
            var field = SwordTrailResources.class.getDeclaredField("settings");
            field.setAccessible(true);
            var settings = (SwordTrailSettings) field.get(null);
            check(settings.style("minecraft:diamond_sword").color() == 0x112233
                            && settings.style("minecraft:diamond_sword").alpha() == .4F,
                    "real resource stack merges pack priority and skips invalid layers");
            check(SwordTrailResources.color(sprite, settings.style("minecraft:diamond_sword")) == 0xFF112233,
                    "explicit pack color overrides texture pixels");
            check(SwordTrailResources.color(sprite, SwordTrailStyle.DEFAULT) == 0xFF66CC22,
                    "texture-only reload invalidates colors even when sprite ID is unchanged");
            layers.clear();
            SwordTrailResources.reload(manager);
            check(((SwordTrailSettings) field.get(null)).style("minecraft:diamond_sword").equals(SwordTrailStyle.DEFAULT),
                    "removing all pack files restores edge color and full alpha defaults");
        }
    }

    private static final class TrailSpriteContents extends net.minecraft.client.renderer.texture.SpriteContents
            implements com.vividmove.fabric.mixin.SwordTrailSpriteAccessor {
        private final com.mojang.blaze3d.platform.NativeImage image;
        private TrailSpriteContents() { this(new com.mojang.blaze3d.platform.NativeImage(16, 16, true)); }
        private TrailSpriteContents(com.mojang.blaze3d.platform.NativeImage image) {
            super(net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", "test_sword"),
                    new net.minecraft.client.resources.metadata.animation.FrameSize(16, 16), image);
            this.image = image;
        }
        @Override public com.mojang.blaze3d.platform.NativeImage vividMove$originalImage() { return image; }
    }

    private static final class TrailSprite extends net.minecraft.client.renderer.texture.TextureAtlasSprite {
        private TrailSprite(TrailSpriteContents contents) {
            super(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "textures/atlas/items.png"),
                    contents, 16, 16, 0, 0, 0);
        }
    }

    private static void verifyScaleAxes() {
        float[][] authored = {{2, 1, 1}, {1, 3, 1}, {1, 1, 4}, {1, 1, 1},
                {0.6F, 0.6F, 0.6F}, {1, 0, 1}, {1, -2, 1}};
        float[][] expected = {{2, 1, 1}, {1, 1, 3}, {1, 4, 1}, {1, 1, 1},
                {0.6F, 0.6F, 0.6F}, {1, 1, 0}, {1, 1, -2}};
        var bone = new PlayerAnimBone("item");
        for (int sample = 0; sample < authored.length; sample++) {
            bone.scale.set(authored[sample][0], authored[sample][1], authored[sample][2]);
            PoseStack enabled = new PoseStack();
            ItemAnimationTransform.apply(enabled, bone, true);
            for (int axis = 0; axis < 3; axis++) {
                Vector3f unit = new Vector3f().setComponent(axis, 1);
                Vector3f actual = enabled.last().pose().transformDirection(new Vector3f(unit));
                check(actual.equals(unit.mul(expected[sample][axis]), 0.00001F),
                        "scale follows rotation's X/X, Y/Z, Z/Y mapping without adding sign flips");
            }
            PoseStack disabled = new PoseStack();
            ItemAnimationTransform.apply(disabled, bone, false);
            check(disabled.last().pose().equals(new Matrix4f(), 0.00001F),
                    "disabled scaling ignores every mapped axis, including zero and negative values");
        }
    }

    private static PoseStack basePose() {
        PoseStack poses = new PoseStack();
        poses.translate(3, 2, 1);
        poses.mulPose(Axis.YP.rotation(0.3F));
        poses.scale(0.7F, 0.8F, 0.9F);
        return poses;
    }

    private static void loadSetting(boolean enabled) throws Exception {
        Files.writeString(CONFIG, "{\"ikEnabled\":true,\"itemAnimationScaling\":" + enabled + "}");
        VividMoveClientConfig.load();
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
