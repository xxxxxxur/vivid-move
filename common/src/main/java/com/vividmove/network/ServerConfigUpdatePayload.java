package com.vividmove.network;

import com.vividmove.VividMove;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Administrator request; the receiving server must verify permission level 2. */
public record ServerConfigUpdatePayload(boolean combatEnabled) implements CustomPacketPayload {
    public static final Type<ServerConfigUpdatePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "server_config_update"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ServerConfigUpdatePayload> CODEC = StreamCodec.of(
            (buffer, payload) -> buffer.writeBoolean(payload.combatEnabled),
            buffer -> new ServerConfigUpdatePayload(buffer.readBoolean()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
