package com.vividmove.fabric;

import com.mojang.blaze3d.platform.NativeImage;
import com.vividmove.VividMove;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** Procedural blood and damaged-armor textures adapted from KingdomCome-combat. */
public final class BloodiedTextureCache {
    private static final boolean NATIVE_PIXELS_ARE_ARGB = false;
    private static final int MAX_BUCKET = 100;
    private static final double MAX_BLOOD_COVERAGE = 0.90D;
    private static final double MAX_HOLE_COVERAGE = 0.15D;
    private static final double BROKEN_ARMOR_HOLE_COVERAGE = 0.38D;
    private static final double LOW_DURABILITY_THRESHOLD = 0.20D;
    private static final int BLOOD_RED = 106;
    private static final int BLOOD_GREEN = 10;
    private static final int BLOOD_BLUE = 7;
    private static final int HOLE_EDGE_RED = 232;
    private static final int HOLE_EDGE_GREEN = 230;
    private static final int HOLE_EDGE_BLUE = 218;
    private static final Map<Key, ResourceLocation> CACHE = new HashMap<>();

    private BloodiedTextureCache() {}

    public static ResourceLocation body(ResourceLocation sourceTexture, double blood, float strength) {
        return texture(sourceTexture, null, blood * strength, 0.0D, "body");
    }

    public static ResourceLocation item(ResourceLocation sourceTexture, ItemStack stack) {
        if (!VividMoveClientConfig.itemBlood()) return sourceTexture;
        return texture(sourceTexture, stack,
                BloodVisualState.stackBlood(stack) * VividMoveClientConfig.itemBloodStrength(), 0.0D, "item");
    }

    public static ResourceLocation equipment(ResourceLocation sourceTexture, ItemStack stack) {
        double blood = VividMoveClientConfig.armorBlood()
                ? BloodVisualState.stackBlood(stack) * VividMoveClientConfig.armorBloodStrength() : 0.0D;
        double holes = VividMoveClientConfig.armorBreaking()
                ? armorHoleDamage(stack) * VividMoveClientConfig.armorBreakingStrength() : 0.0D;
        return texture(sourceTexture, stack, blood, holes, "equipment");
    }

    public static boolean shouldUseItemTexture(ItemStack stack) {
        return VividMoveClientConfig.itemBlood() && BloodVisualState.isWeaponLike(stack)
                && BloodVisualState.stackBlood(stack) > 0.0D;
    }

    public static boolean shouldUseEquipmentTexture(ItemStack stack) {
        return stack != null && !stack.isEmpty() && BloodVisualState.isArmor(stack)
                && (VividMoveClientConfig.armorBlood() && BloodVisualState.stackBlood(stack) > 0.0D
                || VividMoveClientConfig.armorBreaking() && armorDamage(stack) > 0.0D);
    }

    private static ResourceLocation texture(ResourceLocation sourceTexture, ItemStack stack,
                                            double blood, double holes, String type) {
        if (!VividMoveClientConfig.bloodVisuals() || blood <= 0.0D && holes <= 0.0D) return sourceTexture;
        int bloodBucket = bucket(Math.min(1.0D, blood * 1.12D));
        int holeBucket = bucket(Math.min(1.0D, holes));
        Key key = new Key(sourceTexture, bloodBucket, holeBucket,
                VividMoveClientConfig.bloodVisualSignature(), type);
        ResourceLocation cached = CACHE.get(key);
        if (cached != null) return cached;

        try (NativeImage source = loadSource(sourceTexture)) {
            if (source == null) return sourceTexture;
            NativeImage image = new NativeImage(source.getWidth(), source.getHeight(), false);
            image.copyFrom(source);
            int seed = sourceTexture.toString().hashCode();
            if (bloodBucket > 0) applyBlood(image, bloodBucket / (double) MAX_BUCKET, seed);
            if (holeBucket > 0) applyArmorHoles(image, holeBucket / (double) MAX_BUCKET, seed ^ 0x6C39);
            ResourceLocation id = ResourceLocation.tryBuild(VividMove.MOD_ID,
                    "dynamic/blood/" + sanitize(sourceTexture) + "/" + type + "/"
                            + VividMoveClientConfig.bloodVisualSignature() + "/"
                            + bloodBucket + "_" + holeBucket);
            ClientTextures.register(id, image);
            CACHE.put(key, id);
            return id;
        } catch (IOException ignored) {
            return sourceTexture;
        }
    }

