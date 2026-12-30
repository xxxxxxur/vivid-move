package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.PunchyRenderCompat;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks Punchy's submitted first-person render and supplies its camera-space trail root. */
@Pseudo
@Mixin(targets = "punchy.client.render.PunchyArmRenderer", remap = false)
abstract class PunchyArmRendererMixin {
    @Inject(method = "renderFirstPerson", at = @At("HEAD"), require = 0, remap = false)
    private static void vividMove$beginPunchyFirstPerson(ItemInHandRenderer renderer,
                                                          LocalPlayer player, float partialTick,
                                                          PoseStack poses, SubmitNodeCollector nodes,
                                                          int light, CallbackInfo ci) {
        PunchyRenderCompat.beginFirstPersonRender();
        com.vividmove.fabric.SwordTrailClient.firstPersonRoot(player, poses, partialTick, light);
    }

    @Inject(method = "renderFirstPerson", at = @At("RETURN"), require = 0, remap = false)
    private static void vividMove$endPunchyFirstPerson(CallbackInfo ci) {
        PunchyRenderCompat.endFirstPersonRender();
    }
}
