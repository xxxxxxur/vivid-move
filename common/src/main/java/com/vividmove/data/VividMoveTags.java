package com.vividmove.data;

import com.vividmove.VividMove;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class VividMoveTags {
    public static final TagKey<Item> RANGE_WEAPONS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "range_weapons"));
    public static final TagKey<Item> ANIMATED_TOOLS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "animated_tools"));

    private VividMoveTags() {}
}
