package com.vividmove.config;

import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.ConfigHolder;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;

public final class VividMoveServerConfig {
    private static ConfigHolder<Data> configHolder;

    private VividMoveServerConfig() {}

    public static synchronized void load() {
        boolean alreadyRegistered = configHolder != null;
        ConfigHolder<Data> holder = holder();
        if (alreadyRegistered) holder.load();
        holder.save();
    }

    public static synchronized boolean specialCombatEnabled() {
        return holder().getConfig().specialCombatEnabled;
    }

    public static synchronized void setSpecialCombatEnabled(boolean enabled) {
        holder().getConfig().specialCombatEnabled = enabled;
        holder().save();
    }

    private static ConfigHolder<Data> holder() {
        if (configHolder == null) {
            configHolder = AutoConfig.register(Data.class, GsonConfigSerializer::new);
        }
        return configHolder;
    }

    @Config(name = "vivid_move-server")
    public static final class Data implements ConfigData {
        public boolean specialCombatEnabled = true;
    }
}
