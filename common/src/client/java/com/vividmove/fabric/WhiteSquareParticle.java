package com.vividmove.fabric;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

public final class WhiteSquareParticle extends TextureSheetParticle {
    private WhiteSquareParticle(ClientLevel level, double x, double y, double z,
                                double vx, double vy, double vz, SpriteSet sprites, boolean large) {
        super(level, x, y, z, vx, vy, vz);
        this.xd = vx; this.yd = vy; this.zd = vz;
        this.quadSize = large ? 0.11F : 0.0375F;
        this.lifetime = large ? 13 : 8;
        this.friction = large ? 0.88F : 0.94F;
        this.gravity = large ? 0.025F : 0.012F;
        this.setColor(1.0F, 1.0F, 1.0F);
        this.setAlpha(0.5F);
        this.pickSprite(sprites);
    }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partialTick) { return 0xF000F0; }

    public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites, boolean large) {
        return (type, level, x, y, z, vx, vy, vz) ->
                new WhiteSquareParticle(level, x, y, z, vx, vy, vz, sprites, large);
    }
}
