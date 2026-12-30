package com.vividmove.fabric;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.HashMap;
import java.util.Map;

/** Pack layers merge field-by-field; invalid layers cannot partially overwrite valid settings. */
public final class SwordTrailSettings {
    private final JsonObject defaults;
    private final Map<String, JsonObject> overrides;
    private final Map<StyleKey, SwordTrailStyle> styles = new HashMap<>();

    public SwordTrailSettings() { this(new JsonObject(), Map.of()); }

    private SwordTrailSettings(JsonObject defaults, Map<String, JsonObject> overrides) {
        this.defaults = defaults;
        this.overrides = Map.copyOf(overrides);
        // Validate the complete layer now, even if an overridden item is never rendered.
        for (var profile : WeaponTrailProfile.values()) profile.style().override(defaults);
        overrides.forEach((item, json) -> style(item, WeaponTrailProfile.forItemId(item)));
    }

    public SwordTrailSettings withLayer(String source) {
        JsonObject json = JsonParser.parseString(source).getAsJsonObject();
        JsonObject nextDefaults = defaults.deepCopy();
        if (json.has("defaults")) merge(nextDefaults, json.getAsJsonObject("defaults"));
        var nextItems = new HashMap<>(overrides);
        if (json.has("items")) json.getAsJsonObject("items").entrySet().forEach(entry -> {
            if (!entry.getKey().matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
                throw new IllegalArgumentException("Invalid item ID: " + entry.getKey());
            }
            JsonObject value = nextItems.getOrDefault(entry.getKey(), new JsonObject()).deepCopy();
            merge(value, entry.getValue().getAsJsonObject());
            nextItems.put(entry.getKey(), value);
        });
        return new SwordTrailSettings(nextDefaults, nextItems);
    }

    private static void merge(JsonObject target, JsonObject patch) {
        patch.entrySet().forEach(entry -> target.add(entry.getKey(), entry.getValue().deepCopy()));
    }

    public SwordTrailStyle style(String item) { return style(item, WeaponTrailProfile.forItemId(item)); }

    public SwordTrailStyle style(String item, WeaponTrailProfile profile) {
        return styles.computeIfAbsent(new StyleKey(item, profile), key -> {
            SwordTrailStyle result = profile.style().override(defaults);
            JsonObject override = overrides.get(item);
            return override == null ? result : result.override(override);
        });
    }

    private record StyleKey(String item, WeaponTrailProfile profile) {}
}
