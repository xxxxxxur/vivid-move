package com.vividmove.combat;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

public final class CombatEnchantments {
    private CombatEnchantments() {}

    public static int sweepingLevel(ItemStack stack) {
        int level = 0;
        for (var entry : stack.getEnchantments().entrySet()) {
            if (entry.getKey().is(Enchantments.SWEEPING_EDGE)) {
                level = Math.max(level, entry.getIntValue());
            }
        }
        return level;
    }

    /** Sweeping Edge adds twelve degrees per level to Vivid Move's attack fan. */
    public static float effectiveArc(ItemStack stack, float baseArc) {
        return Math.clamp(baseArc + sweepingLevel(stack) * 12.0F, 1.0F, 360.0F);
    }
}
