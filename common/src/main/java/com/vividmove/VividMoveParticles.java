package com.vividmove;

import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

public final class VividMoveParticles {
    public static final SimpleParticleType WHITE_LARGE = new PublicSimpleParticleType();
    public static final SimpleParticleType WHITE_SMALL = new PublicSimpleParticleType();
    public static final SimpleParticleType IMPACT_WAVE = new PublicSimpleParticleType();
    public static final SimpleParticleType MINECART_SPARK = new PublicSimpleParticleType();
    private VividMoveParticles() {}
    public static void register() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "white_large"), WHITE_LARGE);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "white_small"), WHITE_SMALL);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "impact_wave"), IMPACT_WAVE);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, "minecart_spark"), MINECART_SPARK);
    }

    private static final class PublicSimpleParticleType extends SimpleParticleType {
        private PublicSimpleParticleType() { super(false); }
    }
}
