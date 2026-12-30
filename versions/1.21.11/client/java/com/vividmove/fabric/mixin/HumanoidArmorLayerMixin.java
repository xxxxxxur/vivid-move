package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.VividMoveAnimations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Restores the 1.21.1 armor equip curve in the deferred 1.21.11 renderer. */
@Mixin(HumanoidArmorLayer.class)
abstract class HumanoidArmorLayerMixin {
    @Inject(method = "submit", at = @At("HEAD"))
    private void vividMove$pushArmorCurve(PoseStack poses, SubmitNodeCollector submitNodes, int light,
                                          HumanoidRenderState state, float yRot, float xRot,
                                          CallbackInfo ci) {
        poses.pushPose();
        AbstractClientPlayer player = vividMove$player(state);
        if (player != null) {
            float partialTick = Minecraft.getInstance().getDeltaTracker()
                    .getGameTimeDeltaPartialTick(false);
            float scale = VividMoveAnimations.armorEquipScale(player, partialTick);
            poses.scale(scale, scale, scale);
        }
    }

    @Inject(method = "submit", at = @At("RETURN"))
    private void vividMove$popArmorCurve(PoseStack poses, SubmitNodeCollector submitNodes, int light,
                                         HumanoidRenderState state, float yRot, float xRot,
                                         CallbackInfo ci) {
        poses.popPose();
    }

    private static AbstractClientPlayer vividMove$player(HumanoidRenderState state) {
        if (!(state instanceof AvatarRenderState avatar) || avatar.id == 0) return null;
        var level = Minecraft.getInstance().level;
        return level != null && level.getEntity(avatar.id) instanceof AbstractClientPlayer player
                ? player : null;
    }
}
