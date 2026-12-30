package com.vividmove.neoforge;

import com.vividmove.VividMove;
import com.vividmove.fabric.VividMoveClientCore;
import com.vividmove.fabric.VividMoveClientConfig;
import com.vividmove.network.AttackAnimationPayload;
import com.vividmove.network.CombatConfigPayload;
import com.vividmove.network.HitFeedbackPayload;
import com.vividmove.network.EyeSettingsPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

public final class VividMoveNeoForgeClient {
    private static final String KEY_CATEGORY = "category.vivid_move";
    private static final net.minecraft.client.KeyMapping CONFIG_KEY = new net.minecraft.client.KeyMapping(
            "key.vivid_move.eye_editor", org.lwjgl.glfw.GLFW.GLFW_KEY_V, KEY_CATEGORY);
    private static final net.minecraft.client.KeyMapping FREE_LOOK_KEY = new net.minecraft.client.KeyMapping(
            "key.vivid_move.free_look", org.lwjgl.glfw.GLFW.GLFW_KEY_UNKNOWN, KEY_CATEGORY);

    private VividMoveNeoForgeClient() {}

    public static void register(IEventBus modBus, ModContainer modContainer) {
        modContainer.registerExtensionPoint(IConfigScreenFactory.class,
                (IConfigScreenFactory) (container, parent) -> VividMoveClientConfig.screen(parent));
        VividMoveClientCore.initialize(new VividMoveClientCore.NetworkBridge() {
            @Override public boolean canSend(CustomPacketPayload.Type<?> type) {
                var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
                return connection != null && NetworkRegistry.hasChannel(connection, type.id());
            }
            @Override public void send(CustomPacketPayload payload) {
                PacketDistributor.sendToServer(payload);
            }
        }, CONFIG_KEY);
        com.vividmove.fabric.FreeLookClient.register(FREE_LOOK_KEY);
        modBus.addListener(VividMoveNeoForgeClient::registerKeys);
        VividMoveParticleProviders.register(modBus);
        NeoForge.EVENT_BUS.addListener(VividMoveNeoForgeClient::clientTick);
        NeoForge.EVENT_BUS.addListener(MiningBlockFeedbackRenderer::render);
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(CONFIG_KEY);
        event.register(FREE_LOOK_KEY);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        VividMoveClientCore.tick(net.minecraft.client.Minecraft.getInstance());
    }

    public static void handle(AttackAnimationPayload payload) { VividMoveClientCore.handle(payload); }
    public static void handle(HitFeedbackPayload payload) { VividMoveClientCore.handle(payload); }
    public static void handle(CombatConfigPayload payload) { VividMoveClientCore.handle(payload); }
    public static void handle(EyeSettingsPayload payload) { VividMoveClientCore.handle(payload); }
}
