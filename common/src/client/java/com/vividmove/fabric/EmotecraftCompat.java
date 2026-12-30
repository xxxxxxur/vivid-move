package com.vividmove.fabric;

import com.vividmove.VividMove;
import net.minecraft.client.player.AbstractClientPlayer;

import java.lang.reflect.Method;

/** Optional, loader-neutral bridge to Emotecraft's player emote state. */
final class EmotecraftCompat {
    private static final String PLAYER_INTERFACE =
            "io.github.kosmx.emotes.executor.emotePlayer.IEmotePlayerEntity";
    private static boolean resolved;
    private static boolean invocationFailureLogged;
    private static Class<?> emotePlayerType;
    private static Method isPlayingEmote;

    private EmotecraftCompat() {}

    static boolean isPlayingEmote(AbstractClientPlayer player) {
        resolve();
        if (emotePlayerType == null || isPlayingEmote == null
                || !emotePlayerType.isInstance(player)) return false;
        try {
            return Boolean.TRUE.equals(isPlayingEmote.invoke(player));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            if (!invocationFailureLogged) {
                invocationFailureLogged = true;
                VividMove.LOGGER.warn("Unable to read Emotecraft's active emote state", exception);
            }
            return false;
        }
    }

    private static void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            emotePlayerType = Class.forName(PLAYER_INTERFACE, false,
                    EmotecraftCompat.class.getClassLoader());
            isPlayingEmote = emotePlayerType.getMethod("isPlayingEmote");
        } catch (ClassNotFoundException ignored) {
            // Emotecraft is optional.
        } catch (ReflectiveOperationException | RuntimeException exception) {
            VividMove.LOGGER.warn("Emotecraft was found, but its emote-state API is unavailable", exception);
        }
    }
}
