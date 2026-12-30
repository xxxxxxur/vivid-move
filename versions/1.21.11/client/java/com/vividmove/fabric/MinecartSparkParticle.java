package com.vividmove.fabric;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;

public final class MinecartSparkParticle extends SingleQuadParticle {
    private static final float START_RED = 1.0F;
    private static final float START_GREEN = 0.34F;
    private static final float START_BLUE = 0.025F;

    private MinecartSparkParticle(ClientLevel level, double x, double y, double z,
                                  double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z, vx, vy, vz, sprites.first());
        this.quadSize = 0.025F;
        this.lifetime = 15;
        this.friction = 0.91F;
        this.gravity = 0.045F;
        this.setColor(START_RED, START_GREEN, START_BLUE);
        this.setAlpha(0.92F);
    }

    @Override
    public void tick() {
        super.tick();
        float remaining = Math.max(0.0F, 1.0F - age / (float) lifetime);
        float dark = 0.06F + 0.94F * remaining * remaining;
        setColor(START_RED * dark, START_GREEN * dark, START_BLUE * dark);
        setAlpha(0.35F + 0.57F * remaining);
    }

    @Override public ParticleRenderType getGroup() { return ParticleRenderType.SINGLE_QUADS; }
    @Override protected Layer getLayer() { return Layer.TRANSLUCENT; }
    @Override protected int getLightColor(float partialTick) { return 0xF000F0; }

    public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
        return (type, level, x, y, z, vx, vy, vz, random) ->
                new MinecartSparkParticle(level, x, y, z, vx, vy, vz, sprites);
    }
}
