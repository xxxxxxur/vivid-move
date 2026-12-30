package com.vividmove.fabric.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LevelRenderer.class)
public interface LevelRendererInvoker {
    @Invoker("setSectionDirty")
    void vividMove$setSectionDirtyImmediately(int sectionX, int sectionY, int sectionZ, boolean immediate);
}
