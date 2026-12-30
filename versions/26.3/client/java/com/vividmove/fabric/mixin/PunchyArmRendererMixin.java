package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.PunchyRenderCompat;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.3 bridge for Punchy's submitted first-person render. */
@Pseudo
@Mixin(targets = "punchy.client.render.PunchyArmRenderer", remap = false)
abstract class PunchyArmRendererMixin {
    @Inject(method = "renderFirstPerson", at = @At("HEAD"), require = 0, remap = false)
    private static void vividMove$beginPunchyFirstPerson(FirstPersonHandsAndItemsRenderer renderer,
                                                         LocalPlayer player, float partialTick,
                                                         PoseStack poses, SubmitNodeCollector nodes,
                                                         int light,
                                                         FirstPersonHandsAndItemsRenderState state,
                                                         CallbackInfo ci) {
        PunchyRenderCompat.beginFirstPersonRender();
        com.vividmove.fabric.SwordTrailClient.firstPersonRoot(player, poses, partialTick, light);
    }

    @Inject(method = "renderFirstPerson", at = @At("RETURN"), require = 0, remap = false)
    private static void vividMove$endPunchyFirstPerson(CallbackInfo ci) {
        PunchyRenderCompat.endFirstPersonRender();
    }
}
