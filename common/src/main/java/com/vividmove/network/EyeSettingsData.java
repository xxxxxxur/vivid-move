package com.vividmove.network;

import net.minecraft.network.RegistryFriendlyByteBuf;

/** Compact, validated player eye settings shared through a modded server. */
public record EyeSettingsData(boolean enabled,
                              int scleraX, int scleraY, int scleraWidth, int scleraHeight,
                              int pupilX, int pupilY, int pupilWidth, int pupilHeight,
                              float horizontalMovement, float verticalMovement,
                              int blinkMinTicks, int blinkMaxTicks) {
    public EyeSettingsData {
        scleraX = clamp(scleraX, 0, 7);
        scleraY = clamp(scleraY, 0, 7);
        scleraWidth = clamp(scleraWidth, 1, 8 - scleraX);
        scleraHeight = clamp(scleraHeight, 1, 8 - scleraY);
        pupilX = clamp(pupilX, 0, 7);
        pupilY = clamp(pupilY, 0, 7);
        pupilWidth = clamp(pupilWidth, 1, 8 - pupilX);
        pupilHeight = clamp(pupilHeight, 1, 8 - pupilY);
        horizontalMovement = Float.isFinite(horizontalMovement)
                ? clamp(horizontalMovement, 0.0F, 2.0F) : 0.72F;
        verticalMovement = Float.isFinite(verticalMovement)
                ? clamp(verticalMovement, 0.0F, 2.0F) : 0.55F;
        blinkMinTicks = clamp(blinkMinTicks, 10, 300);
        blinkMaxTicks = clamp(blinkMaxTicks, blinkMinTicks, 600);
    }

    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeBoolean(enabled);
        buffer.writeByte(scleraX); buffer.writeByte(scleraY);
        buffer.writeByte(scleraWidth); buffer.writeByte(scleraHeight);
        buffer.writeByte(pupilX); buffer.writeByte(pupilY);
        buffer.writeByte(pupilWidth); buffer.writeByte(pupilHeight);
        buffer.writeFloat(horizontalMovement); buffer.writeFloat(verticalMovement);
        buffer.writeVarInt(blinkMinTicks); buffer.writeVarInt(blinkMaxTicks);
    }

    public static EyeSettingsData read(RegistryFriendlyByteBuf buffer) {
        return new EyeSettingsData(buffer.readBoolean(),
                buffer.readUnsignedByte(), buffer.readUnsignedByte(),
                buffer.readUnsignedByte(), buffer.readUnsignedByte(),
                buffer.readUnsignedByte(), buffer.readUnsignedByte(),
                buffer.readUnsignedByte(), buffer.readUnsignedByte(),
                buffer.readFloat(), buffer.readFloat(),
                buffer.readVarInt(), buffer.readVarInt());
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
