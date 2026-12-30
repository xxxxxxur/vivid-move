package com.vividmove.fabric;

import com.vividmove.VividMove;
import com.vividmove.data.WeaponAttackManager;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;

public final class FabricWeaponAttackReloadListener extends WeaponAttackManager implements IdentifiableResourceReloadListener {
    public static final FabricWeaponAttackReloadListener INSTANCE = new FabricWeaponAttackReloadListener();

    private FabricWeaponAttackReloadListener() {}

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "weapon_attacks");
    }

    @Override
    public void onResourceManagerReload(net.minecraft.server.packs.resources.ResourceManager manager) {
        WeaponAttackManager.INSTANCE.onResourceManagerReload(manager);
    }
}
