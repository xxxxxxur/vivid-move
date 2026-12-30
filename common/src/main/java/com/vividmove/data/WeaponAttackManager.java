package com.vividmove.data;

import com.google.gson.*;
import com.vividmove.VividMove;
import com.vividmove.combat.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/**
 * Atomically loads both layers below:
 * data/<namespace>/vivid_move/attack_actions/*.json
 * data/<namespace>/vivid_move/weapons/*.json
 */
public class WeaponAttackManager implements ResourceManagerReloadListener {
    public static final WeaponAttackManager INSTANCE = new WeaponAttackManager();
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static volatile List<WeaponAttackSet> definitions = List.of();

    protected WeaponAttackManager() {}

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Map<ResourceLocation, JsonElement> resources = new LinkedHashMap<>();
        manager.listResources("vivid_move", id -> id.getPath().endsWith(".json"))
                .forEach((id, resource) -> {
                    try (var reader = resource.openAsReader()) {
                        resources.put(id, JsonParser.parseReader(reader));
                    } catch (Exception exception) {
                        VividMove.LOGGER.error("Unable to read attack resource {}", id, exception);
                    }
                });
        Map<ResourceLocation, AttackDefinition> actionLibrary = new LinkedHashMap<>();
        List<Map.Entry<ResourceLocation, JsonElement>> weaponFiles = new ArrayList<>();

        resources.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            String path = entry.getKey().getPath();
            try {
                if (path.startsWith("attack_actions/") || path.startsWith("vivid_move/attack_actions/")) {
                    parseActionFile(entry.getKey(), entry.getValue().getAsJsonObject(), actionLibrary);
                } else if (path.startsWith("weapons/") || path.startsWith("vivid_move/weapons/")) {
                    weaponFiles.add(entry);
                }
            } catch (RuntimeException exception) {
                VividMove.LOGGER.error("Invalid attack action file {}", entry.getKey(), exception);
            }
        });

        List<WeaponAttackSet> loadedWeapons = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : weaponFiles) {
            try {
                loadedWeapons.add(parseWeapon(entry.getValue().getAsJsonObject(), actionLibrary));
            } catch (RuntimeException exception) {
                VividMove.LOGGER.error("Invalid weapon attack file {}", entry.getKey(), exception);
            }
        }
        definitions = List.copyOf(loadedWeapons);
        VividMove.LOGGER.info("Loaded {} attack actions and {} weapon definitions", actionLibrary.size(), definitions.size());
    }

    public Optional<WeaponAttackSet> find(ItemStack stack) {
        WeaponAttackSet itemMatch = null;
        for (WeaponAttackSet set : definitions) {
            if (set.tag() != null) {
                TagKey<Item> key = TagKey.create(Registries.ITEM, set.tag());
                if (stack.is(key)) return Optional.of(set);
            } else if (BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(set.item())) {
                itemMatch = set;
            }
        }
        return Optional.ofNullable(itemMatch);
    }

    private static void parseActionFile(ResourceLocation fileId, JsonObject root,
                                        Map<ResourceLocation, AttackDefinition> actions) {
        JsonObject entries = root.getAsJsonObject("actions");
        if (entries == null) throw new JsonParseException("Missing actions object");
        for (Map.Entry<String, JsonElement> entry : entries.entrySet()) {
            ResourceLocation actionId = entry.getKey().contains(":")
                    ? id(entry.getKey())
                    : ResourceLocation.fromNamespaceAndPath(fileId.getNamespace(), entry.getKey());
            if (actions.put(actionId, parseAction(entry.getValue().getAsJsonObject())) != null) {
                throw new JsonParseException("Duplicate attack action " + actionId);
            }
        }
    }

    private static WeaponAttackSet parseWeapon(JsonObject root, Map<ResourceLocation, AttackDefinition> library) {
        ResourceLocation item = root.has("item") ? id(root.get("item").getAsString()) : null;
        ResourceLocation tag = root.has("tag") ? id(stripHash(root.get("tag").getAsString())) : null;
        AttackAttribute weaponDefault = enumValue(AttackAttribute.class,
                requiredString(root, "default_attack_attribute"));
        JsonObject mappings = root.getAsJsonObject("attacks");
        if (mappings == null) throw new JsonParseException("Missing attacks object");

        EnumMap<AttackType, AttackDefinition> resolved = new EnumMap<>(AttackType.class);
        for (AttackType type : AttackType.values()) {
            String key = type.serializedName();
            String reference = mappings.has(key) ? mappings.get(key).getAsString()
                    : mappings.has("default") ? mappings.get("default").getAsString() : null;
            if (reference == null) continue;
            ResourceLocation actionId = id(reference);
            AttackDefinition template = library.get(actionId);
            if (template == null) throw new JsonParseException("Unknown attack action " + actionId);
            resolved.put(type, template.resolve(type, weaponDefault));
        }
        if (resolved.isEmpty()) throw new JsonParseException("Weapon resolves no attacks");
        return new WeaponAttackSet(item, tag, weaponDefault, resolved);
    }

    private static AttackDefinition parseAction(JsonObject json) {
        AttackAttribute override = json.has("attack_attribute")
                ? enumValue(AttackAttribute.class, json.get("attack_attribute").getAsString()) : null;
        return new AttackDefinition(null,
                number(json, "damage_multiplier", 1.0F),
                number(json, "knockback_multiplier", 1.0F),
                number(json, "vertical_knockback", 0.0F),
                override,
                number(json, "range", 3.25F),
                number(json, "arc_degrees", 110.0F),
                integer(json, "max_targets", 8),
                integer(json, "charge_freeze_tick", 0),
                integer(json, "charge_ticks", 12),
                number(json, "charged_damage_multiplier", 1.5F));
    }

    private static float number(JsonObject object, String key, float fallback) { return object.has(key) ? object.get(key).getAsFloat() : fallback; }
    private static int integer(JsonObject object, String key, int fallback) { return object.has(key) ? object.get(key).getAsInt() : fallback; }
    private static String requiredString(JsonObject object, String key) { if (!object.has(key)) throw new JsonParseException("Missing " + key); return object.get(key).getAsString(); }
    private static String stripHash(String value) { return value.startsWith("#") ? value.substring(1) : value; }
    private static ResourceLocation id(String value) { return ResourceLocation.parse(value); }
    private static <T extends Enum<T>> T enumValue(Class<T> type, String value) { return Enum.valueOf(type, value.toUpperCase(Locale.ROOT)); }
}
