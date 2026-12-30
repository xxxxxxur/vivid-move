package com.vividmove.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/** Client-side accumulation and decay for the optional KCC-style blood visuals. */
public final class BloodVisualState {
    public static final double MAX_BLOOD = 1.5D;
    private static final double MIN_REMAINING_BLOOD = 0.20D;
    private static final double BODY_FADE_PER_TICK = 0.80D / (7.0D * 60.0D * 20.0D);
    private static final double LOW_BODY_FADE_PER_TICK = MIN_REMAINING_BLOOD / (15.0D * 60.0D * 20.0D);
    private static final double EQUIPMENT_FADE_PER_TICK = 0.01D / 105.0D;
    private static final double SPLASH_RADIUS = 2.0D;
    private static final Map<Integer, EntityBlood> ENTITIES = new HashMap<>();
    private static final IdentityHashMap<ItemStack, Double> STACKS = new IdentityHashMap<>();
    private static final Map<StackKey, Double> STACK_COPIES = new HashMap<>();
    private static Object levelIdentity;

    private BloodVisualState() {}

    public static void tick(Minecraft client) {
        if (client.level == null || !VividMoveClientConfig.bloodVisuals()) {
            clear();
            return;
        }
        if (levelIdentity != client.level) {
            clear();
            levelIdentity = client.level;
        }

        java.util.ArrayList<DamageEvent> damageEvents = new java.util.ArrayList<>();
        java.util.HashSet<Integer> present = new java.util.HashSet<>();
        for (var entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living)) continue;
            present.add(living.getId());
            EntityBlood state = ENTITIES.computeIfAbsent(living.getId(), ignored -> new EntityBlood(living));
            if (state.identity != living) {
                state = new EntityBlood(living);
                ENTITIES.put(living.getId(), state);
            }
            float health = living.getHealth();
            boolean hurtStarted = living.hurtTime > state.hurtTime;
            float lostHealth = Math.max(0.0F, state.health - health);
            if (hurtStarted || lostHealth > 0.001F) {
                float visualDamage = lostHealth > 0.001F ? lostHealth : 4.0F;
                damageEvents.add(new DamageEvent(living, visualDamage));
            }
            state.health = health;
            state.hurtTime = living.hurtTime;
            decayBody(living, state);
        }
        ENTITIES.keySet().removeIf(id -> !present.contains(id));
        for (DamageEvent event : damageEvents) splash(client, event.entity, event.damage);
        decayEquipment(client);
    }

    private static void splash(Minecraft client, LivingEntity damaged, float damage) {
        // This entire accumulator runs from the client tick. The resource pack
        // may suppress blood-emitting source mobs without changing server data,
        // damage, packets, or entity state.
        if (!AnimationRuleSet.allowsBloodSplashSource(damaged)) return;
        double base = Math.min(0.45D, 0.08D + damage * 0.025D) * 1.5D;
        for (var entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) continue;
            double distance = living.distanceTo(damaged);
            if (distance > SPLASH_RADIUS) continue;
            double falloff = Math.pow(Math.max(0.0D, 1.0D - distance / SPLASH_RADIUS), 1.2D);
            double amount = base * falloff;
            EntityBlood state = ENTITIES.computeIfAbsent(living.getId(), ignored -> new EntityBlood(living));
            state.blood = clamp(state.blood + amount);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (isArmorSlot(slot)) addStack(living.getItemBySlot(slot), amount);
            }
            addStack(living.getMainHandItem(), amount);
            addStack(living.getOffhandItem(), amount * 0.75D);
        }
    }

    private static void decayBody(LivingEntity living, EntityBlood state) {
        if (state.blood <= 0.0D) return;
        if (living.isInWater() && state.blood > MIN_REMAINING_BLOOD) {
            state.blood = MIN_REMAINING_BLOOD;
        } else if (state.blood > MIN_REMAINING_BLOOD) {
            state.blood = Math.max(MIN_REMAINING_BLOOD, state.blood - BODY_FADE_PER_TICK);
        } else {
            state.blood = Math.max(0.0D, state.blood - LOW_BODY_FADE_PER_TICK);
        }
    }

    private static void decayEquipment(Minecraft client) {
        boolean wash = client.player != null && client.player.isInWater();
        STACK_COPIES.clear();
        STACKS.entrySet().removeIf(entry -> {
            double value = entry.getValue();
            if (wash && value > MIN_REMAINING_BLOOD) value = MIN_REMAINING_BLOOD;
            else if (value > MIN_REMAINING_BLOOD) value = Math.max(MIN_REMAINING_BLOOD,
                    value - EQUIPMENT_FADE_PER_TICK);
            entry.setValue(value);
            if (value <= 0.0D || entry.getKey().isEmpty()) return true;
            STACK_COPIES.merge(StackKey.of(entry.getKey()), value, Math::max);
            return false;
        });
    }

    private static void addStack(ItemStack stack, double amount) {
        if (stack == null || stack.isEmpty() || amount <= 0.0D || !canStain(stack)) return;
        double value = clamp(STACKS.getOrDefault(stack, 0.0D) + amount);
        STACKS.put(stack, value);
        STACK_COPIES.merge(StackKey.of(stack), value, Math::max);
    }

    public static double bodyBlood(LivingEntity entity) {
        EntityBlood state = entity == null ? null : ENTITIES.get(entity.getId());
        return state == null || state.identity != entity ? 0.0D : state.blood;
    }

    public static double stackBlood(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0.0D;
        Double direct = STACKS.get(stack);
        return direct != null ? direct : STACK_COPIES.getOrDefault(StackKey.of(stack), 0.0D);
    }

    public static boolean isArmor(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof ArmorItem;
    }

    private static boolean isArmorSlot(EquipmentSlot slot) {
        return slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST
                || slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
    }

    public static boolean isWeaponLike(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && (AnimationRuleSet.matches("sword", stack)
                || AnimationRuleSet.matches("tool", stack)
                || AnimationRuleSet.matches("mace", stack)
                || AnimationRuleSet.matches("trident", stack));
    }

    public static boolean canStain(ItemStack stack) {
        return isArmor(stack) || isWeaponLike(stack);
    }

    private static double clamp(double value) {
        return Math.max(0.0D, Math.min(MAX_BLOOD, value));
    }

    public static void clear() {
        ENTITIES.clear();
        STACKS.clear();
        STACK_COPIES.clear();
        levelIdentity = null;
    }

    private static final class EntityBlood {
        private final LivingEntity identity;
        private float health;
        private int hurtTime;
        private double blood;

        private EntityBlood(LivingEntity entity) {
            identity = entity;
            health = entity.getHealth();
            hurtTime = entity.hurtTime;
        }
    }

    private record DamageEvent(LivingEntity entity, float damage) {}

    private record StackKey(ResourceLocation item, int damage) {
        private static StackKey of(ItemStack stack) {
            return new StackKey(BuiltInRegistries.ITEM.getKey(stack.getItem()),
                    stack.isDamageableItem() ? stack.getDamageValue() : 0);
        }
    }
}
