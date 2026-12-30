package com.vividmove.fabric;

import com.vividmove.network.EyeSettingsData;
import com.vividmove.network.EyeSettingsPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Client-first eye settings; optional server relay supplies per-owner overrides. */
public final class PlayerEyeSettingsClient {
    private static final Map<UUID, Settings> REMOTE = new HashMap<>();
    private static final Settings REMOTE_EYES_DISABLED = new Settings(false,
            new VividMoveClientConfig.EyeRegion(0, 0, 1, 1),
            new VividMoveClientConfig.EyeRegion(0, 0, 1, 1),
            0.0F, 0.0F, 20, 20);
    private static EyeSettingsData cachedLocalData;
    private static EyeSettingsData cachedSettingsData;
    private static Settings cachedLocalSettings;
    private static long cachedLocalRevision = Long.MIN_VALUE;

    private PlayerEyeSettingsClient() {}

    public static void apply(EyeSettingsPayload payload) {
        REMOTE.put(payload.playerId(), from(payload.settings()));
    }

    public static Settings forPlayer(AbstractClientPlayer player) {
        if (player == Minecraft.getInstance().player) return local();
        Settings remote = REMOTE.get(player.getUUID());
        // Never guess another player's face regions from this client's skin
        // settings. A modded server relays the owner's authoritative settings;
        // on a vanilla server (client-only installation) remote eyes stay off.
        return remote != null ? remote : REMOTE_EYES_DISABLED;
    }

    public static EyeSettingsData localData() {
        long revision = VividMoveClientConfig.settingsRevision();
        if (cachedLocalData != null && cachedLocalRevision == revision) return cachedLocalData;
        var sclera = VividMoveClientConfig.sclera();
        var pupil = VividMoveClientConfig.pupil();
        cachedLocalData = new EyeSettingsData(VividMoveClientConfig.eyesEnabled(),
                sclera.x(), sclera.y(), sclera.width(), sclera.height(),
                pupil.x(), pupil.y(), pupil.width(), pupil.height(),
                VividMoveClientConfig.eyeHorizontal(), VividMoveClientConfig.eyeVertical(),
                VividMoveClientConfig.blinkMinTicks(), VividMoveClientConfig.blinkMaxTicks());
        cachedLocalRevision = revision;
        return cachedLocalData;
    }

    public static void reset() {
        REMOTE.clear();
    }

    private static Settings local() {
        EyeSettingsData data = localData();
        if (cachedLocalSettings == null || !data.equals(cachedSettingsData)) {
            cachedSettingsData = data;
            cachedLocalSettings = from(data);
        }
        return cachedLocalSettings;
    }

    private static Settings from(EyeSettingsData data) {
        return new Settings(data.enabled(),
                new VividMoveClientConfig.EyeRegion(data.scleraX(), data.scleraY(),
                        data.scleraWidth(), data.scleraHeight()),
                new VividMoveClientConfig.EyeRegion(data.pupilX(), data.pupilY(),
                        data.pupilWidth(), data.pupilHeight()),
                data.horizontalMovement(), data.verticalMovement(),
                data.blinkMinTicks(), data.blinkMaxTicks());
    }

    public record Settings(boolean enabled, VividMoveClientConfig.EyeRegion sclera,
                           VividMoveClientConfig.EyeRegion pupil,
                           float horizontalMovement, float verticalMovement,
                           int blinkMinTicks, int blinkMaxTicks) {
    }
}
