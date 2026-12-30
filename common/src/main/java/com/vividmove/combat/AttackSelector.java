package com.vividmove.combat;

import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AttackSelector {
    private static final Map<UUID, Boolean> NEXT_SWEEP_RIGHT = new ConcurrentHashMap<>();

    private AttackSelector() {}

    public static AttackType select(ServerPlayer player) {
        if (!player.onGround() && player.fallDistance > 0.35F) return AttackType.SMASH;
        if (player.isCrouching()) return AttackType.UPPERCUT;
        if (player.isSprinting() && player.zza > 0.0F) return AttackType.THRUST;
        boolean right = NEXT_SWEEP_RIGHT.compute(player.getUUID(), (ignored, old) -> old == null || !old);
        return right ? AttackType.SWEEP_RIGHT : AttackType.SWEEP_LEFT;
    }
}

