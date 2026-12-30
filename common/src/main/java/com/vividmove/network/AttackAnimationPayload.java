package com.vividmove.network;

import com.vividmove.VividMove;
import com.vividmove.combat.AttackType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record AttackAnimationPayload(int playerId, AttackType attackType, int phase, int freezeTick,
                                     float range, float arcDegrees, int maxTargets) implements CustomPacketPayload {
    public static final int START = 0;
    public static final int RELEASE = 1;
    public static final Type<AttackAnimationPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "attack_animation"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AttackAnimationPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.playerId);
                buffer.writeVarInt(payload.attackType.ordinal());
                buffer.writeVarInt(payload.phase);
                buffer.writeVarInt(payload.freezeTick);
                buffer.writeFloat(payload.range);
                buffer.writeFloat(payload.arcDegrees);
                buffer.writeVarInt(payload.maxTargets);
            },
            buffer -> new AttackAnimationPayload(
                    buffer.readVarInt(), AttackType.values()[Math.clamp(buffer.readVarInt(), 0, AttackType.values().length - 1)],
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readFloat(),
                    buffer.readFloat(), buffer.readVarInt()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
