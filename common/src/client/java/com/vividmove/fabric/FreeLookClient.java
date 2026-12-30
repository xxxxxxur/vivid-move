package com.vividmove.fabric;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** Key-bound camera-only look offset. Player aim, movement and server rotation never change. */
public final class FreeLookClient {
    private static KeyMapping key;
    private static float yaw, pitch;

    private FreeLookClient() {}

    public static void register(KeyMapping mapping) { key = mapping; }
    private static boolean keyActive() { return key != null && key.isDown(); }
    public static boolean active() { return keyActive(); }
    public static boolean capturesInput() { return keyActive(); }
    public static float yaw() { return active() ? yaw : 0.0F; }
    public static float pitch() { return active() ? pitch : 0.0F; }

    /** Consumes MouseHandler's final sensitivity-adjusted turn values directly. */
    public static void captureTurnDelta(LocalPlayer player, double horizontal, double vertical) {
        float dy = (float) horizontal * 0.15F;
        float dp = (float) vertical * 0.15F;
        yaw = Mth.clamp(yaw + dy, -50.0F, 50.0F);
        pitch = Mth.clamp(pitch + dp, -50.0F, 50.0F);
    }

    public static void tick() {
        if (keyActive()) return;
        yaw = 0.0F;
        pitch = 0.0F;
    }
}
