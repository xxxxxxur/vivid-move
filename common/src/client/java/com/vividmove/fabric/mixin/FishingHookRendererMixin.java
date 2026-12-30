package com.vividmove.fabric.mixin;

import com.vividmove.fabric.FishingLineAnchorClient;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FishingHookRenderer.class)
abstract class FishingHookRendererMixin {
    @Inject(method = "getPlayerHandPos", at = @At("RETURN"), cancellable = true)
    private void vividMove$animatedRodAnchor(Player player, float partialTick, float fovScale,
                                             CallbackInfoReturnable<Vec3> cir) {
        Vec3 anchor = FishingLineAnchorClient.anchor(player);
        if (anchor != null) cir.setReturnValue(anchor);
    }
}
