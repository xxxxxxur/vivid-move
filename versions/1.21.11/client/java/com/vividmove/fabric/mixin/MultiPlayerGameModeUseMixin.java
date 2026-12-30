package com.vividmove.fabric.mixin;

import com.vividmove.fabric.MiningBlockFeedbackClient;
import com.vividmove.fabric.VividMoveAnimations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.21.11 moved block use into the prediction callback in
 * {@code performUseItemOn}.  Observe that operation directly so every
 * successful interaction starts the same gesture as 1.21.1, independently
 * of the public prediction wrapper's return plumbing.
 */
@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeUseMixin {
    @Inject(method = "releaseUsingItem", at = @At("HEAD"))
    private void vividMove$releaseBow(Player player, CallbackInfo ci) {
        if (player instanceof LocalPlayer local) VividMoveAnimations.releaseBow(local);
    }

    @Unique private ItemStack vividMove$blockUseStack = ItemStack.EMPTY;
    @Unique private ItemStack vividMove$airUseStack = ItemStack.EMPTY;
    @Unique private boolean vividMove$airFishingWasCast;
    @Unique private BlockState vividMove$blockUseState;

    @Inject(method = "performUseItemOn", at = @At("HEAD"))
    private void vividMove$captureBlockUse(LocalPlayer player, InteractionHand hand,
                                            BlockHitResult hit,
                                            CallbackInfoReturnable<InteractionResult> cir) {
        vividMove$blockUseStack = player.getItemInHand(hand).copy();
        vividMove$blockUseState = player.level().getBlockState(hit.getBlockPos());
    }

    @Inject(method = "performUseItemOn", at = @At("RETURN"))
    private void vividMove$successfulBlockInteraction(LocalPlayer player, InteractionHand hand,
                                                       BlockHitResult hit,
                                                       CallbackInfoReturnable<InteractionResult> cir) {
        InteractionResult result = cir.getReturnValue();
        if (result != null && result.consumesAction()) {
            com.vividmove.fabric.WorldMotionClient.placedPowder(hit, vividMove$blockUseState, vividMove$blockUseStack);
            VividMoveAnimations.startBlockInteraction(player, hand, hit,
                    vividMove$blockUseState, vividMove$blockUseStack);
            vividMove$blockUseFeedback(player, hit);
        }
        vividMove$blockUseStack = ItemStack.EMPTY;
        vividMove$blockUseState = null;
    }

    @Unique
    private void vividMove$blockUseFeedback(AbstractClientPlayer player, BlockHitResult hit) {
        if (vividMove$blockUseStack.is(Items.WATER_BUCKET)) {
            var level = player.level();
            var center = Vec3.atCenterOf(hit.getBlockPos().relative(hit.getDirection()));
            for (int i = 0; i < 14; i++) {
                double spreadX = (level.random.nextDouble() - 0.5D) * 0.75D;
                double spreadZ = (level.random.nextDouble() - 0.5D) * 0.75D;
                level.addParticle(ParticleTypes.SPLASH,
                        center.x + spreadX, center.y + level.random.nextDouble() * 0.35D,
                        center.z + spreadZ, spreadX * 0.08D, 0.08D, spreadZ * 0.08D);
            }
        }
        BlockState after = player.level().getBlockState(hit.getBlockPos());
        if (vividMove$blockUseState != null && after != vividMove$blockUseState) {
            MiningBlockFeedbackClient.startBlockUseBounce(
                    Minecraft.getInstance(), hit.getBlockPos(), after, vividMove$blockUseStack);
        }
    }

    @Inject(method = "useItem", at = @At("HEAD"))
    private void vividMove$captureAirUse(Player player, InteractionHand hand,
                                          CallbackInfoReturnable<InteractionResult> cir) {
        vividMove$airUseStack = player.getItemInHand(hand).copy();
        vividMove$airFishingWasCast = player.fishing != null;
    }

    @Inject(method = "useItem", at = @At("RETURN"))
    private void vividMove$successfulAirInteraction(Player player, InteractionHand hand,
                                                     CallbackInfoReturnable<InteractionResult> cir) {
        InteractionResult result = cir.getReturnValue();
        if (result != null && result.consumesAction()
                && player instanceof AbstractClientPlayer clientPlayer) {
            VividMoveAnimations.startSuccessfulUseGesture(
                    clientPlayer, hand, vividMove$airUseStack, vividMove$airFishingWasCast);
        }
        vividMove$airUseStack = ItemStack.EMPTY;
        vividMove$airFishingWasCast = false;
    }
}
