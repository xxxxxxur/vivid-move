package com.vividmove.fabric;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.vividmove.VividMove;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.core.component.DataComponents;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Resource-pack-owned animation aliases and item predicates. */
public final class AnimationRuleSet {
    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath(
            VividMove.MOD_ID, "animation_rules.json");
    private static Map<String, ResourceLocation> animations = Map.of();
    private static Map<String, ItemRule> itemRules = Map.of();
    private static EntityRule noBloodSplashSources = EntityRule.EMPTY;
    private static String lastJson = "";
    private static int refreshTicks = 19;

    private AnimationRuleSet() {}

    public static void tick(net.minecraft.client.Minecraft client) {
        if (++refreshTicks < 20) return;
        refreshTicks = 0;
        client.getResourceManager().getResource(FILE).ifPresent(resource -> {
            try (var reader = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                String json = new java.io.BufferedReader(reader).lines()
                        .collect(java.util.stream.Collectors.joining("\n"));
                if (!json.equals(lastJson)) load(json);
            } catch (Exception exception) {
                VividMove.LOGGER.error("Failed to load animation rules {}", FILE, exception);
            }
        });
    }

    private static void load(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        Map<String, ResourceLocation> loadedAnimations = new HashMap<>();
        JsonObject names = root.getAsJsonObject("animations");
        if (names != null) names.entrySet().forEach(entry -> {
            ResourceLocation id = ResourceLocation.tryParse(entry.getValue().getAsString());
            if (id != null) loadedAnimations.put(entry.getKey(), id);
        });
        Map<String, ItemRule> loadedRules = new HashMap<>();
        JsonObject rules = root.getAsJsonObject("item_rules");
        if (rules != null) rules.entrySet().forEach(entry ->
                loadedRules.put(entry.getKey(), ItemRule.parse(entry.getValue().getAsJsonObject())));
        JsonObject bloodRules = root.getAsJsonObject("blood_rules");
        JsonObject excludedSources = bloodRules == null ? null
                : bloodRules.getAsJsonObject("no_splash_sources");
        animations = Map.copyOf(loadedAnimations);
        itemRules = Map.copyOf(loadedRules);
        noBloodSplashSources = excludedSources == null
                ? EntityRule.EMPTY : EntityRule.parse(excludedSources);
        lastJson = json;
        VividMoveAnimations.applyAnimationMappings(animations);
        VividMove.LOGGER.info("Loaded {} animation aliases, {} item rules and {} blood splash exclusions from {}",
                animations.size(), itemRules.size(), noBloodSplashSources.size(), FILE);
    }

    public static boolean matches(String rule, ItemStack stack) {
        ItemRule predicate = itemRules.get(rule);
        return predicate != null && predicate.matches(stack);
    }

    public static ResourceLocation animation(String key, ResourceLocation fallback) {
        return animations.getOrDefault(key, fallback);
    }

    /** Resource-pack-owned client rule for whether a hurt mob emits nearby blood. */
    public static boolean allowsBloodSplashSource(LivingEntity entity) {
        return entity != null && !noBloodSplashSources.matches(entity);
    }

    static boolean bloodSplashSourceExcluded(ResourceLocation entityType) {
        return noBloodSplashSources.entities.contains(entityType);
    }

    private record EntityRule(List<TagKey<EntityType<?>>> tags, Set<ResourceLocation> entities) {
        private static final EntityRule EMPTY = new EntityRule(List.of(), Set.of());

        private static EntityRule parse(JsonObject json) {
            List<TagKey<EntityType<?>>> tags = new ArrayList<>();
            Set<ResourceLocation> entities = new HashSet<>();
            for (String value : ItemRule.strings(json.getAsJsonArray("entity_type_tags"))) {
                ResourceLocation id = ResourceLocation.tryParse(value);
                if (id != null) tags.add(TagKey.create(Registries.ENTITY_TYPE, id));
            }
            for (String value : ItemRule.strings(json.getAsJsonArray("entities"))) {
                ResourceLocation id = ResourceLocation.tryParse(value);
                if (id != null) entities.add(id);
            }
            return new EntityRule(List.copyOf(tags), Set.copyOf(entities));
        }

        private boolean matches(LivingEntity entity) {
            ResourceLocation type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                    .getKey(entity.getType());
            return entities.contains(type) || tags.stream().anyMatch(
                    tag -> entity.getType().builtInRegistryHolder().is(tag));
        }

        private int size() {
            return tags.size() + entities.size();
        }
    }

    private record ItemRule(List<TagKey<Item>> tags, Set<ResourceLocation> items,
                            List<String> anyRules, boolean chargedCrossbow) {
        private static ItemRule parse(JsonObject json) {
            List<TagKey<Item>> tags = new ArrayList<>();
            Set<ResourceLocation> items = new HashSet<>();
            List<String> anyRules = strings(json.getAsJsonArray("any_rules"));
            for (String value : strings(json.getAsJsonArray("tags"))) {
                ResourceLocation id = ResourceLocation.tryParse(value);
                if (id != null) tags.add(TagKey.create(Registries.ITEM, id));
            }
            for (String value : strings(json.getAsJsonArray("items"))) {
                ResourceLocation id = ResourceLocation.tryParse(value);
                if (id != null) items.add(id);
            }
            return new ItemRule(List.copyOf(tags), Set.copyOf(items), List.copyOf(anyRules),
                    json.has("charged_crossbow") && json.get("charged_crossbow").getAsBoolean());
        }

        private boolean matches(ItemStack stack) {
            boolean base = tags.stream().anyMatch(stack::is)
                    || items.contains(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()))
                    || anyRules.stream().anyMatch(rule -> AnimationRuleSet.matches(rule, stack));
            if (!base) return false;
            if (!chargedCrossbow) return true;
            ChargedProjectiles projectiles = stack.get(DataComponents.CHARGED_PROJECTILES);
            return projectiles != null && !projectiles.isEmpty();
        }

        private static List<String> strings(JsonArray array) {
            if (array == null) return List.of();
            List<String> values = new ArrayList<>();
            for (JsonElement value : array) values.add(value.getAsString());
            return values;
        }
    }
}
