package com.vividmove.fabric;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

/** Optional, loader-neutral detection of Take a Seat's per-player pose. */
final class TakeASeatCompat {
    private static final ResourceLocation SIT_LAYER =
            ResourceLocation.fromNamespaceAndPath("takeaseat", "sit");

    private TakeASeatCompat() {}

    static boolean isSitting(AbstractClientPlayer player) {
        try {
            // TAS uses this layer for both local and networked sitting poses;
            // its static isSitting() flag only describes the local player.
            // Read the live layer so sit/stand changes after our tick are also
            // respected, without stopping or restarting either mod's clocks.
            var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, SIT_LAYER);
            return layer != null && layer.isActive();
        } catch (IllegalArgumentException ignored) {
            // PAL may not have initialized this player yet. An absent TAS
            // installation simply has no layer and needs no special handling.
            return false;
        }
    }
}
