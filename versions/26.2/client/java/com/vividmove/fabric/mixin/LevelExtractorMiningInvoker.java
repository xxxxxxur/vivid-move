package com.vividmove.fabric.mixin;

import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LevelExtractor.class)
public interface LevelExtractorMiningInvoker {
    @Invoker("setSectionDirty")
    void vividMove$setSectionDirtyImmediately(int sectionX, int sectionY, int sectionZ, boolean immediate);
}
