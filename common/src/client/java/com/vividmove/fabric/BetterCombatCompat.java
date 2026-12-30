package com.vividmove.fabric;

import com.vividmove.VividMove;
import net.minecraft.client.player.AbstractClientPlayer;

import java.lang.reflect.Method;

/** Optional bridge for Better Combat's legacy (1.21.1) KosmX Player Animator backend. */
public final class BetterCombatCompat {
    private static boolean resolved;
    private static boolean failed;
    private static Class<?> combatPlayer;
    private static Class<?> animatedPlayer;
    private static Method currentAttack;
    private static Method animationStack;
    private static Method stackActive;

    private BetterCombatCompat() {}

    /** Weapon eligibility, not swing state: yield input before Better Combat starts its windup. */
    static boolean controlsAttack(AbstractClientPlayer player) {
        resolve();
        if (failed || currentAttack == null || !combatPlayer.isInstance(player)) return false;
        try {
            return currentAttack.invoke(player) != null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            disable(exception);
            return false;
        }
    }

    /** Read the live per-player stack, including idle stances and fade-out on remote players. */
    public static boolean isAnimationActive(AbstractClientPlayer player) {
        resolve();
        if (failed || stackActive == null || !combatPlayer.isInstance(player)
                || !animatedPlayer.isInstance(player)) return false;
        try {
            Object stack = animationStack.invoke(player);
            return stack != null && Boolean.TRUE.equals(stackActive.invoke(stack));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            disable(exception);
            return false;
        }
    }

    private static void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            ClassLoader loader = BetterCombatCompat.class.getClassLoader();
            combatPlayer = Class.forName("net.bettercombat.api.EntityPlayer_BetterCombat", false, loader);
            animatedPlayer = Class.forName("dev.kosmx.playerAnim.impl.IAnimatedPlayer", false, loader);
            Method attack = combatPlayer.getMethod("getCurrentAttack");
            Method stack = animatedPlayer.getMethod("getAnimationStack");
            Method active = stack.getReturnType().getMethod("isActive");
            currentAttack = attack;
            animationStack = stack;
            stackActive = active;
        } catch (ClassNotFoundException ignored) {
            // No legacy backend: newer Better Combat releases already share PAL's priorities.
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            disable(exception);
        }
    }

    private static void disable(Throwable exception) {
        if (!failed) VividMove.LOGGER.warn("Disabling Better Combat Player Animator compatibility bridge", exception);
        failed = true;
    }
}
