package com.vividmove.network;

import com.vividmove.VividMove;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record AttackIntentPayload(int heldTicks, int[] entityIds, int[] penetrationDepths,
                                  float attackStrength,
                                  boolean critical) implements CustomPacketPayload {
    public static final Type<AttackIntentPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "attack_intent"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AttackIntentPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.heldTicks);
                buffer.writeVarIntArray(payload.entityIds);
                buffer.writeVarIntArray(payload.penetrationDepths);
                buffer.writeFloat(payload.attackStrength);
                buffer.writeBoolean(payload.critical);
            },
            buffer -> new AttackIntentPayload(buffer.readVarInt(), buffer.readVarIntArray(64),
                    buffer.readVarIntArray(64), buffer.readFloat(), buffer.readBoolean()));

    public AttackIntentPayload {
        heldTicks = Math.clamp(heldTicks, 0, 200);
        entityIds = entityIds == null ? new int[0] : java.util.Arrays.copyOf(entityIds, Math.min(entityIds.length, 64));
        penetrationDepths = penetrationDepths == null ? new int[0]
                : java.util.Arrays.copyOf(penetrationDepths, Math.min(penetrationDepths.length, entityIds.length));
        for (int i = 0; i < penetrationDepths.length; i++) penetrationDepths[i] = Math.clamp(penetrationDepths[i], 0, 16);
        attackStrength = Float.isFinite(attackStrength) ? Math.clamp(attackStrength, 0.0F, 1.0F) : 0.0F;
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
