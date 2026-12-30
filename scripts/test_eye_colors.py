#!/usr/bin/env python3
"""Test production skin sampling with two independently colored eyes (JDK 17+)."""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile

repo = Path(__file__).resolve().parents[1]
java_home = os.environ.get('JAVA_HOME')
javac = str(Path(java_home) / 'bin/javac') if java_home else shutil.which('javac')
java = str(Path(java_home) / 'bin/java') if java_home else shutil.which('java')

fixtures = {
    'net/minecraft/resources/ResourceLocation.java': '''
package net.minecraft.resources;
public record ResourceLocation(String name) {}
''',
    'com/mojang/blaze3d/platform/NativeImage.java': '''
package com.mojang.blaze3d.platform;
public class NativeImage implements AutoCloseable {
    public void close() {}
    public final int[] pixels = new int[64 * 64];
    public int getWidth() { return 64; }
    public int getHeight() { return 64; }
    public int getPixelRGBA(int x, int y) { return pixels[y * 64 + x]; }
    public void face(int x, int y, int argb) {
        pixels[(8 + y) * 64 + 8 + x] = (argb & 0xFF00FF00)
                | ((argb & 255) << 16) | ((argb >>> 16) & 255);
    }
}
''',
    'com/vividmove/fabric/ClientTextures.java': '''
package com.vividmove.fabric;
public class ClientTextures {
    public static com.mojang.blaze3d.platform.NativeImage copy(net.minecraft.resources.ResourceLocation id) { return null; }
}
''',
    'net/minecraft/client/Minecraft.java': '''
package net.minecraft.client;
public class Minecraft {
    private static final Minecraft INSTANCE = new Minecraft();
    public static Minecraft getInstance() { return INSTANCE; }
    public Minecraft getTextureManager() { return this; }
    public Object getTexture(net.minecraft.resources.ResourceLocation skin) { return skin; }
}
''',
    'com/vividmove/fabric/VividMoveClientConfig.java': '''
package com.vividmove.fabric;
public class VividMoveClientConfig {
    public record EyeRegion(int x, int y, int width, int height) {}
    public enum EyeTextureReadMode { CENTER, DOMINANT, AVERAGE }
    public static EyeTextureReadMode mode = EyeTextureReadMode.CENTER;
    public static EyeTextureReadMode eyeTextureReadMode() { return mode; }
}
''',
    'com/vividmove/fabric/EyeColorsTest.java': '''
package com.vividmove.fabric;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.ResourceLocation;
import com.vividmove.fabric.VividMoveClientConfig.EyeRegion;
public class EyeColorsTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        var skin = new ResourceLocation("two-colors");
        var white = new EyeRegion(0, 3, 3, 2);
        var pupil = new EyeRegion(2, 3, 1, 2);
        var image = new NativeImage();
        for (int y = 3; y < 5; y++) {
            for (int x = 0; x < 3; x++) image.face(x, y, 0xFFF0E0D0);
            for (int x = 5; x < 8; x++) image.face(x, y, 0xFFD0E0F0);
            image.face(2, y, 0xFF2288DD);
            image.face(5, y, 0xFFCC7733);
        }
        SkinPixelSampler.capture(skin, image);
        for (var mode : VividMoveClientConfig.EyeTextureReadMode.values()) {
            VividMoveClientConfig.mode = mode;
            var left = SkinPixelSampler.colors(skin, white, pupil);
            var right = SkinPixelSampler.mirroredColors(skin, white, pupil);
            check(left.pupil() == 0xFF2288DD, mode + " selected blue eye");
            check(right.pupil() == 0xFFCC7733, mode + " opposite brown eye");
            check(left.sclera() == 0xFFF0E0D0, mode + " selected sclera excludes pupil");
            check(right.sclera() == 0xFFD0E0F0, mode + " mirrored sclera excludes mirrored pupil");
            check(SkinPixelSampler.colors(skin, white, pupil).equals(left), "cache preserves selected eye");
            check(SkinPixelSampler.mirroredColors(skin, white, pupil).equals(right), "cache preserves opposite eye");
            check(SkinPixelSampler.mirroredColors(skin, new EyeRegion(5, 3, 3, 2),
                    new EyeRegion(5, 3, 1, 2)).equals(left), "selection on either face side");
        }
        for (int y = 3; y < 5; y++) image.face(5, y, 0xFF2288DD);
        SkinPixelSampler.capture(skin, image);
        check(SkinPixelSampler.mirroredColors(skin, white, pupil).pupil() == 0xFF2288DD,
                "skin replacement invalidates cached color and supports matching eyes");
        var missing = new ResourceLocation("missing");
        check(SkinPixelSampler.colors(missing, white, pupil).equals(
                SkinPixelSampler.mirroredColors(missing, white, pupil)), "missing skin defaults match");
        System.out.println("PASS: independent eye colors, all modes, pupil exclusion, cache replacement, and fallback");
    }
}
''',
}

with tempfile.TemporaryDirectory(prefix='vivid-eye-tests-') as directory:
    root = Path(directory)
    for name, source in fixtures.items():
        path = root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(source)
    shutil.copyfile(repo / 'common/src/client/java/com/vividmove/fabric/SkinPixelSampler.java',
                    root / 'com/vividmove/fabric/SkinPixelSampler.java')
    subprocess.run([javac, '-d', str(root / 'classes'),
                    *map(str, root.rglob('*.java'))], check=True)
    subprocess.run([java, '-cp', str(root / 'classes'),
                    'com.vividmove.fabric.EyeColorsTest'], check=True)
