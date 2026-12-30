package com.vividmove.fabric;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Optional Mod Menu bridge; Fabric only loads this entrypoint when Mod Menu is present. */
public final class VividMoveModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return VividMoveClientConfig::screen;
    }
}
