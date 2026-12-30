# Vivid Move

Vivid Move adds expressive full-body movement, contextual item actions, animated eyes,
combat feedback, and polished traversal while preserving familiar Minecraft controls.
It supports both Fabric and NeoForge through one Universal JAR for each Minecraft version.

Vivid Move 为玩家加入更自然的全身移动、情境物品动作、动态眼睛、战斗反馈和移动细节，
同时尽量保持原版操作习惯。每个 Minecraft 版本提供一个同时兼容 Fabric 与 NeoForge 的 Universal JAR。

## Features

- Ground movement follows actual travel for local and remote players. Acceleration moves
  the hips first, followed by the chest and arms. Sprint banking follows changes in travel
  direction. Turning in place shifts weight onto the foot opposite the lifted leg.
- A first step starts over the support foot. Braking sets the free foot down before
  releasing the previous contact. The legs stay rigid as the hips move over planted
  feet. Step IK samples the collision surface ahead of each foot. The free leg
  clears a higher tread or reaches down after passing the edge. The support foot
  keeps its horizontal anchor unless a ledge correction takes priority.
- Dry crawling and ladder climbing use alternating straight limbs. Descending reverses the
  climbing cycle. While hanging, looking to either side opens that shoulder and braces the other.
- Sword sweeps, punches and mining transfer weight into the strike before the arm finishes
  its swing. A second sweep can flow into a shorter return cut. Confirmed hits slow
  the arm briefly according to armor and shield contact. A finishing blow follows
  through. Mining resistance follows the block and the clip's contact marker.
- Changing actions carries the last visible chest and arm rotation and angular
  velocity into the next pose. Speed lean keeps the existing `motionStretch` and
  `motionStretchStrength` settings. Player speed and teleport cues preserve limb length.
- Bow aim transforms the view direction into the rendered model frame for both hands.
  Short and full draws have separate releases. Local right-click gestures use the
  clicked face and active hand for buttons, levers, doors, menus and placement.
- Directional walking, running, jumping, swimming, riding, and elytra animation.
- **Animation → Airborne run leg spread (degrees)** adds pitch in each leg’s existing
  direction during the run-jump hold (default 10°, range 0–90°; 0 disables). It blends
  in over 1 tick and out over 4 ticks on landing or when the hold ends. The saved
  JSON setting is `runJumpLegSpreadDegrees`. Vertical speed scales the spread
  from 1.5× at the apex to 0.4× at 0.42 blocks/tick or faster, equally on ascent
  and descent. A new jump cancels any remaining landing spring. At takeoff, the running animation
  plays forward at 1.5× speed from 0–0.29 seconds to 0.29 seconds, or from
  0.29–0.58 seconds to 0.58 seconds, then resumes the configured airborne speed.
  The final advance step is capped to reach the endpoint without overshoot.
  Active item-running overlays use the same speed override.
  Airborne run playback defaults to 25% after the stride advance finishes.
  The speed slider supports 1–60% (`runJumpPlaybackSpeed` in JSON).
- Upright players partly in water with no ground support use in-air animations;
  submerged players and active swimmers keep swimming, while grounded wading is unchanged.
- Boat drivers use `boat_roll` while paddling and return to `boat` when they stop;
  other passengers stay seated. The torch hold pose comes from `torch_hold.json`.
