package com.vividmove.network;

import com.vividmove.VividMove;
import com.vividmove.combat.AttackType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ChargeStartPayload(AttackType attackType) implements CustomPacketPayload {
    public static final Type<ChargeStartPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "charge_start"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChargeStartPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> buffer.writeVarInt(payload.attackType.ordinal()),
            buffer -> new ChargeStartPayload(AttackType.values()[Math.clamp(buffer.readVarInt(), 0, AttackType.values().length - 1)]));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
