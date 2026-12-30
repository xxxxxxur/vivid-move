package com.vividmove.fabric.mixin;

import com.vividmove.fabric.BloodItemRenderStateAccess;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemModelResolver.class)
abstract class BloodiedItemModelResolverMixin {
    @Inject(method = "updateForLiving", at = @At("HEAD"), require = 0)
    private void vividMove$living(ItemStackRenderState state, ItemStack stack,
                                  ItemDisplayContext display, LivingEntity entity, CallbackInfo ci) {
        if (state instanceof BloodItemRenderStateAccess bloodState) {
            bloodState.vividMove$setBloodStack(stack);
        }
    }

    @Inject(method = "updateForNonLiving", at = @At("HEAD"), require = 0)
    private void vividMove$entity(ItemStackRenderState state, ItemStack stack,
                                  ItemDisplayContext display, Entity entity, CallbackInfo ci) {
        if (state instanceof BloodItemRenderStateAccess bloodState) {
            bloodState.vividMove$setBloodStack(stack);
        }
    }

    @Inject(method = "updateForTopItem", at = @At("HEAD"), require = 0)
    private void vividMove$top(ItemStackRenderState state, ItemStack stack, ItemDisplayContext display,
                               Level level, ItemOwner owner, int seed, CallbackInfo ci) {
        if (state instanceof BloodItemRenderStateAccess bloodState) {
            bloodState.vividMove$setBloodStack(stack);
        }
    }
}
