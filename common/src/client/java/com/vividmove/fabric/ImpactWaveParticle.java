package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/** A stationary impact plane whose normal follows the supplied direction. */
public final class ImpactWaveParticle extends TextureSheetParticle {
    private final Quaternionf orientation;
    private final float baseSize;
    private final float alphaMultiplier;

    private ImpactWaveParticle(ClientLevel level, double x, double y, double z,
                               double nx, double ny, double nz, SpriteSet sprites) {
        super(level, x, y, z);
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1.0E-6D) { nx = 0.0D; ny = 1.0D; nz = 0.0D; length = 1.0D; }
        float effectScale;
        if (length >= 10.0D) {
            double encoded = length - 10.0D;
            effectScale = Mth.clamp((float) (Math.floor(encoded * 10.0D) / 10.0D), 0.1F, 3.0F);
            this.alphaMultiplier = Mth.clamp((float) ((encoded - effectScale) * 10.0D), 0.0F, 1.0F);
        } else {
            effectScale = Mth.clamp((float) length, 0.1F, 3.0F);
            this.alphaMultiplier = 1.0F;
        }
        nx /= length; ny /= length; nz /= length;
        this.x -= nx * 0.018D;
        this.y -= ny * 0.018D;
        this.z -= nz * 0.018D;
        this.xo = this.x; this.yo = this.y; this.zo = this.z;
        this.orientation = new Quaternionf().rotationTo(
                0.0F, 0.0F, 1.0F, (float) nx, (float) ny, (float) nz);
        float strength = Math.min(2.0F, VividMoveClientConfig.impactWaveStrength());
        this.baseSize = 0.62F * strength * effectScale;
        this.quadSize = baseSize;
        this.lifetime = 10;
        this.hasPhysics = false;
        this.setColor(1.0F, 1.0F, 1.0F);
        this.setAlpha(Math.min(1.0F, strength) * alphaMultiplier);
        this.pickSprite(sprites);
    }

    @Override
    public void render(VertexConsumer vertices, Camera camera, float partialTick) {
        float progress = Mth.clamp((age + partialTick) / lifetime, 0.0F, 1.0F);
        float remaining = 1.0F - progress;
        this.setAlpha(remaining * remaining
                * Math.min(1.0F, VividMoveClientConfig.impactWaveStrength()) * alphaMultiplier);
        renderRotatedQuad(vertices, camera, new Quaternionf(orientation), partialTick);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float progress = Mth.clamp((age + partialTick) / lifetime, 0.0F, 1.0F);
        float eased = 1.0F - (float) Math.pow(1.0F - progress, 3.0D);
        return baseSize * (0.16F + 1.44F * eased);
    }

    @Override public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override protected int getLightColor(float partialTick) { return 0xF000F0; }

    public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
        return (type, level, x, y, z, nx, ny, nz) ->
                !VividMoveClientConfig.impactWave()
                        || VividMoveClientConfig.impactWaveStrength() <= 0.0F
                        ? null : new ImpactWaveParticle(level, x, y, z, nx, ny, nz, sprites);
    }
}
