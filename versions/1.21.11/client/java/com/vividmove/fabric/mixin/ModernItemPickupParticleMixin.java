package com.vividmove.fabric.mixin;

import com.vividmove.fabric.ItemPickupAnimationClient;
import com.vividmove.fabric.ModernPickupParticleAccess;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ItemPickupParticle;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pickup effect bridge for the 1.21.11+ particle render-state pipeline. */
@Mixin(ItemPickupParticle.class)
abstract class ModernItemPickupParticleMixin implements ModernPickupParticleAccess {
    @Shadow protected int life;
    @Shadow @Final protected EntityRenderState itemRenderState;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vividMove$spawnPickupPlane(ClientLevel level, EntityRenderState itemState,
                                             Entity target, Vec3 velocity, CallbackInfo ci) {
        ItemPickupAnimationClient.spawnPlane(itemState.x,
                itemState.y + itemState.boundingBoxHeight * 0.5D, itemState.z);
    }

    @Override
    public int vividMove$pickupLife() {
        return life;
    }

    @Override
    public Object vividMove$pickupRenderState() {
        return itemRenderState;
    }
}
