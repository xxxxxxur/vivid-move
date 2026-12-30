package com.vividmove.fabric;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

final class ClientTextures {
    private ClientTextures() {}

    static NativeImage copy(ResourceLocation id) {
        var texture = Minecraft.getInstance().getTextureManager().getTexture(id);
        if (!(texture instanceof DynamicTexture dynamic) || dynamic.getPixels() == null) return null;
        NativeImage image = dynamic.getPixels();
        NativeImage copy = new NativeImage(image.getWidth(), image.getHeight(), false);
        copy.copyFrom(image);
        return copy;
    }

    static void register(ResourceLocation id, NativeImage image) {
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
    }
}
