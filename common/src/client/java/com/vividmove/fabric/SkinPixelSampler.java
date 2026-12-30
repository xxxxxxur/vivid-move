package com.vividmove.fabric;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** Keeps only the 8x8 inner face pixels captured while downloaded skins upload. */
public final class SkinPixelSampler {
    // Rewritten to true by the 1.21.11 source bridge. Older NativeImage APIs
    // expose ABGR; 1.21.11's public getPixel method exposes canonical ARGB.
    private static final boolean NATIVE_PIXELS_ARE_ARGB = false;
    private static final Map<Object, int[]> FACES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ResourceLocation, int[]> FACES_BY_LOCATION =
            Collections.synchronizedMap(new java.util.HashMap<>());
    private static final Map<Object, Map<ColorKey, Colors>> COLOR_CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());

    private SkinPixelSampler() {}

    public static void capture(Object texture, NativeImage image) {
        if (image.getWidth() < 16 || image.getHeight() < 16) return;
        int[] pixels = new int[64];
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
            pixels[y * 8 + x] = readPixelArgb(image, 8 + x, 8 + y);
        }
        FACES.put(texture, pixels);
        COLOR_CACHE.remove(pixels);
    }

    /** 1.21.11 stores downloaded skins as GPU assets rather than HttpTexture objects. */
    public static void capture(ResourceLocation location, NativeImage image) {
        int[] pixels = readFace(image);
        if (pixels != null) FACES_BY_LOCATION.put(location, pixels);
    }

    private static int[] readFace(NativeImage image) {
        if (image.getWidth() < 16 || image.getHeight() < 16) return null;
        int[] pixels = new int[64];
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
            pixels[y * 8 + x] = readPixelArgb(image, 8 + x, 8 + y);
        }
        return pixels;
    }

    public static Colors colors(ResourceLocation skin, VividMoveClientConfig.EyeRegion white,
                                VividMoveClientConfig.EyeRegion pupil) {
        int[] pixels = pixels(skin);
        if (pixels == null) {
            return new Colors(0xFFF0F0F0, 0xFF303030);
        }
        // Cache against the captured pixel array itself. Replacing a skin at
        // the same Identifier then cannot reuse colors from the previous image.
        Map<ColorKey, Colors> textureCache = COLOR_CACHE.computeIfAbsent(pixels,
                ignored -> new java.util.HashMap<>());
        var mode = VividMoveClientConfig.eyeTextureReadMode();
        ColorKey key = new ColorKey(white, pupil, mode);
        Colors cached = textureCache.get(key);
        if (cached != null) return cached;
        int pupilColor = sample(pixels, pupil, null, mode, 0xFF303030);
        int whiteColor = sample(pixels, white, pupil, mode, 0xFFF0F0F0);
        Colors colors = new Colors(whiteColor, pupilColor);
        textureCache.put(key, colors);
        return colors;
    }

    /** Sample the opposite eye at the same mirrored coordinates used by the renderer. */
    public static Colors mirroredColors(ResourceLocation skin, VividMoveClientConfig.EyeRegion white,
                                         VividMoveClientConfig.EyeRegion pupil) {
        return colors(skin, mirrored(white), mirrored(pupil));
    }

    private static VividMoveClientConfig.EyeRegion mirrored(VividMoveClientConfig.EyeRegion region) {
        return new VividMoveClientConfig.EyeRegion(8 - region.x() - region.width(),
                region.y(), region.width(), region.height());
    }

    /** ARGB face pixels for GUI rendering, or null until the downloaded skin uploads. */
    public static int[] face(ResourceLocation skin) {
        int[] pixels = pixels(skin);
        if (pixels == null) return null;
        int[] argb = new int[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            argb[i] = pixels[i];
        }
        return argb;
    }

    private static int[] pixels(ResourceLocation skin) {
        Object texture = Minecraft.getInstance().getTextureManager().getTexture(skin);
        int[] pixels = FACES_BY_LOCATION.get(skin);
        if (pixels == null) pixels = FACES.get(texture);
        if (pixels == null) {
            try (NativeImage image = ClientTextures.copy(skin)) {
                if (image != null) pixels = readFace(image);
            }
            if (pixels != null) FACES_BY_LOCATION.put(skin, pixels);
        }
        return pixels;
    }

    static int sample(int[] pixels, VividMoveClientConfig.EyeRegion region,
                      VividMoveClientConfig.EyeRegion excluded,
                      VividMoveClientConfig.EyeTextureReadMode mode, int fallback) {
        return switch (mode) {
            case CENTER -> center(pixels, region, excluded, fallback);
            case DOMINANT -> dominant(pixels, region, excluded, fallback);
            case AVERAGE -> average(pixels, region, excluded, fallback);
        };
    }

    private static int average(int[] pixels, VividMoveClientConfig.EyeRegion region,
                               VividMoveClientConfig.EyeRegion excluded, int fallback) {
        long r = 0, g = 0, b = 0, a = 0, count = 0;
        for (int y = region.y(); y < region.y() + region.height(); y++) {
            for (int x = region.x(); x < region.x() + region.width(); x++) {
                if (excluded(excluded, x, y)) continue;
                int c = pixels[y * 8 + x];
                a += c >>> 24 & 255;
                r += c >>> 16 & 255;
                g += c >>> 8 & 255;
                b += c & 255;
                count++;
            }
        }
        if (count == 0) return fallback;
        return ((int) (a / count) << 24) | ((int) (r / count) << 16)
                | ((int) (g / count) << 8) | (int) (b / count);
    }

    private static int center(int[] pixels, VividMoveClientConfig.EyeRegion region,
                              VividMoveClientConfig.EyeRegion excluded, int fallback) {
        double centerX = region.x() + (region.width() - 1) * 0.5;
        double centerY = region.y() + (region.height() - 1) * 0.5;
        int best = fallback;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (int y = region.y(); y < region.y() + region.height(); y++) {
            for (int x = region.x(); x < region.x() + region.width(); x++) {
                if (excluded(excluded, x, y)) continue;
                int color = pixels[y * 8 + x];
                if ((color >>> 24) == 0) continue;
                double distance = (x - centerX) * (x - centerX) + (y - centerY) * (y - centerY);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = color;
                }
            }
        }
        return best;
    }

    private static int dominant(int[] pixels, VividMoveClientConfig.EyeRegion region,
                                VividMoveClientConfig.EyeRegion excluded, int fallback) {
        Map<Integer, Integer> counts = new java.util.LinkedHashMap<>();
        int best = fallback, bestCount = 0;
        for (int y = region.y(); y < region.y() + region.height(); y++) {
            for (int x = region.x(); x < region.x() + region.width(); x++) {
                if (excluded(excluded, x, y)) continue;
                int color = pixels[y * 8 + x];
                if ((color >>> 24) == 0) continue;
                int count = counts.merge(color, 1, Integer::sum);
                if (count > bestCount) {
                    bestCount = count;
                    best = color;
                }
            }
        }
        return best;
    }

    private static boolean excluded(VividMoveClientConfig.EyeRegion excluded, int x, int y) {
        return excluded != null && x >= excluded.x() && x < excluded.x() + excluded.width()
                && y >= excluded.y() && y < excluded.y() + excluded.height();
    }

    private static int readPixelArgb(NativeImage image, int x, int y) {
        int color = image.getPixelRGBA(x, y);
        if (NATIVE_PIXELS_ARE_ARGB) return color;
        return (color & 0xFF000000) | ((color & 0x000000FF) << 16)
                | (color & 0x0000FF00) | ((color & 0x00FF0000) >>> 16);
    }

    private record ColorKey(VividMoveClientConfig.EyeRegion white,
                            VividMoveClientConfig.EyeRegion pupil,
                            VividMoveClientConfig.EyeTextureReadMode mode) {}
    public record Colors(int sclera, int pupil) {}
}
