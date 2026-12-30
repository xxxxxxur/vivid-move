package com.vividmove.combat;

import com.vividmove.VividMove;
import com.vividmove.data.WeaponAttackManager;
import com.vividmove.data.WeaponAttackSet;
import com.vividmove.config.VividMoveServerConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CombatController {
    private static final int MIN_ATTACK_INTERVAL_TICKS = 4;
    private static final Map<UUID, PendingAttack> PENDING = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_ATTACK = new ConcurrentHashMap<>();
    private static final Map<UUID, java.util.Set<Integer>> LAST_LANDED = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<Integer, Integer>> LAST_IMPACT_WAVES = new ConcurrentHashMap<>();

    private CombatController() {}

    public static AttackDefinition beginCharge(ServerPlayer player, AttackType requestedType) {
        if (!VividMoveServerConfig.specialCombatEnabled()) return null;
        WeaponAttackSet set = WeaponAttackManager.INSTANCE.find(player.getMainHandItem()).orElse(null);
        if (set == null) return null;
        long now = player.serverLevel().getGameTime();
        AttackType type = requestedType;
        AttackDefinition attack = set.attacks().getOrDefault(type, set.attacks().values().iterator().next());
        int ticker = ((com.vividmove.mixin.LivingEntityAttackTickerAccessor) player)
                .vividMove$getAttackStrengthTicker();
        Long previousAttack = LAST_ATTACK.get(player.getUUID());
        float authoritativeStrength = previousAttack == null ? 1.0F
                : Math.clamp((now - previousAttack + 0.5F)
                / Math.max(1.0F, player.getCurrentItemAttackStrengthDelay()), 0.0F, 1.0F);
        PENDING.put(player.getUUID(), new PendingAttack(attack, now, ticker,
                authoritativeStrength));
        VividMove.LOGGER.debug("Begin {} attack for {}", type, player.getGameProfile().getName());
        return attack;
    }

    public static AttackDefinition attack(ServerPlayer player, int heldTicks, int[] clientEntityIds,
                                          int[] clientPenetrationDepths,
                                          float clientAttackStrength, boolean clientCritical) {
        if (!VividMoveServerConfig.specialCombatEnabled()) {
            PENDING.remove(player.getUUID());
            return null;
        }
        long now = player.serverLevel().getGameTime();
        PendingAttack pending = PENDING.remove(player.getUUID());
        AttackDefinition attack;
        int serverHeldTicks;
        int tickerAtStart;
        float strengthAtStart;
        if (pending != null && now - pending.startedAt <= 200) {
            attack = pending.definition;
            serverHeldTicks = Math.clamp((int) (now - pending.startedAt), 0, 200);
            tickerAtStart = pending.attackTickerAtStart;
            strengthAtStart = pending.attackStrengthAtStart;
        } else {
            attack = beginCharge(player, AttackSelector.select(player));
            PendingAttack fallback = PENDING.remove(player.getUUID());
            serverHeldTicks = 0;
            tickerAtStart = fallback == null ? 0 : fallback.attackTickerAtStart;
            strengthAtStart = fallback == null ? 0.0F : fallback.attackStrengthAtStart;
        }
        if (attack == null) return null;
        java.util.Set<Integer> landedTargets = new java.util.HashSet<>();
        java.util.Map<Integer, Integer> impactWaves = new java.util.HashMap<>();
        java.util.Map<Integer, Integer> penetrationDepths = new java.util.HashMap<>();

        java.util.LinkedHashSet<Entity> targets = new java.util.LinkedHashSet<>();
        double allowedRange = player.entityInteractionRange() * attack.range();
        float allowedArc = CombatEnchantments.effectiveArc(player.getMainHandItem(), attack.arcDegrees());
        for (int clientIndex = 0; clientIndex < clientEntityIds.length; clientIndex++) {
            int entityId = clientEntityIds[clientIndex];
            var entity = player.serverLevel().getEntity(entityId);
            if (entity != null && entity != player && entity.isAlive() && !entity.isSpectator()
                    && entity.isPickable() && distanceToBoxSqr(player.getEyePosition(), entity.getBoundingBox())
                    <= (allowedRange + 0.15D) * (allowedRange + 0.15D)
                    && withinAttackArc(player, entity, allowedArc)) {
                targets.add(entity);
                int claimedDepth = clientIndex < clientPenetrationDepths.length
                        ? clientPenetrationDepths[clientIndex] : 0;
                penetrationDepths.put(entityId, Math.max(claimedDepth,
                        serverPenetrationDepth(player, entity)));
                if (targets.size() >= attack.maxTargets()) break;
            }
        }
        int currentAttackTicker = ((com.vividmove.mixin.LivingEntityAttackTickerAccessor) player)
                .vividMove$getAttackStrengthTicker();
        // Preserve the cooldown that existed when the click began. If another
        // client-side animation/swing packet causes a ticker reset while the
        // attack is being released, the custom attack must not lose damage.
        int restoredAttackTicker = Math.max(currentAttackTicker,
                tickerAtStart + Math.max(0, serverHeldTicks));
        ((com.vividmove.mixin.LivingEntityAttackTickerAccessor) player)
                .vividMove$setAttackStrengthTicker(restoredAttackTicker);
        float serverAttackStrength = player.getAttackStrengthScale(0.5F);
        // The vanilla ticker can be reset by swing/compatibility packets before
        // this packet arrives. strengthAtStart is the server-authoritative time
        // since the previous Vivid Move attack and is therefore the stable source.
        float effectiveAttackStrength = Math.clamp(strengthAtStart, 0.0F, 1.0F);
        int effectiveHeldTicks = Math.clamp(Math.max(serverHeldTicks, heldTicks), 0, 200);
        float cooldownDamageScale = 0.2F
                + effectiveAttackStrength * effectiveAttackStrength * 0.8F;
        boolean fullyCharged = effectiveAttackStrength > 0.9F;
        boolean validCriticalIntent = clientCritical && fullyCharged
                && !player.onGround() && player.getDeltaMovement().y < 0.0D
                && !player.onClimbable() && !player.isInWater()
                && !player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
                && !player.isPassenger() && !player.isSprinting();
        // Client sees short-hop falling one or two ticks before fallDistance reaches the server.
        boolean forcedCritical = validCriticalIntent && player.fallDistance <= 0.0F;
        boolean heldMace = player.getMainHandItem().getItem() instanceof net.minecraft.world.item.MaceItem;
        boolean highImpactAttack = (heldMace && (player.fallDistance > 5.0F
                || net.minecraft.world.item.MaceItem.canSmashAttack(player)))
                || attack.type() == AttackType.SMASH && player.fallDistance > 5.0F;
        int targetIndex = 0;
        for (Entity target : targets) {
            int penetrationDepth = penetrationDepths.getOrDefault(target.getId(), 0);
            float penetrationScale = (float) Math.pow(0.5D, penetrationDepth);
            float healthBefore = target instanceof LivingEntity living ? living.getHealth() : Float.NaN;
            int hurtTimeBefore = target instanceof LivingEntity living ? living.hurtTime : 0;
            net.minecraft.world.item.ItemStack weaponBefore = player.getMainHandItem().copy();
            var foodAccessor = (com.vividmove.mixin.FoodDataAccessor) player.getFoodData();
            float exhaustionBefore = foodAccessor.vividMove$getExhaustionLevel();
            // Keep the complete vanilla/modded Player#attack pipeline (events,
            // enchantments, weapon callbacks and compatibility hooks), but do
            // not let the first ray target consume the cooldown for all later
            // targets. Every explicit target sees the same restored ticker;
            // the complete Vivid Move attack consumes it once after this loop.
            // Run the complete vanilla/modded attack pipeline at a stable full
            // ticker, then apply the captured cooldown curve exactly once in
            // AttackContext. This avoids Player#attack consuming/re-reading the
            // ticker and incorrectly reducing even fully cooled attacks.
            int fullyCooledTicker = Math.max(restoredAttackTicker,
                    (int) Math.ceil(player.getCurrentItemAttackStrengthDelay()) + 1);
            ((com.vividmove.mixin.LivingEntityAttackTickerAccessor) player)
                    .vividMove$setAttackStrengthTicker(fullyCooledTicker);
            try (AttackContext ignored = AttackContext.enter(
                    attack.damageForCharge(effectiveHeldTicks) * cooldownDamageScale * penetrationScale,
                    attack.knockbackMultiplier(), true, forcedCritical, target.getId(),
                    penetrationDepth > 0 ? 1.0F : 0.0F)) {
                player.attack(target);
            }
            // One click is one attack. Vanilla Player#attack charges durability
            // and exhaustion per invocation, but the extra invocations here are
            // only the ray fan's additional targets.
            if (targetIndex++ > 0) {
                foodAccessor.vividMove$setExhaustionLevel(exhaustionBefore);
                var weaponAfter = player.getMainHandItem();
                if (net.minecraft.world.item.ItemStack.isSameItem(weaponBefore, weaponAfter)) {
                    weaponAfter.setDamageValue(weaponBefore.getDamageValue());
                } else if (weaponBefore.isDamageableItem()) {
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, weaponBefore);
                }
            }
            boolean landed = !(target instanceof LivingEntity living)
                    || living.getHealth() < healthBefore || living.hurtTime > hurtTimeBefore;
            if (landed) landedTargets.add(target.getId());
            // Visual impact waves follow the selected attack gesture, not the
            // weapon's physical damage attribute or its resource-pack clip.
            boolean directionalThrust = attack.type() == AttackType.THRUST
                    && !weaponBefore.isEmpty();
            if (landed && (directionalThrust || highImpactAttack)) {
                impactWaves.put(target.getId(), highImpactAttack ? heldMace ? 3 : 2 : 1);
            }
            if (landed && target instanceof LivingEntity living && attack.knockbackMultiplier() > 0.0F) {
                float yaw = player.getYRot() * ((float) Math.PI / 180.0F);
                living.knockback(0.4F * attack.knockbackMultiplier(),
                        net.minecraft.util.Mth.sin(yaw), -net.minecraft.util.Mth.cos(yaw));
            }
            if (landed && target instanceof LivingEntity living && attack.verticalKnockback() > 0.0F) {
                living.push(0.0D, attack.verticalKnockback(), 0.0D);
                living.hurtMarked = true;
            }
            if (forcedCritical) player.crit(target);
        }
        if (!targets.isEmpty()) {
            boolean sweeping = fullyCharged && player.onGround() && !player.isSprinting()
                    && player.getMainHandItem().is(net.minecraft.tags.ItemTags.SWORDS);
            var sound = validCriticalIntent ? net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_CRIT
                    : sweeping ? net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP
                    : fullyCharged ? net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_STRONG
                    : net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_WEAK;
            player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                    sound,
                    net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        player.resetAttackStrengthTicker();
        LAST_LANDED.put(player.getUUID(), java.util.Set.copyOf(landedTargets));
        LAST_IMPACT_WAVES.put(player.getUUID(), Map.copyOf(impactWaves));
        LAST_ATTACK.put(player.getUUID(), now);
        VividMove.LOGGER.info("Executed {} for {}: {} targets, hold={} server ticks (client {}), cooldown server={} start={} client={} effective={} full={}",
                attack.type(), player.getGameProfile().getName(), targets.size(), effectiveHeldTicks, heldTicks,
                serverAttackStrength, strengthAtStart, clientAttackStrength, effectiveAttackStrength, fullyCharged);
        return attack;
    }

    public static boolean didLand(ServerPlayer player, int entityId) {
        return LAST_LANDED.getOrDefault(player.getUUID(), java.util.Set.of()).contains(entityId);
    }

    public static int impactWaveMode(ServerPlayer player, int entityId) {
        return LAST_IMPACT_WAVES.getOrDefault(player.getUUID(), Map.of())
                .getOrDefault(entityId, 0);
    }

    private static double distanceToBoxSqr(net.minecraft.world.phys.Vec3 point,
                                           net.minecraft.world.phys.AABB box) {
        double x = Math.clamp(point.x, box.minX, box.maxX);
        double y = Math.clamp(point.y, box.minY, box.maxY);
        double z = Math.clamp(point.z, box.minZ, box.maxZ);
        return point.distanceToSqr(x, y, z);
    }

    private static boolean withinAttackArc(ServerPlayer player, Entity target, float arcDegrees) {
        if (arcDegrees >= 359.9F) return true;
        var forward = player.getLookAngle();
        forward = new net.minecraft.world.phys.Vec3(forward.x, 0.0D, forward.z).normalize();
        var toTarget = target.getBoundingBox().getCenter().subtract(player.getEyePosition());
        toTarget = new net.minecraft.world.phys.Vec3(toTarget.x, 0.0D, toTarget.z).normalize();
        if (forward.lengthSqr() < 1.0E-6D || toTarget.lengthSqr() < 1.0E-6D) return true;
        double cosine = Math.clamp(forward.dot(toTarget), -1.0D, 1.0D);
        return Math.toDegrees(Math.acos(cosine)) <= arcDegrees * 0.5F + 3.0F;
    }

    private static net.minecraft.world.phys.Vec3 impactPoint(ServerPlayer player, Entity target,
                                                              double range) {
        var start = player.getEyePosition();
        var end = start.add(player.getLookAngle().scale(range + 0.5D));
        return target.getBoundingBox().inflate(0.08D).clip(start, end)
                .orElse(target.getBoundingBox().getCenter());
    }

    private static int serverPenetrationDepth(ServerPlayer player, Entity target) {
        var start = player.getEyePosition();
        var end = target.getBoundingBox().getCenter();
        double targetDistance = target.getBoundingBox().inflate(0.3D).clip(start, end)
                .map(start::distanceToSqr).orElse(start.distanceToSqr(end));
        var corridor = new net.minecraft.world.phys.AABB(start, end).inflate(0.4D);
        int depth = 0;
        for (Entity entity : player.serverLevel().getEntities(player, corridor,
                entity -> entity != target && entity.isAlive() && !entity.isSpectator() && entity.isPickable())) {
            var hit = entity.getBoundingBox().inflate(0.3D).clip(start, end);
            if (hit.isPresent() && start.distanceToSqr(hit.get()) + 1.0E-4D < targetDistance) depth++;
        }
        return Math.min(depth, 16);
    }

    private record PendingAttack(AttackDefinition definition, long startedAt, int attackTickerAtStart,
                                 float attackStrengthAtStart) {}

}
