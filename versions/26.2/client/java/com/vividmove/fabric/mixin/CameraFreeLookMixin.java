package com.vividmove.fabric.mixin;

import com.vividmove.fabric.FreeLookClient;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraFreeLookMixin {
    @Shadow private float xRot;
    @Shadow private float yRot;
    @Shadow private net.minecraft.world.entity.Entity entity;
    @Shadow private net.minecraft.world.phys.Vec3 position;
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void setPosition(double x, double y, double z);

    // Camera.update caches the culling matrix after aligning with the entity.
    // Apply the offset here so rendering and culling use the same rotation.
    @Inject(method = "alignWithEntity(F)V", at = @At("RETURN"))
    private void vividMove$freeLook(float partialTick, CallbackInfo ci) {
        if (FreeLookClient.active()) {
            setRotation(yRot + FreeLookClient.yaw(),
                    Mth.clamp(xRot + FreeLookClient.pitch(), -90.0F, 90.0F));
        }
        if (entity instanceof net.minecraft.client.player.AbstractClientPlayer player) {
            float offset = com.vividmove.fabric.SimulatedLegIkClient.cameraStepOffset(player, partialTick);
            offset += com.vividmove.fabric.VividMoveAnimations.landingCameraOffset(player, partialTick);
            if (offset != 0) setPosition(position.x, position.y - offset, position.z);
        }
        var held = com.vividmove.fabric.CriticalHitCameraStop.position(entity, position);
        setPosition(held.x, held.y, held.z);
    }
}
