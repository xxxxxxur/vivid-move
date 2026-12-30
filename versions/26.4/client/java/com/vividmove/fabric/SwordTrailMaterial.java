package com.vividmove.fabric;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** 26.4 selects its world text pipeline per transparency pass. */
public final class SwordTrailMaterial {
    private SwordTrailMaterial() {}

    public static RenderType create(Identifier texture) {
        return RenderTypes.text(texture);
    }
}