- **Special Visual Effects** includes these independent client-side animations. Each
  defaults to on at 100% and has a 0–200% slider. Changing the visuals leaves block
  timing, pickup positions, collision and vehicle speed unchanged.
  - `chestJoin` slides the locks toward the seam of a double chest. When one half
    disappears, the remaining lock settles back at the center of its lid.
  - `dropPose` blends a nearby matching drop from its source into normal item
    spin over eight ticks. The client matches by item, distance and time within
    four ticks. Unmatched drops keep the normal animation.
  - `concreteCuring` reveals hardened concrete from the wet faces inward. If a
    falling block consumes the only water cell, the reveal starts at the base.
  - `anvilCracks` reveals the next damage texture across the anvil top. The top
    breaks into fragments only when the client also receives a break event.
  - `vehicleImpact` rocks boats and minecarts as they collide. A row of touching
    vehicles passes the motion along with decreasing strength, one contact per tick.
  - `potShatter` preserves the four patterns of a broken decorated pot. The
    panel closest to the impact separates first when a projectile or hit face
    can be identified. Matching drops take over as the pieces shrink.
  - `tripwireTension` sends a wave from the contact point to the hooks. Attach,
    press, release and break have distinct responses. Shears give a softer
    recoil when the client can identify a disarmed strand.
  - `railSwitch` pivots a flat junction around its common entry, with a brief
    vibration if a cart crosses during the switch. A second switch starts
    from the current angle.
  - `copperFlash` follows lightning and actual reductions in oxidation. The
    reveal travels across copper blocks, cut copper, stairs, slabs, grates,
    chiseled copper and bulbs. Waxed copper stays unchanged.

  Each JSON toggle has a matching strength field, such as `dropPoseStrength`
  (0–2, default 1). For concrete, anvils and copper, the slider adjusts animation duration.
- Context-aware combat, tools, shields, bows, spears, fishing rods, and block interaction.
- Item-specific running poses (weapons/tools, crossbows, and either torch hand)
  blend in and back out over 12 ticks, longer than the normal 6-tick movement
  and 8-tick landing blends. Only the replacement overlay changes: run clips,
  playback speed, phase synchronization, and base locomotion timing are unchanged.
  These overlays stay active through the run-jump hold, without restarting at
  each takeoff or briefly switching to stationary item holds.
