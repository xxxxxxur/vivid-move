package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3d;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Render-thread bridge shared by the immediate and submitted item renderers. */
public final class SwordTrailClient {
    private static final Map<Key, Trail> TRAILS = new HashMap<>();
    private static final ThreadLocal<ArrayDeque<Context>> CONTEXTS = ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<Root> ENTITY_ROOT = new ThreadLocal<>();
    private static Object level;
    private static Object cameraType;

    private SwordTrailClient() {}

    public static void resourcesReloaded() { TRAILS.clear(); }

    static boolean visibleInView(boolean firstPersonItem, boolean cameraPlayer, boolean firstPersonView) {
        // First-person body renderers (including Punchy and First Person Model)
        // intentionally submit the camera player's held item with a third-person
        // display context. The user's setting describes the active camera view,
        // not the model transform selected by another renderer.
        return firstPersonItem || cameraPlayer && firstPersonView
                ? VividMoveClientConfig.firstPersonWeaponTrail() : true;
    }

    public static boolean needsCapture() {
        Context context = CONTEXTS.get().peek();
        return context != null && context.root != null && !context.captured;
    }

    public static void tick(Minecraft client) {
        updateEnvironment(client);
        if (client.level != null) {
            TRAILS.entrySet().removeIf(entry -> {
                var player = client.level.getPlayerByUUID(entry.getKey().player);
                return player == null || player.getItemInHand(entry.getKey().hand).getItem() != entry.getValue().item
                        || client.level.getGameTime() - entry.getValue().lastSeen > 20;
            });
        }
    }

    private static void updateEnvironment(Minecraft client) {
        if (level != client.level || cameraType != client.options.getCameraType()
                || !VividMoveClientConfig.swordTrail() || VividMoveClientConfig.swordTrailStrength() <= 0) {
            TRAILS.clear();
            ENTITY_ROOT.remove();
            level = client.level;
            cameraType = client.options.getCameraType();
        }
    }

    /** Called before the renderer appends any player/body/arm animation matrices. */
    public static void entityRoot(AbstractClientPlayer player, PoseStack poses, float partialTick,
                                  double x, double y, double z, int light) {
        if (!VividMoveClientConfig.swordTrail() || VividMoveClientConfig.swordTrailStrength() <= 0) return;
        ENTITY_ROOT.set(new Root(player, new Matrix4f(poses.last().pose()), new Vector3d(x, y, z),
                player.tickCount + partialTick, light, new Matrix4f(poses.last().pose())));
    }

    /** Captures the complete current player root for locally attached trail history. */
    public static void playerSpaceRoot(AbstractClientPlayer player, PoseStack poses) {
        Root root = ENTITY_ROOT.get();
        if (root == null || root.player != player) return;
        ENTITY_ROOT.set(new Root(root.player, root.pose, root.origin, root.time, root.light,
                new Matrix4f(poses.last().pose())));
    }

    /** Camera-space root for vanilla and replacement first-person hand renderers. */
    public static void firstPersonRoot(AbstractClientPlayer player, PoseStack poses,
                                       float partialTick, int light) {
        if (player == null || !VividMoveClientConfig.firstPersonWeaponTrail()) return;
        var position = player.getPosition(partialTick);
        entityRoot(player, poses, partialTick, position.x, position.y, position.z, light);
    }

