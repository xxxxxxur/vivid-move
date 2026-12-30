package com.vividmove.network;

import com.vividmove.VividMove;
import com.vividmove.combat.AttackType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record HitFeedbackPayload(int attackerId, int targetId, AttackType attackType,
                                 int impactWaveMode) implements CustomPacketPayload {
    public static final Type<HitFeedbackPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "hit_feedback"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HitFeedbackPayload> CODEC = StreamCodec.of(
            (buffer, value) -> {
                buffer.writeVarInt(value.attackerId);
                buffer.writeVarInt(value.targetId);
                buffer.writeVarInt(value.attackType.ordinal());
                buffer.writeVarInt(value.impactWaveMode);
            }, buffer -> new HitFeedbackPayload(buffer.readVarInt(), buffer.readVarInt(),
                    AttackType.values()[Math.clamp(buffer.readVarInt(), 0, AttackType.values().length - 1)],
                    Math.clamp(buffer.readVarInt(), 0, 3)));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
