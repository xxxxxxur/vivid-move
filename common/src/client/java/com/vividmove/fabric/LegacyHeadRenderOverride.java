package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import org.joml.Quaternionf;

import java.util.IdentityHashMap;
import java.util.Map;

/** Applies the final head target against the real 1.21.1 renderer matrix. */
public final class LegacyHeadRenderOverride {
    private static final ThreadLocal<Map<ModelPart, Target>> TARGETS =
            ThreadLocal.withInitial(IdentityHashMap::new);

    private LegacyHeadRenderOverride() {}

    public static void begin() {
        TARGETS.get().clear();
    }

    public static void register(AbstractClientPlayer player, ModelPart head, ModelPart hat,
                                float partialTick) {
        Map<ModelPart, Target> targets = TARGETS.get();
        targets.remove(head);
        targets.remove(hat);
        if (VividMoveClientConfig.palHeadCompatibility()) return;
        // Swimming and elytra rotate the complete renderer root toward horizontal.
        // The local model-space head solver already follows that root correctly;
        // the upright matrix adapter would instead cancel/reapply part of it.
        if (!usesUprightParentOverride(player.isSwimming() || player.isVisuallyCrawling(), player.isFallFlying())) return;
        Quaternionf finalRotation = VividMoveAnimations.viewFacingHeadFinalRotation(player);
        if (finalRotation == null) return;
        Target target = new Target(
                VividMoveAnimations.effectiveRendererBodyYaw(player, partialTick), finalRotation);
        targets.put(head, target);
        targets.put(hat, target);
    }

    static boolean usesUprightParentOverride(boolean swimming, boolean fallFlying) {
        return !swimming && !fallFlying;
    }

    /** Armor and replacement humanoid models inherit the same final head target. */
    public static void copyTarget(ModelPart source, ModelPart destination) {
        Target target = TARGETS.get().get(source);
        if (target == null) TARGETS.get().remove(destination);
        else TARGETS.get().put(destination, target);
    }

    /**
     * Converts the shared 1.21.11-style final-facing target into a local head
     * rotation using the matrix that 1.21.1 actually produced. This includes
     * PAL's immediate root transform and any later root feedback transforms.
     */
    public static boolean applyIfRegistered(ModelPart part, PoseStack poses) {
        Target target = TARGETS.get().get(part);
        if (target == null) return false;

        Quaternionf actualParent = poses.last().pose()
                .getUnnormalizedRotation(new Quaternionf()).normalize();
        Quaternionf vanillaModelBasis = new Quaternionf()
                .rotationY((float) Math.toRadians(180.0F - target.bodyYaw))
                .rotateZ((float) Math.PI);
        Quaternionf desiredWorld = vanillaModelBasis.mul(
                new Quaternionf(target.finalRotation)).normalize();
        Quaternionf local = actualParent.conjugate().mul(desiredWorld).normalize();
        if (!Float.isFinite(local.x) || !Float.isFinite(local.y)
                || !Float.isFinite(local.z) || !Float.isFinite(local.w)) return false;
        poses.translate(part.x / 16.0F, part.y / 16.0F, part.z / 16.0F);
        poses.mulPose(local);
        if (part.xScale != 1.0F || part.yScale != 1.0F || part.zScale != 1.0F) {
            poses.scale(part.xScale, part.yScale, part.zScale);
        }
        return true;
    }

    private record Target(float bodyYaw, Quaternionf finalRotation) {}
}
