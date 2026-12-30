package com.vividmove.network;

import com.vividmove.VividMove;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CombatConfigPayload(boolean enabled, boolean canEdit) implements CustomPacketPayload {
    public static final Type<CombatConfigPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "combat_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CombatConfigPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeBoolean(payload.enabled);
                buffer.writeBoolean(payload.canEdit);
            },
            buffer -> new CombatConfigPayload(buffer.readBoolean(), buffer.readBoolean()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
