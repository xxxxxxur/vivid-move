package com.vividmove.network;

import com.vividmove.VividMove;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client-to-server update; the server always supplies the authoritative player UUID. */
public record EyeSettingsUpdatePayload(EyeSettingsData settings) implements CustomPacketPayload {
    public static final Type<EyeSettingsUpdatePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "eye_settings_update"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EyeSettingsUpdatePayload> CODEC = StreamCodec.of(
            (buffer, payload) -> payload.settings.write(buffer),
            buffer -> new EyeSettingsUpdatePayload(EyeSettingsData.read(buffer)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
