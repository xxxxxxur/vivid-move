package com.vividmove.fabric.mixin;

import com.vividmove.fabric.VividMoveAnimations;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeUseMixin {
    @Inject(method = "releaseUsingItem", at = @At("HEAD"))
    private void vividMove$releaseBow(Player player, CallbackInfo ci) {
        if (player instanceof LocalPlayer local) VividMoveAnimations.releaseBow(local);
    }

    @Unique private net.minecraft.world.item.ItemStack vividMove$blockUseStack = net.minecraft.world.item.ItemStack.EMPTY;
    @Unique private net.minecraft.world.item.ItemStack vividMove$airUseStack = net.minecraft.world.item.ItemStack.EMPTY;
    @Unique private boolean vividMove$airFishingWasCast;
    @Unique private net.minecraft.world.level.block.state.BlockState vividMove$blockUseState;

    @Inject(method = "useItemOn", at = @At("HEAD"))
    private void vividMove$captureBlockUse(LocalPlayer player, InteractionHand hand,
                                            BlockHitResult hit,
                                            CallbackInfoReturnable<InteractionResult> cir) {
        vividMove$blockUseStack = player.getItemInHand(hand).copy();
        vividMove$blockUseState = player.level().getBlockState(hit.getBlockPos());
    }

    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void vividMove$successfulBlockInteraction(LocalPlayer player, InteractionHand hand,
                                                       BlockHitResult hit,
                                                       CallbackInfoReturnable<InteractionResult> cir) {
        InteractionResult result = cir.getReturnValue();
        if (result != null && result.consumesAction() && player instanceof AbstractClientPlayer clientPlayer) {
            com.vividmove.fabric.WorldMotionClient.placedPowder(hit, vividMove$blockUseState, vividMove$blockUseStack);
            VividMoveAnimations.startBlockInteraction(clientPlayer, hand, hit,
                    vividMove$blockUseState, vividMove$blockUseStack);
            if (vividMove$blockUseStack.is(net.minecraft.world.item.Items.WATER_BUCKET)) {
                var level = clientPlayer.level();
                var face = hit.getDirection();
                var center = net.minecraft.world.phys.Vec3.atCenterOf(hit.getBlockPos().relative(face));
                for (int i = 0; i < 14; i++) {
                    double spreadX = (level.random.nextDouble() - 0.5D) * 0.75D;
                    double spreadZ = (level.random.nextDouble() - 0.5D) * 0.75D;
                    level.addParticle(net.minecraft.core.particles.ParticleTypes.SPLASH,
                            center.x + spreadX, center.y + level.random.nextDouble() * 0.35D,
                            center.z + spreadZ, spreadX * 0.08D, 0.08D, spreadZ * 0.08D);
                }
            }
            var after = clientPlayer.level().getBlockState(hit.getBlockPos());
            if (vividMove$blockUseState != null && after != vividMove$blockUseState) {
                com.vividmove.fabric.MiningBlockFeedbackClient.startBlockUseBounce(
                        net.minecraft.client.Minecraft.getInstance(), hit.getBlockPos(), after,
                        vividMove$blockUseStack);
            }
        }
        vividMove$blockUseStack = net.minecraft.world.item.ItemStack.EMPTY;
        vividMove$blockUseState = null;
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
        if (result != null && result.consumesAction() && player instanceof AbstractClientPlayer clientPlayer) {
            VividMoveAnimations.startSuccessfulUseGesture(clientPlayer, hand, vividMove$airUseStack,
                    vividMove$airFishingWasCast);
        }
        vividMove$airUseStack = net.minecraft.world.item.ItemStack.EMPTY;
        vividMove$airFishingWasCast = false;
    }
}
