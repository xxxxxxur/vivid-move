package com.vividmove.neoforge;

import com.vividmove.VividMove;
import com.vividmove.VividMoveParticles;
import com.vividmove.combat.CombatController;
import com.vividmove.config.VividMoveServerConfig;
import com.vividmove.data.WeaponAttackManager;
import com.vividmove.network.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(VividMove.MOD_ID)
public final class VividMoveNeoForge {
    public VividMoveNeoForge(IEventBus modBus, ModContainer modContainer) {
        VividMove.init();
        VividMoveServerConfig.load();
        var particles = net.neoforged.neoforge.registries.DeferredRegister.create(
                net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE, VividMove.MOD_ID);
        particles.register("white_large", () -> VividMoveParticles.WHITE_LARGE);
        particles.register("white_small", () -> VividMoveParticles.WHITE_SMALL);
        particles.register("impact_wave", () -> VividMoveParticles.IMPACT_WAVE);
        particles.register("minecart_spark", () -> VividMoveParticles.MINECART_SPARK);
        particles.register(modBus);
        modBus.addListener(this::registerPayloads);
        modBus.addListener(this::addBuiltInPack);
        NeoForge.EVENT_BUS.addListener(this::addReloadListener);
        NeoForge.EVENT_BUS.addListener(this::registerCommands);
        NeoForge.EVENT_BUS.addListener(this::playerLoggedIn);
        NeoForge.EVENT_BUS.addListener(this::playerLoggedOut);
        if (FMLEnvironment.dist.isClient()) VividMoveNeoForgeClient.register(modBus, modContainer);
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToServer(ChargeStartPayload.TYPE, ChargeStartPayload.CODEC, (payload, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            var attack = CombatController.beginCharge(player, payload.attackType());
            if (attack != null) broadcastAnimation(player, new AttackAnimationPayload(
                    player.getId(), attack.type(), AttackAnimationPayload.START,
                    attack.chargeFreezeTick(), attack.range(), attack.arcDegrees(), attack.maxTargets()));
        });
        registrar.playToServer(AttackIntentPayload.TYPE, AttackIntentPayload.CODEC, (payload, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            var attack = CombatController.attack(player, payload.heldTicks(), payload.entityIds(),
                    payload.penetrationDepths(), payload.attackStrength(), payload.critical());
            if (attack == null) return;
            for (int targetId : payload.entityIds()) {
                if (!CombatController.didLand(player, targetId)) continue;
                var target = player.serverLevel().getEntity(targetId);
                var feedback = new HitFeedbackPayload(player.getId(), targetId, attack.type(),
                        CombatController.impactWaveMode(player, targetId));
                PacketDistributor.sendToPlayer(player, feedback);
                if (target instanceof net.minecraft.world.entity.LivingEntity living
                        && player.distanceToSqr(living) <= 64.0 && player.getServer() != null) {
                    for (ServerPlayer observer : player.getServer().getPlayerList().getPlayers()) {
                        if (observer != player && observer.distanceToSqr(living) <= 64.0) {
                            PacketDistributor.sendToPlayer(observer, feedback);
                        }
                    }
                }
            }
            broadcastAnimation(player, new AttackAnimationPayload(player.getId(), attack.type(),
                    AttackAnimationPayload.RELEASE, attack.chargeFreezeTick(), attack.range(),
                    attack.arcDegrees(), attack.maxTargets()));
        });
        registrar.playToServer(EyeSettingsUpdatePayload.TYPE, EyeSettingsUpdatePayload.CODEC, (payload, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            EyeSettingsPayload relayed = ServerEyeSettings.update(player.getUUID(), payload.settings());
            if (player.getServer() != null) {
                for (ServerPlayer observer : player.getServer().getPlayerList().getPlayers()) {
                    if (observer != player) PacketDistributor.sendToPlayer(observer, relayed);
                }
            }
        });
        registrar.playToServer(ServerConfigUpdatePayload.TYPE, ServerConfigUpdatePayload.CODEC, (payload, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            if (!player.createCommandSourceStack().hasPermission(2)) {
                sendCombatConfig(player);
                return;
            }
            VividMoveServerConfig.setSpecialCombatEnabled(payload.combatEnabled());
            if (player.getServer() != null) {
                for (ServerPlayer online : player.getServer().getPlayerList().getPlayers()) {
                    sendCombatConfig(online);
                }
            }
        });
        registrar.playToClient(AttackAnimationPayload.TYPE, AttackAnimationPayload.CODEC,
                (payload, context) -> VividMoveNeoForgeClient.handle(payload));
        registrar.playToClient(HitFeedbackPayload.TYPE, HitFeedbackPayload.CODEC,
                (payload, context) -> VividMoveNeoForgeClient.handle(payload));
        registrar.playToClient(CombatConfigPayload.TYPE, CombatConfigPayload.CODEC,
                (payload, context) -> VividMoveNeoForgeClient.handle(payload));
        registrar.playToClient(EyeSettingsPayload.TYPE, EyeSettingsPayload.CODEC,
                (payload, context) -> VividMoveNeoForgeClient.handle(payload));
    }

    private void addBuiltInPack(AddPackFindersEvent event) {
        boolean data = event.getPackType() == PackType.SERVER_DATA;
        ResourceLocation location = ResourceLocation.fromNamespaceAndPath(
                VividMove.MOD_ID, data ? "resourcepacks/vivid_move_combat"
                        : "resourcepacks/vivid_move_default");
        event.addPackFinders(location, event.getPackType(),
                Component.translatableWithFallback(data ? "pack.vivid_move.combat.title" : "pack.vivid_move.default.title",
                        data ? "Vivid Move — Combat Data" : "Vivid Move — Animations & Visuals"),
                PackSource.BUILT_IN, true, Pack.Position.BOTTOM);
    }

    private void addReloadListener(AddReloadListenerEvent event) {
        event.addListener(WeaponAttackManager.INSTANCE);
    }

    private void playerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sendCombatConfig(player);
            for (EyeSettingsPayload settings : ServerEyeSettings.all()) {
                if (!settings.playerId().equals(player.getUUID())) {
                    PacketDistributor.sendToPlayer(player, settings);
                }
            }
        }
    }

    private void playerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ServerEyeSettings.remove(player.getUUID());
        }
    }

    private void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("vividmove")
                .requires(source -> source.hasPermission(2))
                .then(net.minecraft.commands.Commands.literal("combat")
                        .then(net.minecraft.commands.Commands.literal("enable")
                                .executes(context -> setCombat(context.getSource(), true)))
                        .then(net.minecraft.commands.Commands.literal("disable")
                                .executes(context -> setCombat(context.getSource(), false)))));
    }

    private static void broadcastAnimation(ServerPlayer player, AttackAnimationPayload payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, payload);
    }

    private static int setCombat(net.minecraft.commands.CommandSourceStack source, boolean enabled) {
        VividMoveServerConfig.setSpecialCombatEnabled(enabled);
        for (ServerPlayer player : source.getServer().getPlayerList().getPlayers()) {
            sendCombatConfig(player);
        }
        source.sendSuccess(() -> Component.literal(
                "Vivid Move special combat " + (enabled ? "enabled" : "disabled")), true);
        return 1;
    }

    private static void sendCombatConfig(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new CombatConfigPayload(
                VividMoveServerConfig.specialCombatEnabled(),
                player.createCommandSourceStack().hasPermission(2)));
    }
}
