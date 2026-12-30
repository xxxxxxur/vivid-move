package com.vividmove.fabric;

import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.textures.GpuTexture;

/** Optional, reflection-only access to NeoForge's GPU validation wrappers. */
public final class NeoForgeGpuValidationCompat {
    private static final String VALIDATION_TEXTURE =
            "net.neoforged.neoforge.client.blaze3d.validation.ValidationGpuTexture";
    private static final String VALIDATION_DEVICE =
            "net.neoforged.neoforge.client.blaze3d.validation.ValidationGpuDevice";

    private NeoForgeGpuValidationCompat() {}

    public static GpuTexture unwrapTexture(GpuTexture texture) {
        Object unwrapped = unwrap(texture, VALIDATION_TEXTURE, "getRealTexture");
        return unwrapped instanceof GpuTexture gpuTexture ? gpuTexture : texture;
    }

    public static GpuDevice unwrapDevice(GpuDevice device) {
        Object unwrapped = unwrap(device, VALIDATION_DEVICE, "getRealDevice");
        return unwrapped instanceof GpuDevice gpuDevice ? gpuDevice : device;
    }

    private static Object unwrap(Object value, String wrapperName, String methodName) {
        if (value == null || !wrapperName.equals(value.getClass().getName())) return value;
        try {
            return value.getClass().getMethod(methodName).invoke(value);
        } catch (ReflectiveOperationException ignored) {
            // Keep the original value if a future NeoForge implementation
            // changes or removes its internal validation wrapper contract.
            return value;
        }
    }
}
