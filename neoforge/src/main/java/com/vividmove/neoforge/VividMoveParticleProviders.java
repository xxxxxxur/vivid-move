package com.vividmove.neoforge;

import com.vividmove.VividMoveParticles;
import com.vividmove.fabric.WhiteSquareParticle;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

final class VividMoveParticleProviders {
    private VividMoveParticleProviders() {}

    static void register(IEventBus modBus) {
        modBus.addListener(VividMoveParticleProviders::registerParticles);
    }

    private static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(VividMoveParticles.WHITE_LARGE,
                sprites -> WhiteSquareParticle.provider(sprites, true));
        event.registerSpriteSet(VividMoveParticles.WHITE_SMALL,
                sprites -> WhiteSquareParticle.provider(sprites, false));
        event.registerSpriteSet(VividMoveParticles.IMPACT_WAVE,
                com.vividmove.fabric.ImpactWaveParticle::provider);
        event.registerSpriteSet(VividMoveParticles.MINECART_SPARK,
                com.vividmove.fabric.MinecartSparkParticle::provider);
    }
}
