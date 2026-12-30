package com.vividmove.fabric.mixin;

import com.vividmove.fabric.EyeConfigScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkinCustomizationScreen.class)
abstract class SkinCustomizationScreenMixin extends Screen {
    protected SkinCustomizationScreenMixin(Component title) { super(title); }

    @Inject(method = "addOptions", at = @At("TAIL"))
    private void vividMove$addConfigButtons(CallbackInfo ci) {
        Screen self = (Screen) (Object) this;
        addRenderableWidget(Button.builder(Component.translatable("config.vivid_move.eyes.open_editor"),
                button -> minecraft.setScreen(new EyeConfigScreen(self)))
                .bounds(width - 158, 6, 152, 20).build());
    }
}
