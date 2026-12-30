package com.vividmove.fabric;

import com.vividmove.VividMove;
import com.vividmove.fabric.mixin.SwordTrailSpriteAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class SwordTrailResources {
    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("vivid_move", "sword_trails.json");
    private static final boolean NATIVE_PIXELS_ARE_ARGB = false;
    private static final Map<SpriteContents, Map<SwordTrailStyle.UV, Integer>> COLORS = new WeakHashMap<>();
    private static final Map<ResourceLocation, Map<SwordTrailStyle.UV, Integer>> TEXTURE_COLORS = new HashMap<>();
    private static SwordTrailSettings settings = new SwordTrailSettings();
    private static ResourceManager resourceManager;
    private static boolean loaded;

    private SwordTrailResources() {}

    public static void reload(ResourceManager resources) {
        SwordTrailSettings next = new SwordTrailSettings();
        // Resource stacks are ordered from lowest to highest pack priority.
        for (var resource : resources.getResourceStack(FILE)) {
            try (var stream = resource.open()) {
                next = next.withLayer(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
            } catch (Exception exception) {
                VividMove.LOGGER.warn("Ignoring invalid sword trail settings from {}", resource.sourcePackId(), exception);
            }
        }
        settings = next;
        resourceManager = resources;
        loaded = true;
        COLORS.clear(); // Even texture-only reloads must invalidate colors and existing ribbons.
        TEXTURE_COLORS.clear();
        SwordTrailClient.resourcesReloaded();
    }

    public static SwordTrailStyle style(ItemStack stack) {
        return style(stack, profile(stack));
    }

    public static SwordTrailStyle style(ItemStack stack, WeaponTrailProfile profile) {
        if (!loaded) reload(Minecraft.getInstance().getResourceManager());
        return settings.style(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), profile);
    }

    public static WeaponTrailProfile profile(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return WeaponTrailProfile.NONE;
        if (stack.is(net.minecraft.tags.ItemTags.AXES)) return WeaponTrailProfile.AXE;
        if (stack.is(net.minecraft.tags.ItemTags.PICKAXES)) return WeaponTrailProfile.PICKAXE;
        if (stack.is(net.minecraft.tags.ItemTags.SHOVELS)) return WeaponTrailProfile.SHOVEL;
        if (stack.is(net.minecraft.tags.ItemTags.HOES)) return WeaponTrailProfile.HOE;
        var profile = WeaponTrailProfile.forItemId(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        if (profile != WeaponTrailProfile.NONE) return profile;
        if (AnimationRuleSet.matches("sword", stack)) return WeaponTrailProfile.SWORD;
        if (AnimationRuleSet.matches("mace", stack)) return WeaponTrailProfile.MACE;
        if (AnimationRuleSet.matches("trident", stack)) return WeaponTrailProfile.TRIDENT;
        if (AnimationRuleSet.matches("tool", stack) || AnimationRuleSet.matches("bow", stack)
                || AnimationRuleSet.matches("crossbow", stack)) return WeaponTrailProfile.TOOL;
        return WeaponTrailProfile.NONE;
    }

    /** Special models such as tridents use an entity texture instead of an atlas sprite. */
    public static int color(ResourceLocation texture, SwordTrailStyle style) {
        if (style.color() != null) return 0xFF000000 | style.color();
        if (!loaded) reload(Minecraft.getInstance().getResourceManager());
        return TEXTURE_COLORS.computeIfAbsent(texture, ignored -> new HashMap<>())
                .computeIfAbsent(style.sampleUV(), uv -> {
                    try (var stream = resourceManager.open(texture);
                         var image = com.mojang.blaze3d.platform.NativeImage.read(stream)) {
                        return SwordEdgeColor.sample(image.getWidth(), image.getHeight(),
                                (x, y) -> pixelArgb(image, x, y), uv);
                    } catch (Exception exception) {
                        VividMove.LOGGER.warn("Unable to sample weapon trail texture {}", texture, exception);
                        return 0xFFFFFFFF;
                    }
                });
    }

    public static int color(TextureAtlasSprite sprite, SwordTrailStyle style) {
        if (style.color() != null) return 0xFF000000 | style.color();
        if (sprite == null) return 0xFFFFFFFF;
        SpriteContents contents = sprite.contents();
        return COLORS.computeIfAbsent(contents, ignored -> new HashMap<>()).computeIfAbsent(style.sampleUV(), uv -> {
            var image = ((SwordTrailSpriteAccessor) contents).vividMove$originalImage();
            // Select the first displayed animation frame, not an arbitrary sheet cell.
            var frames = contents.getUniqueFrames().iterator();
            int frame = frames.hasNext() ? frames.nextInt() : 0;
            int columns = Math.max(1, image.getWidth() / contents.width());
            int rows = Math.max(1, image.getHeight() / contents.height());
            // 26.2 reports frame 1 for a static sprite even when its only frame is 0.
            if (frame < 0 || frame >= columns * rows) frame = 0;
            int startX = frame % columns * contents.width(), startY = frame / columns * contents.height();
            return SwordEdgeColor.sample(contents.width(), contents.height(), (x, y) -> {
                return pixelArgb(image, startX + x, startY + y);
            }, uv);
        });
    }

    private static int pixelArgb(com.mojang.blaze3d.platform.NativeImage image, int x, int y) {
        int pixel = image.getPixelRGBA(x, y);
        return NATIVE_PIXELS_ARE_ARGB ? pixel : (pixel & 0xFF00FF00)
                | (pixel & 0xFF) << 16 | (pixel >>> 16 & 0xFF);
    }
}
