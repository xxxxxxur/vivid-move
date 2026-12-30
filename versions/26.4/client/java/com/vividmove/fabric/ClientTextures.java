package com.vividmove.fabric;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.WeakHashMap;

/** 26.4 texture handles no longer expose the CPU image after upload. */
public final class ClientTextures {
    private record Skin(int width, int height, int[] pixels) {}
    private static final Map<Identifier, Skin> SKINS = new WeakHashMap<>();

    private ClientTextures() {}

    public static synchronized void capture(Identifier id, NativeImage image) {
        SkinPixelSampler.capture(id, image);
        if (image.getWidth() <= 512 && image.getHeight() <= 512) {
            SKINS.put(id, new Skin(image.getWidth(), image.getHeight(), image.getPixels()));
        }
    }

    static synchronized NativeImage copy(Identifier id) {
        Skin skin = SKINS.get(id);
        if (skin == null) return null;
        NativeImage result = new NativeImage(skin.width, skin.height, false);
        for (int y = 0; y < skin.height; y++) {
            for (int x = 0; x < skin.width; x++) {
                result.setPixel(x, y, skin.pixels[y * skin.width + x]);
            }
        }
        return result;
    }

    static void register(Identifier id, NativeImage image) {
        try (image) {
            TextureResources resources = TextureResources.from2dImage(id::toString, image);
            Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(resources));
        }
    }
}
