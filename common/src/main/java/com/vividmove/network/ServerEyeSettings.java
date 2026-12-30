package com.vividmove.network;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-thread-owned online-player eye settings cache. */
public final class ServerEyeSettings {
    private static final Map<UUID, EyeSettingsData> SETTINGS = new HashMap<>();

    private ServerEyeSettings() {}

    public static EyeSettingsPayload update(UUID playerId, EyeSettingsData settings) {
        SETTINGS.put(playerId, settings);
        return new EyeSettingsPayload(playerId, settings);
    }

    public static Collection<EyeSettingsPayload> all() {
        return SETTINGS.entrySet().stream()
                .map(entry -> new EyeSettingsPayload(entry.getKey(), entry.getValue()))
                .toList();
    }

    public static void remove(UUID playerId) { SETTINGS.remove(playerId); }
}
