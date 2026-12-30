package com.vividmove.fabric;

import net.minecraft.client.model.geom.ModelPart;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Name-based model topology resolver for vanilla and EMF-replaced entity models. */
public final class ModelPartRoleResolver {
    private static final Map<Object, Parts> CACHE = Collections.synchronizedMap(new WeakHashMap<>());
    private ModelPartRoleResolver() {}

    public static Parts resolve(Object model) {
        return CACHE.computeIfAbsent(model, ModelPartRoleResolver::scan);
    }

    private static Parts scan(Object model) {
        Map<String, ModelPart> named = new LinkedHashMap<>();
        Set<ModelPart> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Class<?> type = model.getClass(); type != null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!ModelPart.class.isAssignableFrom(field.getType()) || Modifier.isStatic(field.getModifiers())) continue;
                try {
                    field.setAccessible(true);
                    ModelPart part = (ModelPart) field.get(model);
                    if (part != null) collect(field.getName(), part, named, visited);
                } catch (ReflectiveOperationException | RuntimeException ignored) {}
            }
        }
        // A structural root has no chest pivot (notably slime/silverfish).
        // Whole-body feedback handles it; rotating it as a bone applies a
        // second impulse around the model origin, often far above a small mob.
        return new Parts(find(named, "body", "torso", "chest", "upper_body"),
                find(named, "head", "neck", "skull"),
                find(named, "left_arm", "leftarm", "arm_left", "left_front_leg", "front_left_leg", "left_hand"),
                find(named, "right_arm", "rightarm", "arm_right", "right_front_leg", "front_right_leg", "right_hand"),
                find(named, "left_leg", "leftleg", "leg_left", "left_hind_leg", "hind_left_leg", "left_back_leg"),
                find(named, "right_leg", "rightleg", "leg_right", "right_hind_leg", "hind_right_leg", "right_back_leg"));
    }

    @SuppressWarnings("unchecked")
    private static void collect(String name, ModelPart part, Map<String, ModelPart> named, Set<ModelPart> visited) {
        named.putIfAbsent(normalize(name), part);
        if (!visited.add(part)) return;
        try {
            Map<String, ModelPart> children =
                    ((com.vividmove.fabric.mixin.ModelPartChildrenAccessor) (Object) part).vividMove$getChildren();
            for (var entry : children.entrySet()) {
                if (entry.getValue() != null) {
                    collect(entry.getKey(), entry.getValue(), named, visited);
                }
            }
        } catch (RuntimeException ignored) {}
    }

    private static ModelPart find(Map<String, ModelPart> named, String... aliases) {
        for (String alias : aliases) {
            ModelPart exact = named.get(alias);
            if (exact != null) return exact;
        }
        for (var entry : named.entrySet()) {
            for (String alias : aliases) {
                if (entry.getKey().endsWith(alias) || entry.getKey().contains("_" + alias + "_")) return entry.getValue();
            }
        }
        return null;
    }

    private static String normalize(String value) {
        return value.replaceAll("([a-z])([A-Z])", "$1_$2").replace('-', '_').toLowerCase(Locale.ROOT);
    }

    public record Parts(ModelPart body, ModelPart head, ModelPart leftArm, ModelPart rightArm,
                        ModelPart leftLeg, ModelPart rightLeg) {
        public boolean hasDetail() {
            return body != null || head != null || leftArm != null || rightArm != null
                    || leftLeg != null || rightLeg != null;
        }
    }
}
