package com.vividmove.fabric.mixin;

import com.vividmove.fabric.BloodItemRenderStateAccess;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemStackRenderState.class)
abstract class BloodiedItemRenderStateMixin implements BloodItemRenderStateAccess {
    @Unique private ItemStack vividMove$bloodStack = ItemStack.EMPTY;
    @Override public void vividMove$setBloodStack(ItemStack stack) { vividMove$bloodStack = stack; }
    @Override public ItemStack vividMove$getBloodStack() { return vividMove$bloodStack; }
}
