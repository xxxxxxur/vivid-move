package com.vividmove.fabric.mixin;

import com.vividmove.fabric.VividMoveClientCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Shadow @Final private Minecraft minecraft;
    @Inject(method = "onButton", at = @At("TAIL"))
    private void vividMove$rawLeftButton(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (button.button() != 0) return;
        if (action == 1) VividMoveClientCore.rawLeftPressed(minecraft);
        else if (action == 0) VividMoveClientCore.rawLeftReleased(minecraft);
    }
}