- Weapon and tool attack/draw trails follow the final rendered working edge every frame in third
  person, including left-handed players, remote players, and animated item scaling.
  Your own trail is hidden in first-person view by default. **Visual → Weapon trails in first
  person** enables it for vanilla hands, Punchy, and first-person body model mods.
  **Visual → Weapon and tool trails** enables the effect; **Weapon/tool trail strength (%)**
  directly scales trail lifetime (0–200%, default 100%; 50% halves it and 200% doubles it). The JSON keys in
  `config/vivid_move-client.json` are `swordTrail`, `firstPersonWeaponTrail` (default false),
  `swordTrailStrength` (0.0–2.0), and `swordTrailEmissive` (default false).
  Trails are cosmetic and do not alter damage or hitboxes. Charging/holding a sword
  does not emit a trail. By default, each weapon/tool uses a working-edge pixel from its
  rendered texture. A binary-alpha 16×16 trail mask is stretched over each swept blade
  patch and advances with age. Surviving pixels are fully opaque: trails use no
  alpha blending and write depth. World light modulates the sampled RGB equally on both sides, including
  resource-pack textures, with no additional directional face shading or shadow pass.
  Trails draw after player skin and animated-eye layers with opaque cutout depth
  writes. The 26.2 material uses that version's reversed depth
  comparison, so trails remain visible against the world and sky while solid
  objects in front still occlude them.
  Axe and pickaxe trails cover only the head; spear trails cover only the tip and
  also emit while holding right-click/use. Maces and tridents use their heads, with
  the trident sampled inside its actual 3D renderer. Resource packs
  can override color, duration, fading, sampling location, and edge
  anchors globally or per item; see [Sword trail resources](docs/DATAPACKS.md#sword-trail-resources).
- Skin-aware animated eyes with blinking, gaze, damage response, and customization.
  Eye settings can read each selected skin region by its average, center pixel, or
  dominant color. Skin upload hooks are optional so compatible runtime texture
  sampling can keep the client usable when another rendering mod replaces them.
- Client-side visual fallbacks designed to remain useful on vanilla multiplayer servers.
- Take a Seat compatibility: Vivid Move's player poses pause while that player's
  sitting animation is active and resume on standing, including synced remote players.
  Take a Seat is optional; no extra dependency or configuration is needed.
- **Animation → Critical-hit camera stop** holds your camera at its current world
  position for the configured number of ticks when a critical hit connects. Your
  body and animations keep moving, view rotation and impact shake remain active,
  and the camera resumes following afterward. The setting defaults to off; the
  existing `criticalFreeze` and `criticalFreezeTicks` JSON keys are preserved.
- On 1.21.1, helmet model parts that copy the player head pose inherit its final
  rotation correction, keeping armor aligned with the animated head. This also
  applies to replacement humanoid armor models that use vanilla pose copying.
- Configurable IK, hit feedback, impact waves, motion effects, FOV, and idle animations.
  Hit reactions rotate around the scaled entity body center, including small mobs
  such as slimes and silverfish; squash stays anchored at the feet. Structural model
  roots are not treated as chest bones.
- Optional one-tick projectile render delay and death tilt toward horizontal knockback
  (both enabled by default under Visual settings; neither changes gameplay physics).
- Movement inertia also applies underwater: sprint swimming uses running inertia,
  while other underwater movement uses walking inertia and its relative strength.
  Acceleration spikes are integrated over multiple ticks, and motion baselines are
  rebased across teleports, dimension changes, and riding transitions to avoid pose-frame jumps.
  Water response is amplified to compensate for the smaller acceleration in fluids.
- Walking inertia defaults to 45% relative strength; existing saved values are preserved.
  Land walking inertia is 1.75 times stronger, including existing saved settings;
  running and underwater inertia retain their previous strengths.
- Idle turn-in-place legs interpolate their step phase on render frames; reversing
  turn direction eases through neutral instead of swapping the lifted leg abruptly.
- **Animation → Keep feet on ledges** smoothly rotates each leg about its hip toward
  the nearest collision top actually supporting the player, keeping leg pivots and
  lengths unchanged. When the player is too far over the edge, a smooth whole-body
  render shift of at most ⅛ block helps the legs reach. It defaults to on and works
  independently of step IK. `ledgeFootPlacement` controls both effects in the client
  JSON. Neither effect changes the player's position or collisions.
  Leaving an edge smoothly releases the leg and body correction into the airborne pose.
  Ledge correction also releases when moving toward an edge at 3.8 m/s or faster,
  or when the feet overlap a lower floor within half a block.
  Stair/slab IK takes 0.125 seconds (2.5 ticks) for a half-block rise, scaling with height.
  **Animation → Camera smooth** (`cameraSmooth`, default on) applies the same vertical
  step offset to the camera when step IK is enabled. Neither changes actual movement.
- Each stair rise eases in and out independently. On a descent of up to one block,
  the feet keep the measured walking cadence and the body settles without a jump
  landing pulse. The camera uses the same height curve when camera smoothing is on.
  A passive walk-off holds the walking pose for five ticks, or up to seven with
  a nearby tread. An upward impulse starts a jump immediately. Running jumps
  keep their configurable hold and smoothly narrow the leg spread through vertical.
- A shield block makes the shield arm yield before the torso follows. The matching
  local swing recoils once, with a short camera response and a burst of white sparks.
  The client listens for the vanilla block event on 1.21.1 and the shield sound
  packet on newer versions. The existing hit feedback and camera settings apply.
- Sneaking uses shorter, quieter steps and restrained arm swing. An uppercut lifts
  the torso slightly while keeping the crouched stance. Pushing into a wall or
  reaching the safe edge of a block while sneaking shifts the local player's weight.
- Sword cuts and punches adapt to movement, retreat, airborne and confined poses.
  Pickaxes, shovels, hoes and axes each have five directional attacks. Their
  resource-pack mappings live in `animation_rules.json`. The normal attack type
  continues to control the server trace, timing and damage.
- A connected swing checks the weapon once even if it catches several targets.
  With server combat enabled the hit packet confirms contact. On vanilla servers,
  a fresh hurt event on the targeted entity within eight ticks provides the cue.
  Blocked or unconfirmed swings leave out the normal hit flash and camera kick.
- **Visual → High fall camera dip** and **Water entry camera dip** have separate
  toggles and strength sliders. The default minimum drop is three blocks, adjustable
  from 2 to 16. Solid ground has a short rebound. Water has a slower return.
  The client settings are `landingCamera`, `landingCameraStrength`,
  `waterLandingCamera`, `waterLandingCameraStrength` and `landingCameraHeight`.
  Camera motion only changes the rendered height.
- Generic item switching keeps its original six-tick timing and small hand flick.
  The item has a larger scale change (30% to full size, with the original settling
  curve) and rotation (160 degrees); sword/tool draw clips retain their original
  timing and selection behavior. Generic item scale/spin use cubic Bézier easing
  with smooth starts and stops; authored draw clips retain their existing overlays.

**Animation → PAL head compatibility** (`palHeadCompatibility`, default off) publishes
head tracking, crouch head offset, head hit motion, and sleepy head droop through PAL.
Enable it for custom armor renderers that consume PAL bone transforms. Disabling it
restores the original model/render correction path. Renderers that ignore PAL still
need their own integration; this option does not guarantee support for every armor mod.

## Development

After a Fabric build has cached its dependencies, run `python3 scripts/test_visual_motion.py`
for isolated rowing, motion-curve, projectile-visibility, death-direction, Take a Seat,
weapon/tool trail profiles, falling-delay timing, ledge eligibility, and animation resource checks. An in-game check is still
needed to judge animation appearance. The 26.2 `verifyItemAnimationConfig` task also
checks trail config migration/persistence, deferred trail vertex submission,
actual sprite/trident pixel sampling, pack layering, camera config persistence, step timing,
uppercut blends, scaled mob hit pivots, uniform trail light submission, and resource-reload
cache invalidation. Mining uses terrain/moving-block materials across versions to avoid
applying item lighting on top of baked terrain shading.

For unobfuscated 26.2 builds, validate the enabled mixins against the cached game
bytecode before launching. Supply both common and client Minecraft JARs for Fabric,
or the merged Minecraft JAR for NeoForge:

```shell
java -cp libs/javassist-3.30.2-GA.jar scripts/VerifyMixinTargets.java <mod.jar> <minecraft.jar> [<minecraft-client.jar>]
```

This checks target methods, callback argument types, invocation sites, and explicit
accessors/invokers. It does not replace an actual client launch or test third-party
mixins whose target mods are absent.

The 26.2 `check`/`build` tasks also run `verifyMiningFeedback`. It exercises the
production block-tilt transform and submission code against Minecraft's classes,
including matching model/crack poses, captured per-vertex tint/light through the
final vertex consumer, translucency, and retiring-block rendering. On Fabric,
an actual terrain-tessellator fixture checks that
neighboring blocks shade the quad's corners with AO enabled and that disabling
AO preserves vanilla flat shading. That fixture needs registry bootstrap, so it
is skipped outside an active FML loader in the standalone NeoForge test; the
lighting-copy, vertex-output, transform, and submission checks run on both loaders.

The 1.21.1 and 1.21.11 builds run `verifySwordTrailBuffer` for deferred trail
ordering. The legacy fixture checks complete-batch ordering, source isolation,
and one-shot flushing on Fabric; its `RenderType` registry bootstrap requires an
active FML loader on NeoForge, so that standalone fixture is skipped there.
The modern fixtures use actual game collectors to check that trails run after
eyes/skin even when captured first; 26.2 also checks reverse-Z depth testing,
opaque cutout routing, depth writes, and the dedicated eye-layer ordering in
`verifyItemAnimationConfig`.

Animated mining blocks retain Minecraft's ambient occlusion and biome lighting
on 1.21.1, 1.21.11, 26.2, 26.3, and 26.4. They respect the game's ambient-occlusion setting;
26.2 freezes the terrain tessellator's per-corner light and color before submission
instead of replacing them with a single averaged light value.
Block-targeted clicks go straight to vanilla mining without a combat tap/hold
delay. Replacement effects exclude raycast misses, fluid-only states, blocks
with block entities (including chests and shulker boxes), and blocks the player
cannot break. Waterlogged terrain models remain supported.

Both built-in packs have a Vivid Move logo, English/Chinese titles and
descriptions, and English fallbacks. Their labels live in the base mod's language
files so they remain available independently of pack activation. Pack metadata
is generated for each Minecraft version and separately for resources and data.
Run `python3 scripts/test_builtin_packs.py [release.jar ...]` to check icons,
localization and pack formats. The 26.2 Fabric build also decodes both metadata
files using Minecraft's actual codecs via `verifyBuiltInPackMetadata`; registry
bootstrap requires FML in NeoForge, so that fixture runs on Fabric only.
NeoForge mod-list artwork uses `iconFile` on 26.x and the legacy `logoFile`
property on older targets, preserving their logos without the modern warning.

**Animation → Item animation scaling** controls the final held-item animation
scale, including authored keyframes and draw/switch effects. It defaults to on;
turning it off preserves animated position/rotation and vanilla item sizing.
Scale uses the same axes as item rotation: animation X maps to item X, Y to Z,
and Z to Y, without introducing sign flips. Uniform scaling is unchanged.
Pickup, block, and player-body scaling are unaffected. The client JSON setting
is `itemAnimationScaling` in `config/vivid_move-client.json`, and saving the
in-game config applies it without restarting animations. Both 26.2 loader builds
test default migration, persistence, live toggling, and zero/non-uniform scale
using the actual config and transform code in an isolated test directory.

## Layout

- `common/`: combat state, action model, shared assets and future networking contracts.
- `fabric/`: Fabric entrypoints, input hooks and Fabric networking.
- `neoforge/`: NeoForge mod entrypoint, event bus and payload registration.
- `versions/`: Java, loader, API, Cloth Config and Player Animation Library versions.
- `docs/ARCHITECTURE.md`: boundaries for the control/combat rewrite.
- `docs/DATAPACKS.md`: attack-action library and weapon-definition formats.

## Build targets

For a universal release, set `mod_version` in `gradle.properties` and run
`bash build_all_mac.sh` (add `--offline` when dependencies are already cached).
The script builds both loaders for 1.21.1, 1.21.11, 26.2, 26.3, and 26.4, then writes one
universal JAR per Minecraft version into `releases/`. It reads the version from
Gradle, so the release script no longer needs a separate version edit.

```shell
./gradlew build -Ptarget_mc=1.20.1 -Ptarget_loader=fabric
./gradlew build -Ptarget_mc=1.20.1 -Ptarget_loader=neoforge
./gradlew build -Ptarget_mc=1.21.1 -Ptarget_loader=fabric
./gradlew build -Ptarget_mc=1.21.1 -Ptarget_loader=neoforge
./gradlew build -Ptarget_mc=1.21.11 -Ptarget_loader=fabric
./gradlew build -Ptarget_mc=1.21.11 -Ptarget_loader=neoforge
./gradlew build -Ptarget_mc=26.2 -Ptarget_loader=fabric
./gradlew build -Ptarget_mc=26.2 -Ptarget_loader=neoforge
./gradlew build -Ptarget_mc=26.3 -Ptarget_loader=fabric
./gradlew build -Ptarget_mc=26.3 -Ptarget_loader=neoforge
./gradlew build -Ptarget_mc=26.4 -Ptarget_loader=fabric
./gradlew build -Ptarget_mc=26.4 -Ptarget_loader=neoforge
```

The declared 1.20.1 targets are incomplete ports, not current release artifacts.
They still have shared-code API errors (including `RegistryFriendlyByteBuf`).
The legacy NeoForge coordinate is `net.neoforged:forge:1.20.1-47.1.106`; newer
targets use `net.neoforged:neoforge`. The current release builds for 1.21.1,
1.21.11, 26.2, 26.3, and 26.4 on both loaders.

Minecraft 1.20.1 uses Java 17, the 1.21 targets use Java 21, and 26.x uses Java 25. Each target must be built in a fresh Gradle invocation because Loom selects its platform during configuration.

The 26.2 target keeps the combat, movement, eye, particle, vehicle, and Player Animation Library integrations. Block-mining tilt and its crack overlay use 26.2's extracted block-model submissions, including the break shrink and tool-use bounce. The legacy deferred model-outline hook remains disabled because its old submission type was removed.

The 26.3 and 26.4 targets carry those systems onto Mojang's RenderPearl and structured-swing APIs. Three hooks into the removed legacy first-person item renderer (first-person weapon trails, Punchy first-person capture, and the fishing-line hand anchor) are omitted until equivalent hooks are available in `FirstPersonHandsAndItemsRenderer`; third-person animation and effects remain enabled.

The 26.4 target uses PAL 1.3.1 and Cloth Config 26.4.173. It uses the new texture providers, the world text render type for trails, and separate tint and per-vertex brightness for mining feedback.

The project declares the standard Intel Homebrew JDK locations in `gradle.properties`. If Homebrew is installed under Apple Silicon's `/opt/homebrew`, update `org.gradle.java.installations.paths` accordingly.

The dependency coordinates are intentionally centralized. Before the first release, verify the 1.20.1 PAL artifact and the 1.21.11 NeoForge/PAL pair against the selected upstream distributions; artifact availability differs by loader and repository.

### Better Combat and TACZ compatibility (1.5.2)

Minecraft 1.21.1 Better Combat uses KosmX Player Animator. Vivid Move detects that
optional backend and yields its PAL layers, head/IK corrections, root inertia,
and cached final pose while the player's Player Animator stack is active. This
includes Better Combat weapon stances and attack fades, for local and remote
players. Normal Vivid Move animation resumes when the stack becomes inactive.
Better Combat's eligible weapons bypass Vivid Move's custom attack input and
vanilla-swing prediction. Keep both Player Animator and PAL installed: each mod
still uses its own animation library. Newer PAL-based Better Combat releases
continue to use the existing PAL priority handling.

TACZ items implementing `com.tacz.guns.api.item.IGun` are automatically added to
`disableFullBodyItems` on config load/save. This covers gun-pack variants sharing
those registered item types, preserves existing user entries, and excludes ammo
and attachments. Holding a listed item in either hand also suppresses Vivid Move's
root/head corrections and custom attack input.

Run `python3 scripts/test_legacy_combat_compat.py` for isolated optional-API checks.
These checks and release builds do not replace an in-game test with the mods installed.

### ParCool compatibility

NeoForge 1.20.1 and 1.21.1 compile against pinned ParCool 3.4.3.3 Modrinth
artifacts. `check` verifies that the selected JAR still exposes one of the two
supported animation APIs. To include it in a development client, add
`-Pparcool_runtime=true`.

ParCool's 1.21.11 support currently exists only on its upstream
`1.21.11-NF` branch. After building that branch, compile and launch against the
real local JAR with
`-Pparcool_jar=/absolute/path/to/ParCool-1.21.11-3.4.3.3-NF.jar`; add
`-Pparcool_runtime=true` for a startup test. ParCool is not published for 26.2.
The compatibility bridge detects both its older PlayerAnimator API and newer
attachment API at runtime. When ParCool takes ownership of a pose, Vivid Move
blends its normal PAL layers out over eight ticks instead of cutting them in a
single frame. Renderer corrections still stand down immediately so they do not
distort the parkour animation; the normal layers blend back in after ParCool
releases the pose.
