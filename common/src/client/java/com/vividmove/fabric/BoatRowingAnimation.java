package com.vividmove.fabric;

import net.minecraft.world.entity.Entity;

/** Local controls and remote paddle activity distinguish rowing from passive drift. */
public final class BoatRowingAnimation {
    private BoatRowingAnimation() {}

    public static boolean isRowing(Entity rider) {
        if (!(rider.getVehicle() instanceof net.minecraft.world.entity.vehicle.Boat boat)
                || boat.getControllingPassenger() != rider) return false;
        if (rider instanceof net.minecraft.client.player.LocalPlayer local) {
            // Vanilla does not set the paddle flags when reversing. Read local
            // boat controls so backward movement also plays the authored clip.
            return local.input.up || local.input.down || local.input.left || local.input.right;
        }
        return boat.getPaddleState(net.minecraft.world.entity.vehicle.Boat.PADDLE_LEFT)
                || boat.getPaddleState(net.minecraft.world.entity.vehicle.Boat.PADDLE_RIGHT);
    }
}
