package com.vividmove.fabric;

import net.minecraft.world.item.ItemStack;

public interface BloodItemRenderStateAccess {
    void vividMove$setBloodStack(ItemStack stack);
    ItemStack vividMove$getBloodStack();
}
