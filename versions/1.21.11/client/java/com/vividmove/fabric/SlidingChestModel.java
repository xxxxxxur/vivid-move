package com.vividmove.fabric;

import net.minecraft.client.model.object.chest.ChestModel;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** Carry the extracted slide through deferred submission, keeping vanilla lid opening and materials. */
public final class SlidingChestModel extends ChestModel {
    private static final Map<ChestRenderState, Float> OFFSETS = Collections.synchronizedMap(new WeakHashMap<>());
    private final float shift;

    private SlidingChestModel(ChestModel original, float shift) {
        super(original.root());
        this.shift = shift;
    }

    public static void capture(ChestRenderState state, float partial) {
        float shift = WorldMotionClient.chestOffset(state.blockPos, state.type, partial);
        if (shift == 0) OFFSETS.remove(state);
        else OFFSETS.put(state, shift);
    }

    public static ChestModel forFrame(ChestModel original, ChestRenderState state) {
        Float shift = OFFSETS.get(state);
        if (shift == null || original.getClass() != ChestModel.class) return original;
        return new SlidingChestModel(original, shift);
    }

    @Override
    public void setupAnim(Float open) {
        // The superclass resets the shared parts on each draw, including the
        // next unmodified chest drawn using the original model.
        super.setupAnim(open);
        root().getChild("lock").x += shift;
        root().getChild("lid").x += shift * .075F;
    }
}
