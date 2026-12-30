package com.vividmove.neoforge;

import com.vividmove.VividMove;
import com.vividmove.fabric.ImpactWaveParticle;
import com.vividmove.fabric.MinecartSparkParticle;
import com.vividmove.fabric.WhiteSquareParticle;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

/** NeoForge 26.4 registers providers against the corresponding deferred particle type. */
final class VividMoveParticleProviders {
    private VividMoveParticleProviders() {}

    static void register(IEventBus modBus) {
        var providers = DependentDeferredRegister.createParticleProviders(VividMove.MOD_ID);
        providers.registerSpriteRegistration(type("white_large"), sprites -> WhiteSquareParticle.provider(sprites, true));
        providers.registerSpriteRegistration(type("white_small"), sprites -> WhiteSquareParticle.provider(sprites, false));
        providers.registerSpriteRegistration(type("impact_wave"), ImpactWaveParticle::provider);
        providers.registerSpriteRegistration(type("minecart_spark"), MinecartSparkParticle::provider);
        providers.register(modBus);
    }

    private static DeferredHolder<ParticleType<?>, SimpleParticleType> type(String path) {
        return DeferredHolder.create(Registries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(VividMove.MOD_ID, path));
    }
}
