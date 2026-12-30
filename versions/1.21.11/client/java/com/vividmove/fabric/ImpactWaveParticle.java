package com.vividmove.fabric;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.QuadParticleRenderState;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/** 1.21.11 render-state implementation of the oriented impact plane. */
public final class ImpactWaveParticle extends SingleQuadParticle {
    private final Quaternionf orientation;
    private final float baseSize;
    private final float alphaMultiplier;

    private ImpactWaveParticle(ClientLevel level, double x, double y, double z,
                               double nx, double ny, double nz, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1.0E-6D) { nx = 0.0D; ny = 1.0D; nz = 0.0D; length = 1.0D; }
        float effectScale;
        if (length >= 10.0D) {
            double encoded = length - 10.0D;
            effectScale = Mth.clamp((float) (Math.floor(encoded * 10.0D) / 10.0D), 0.1F, 3.0F);
            alphaMultiplier = Mth.clamp((float) ((encoded - effectScale) * 10.0D), 0.0F, 1.0F);
        } else {
            effectScale = Mth.clamp((float) length, 0.1F, 3.0F);
            alphaMultiplier = 1.0F;
        }
        nx /= length; ny /= length; nz /= length;
        setPos(x - nx * 0.018D, y - ny * 0.018D, z - nz * 0.018D);
        xo = this.x; yo = this.y; zo = this.z;
        orientation = new Quaternionf().rotationTo(
                0.0F, 0.0F, 1.0F, (float) nx, (float) ny, (float) nz);
        float strength = Math.min(2.0F, VividMoveClientConfig.impactWaveStrength());
        baseSize = 0.62F * strength * effectScale;
        quadSize = baseSize;
        lifetime = 10;
        hasPhysics = false;
        setColor(1.0F, 1.0F, 1.0F);
        setAlpha(Math.min(1.0F, strength) * alphaMultiplier);
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
        float progress = Mth.clamp((age + partialTick) / lifetime, 0.0F, 1.0F);
        float remaining = 1.0F - progress;
        setAlpha(remaining * remaining
                * Math.min(1.0F, VividMoveClientConfig.impactWaveStrength()) * alphaMultiplier);
        extractRotatedQuad(state, camera, new Quaternionf(orientation), partialTick);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float progress = Mth.clamp((age + partialTick) / lifetime, 0.0F, 1.0F);
        float eased = 1.0F - (float) Math.pow(1.0F - progress, 3.0D);
        return baseSize * (0.16F + 1.44F * eased);
    }

    @Override public ParticleRenderType getGroup() { return ParticleRenderType.SINGLE_QUADS; }
    @Override protected Layer getLayer() { return Layer.TRANSLUCENT; }
    @Override protected int getLightColor(float partialTick) { return 0xF000F0; }

    public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
        return (type, level, x, y, z, nx, ny, nz, random) ->
                !VividMoveClientConfig.impactWave()
                        || VividMoveClientConfig.impactWaveStrength() <= 0.0F
                        ? null : new ImpactWaveParticle(level, x, y, z, nx, ny, nz, sprites);
    }
}
