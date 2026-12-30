package com.vividmove.fabric;

import com.google.gson.JsonObject;

/** Resource-pack parameters, independent of the renderer and Minecraft registries. */
public record SwordTrailStyle(boolean enabled, Integer color, float alpha, float lifetimeTicks,
                              boolean fade, Point base, Point tip, UV sampleUV) {
    public static final SwordTrailStyle DEFAULT = new SwordTrailStyle(true, null, 1, 4, true,
            new Point(0.375F, 0.375F, 0.5F), new Point(0.9375F, 0.9375F, 0.5F), new UV(0.75F, 0.25F));

    public SwordTrailStyle override(JsonObject json) {
        Integer rgb = color;
        if (json.has("color")) {
            String value = json.get("color").getAsString();
            if (value.equals("edge")) rgb = null;
            else if (value.matches("#[0-9a-fA-F]{6}")) rgb = Integer.parseInt(value.substring(1), 16);
            else throw new IllegalArgumentException("color must be edge or #RRGGBB");
        }
        Point nextBase = point(json, "base", base), nextTip = point(json, "tip", tip);
        if (nextBase.equals(nextTip)) throw new IllegalArgumentException("base and tip must differ");
        UV uv = sampleUV;
        if (json.has("sample_uv")) {
            var values = json.getAsJsonArray("sample_uv");
            if (values.size() != 2) throw new IllegalArgumentException("sample_uv must contain two values");
            uv = new UV(range(values.get(0).getAsFloat(), 0, 1), range(values.get(1).getAsFloat(), 0, 1));
        }
        return new SwordTrailStyle(bool(json, "enabled", enabled), rgb,
                number(json, "alpha", alpha, 0, 1), number(json, "lifetime_ticks", lifetimeTicks, 0.1F, 20),
                bool(json, "fade", fade), nextBase, nextTip, uv);
    }

    private static Point point(JsonObject json, String key, Point fallback) {
        if (!json.has(key)) return fallback;
        var values = json.getAsJsonArray(key);
        if (values.size() != 3) throw new IllegalArgumentException(key + " must contain three values");
        return new Point(range(values.get(0).getAsFloat(), -16, 16),
                range(values.get(1).getAsFloat(), -16, 16), range(values.get(2).getAsFloat(), -16, 16));
    }

    private static boolean bool(JsonObject json, String key, boolean fallback) {
        if (!json.has(key)) return fallback;
        if (!json.get(key).isJsonPrimitive() || !json.getAsJsonPrimitive(key).isBoolean()) {
            throw new IllegalArgumentException(key + " must be a boolean");
        }
        return json.get(key).getAsBoolean();
    }

    private static float number(JsonObject json, String key, float fallback, float min, float max) {
        return json.has(key) ? range(json.get(key).getAsFloat(), min, max) : fallback;
    }

    private static float range(float value, float min, float max) {
        if (!Float.isFinite(value) || value < min || value > max) {
            throw new IllegalArgumentException("Expected a finite value between " + min + " and " + max);
        }
        return value;
    }

    public record Point(float x, float y, float z) {}
    public record UV(float u, float v) {}
}
