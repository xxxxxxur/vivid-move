package com.vividmove.network;

import com.vividmove.VividMove;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** Server-to-client settings for one online player. */
public record EyeSettingsPayload(UUID playerId, EyeSettingsData settings) implements CustomPacketPayload {
    public static final Type<EyeSettingsPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "eye_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EyeSettingsPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeUUID(payload.playerId);
                payload.settings.write(buffer);
            },
            buffer -> new EyeSettingsPayload(buffer.readUUID(), EyeSettingsData.read(buffer)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