    public static void begin(LivingEntity entity, ItemStack stack, ItemDisplayContext display) {
        Context context = new Context();
        CONTEXTS.get().push(context); // Also scope non-weapons/nested item renders.
        Minecraft client = Minecraft.getInstance();
        updateEnvironment(client);
        if (!(entity instanceof AbstractClientPlayer player) || client.level == null
                || !VividMoveClientConfig.swordTrail() || VividMoveClientConfig.swordTrailStrength() <= 0
                || VividMoveAnimations.isInventoryPlayerPreview() || player.isInvisible() || !player.isAlive()) return;
        boolean firstPerson = display.firstPerson();
        // This also covers body-rendering mods that draw the camera player's
        // full model using a third-person item context in first-person view.
        if (!visibleInView(firstPerson, client.getCameraEntity() == player,
                client.options.getCameraType().isFirstPerson())) return;
        if (!firstPerson && display != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                && display != ItemDisplayContext.THIRD_PERSON_LEFT_HAND) return;
        HumanoidArm arm = display == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || display == ItemDisplayContext.THIRD_PERSON_LEFT_HAND ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
        InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        Key key = new Key(player.getUUID(), hand, firstPerson);
        WeaponTrailProfile profile = SwordTrailResources.profile(stack);
        if (profile == WeaponTrailProfile.NONE || !VividMoveAnimations.playerAnimationsEnabled(player)) {
            TRAILS.remove(key);
            return;
        }
        SwordTrailStyle style = SwordTrailResources.style(stack, profile);
        if (!style.enabled() || style.alpha() <= 0) {
            TRAILS.remove(key);
            return;
        }
        Root root = ENTITY_ROOT.get();
        if (root == null || root.player != player) return;
        Trail trail = TRAILS.computeIfAbsent(key, ignored -> new Trail());
        int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : -1;
        if (trail.item != stack.getItem() || trail.player != player || trail.slot != slot) trail.history.clear();
        trail.item = stack.getItem();
        trail.player = player;
        trail.slot = slot;
        trail.lastSeen = client.level.getGameTime();
        if (VividMoveClientConfig.swordTrailTransitionDisable()
                && (VividMoveAnimations.isTrailTransitioning(player)
                || VividMoveAnimations.isChainTrailDelayed(player))) {
            // Optional clean gap during switch and attack transitions.
            trail.history.clear();
            trail.attack = null;
            return;
        }
        var attack = VividMoveAnimations.localAttack(player);
        int drawRevision = VividMoveAnimations.drawTrailRevision(player, hand);
        boolean emit;
        Object token;
        if (profile.emitsDuringUse(player.isUsingItem(), player.getUsedItemHand() == hand)) {
            emit = true;
            // Keep one continuous ribbon for the entire held-use session, including movement.
            token = new SpearUse(player.tickCount - player.getTicksUsingItem());
        } else if (attack != null && hand == InteractionHand.MAIN_HAND) {
            emit = attack.emitsSwordTrail();
            token = attack;
        } else if (drawRevision >= 0) {
            emit = true;
            token = new DrawUse(drawRevision);
        } else {
            emit = player.swinging && (player.swingingArm == null
                    ? hand == InteractionHand.MAIN_HAND : player.swingingArm == hand);
            token = player.tickCount - player.swingTime;
        }
        if (emit && !Objects.equals(trail.attack, token)) {
            trail.history.clear();
            trail.attack = token;
        }
        if (!emit && trail.history.isEmpty()) return;
        context.style = style;
        context.profile = profile;
        context.root = root;
        context.trail = trail;
        context.emit = emit;
    }

    public static void end() {
        var contexts = CONTEXTS.get();
        if (!contexts.isEmpty()) contexts.pop();
    }

    /** Called after the item model's own display transform, immediately before its pose is popped. */
    public static Mesh capture(PoseStack poses, net.minecraft.client.renderer.texture.TextureAtlasSprite sprite) {
        return capture(poses, style -> SwordTrailResources.color(sprite, style));
    }

    public static Mesh captureTrident(PoseStack poses, net.minecraft.resources.ResourceLocation texture) {
        Context context = CONTEXTS.get().peek();
        if (context == null || context.profile != WeaponTrailProfile.TRIDENT) return null;
        return capture(poses, style -> SwordTrailResources.color(texture, style));
    }

    private static Mesh capture(PoseStack poses, java.util.function.ToIntFunction<SwordTrailStyle> color) {
        Context context = CONTEXTS.get().peek();
        if (context == null || context.root == null || context.captured) return null;
        context.captured = true; // Composite models/foil passes contribute only one sample.
        Root root = context.root;
        boolean worldSpace = VividMoveClientConfig.swordTrailSpace()
                == VividMoveClientConfig.TrailSpace.WORLD;
        Matrix4f coordinatePose = worldSpace ? root.pose : root.playerPose;
        if (context.emit) {
            Matrix4f modelToRoot = new Matrix4f(coordinatePose).invert().mul(poses.last().pose());
            context.trail.history.sample(modelToRoot, root.origin, root.time, context.style,
                    color.applyAsInt(context.style), worldSpace);
        }
        List<SwordTrailHistory.Vertex> vertices = context.trail.history.mesh(root.time,
                VividMoveClientConfig.swordTrailStrength(), root.origin, context.style, worldSpace);
        return vertices.isEmpty() ? null : new Mesh(new Matrix4f(coordinatePose), vertices, root.light);
    }

    public record Mesh(Matrix4f pose, List<SwordTrailHistory.Vertex> vertices, int light) {}
    private record Key(UUID player, InteractionHand hand, boolean firstPerson) {}
    private record Root(AbstractClientPlayer player, Matrix4f pose, Vector3d origin, double time,
                        int light, Matrix4f playerPose) {}
    private record SpearUse(int startTick) {}
    private record DrawUse(int revision) {}
    private static final class Trail {
        final SwordTrailHistory history = new SwordTrailHistory();
        Object item, attack;
        AbstractClientPlayer player;
        int slot;
        long lastSeen;
    }
    private static final class Context {
        Root root;
        SwordTrailStyle style;
        WeaponTrailProfile profile;
        Trail trail;
        boolean emit, captured;
    }
}
