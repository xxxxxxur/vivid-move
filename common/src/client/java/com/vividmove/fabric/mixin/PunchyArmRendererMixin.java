package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.PunchyRenderCompat;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks only Punchy's private first-person render pass. Punchy remains optional. */
@Pseudo
@Mixin(targets = "punchy.client.render.PunchyArmRenderer", remap = false)
abstract class PunchyArmRendererMixin {
    @Inject(method = "renderFirstPerson", at = @At("HEAD"), require = 0, remap = false)
    private static void vividMove$beginPunchyFirstPerson(ItemInHandRenderer renderer,
                                                          LocalPlayer player, float partialTick,
                                                          PoseStack poses, MultiBufferSource buffers,
                                                          int light, CallbackInfo ci) {
        PunchyRenderCompat.beginFirstPersonRender();
        com.vividmove.fabric.SwordTrailClient.firstPersonRoot(player, poses, partialTick, light);
    }

    @Inject(method = "renderFirstPerson", at = @At("RETURN"), require = 0, remap = false)
    private static void vividMove$endPunchyFirstPerson(CallbackInfo ci) {
        PunchyRenderCompat.endFirstPersonRender();
    }
}
