package com.vividmove.fabric;

import com.vividmove.VividMove;
import com.vividmove.VividMoveParticles;
import com.vividmove.combat.CombatController;
import com.vividmove.data.WeaponAttackManager;
import com.vividmove.network.AttackIntentPayload;
import com.vividmove.network.AttackAnimationPayload;
import com.vividmove.network.ChargeStartPayload;
import com.vividmove.network.HitFeedbackPayload;
import com.vividmove.network.CombatConfigPayload;
import com.vividmove.network.EyeSettingsPayload;
import com.vividmove.network.EyeSettingsUpdatePayload;
import com.vividmove.network.ServerEyeSettings;
import com.vividmove.network.ServerConfigUpdatePayload;
import com.vividmove.config.VividMoveServerConfig;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;

public final class VividMoveFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        VividMove.init();
        VividMoveServerConfig.load();
        VividMoveParticles.register();
        FabricLoader.getInstance().getModContainer(VividMove.MOD_ID).ifPresent(container -> {
            for (String pack : new String[] { "vivid_move_default", "vivid_move_combat" }) {
                boolean registered = ResourceManagerHelper.registerBuiltinResourcePack(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VividMove.MOD_ID, pack),
                        container, net.minecraft.network.chat.Component.translatableWithFallback(
                                pack.equals("vivid_move_combat") ? "pack.vivid_move.combat.title" : "pack.vivid_move.default.title",
                                pack.equals("vivid_move_combat") ? "Vivid Move — Combat Data" : "Vivid Move — Animations & Visuals"),
                        ResourcePackActivationType.ALWAYS_ENABLED);
                if (!registered) VividMove.LOGGER.error("Unable to register built-in pack {}", pack);
            }
        });
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(FabricWeaponAttackReloadListener.INSTANCE);
        PayloadTypeRegistry.playC2S().register(AttackIntentPayload.TYPE, AttackIntentPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ChargeStartPayload.TYPE, ChargeStartPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(EyeSettingsUpdatePayload.TYPE, EyeSettingsUpdatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ServerConfigUpdatePayload.TYPE, ServerConfigUpdatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(AttackAnimationPayload.TYPE, AttackAnimationPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(HitFeedbackPayload.TYPE, HitFeedbackPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CombatConfigPayload.TYPE, CombatConfigPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(EyeSettingsPayload.TYPE, EyeSettingsPayload.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            sendCombatConfig(handler.player);
            for (EyeSettingsPayload settings : ServerEyeSettings.all()) {
                if (!settings.playerId().equals(handler.player.getUUID())) {
                    ServerPlayNetworking.send(handler.player, settings);
                }
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                ServerEyeSettings.remove(handler.player.getUUID()));
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(net.minecraft.commands.Commands.literal("vividmove")
                        .requires(source -> source.hasPermission(2))
                        .then(net.minecraft.commands.Commands.literal("combat")
                                .then(net.minecraft.commands.Commands.literal("enable")
                                        .executes(context -> setCombat(context.getSource(), true)))
                                .then(net.minecraft.commands.Commands.literal("disable")
                                        .executes(context -> setCombat(context.getSource(), false))))));
        ServerPlayNetworking.registerGlobalReceiver(ChargeStartPayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    var attack = CombatController.beginCharge(context.player(), payload.attackType());
                    if (attack != null) broadcastAnimation(context.player(), new AttackAnimationPayload(
                            context.player().getId(), attack.type(), AttackAnimationPayload.START,
                            attack.chargeFreezeTick(), attack.range(), attack.arcDegrees(), attack.maxTargets()));
                }));
        ServerPlayNetworking.registerGlobalReceiver(AttackIntentPayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    var attack = CombatController.attack(context.player(), payload.heldTicks(),
                            payload.entityIds(), payload.penetrationDepths(), payload.attackStrength(), payload.critical());
                    if (attack == null) return;
                    for (int targetId : payload.entityIds()) {
                        if (!CombatController.didLand(context.player(), targetId)) continue;
                        var target = context.player().serverLevel().getEntity(targetId);
                        var feedback = new HitFeedbackPayload(context.player().getId(), targetId,
                                attack.type(), CombatController.impactWaveMode(context.player(), targetId));
                        ServerPlayNetworking.send(context.player(), feedback);
                        if (target instanceof net.minecraft.world.entity.LivingEntity living
                                && context.player().distanceToSqr(living) <= 64.0) {
                            for (ServerPlayer observer : PlayerLookup.tracking(living)) {
                                if (observer != context.player()) ServerPlayNetworking.send(observer, feedback);
                            }
                        }
                    }
                    broadcastAnimation(context.player(), new AttackAnimationPayload(
                            context.player().getId(), attack.type(), AttackAnimationPayload.RELEASE,
                            attack.chargeFreezeTick(), attack.range(), attack.arcDegrees(), attack.maxTargets()));
                }));
        ServerPlayNetworking.registerGlobalReceiver(EyeSettingsUpdatePayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    EyeSettingsPayload relayed = ServerEyeSettings.update(
                            context.player().getUUID(), payload.settings());
                    for (ServerPlayer observer : context.server().getPlayerList().getPlayers()) {
                        if (observer != context.player()) ServerPlayNetworking.send(observer, relayed);
                    }
                }));
        ServerPlayNetworking.registerGlobalReceiver(ServerConfigUpdatePayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    // Never trust the client-side read-only state. Permission
                    // is evaluated again for every mutation request.
                    if (!context.player().createCommandSourceStack().hasPermission(2)) {
                        sendCombatConfig(context.player());
                        return;
                    }
                    VividMoveServerConfig.setSpecialCombatEnabled(payload.combatEnabled());
                    for (ServerPlayer player : context.server().getPlayerList().getPlayers()) {
                        sendCombatConfig(player);
                    }
                }));

    }

    private static void broadcastAnimation(ServerPlayer player, AttackAnimationPayload animation) {
        ServerPlayNetworking.send(player, animation);
        for (ServerPlayer observer : PlayerLookup.tracking(player)) ServerPlayNetworking.send(observer, animation);
    }

    private static int setCombat(net.minecraft.commands.CommandSourceStack source, boolean enabled) {
        VividMoveServerConfig.setSpecialCombatEnabled(enabled);
        for (ServerPlayer player : source.getServer().getPlayerList().getPlayers()) {
            sendCombatConfig(player);
        }
        source.sendSuccess(() -> net.minecraft.network.chat.Component.literal(
                "Vivid Move special combat " + (enabled ? "enabled" : "disabled")), true);
        return 1;
    }

    private static void sendCombatConfig(ServerPlayer player) {
        ServerPlayNetworking.send(player, new CombatConfigPayload(
                VividMoveServerConfig.specialCombatEnabled(),
                player.createCommandSourceStack().hasPermission(2)));
    }
}
