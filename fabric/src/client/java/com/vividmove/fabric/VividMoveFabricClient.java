package com.vividmove.fabric;

import com.vividmove.VividMoveParticles;
import com.vividmove.network.AttackAnimationPayload;
import com.vividmove.network.CombatConfigPayload;
import com.vividmove.network.HitFeedbackPayload;
import com.vividmove.network.EyeSettingsPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class VividMoveFabricClient implements ClientModInitializer {
    private static final String KEY_CATEGORY = "category.vivid_move";

    @Override
    public void onInitializeClient() {
        var configKey = KeyBindingHelper.registerKeyBinding(new net.minecraft.client.KeyMapping(
                "key.vivid_move.eye_editor", org.lwjgl.glfw.GLFW.GLFW_KEY_V, KEY_CATEGORY));
        var freeLookKey = KeyBindingHelper.registerKeyBinding(new net.minecraft.client.KeyMapping(
                "key.vivid_move.free_look", org.lwjgl.glfw.GLFW.GLFW_KEY_UNKNOWN, KEY_CATEGORY));
        FreeLookClient.register(freeLookKey);
        VividMoveClientCore.initialize(new VividMoveClientCore.NetworkBridge() {
            @Override public boolean canSend(CustomPacketPayload.Type<?> type) {
                return ClientPlayNetworking.canSend(type);
            }
            @Override public void send(CustomPacketPayload payload) {
                ClientPlayNetworking.send(payload);
            }
        }, configKey);
        ParticleFactoryRegistry.getInstance().register(VividMoveParticles.WHITE_LARGE,
                sprites -> WhiteSquareParticle.provider(sprites, true));
        ParticleFactoryRegistry.getInstance().register(VividMoveParticles.WHITE_SMALL,
                sprites -> WhiteSquareParticle.provider(sprites, false));
        ParticleFactoryRegistry.getInstance().register(VividMoveParticles.IMPACT_WAVE,
                ImpactWaveParticle::provider);
        ParticleFactoryRegistry.getInstance().register(VividMoveParticles.MINECART_SPARK,
                MinecartSparkParticle::provider);
        AttackDebugRenderer.register();
        MiningBlockFeedbackRenderer.register();
        ClientPlayNetworking.registerGlobalReceiver(AttackAnimationPayload.TYPE, (payload, context) ->
                context.client().execute(() -> VividMoveClientCore.handle(payload)));
        ClientPlayNetworking.registerGlobalReceiver(HitFeedbackPayload.TYPE, (payload, context) ->
                context.client().execute(() -> VividMoveClientCore.handle(payload)));
        ClientPlayNetworking.registerGlobalReceiver(CombatConfigPayload.TYPE, (payload, context) ->
                context.client().execute(() -> VividMoveClientCore.handle(payload)));
        ClientPlayNetworking.registerGlobalReceiver(EyeSettingsPayload.TYPE, (payload, context) ->
                context.client().execute(() -> VividMoveClientCore.handle(payload)));
        ClientTickEvents.END_CLIENT_TICK.register(VividMoveClientCore::tick);
    }
}
