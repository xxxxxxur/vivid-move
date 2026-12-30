package com.vividmove.fabric;

import com.vividmove.VividMoveParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Client-observable triggers that do not need an extra network packet. */
public final class ImpactWaveClient {
    private static final Map<Integer, FallState> FALLS = new HashMap<>();
    private static long tick;

    private ImpactWaveClient() {}

    public static void tick() {
        tick++;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            FALLS.clear();
            return;
        }
        FallState state = FALLS.computeIfAbsent(player.getId(), ignored ->
                new FallState(player.onGround()));
        if (!player.onGround()) {
            state.maximumFallDistance = Math.max(state.maximumFallDistance, (float) player.fallDistance);
        } else {
            if (!state.wasOnGround && state.maximumFallDistance > 5.0F) {
                spawn(new Vec3(player.getX(), player.getY() + 0.025D, player.getZ()),
                        new Vec3(0.0D, 1.0D, 0.0D));
            }
            state.maximumFallDistance = 0.0F;
        }
        state.wasOnGround = player.onGround();
        if (tick % 200L == 0L) FALLS.keySet().removeIf(id -> id != player.getId());
    }

    public static void spawn(Vec3 position, Vec3 normal) {
        spawn(position, normal, 1.0F);
    }

    public static void spawn(Vec3 position, Vec3 normal, float effectScale) {
        spawn(position, normal, effectScale, 1.0F);
    }

    public static void spawn(Vec3 position, Vec3 normal, float effectScale, float alphaMultiplier) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !VividMoveClientConfig.impactWave()
                || VividMoveClientConfig.impactWaveStrength() <= 0.0F) return;
        float scale = Math.clamp(effectScale, 0.1F, 3.0F);
        float alpha = Math.clamp(alphaMultiplier, 0.0F, 1.0F);
        // Particle packets only provide three velocity doubles. Values above
        // ten are a private encoding for independent size and opacity.
        double encodedMagnitude = alpha >= 0.999F ? scale : 10.0D + scale + alpha * 0.1D;
        Vec3 direction = (normal.lengthSqr() < 1.0E-6D
                ? new Vec3(0.0D, 1.0D, 0.0D) : normal.normalize()).scale(encodedMagnitude);
        client.level.addParticle(VividMoveParticles.IMPACT_WAVE,
                position.x, position.y, position.z,
                direction.x, direction.y, direction.z);
        // Particle quads use a single visible winding. A second copy with the
        // opposite normal supplies the back face; ImpactWaveParticle offsets
        // each copy slightly along its own normal to prevent coplanar flicker.
        client.level.addParticle(VividMoveParticles.IMPACT_WAVE,
                position.x, position.y, position.z,
                -direction.x, -direction.y, -direction.z);
    }

    private static final class FallState {
        private boolean wasOnGround;
        private float maximumFallDistance;
        private FallState(boolean wasOnGround) { this.wasOnGround = wasOnGround; }
    }
}