    private static NativeImage loadSource(ResourceLocation texture) throws IOException {
        Minecraft client = Minecraft.getInstance();
        ResourceLocation resource = toTextureResource(texture);
        var found = client.getResourceManager().getResource(resource);
        if (found.isPresent()) {
            try (InputStream input = found.get().open()) {
                return NativeImage.read(input);
            }
        }
        return ClientTextures.copy(texture);
    }

    private static void applyBlood(NativeImage image, double blood, int seed) {
        int width = image.getWidth();
        int height = image.getHeight();
        double[] scores = new double[width * height];
        int visible = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int index = y * width + x;
                if (alpha(pixel(image, x, y)) == 0) scores[index] = Double.NEGATIVE_INFINITY;
                else {
                    visible++;
                    scores[index] = bloodScore(x, y, width, height, seed);
                }
            }
        }
        int covered = (int) Math.round(visible * Math.min(MAX_BLOOD_COVERAGE,
                blood * MAX_BLOOD_COVERAGE));
        if (covered <= 0) return;
        double[] sorted = Arrays.copyOf(scores, scores.length);
        Arrays.sort(sorted);
        double threshold = sorted[Math.max(0, sorted.length - covered)];
        double high = sorted[sorted.length - 1];
        double range = Math.max(0.000001D, high - threshold);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double score = scores[y * width + x];
                if (score < threshold) continue;
                int color = pixel(image, x, y);
                int alpha = alpha(color);
                if (alpha == 0) continue;
                double shaped = fade(Math.max(0.0D, Math.min(1.0D, (score - threshold) / range)));
                double detail = smoothNoise(x * 0.247D, y * 0.247D, seed ^ 0x4F11);
                double amount = Math.min(0.90D, (0.04D + shaped * (0.68D - 0.04D))
                        * (0.72D + detail * 0.28D) * 1.16D);
                setPixel(image, x, y, color(alpha,
                        blend(red(color), BLOOD_RED, amount),
                        blend(green(color), BLOOD_GREEN, amount),
                        blend(blue(color), BLOOD_BLUE, amount)));
            }
        }
    }

    private static void applyArmorHoles(NativeImage image, double damage, int seed) {
        int width = image.getWidth();
        int height = image.getHeight();
        double[] scores = new double[width * height];
        int visible = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int index = y * width + x;
                if (alpha(pixel(image, x, y)) == 0) scores[index] = Double.NEGATIVE_INFINITY;
                else {
                    visible++;
                    scores[index] = holeScore(x, y, seed);
                }
            }
        }
        boolean broken = damage >= 0.999D;
        double maximum = broken ? BROKEN_ARMOR_HOLE_COVERAGE : MAX_HOLE_COVERAGE;
        int requested = (int) Math.round(visible * Math.min(maximum, damage * maximum));
        if (requested <= 0) return;
        boolean[] holes = distributedHoles(image, scores, requested, seed);
        if (broken) preserveConnections(image, holes);
        int[] original = new int[width * height];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            original[y * width + x] = pixel(image, x, y);
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int index = y * width + x;
                if (holes[index]) {
                    setPixel(image, x, y, 0);
                    continue;
                }
                int base = original[index];
                int alpha = alpha(base);
                if (alpha == 0 || !touchesHole(holes, width, height, x, y)) continue;
                double amount = 0.07D + smoothNoise(x * 0.35D, y * 0.35D, seed ^ 0x2A91) * 0.06D;
                setPixel(image, x, y, color(alpha,
                        blend(red(base), HOLE_EDGE_RED, amount),
                        blend(green(base), HOLE_EDGE_GREEN, amount),
                        blend(blue(base), HOLE_EDGE_BLUE, amount)));
            }
        }
    }

    private static boolean[] distributedHoles(NativeImage image, double[] scores, int holes, int seed) {
        int width = image.getWidth();
        int height = image.getHeight();
        int columns = Math.min(5, Math.max(1, width / 8));
        int rows = Math.min(5, Math.max(1, height / 8));
        int tiles = columns * rows;
        int[] visible = new int[tiles];
        double[] best = new double[tiles];
        Arrays.fill(best, Double.NEGATIVE_INFINITY);
        int total = 0;
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            if (alpha(pixel(image, x, y)) == 0) continue;
            int tile = tile(x, y, width, height, columns, rows);
            visible[tile]++;
            total++;
            best[tile] = Math.max(best[tile], scores[y * width + x]);
        }
        boolean[] result = new boolean[width * height];
        if (total == 0) return result;
        int[] count = new int[tiles];
        double[] fractions = new double[tiles];
        int assigned = 0;
        for (int i = 0; i < tiles; i++) {
            double ideal = holes * (visible[i] / (double) total);
            count[i] = Math.min(visible[i], (int) Math.floor(ideal));
            fractions[i] = ideal - count[i];
            assigned += count[i];
        }
        while (assigned < holes) {
            int selected = -1;
            double priority = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < tiles; i++) {
                if (count[i] >= visible[i]) continue;
                double candidate = fractions[i] + best[i] * 0.08D
                        + smoothNoise(i * 1.7D, 0.0D, seed ^ 0x7A31) * 0.02D;
                if (candidate > priority) {
                    priority = candidate;
                    selected = i;
                }
            }
            if (selected < 0) break;
            count[selected]++;
            fractions[selected] = 0.0D;
            assigned++;
        }
        for (int i = 0; i < tiles; i++) markTile(image, scores, result, columns, rows, i, count[i]);
        return result;
    }

    private static void markTile(NativeImage image, double[] scores, boolean[] holes,
                                 int columns, int rows, int tile, int requested) {
        if (requested <= 0) return;
        int width = image.getWidth();
        int height = image.getHeight();
        int tx = tile % columns;
        int ty = tile / columns;
        int minX = tx * width / columns, maxX = (tx + 1) * width / columns;
        int minY = ty * height / rows, maxY = (ty + 1) * height / rows;
        double[] values = new double[Math.max(1, (maxX - minX) * (maxY - minY))];
        int count = 0;
        for (int y = minY; y < maxY; y++) for (int x = minX; x < maxX; x++) {
            if (alpha(pixel(image, x, y)) > 0) values[count++] = scores[y * width + x];
        }
        if (count == 0) return;
        Arrays.sort(values, 0, count);
        double threshold = values[Math.max(0, count - Math.min(requested, count))];
        for (int y = minY; y < maxY; y++) for (int x = minX; x < maxX; x++) {
            int index = y * width + x;
            if (alpha(pixel(image, x, y)) > 0 && scores[index] >= threshold) holes[index] = true;
        }
    }

    private static void preserveConnections(NativeImage image, boolean[] holes) {
        int width = image.getWidth(), height = image.getHeight();
        boolean[] original = Arrays.copyOf(holes, holes.length);
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            int index = y * width + x;
            if (original[index] && visibleNeighborGroups(image, original, x, y) >= 2) holes[index] = false;
        }
    }

    private static int visibleNeighborGroups(NativeImage image, boolean[] holes, int x, int y) {
        boolean[] around = new boolean[8];
        int[][] offsets = {{-1,-1},{0,-1},{1,-1},{1,0},{1,1},{0,1},{-1,1},{-1,0}};
        for (int i = 0; i < 8; i++) around[i] = visible(image, holes, x + offsets[i][0], y + offsets[i][1]);
        int count = 0, groups = 0;
        for (int i = 0; i < 8; i++) {
            if (around[i]) count++;
            if (around[i] && !around[(i + 7) % 8]) groups++;
        }
        return count <= 1 ? 0 : groups;
    }

    private static boolean visible(NativeImage image, boolean[] holes, int x, int y) {
        if (x < 0 || y < 0 || x >= image.getWidth() || y >= image.getHeight()) return false;
        int index = y * image.getWidth() + x;
        return !holes[index] && alpha(pixel(image, x, y)) > 0;
    }

    private static boolean touchesHole(boolean[] holes, int width, int height, int x, int y) {
        for (int oy = -1; oy <= 1; oy++) for (int ox = -1; ox <= 1; ox++) {
            int nx = x + ox, ny = y + oy;
            if ((ox != 0 || oy != 0) && nx >= 0 && ny >= 0 && nx < width && ny < height
                    && holes[ny * width + nx]) return true;
        }
        return false;
    }

    private static double bloodScore(int x, int y, int width, int height, int seed) {
        double nx = x / Math.max(1.0D, width - 1.0D);
        double ny = y / Math.max(1.0D, height - 1.0D);
        double low = smoothNoise(x * 0.0975D, y * 0.0975D, seed);
        double mid = smoothNoise(x * 0.245D + 17.0D, y * 0.245D - 9.0D, seed ^ 0x55AA);
        double fine = smoothNoise(x * 0.650D - 21.0D, y * 0.650D + 4.0D, seed ^ 0x7B2D);
        double speckle = smoothNoise(x * 1.367D + 3.0D, y * 1.367D - 19.0D, seed ^ 0x346D);
        double drip = 1.0D - Math.abs((ny + smoothNoise(x * 0.065D, 0.0D, seed ^ 0x31C3) * 0.35D) - 0.58D);
        double edge = 1.0D - Math.abs(nx - 0.5D) * 0.45D;
        return low * 0.24D + mid * 0.28D + fine * 0.24D + speckle * 0.18D + drip * 0.04D + edge * 0.02D;
    }

    private static double holeScore(int x, int y, int seed) {
        double large = smoothNoise(x * 0.019D - 4.0D, y * 0.019D + 6.0D, seed ^ 0x0D31);
        double coarse = smoothNoise(x * 0.034D, y * 0.034D, seed);
        double mid = smoothNoise(x * 0.072D + 13.0D, y * 0.072D - 7.0D, seed ^ 0x51E7);
        double jagged = randomUnit(Math.floorDiv(x, 2), Math.floorDiv(y, 2), seed ^ 0x19B3);
        return large * 0.48D + coarse * 0.34D + mid * 0.10D + jagged * 0.08D;
    }

    private static double smoothNoise(double x, double y, int seed) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        double fx = x - x0, fy = y - y0;
        double sx = fade(fx), sy = fade(fy);
        return lerp(lerp(randomUnit(x0, y0, seed), randomUnit(x0 + 1, y0, seed), sx),
                lerp(randomUnit(x0, y0 + 1, seed), randomUnit(x0 + 1, y0 + 1, seed), sx), sy);
    }

    private static double randomUnit(int x, int y, int seed) {
        int hash = x * 73428767 ^ y * 912931 ^ seed * 42349;
        hash ^= hash >>> 13;
        hash *= 1274126177;
        hash ^= hash >>> 16;
        return (hash & 0xFFFF) / 65535.0D;
    }

    private static double fade(double value) {
        return value * value * value * (value * (value * 6.0D - 15.0D) + 10.0D);
    }

    private static double lerp(double a, double b, double amount) { return a + (b - a) * amount; }
    private static int blend(int base, int target, double amount) {
        return (int) Math.round(base + (target - base) * Math.max(0.0D, Math.min(1.0D, amount)));
    }

    private static int bucket(double value) {
        return value <= 0.0D ? 0 : Math.max(1, Math.min(MAX_BUCKET, (int) Math.ceil(value * MAX_BUCKET)));
    }

    private static double armorDamage(ItemStack stack) {
        return stack != null && stack.isDamageableItem() && stack.getMaxDamage() > 0
                ? Math.max(0.0D, Math.min(1.0D, stack.getDamageValue() / (double) stack.getMaxDamage())) : 0.0D;
    }

    private static double armorHoleDamage(ItemStack stack) {
        double damage = armorDamage(stack);
        double remaining = 1.0D - damage;
        if (remaining >= LOW_DURABILITY_THRESHOLD) return damage * 0.58D;
        double progress = 1.0D - remaining / LOW_DURABILITY_THRESHOLD;
        return Math.max(damage * 0.58D, 0.46D + Math.pow(progress, 0.42D) * 0.54D);
    }

    private static int pixel(NativeImage image, int x, int y) { return image.getPixelRGBA(x, y); }
    private static void setPixel(NativeImage image, int x, int y, int color) { image.setPixelRGBA(x, y, color); }
    private static int alpha(int color) { return color >>> 24 & 255; }
    private static int red(int color) { return NATIVE_PIXELS_ARE_ARGB ? color >>> 16 & 255 : color & 255; }
    private static int green(int color) { return color >>> 8 & 255; }
    private static int blue(int color) { return NATIVE_PIXELS_ARE_ARGB ? color & 255 : color >>> 16 & 255; }
    private static int color(int alpha, int red, int green, int blue) {
        return NATIVE_PIXELS_ARE_ARGB
                ? alpha << 24 | red << 16 | green << 8 | blue
                : alpha << 24 | blue << 16 | green << 8 | red;
    }

    private static ResourceLocation toTextureResource(ResourceLocation texture) {
        String path = texture.getPath();
        return path.startsWith("textures/") && path.endsWith(".png") ? texture
                : ResourceLocation.tryBuild(texture.getNamespace(), "textures/" + path + ".png");
    }

    private static String sanitize(ResourceLocation id) {
        return (id.getNamespace() + "/" + id.getPath()).replaceAll("[^a-zA-Z0-9_./-]", "_");
    }

    private static int tile(int x, int y, int width, int height, int columns, int rows) {
        return Math.min(rows - 1, y * rows / Math.max(1, height)) * columns
                + Math.min(columns - 1, x * columns / Math.max(1, width));
    }

    private record Key(ResourceLocation source, int blood, int holes, int config, String type) {}
}
