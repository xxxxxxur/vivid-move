package com.vividmove.fabric;

import java.util.function.IntBinaryOperator;

/** Selects one actual silhouette pixel; never averages blade, hilt, or transparent RGB. */
public final class SwordEdgeColor {
    private SwordEdgeColor() {}

    public static int sample(int width, int height, IntBinaryOperator argb, SwordTrailStyle.UV uv) {
        double best = Double.POSITIVE_INFINITY;
        int selected = 0xFFFFFF;
        double targetX = uv.u() * width - 0.5, targetY = uv.v() * height - 0.5;
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            int color = argb.applyAsInt(x, y);
            if ((color >>> 24) == 0) continue;
            boolean edge = x == 0 || y == 0 || x == width - 1 || y == height - 1
                    || argb.applyAsInt(x - 1, y) >>> 24 == 0 || argb.applyAsInt(x + 1, y) >>> 24 == 0
                    || argb.applyAsInt(x, y - 1) >>> 24 == 0 || argb.applyAsInt(x, y + 1) >>> 24 == 0;
            double distance = (x - targetX) * (x - targetX) + (y - targetY) * (y - targetY);
            if (edge && distance < best) {
                best = distance;
                selected = color & 0xFFFFFF;
            }
        }
        return 0xFF000000 | selected; // Texture alpha never reduces the default trail alpha.
    }
}
