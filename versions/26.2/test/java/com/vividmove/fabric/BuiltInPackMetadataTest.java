package com.vividmove.fabric;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackFormat;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Decode the packaged metadata with Minecraft's actual resource/data pack codecs. */
public final class BuiltInPackMetadataTest {
    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        verify("vivid_move_default", PackType.CLIENT_RESOURCES, PackFormat.of(88, 0),
                "Expressive player animations, animated eyes, and visual effects.");
        verify("vivid_move_combat", PackType.SERVER_DATA, PackFormat.of(107, 1),
                "Default attack actions and weapon definitions for Vivid Move.");
        System.out.println("PASS: both built-in packs decode with correct formats and description fallbacks");
    }

    private static void verify(String name, PackType type, PackFormat format, String fallback) throws Exception {
        String path = "/resourcepacks/" + name + "/pack.mcmeta";
        try (var stream = BuiltInPackMetadataTest.class.getResourceAsStream(path)) {
            if (stream == null) throw new AssertionError("Missing " + path);
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject().get("pack");
            var metadata = PackMetadataSection.forPackType(type).codec().parse(JsonOps.INSTANCE, json).getOrThrow();
            if (!metadata.supportedFormats().minInclusive().equals(format)
                    || !metadata.supportedFormats().maxInclusive().equals(format)) {
                throw new AssertionError("Incorrect format: " + name);
            }
            if (!metadata.description().getString().equals(fallback)) {
                throw new AssertionError("Missing description fallback: " + name);
            }
        }
    }
}
