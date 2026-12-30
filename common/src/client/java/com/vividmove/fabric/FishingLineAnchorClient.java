package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/** Captures the animated third-person rod/hand transform for the fishing line renderer. */
public final class FishingLineAnchorClient {
    private static final Map<Integer, Anchor> ANCHORS = new HashMap<>();
    private FishingLineAnchorClient() {}

    public static void capture(AbstractClientPlayer player, PoseStack poses) {
        if (!VividMoveClientConfig.fishingLineToRod()) return;
        Vector3f tip = new Vector3f(0.0F, -0.05F, -0.65F);
        poses.last().pose().transformPosition(tip);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        ANCHORS.put(player.getId(), new Anchor(new Vec3(
                tip.x + camera.x, tip.y + camera.y, tip.z + camera.z), player.tickCount));
    }

    public static Vec3 anchor(net.minecraft.world.entity.player.Player player) {
        if (!VividMoveClientConfig.fishingLineToRod()) return null;
        Anchor anchor = ANCHORS.get(player.getId());
        return anchor != null && player.tickCount - anchor.tick <= 2 ? anchor.position : null;
    }

    private record Anchor(Vec3 position, int tick) {}
}
