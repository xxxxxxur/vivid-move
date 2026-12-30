package com.vividmove.fabric;

import com.vividmove.VividMove;
import net.minecraft.client.player.AbstractClientPlayer;

import java.lang.reflect.Method;

/** Optional, version-tolerant bridge to ParCool's active player animation. */
final class ParCoolCompat {
    private enum Api { NONE, LEGACY_PLAYER_ANIMATOR, MODERN_ATTACHMENT }

    private static boolean resolved;
    private static boolean failed;
    private static Api api = Api.NONE;
    private static Class<?> legacyHolder;
    private static Method legacyGetAnimator;
    private static Method legacyGetTransformation;
    private static Method modernGetAnimation;
    private static Method modernHasAnimator;

    private ParCoolCompat() {}

    static boolean isAnimationActive(AbstractClientPlayer player) {
        resolve();
        if (failed || api == Api.NONE) return false;
        try {
            if (api == Api.LEGACY_PLAYER_ANIMATOR) {
                if (!legacyHolder.isInstance(player)) return false;
                Object animator = legacyGetAnimator.invoke(player);
                return animator != null && legacyGetTransformation.invoke(animator) != null;
            }
            Object animation = modernGetAnimation.invoke(null, player);
            return animation != null && Boolean.TRUE.equals(modernHasAnimator.invoke(animation));
        } catch (ReflectiveOperationException | LinkageError exception) {
            // ParCool is optional and has changed animation APIs between game
            // versions. Disable a stale bridge instead of breaking rendering.
            failed = true;
            VividMove.LOGGER.warn("Disabling ParCool animation compatibility bridge", exception);
            return false;
        }
    }

    private static void resolve() {
        if (resolved) return;
        resolved = true;
        ClassLoader loader = ParCoolCompat.class.getClassLoader();
        try {
            legacyHolder = Class.forName(
                    "com.alrex.parcool.client.animation.system.IPlayerAnimatorHolder", false, loader);
            legacyGetAnimator = legacyHolder.getMethod("getParCoolPlayerAnimator");
            Class<?> animator = Class.forName(
                    "com.alrex.parcool.client.animation.system.PlayerAnimator", false, loader);
            legacyGetTransformation = animator.getMethod("getCurrentTransformation");
            api = Api.LEGACY_PLAYER_ANIMATOR;
            VividMove.LOGGER.info("Enabled ParCool PlayerAnimator compatibility");
            return;
        } catch (ClassNotFoundException | NoSuchMethodException ignored) {
            // Newer ParCool releases replaced PlayerAnimator with an attachment.
        }
        try {
            Class<?> animation = Class.forName(
                    "com.alrex.parcool.common.attachment.client.Animation", false, loader);
            modernGetAnimation = animation.getMethod(
                    "get", net.minecraft.world.entity.player.Player.class);
            modernHasAnimator = animation.getMethod("hasAnimator");
            api = Api.MODERN_ATTACHMENT;
            VividMove.LOGGER.info("Enabled ParCool attachment animation compatibility");
        } catch (ClassNotFoundException | NoSuchMethodException ignored) {
            // ParCool is not installed (the normal Fabric/26.2 case).
        }
    }
}
