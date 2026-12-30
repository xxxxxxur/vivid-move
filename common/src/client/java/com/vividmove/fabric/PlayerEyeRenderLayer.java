package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Six head-local rectangles: two sclerae, two pupils, and two textured upper lids. */
public final class PlayerEyeRenderLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final float EYELID_TOP_OVERLAP = 0.125F;
    private static final net.minecraft.resources.ResourceLocation WHITE =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("vivid_move", "textures/particle/white_square.png");

    public PlayerEyeRenderLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poses, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        var client = net.minecraft.client.Minecraft.getInstance();
        if (player.isInvisible() || client.player != null && player != client.player
                && client.player.distanceToSqr(player) > 900.0D) return;
        var settings = PlayerEyeSettingsClient.forPlayer(player);
        if (!settings.enabled() || !getParentModel().head.visible) return;
        var whiteRegion = settings.sclera();
        var pupilRegion = settings.pupil();
        var skin = player.getSkin().texture();
        var leftColors = SkinPixelSampler.colors(skin, whiteRegion, pupilRegion);
        var rightColors = SkinPixelSampler.mirroredColors(skin, whiteRegion, pupilRegion);
        var animation = PlayerEyeAnimation.sample(player);
        int eyeLight = PlayerEyeAnimation.eyeLight(player, light, partialTick);
        int scleraLight = VividMoveClientConfig.eyePupilOnlyBrightness() ? light : eyeLight;
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0.0F);
        // One selected skin pixel is exactly one model pixel. Animation may scale the
        // pupil from that authored baseline, but no hidden minimum/maximum or halving
        // is applied (a selected 1x1 pupil is therefore exactly 1x1 at rest).
        float eyeWidth = whiteRegion.width() * animation.scleraScale();
        float eyeHeight = whiteRegion.height() * animation.scleraScale();
        float pupilWidth = pupilRegion.width() * animation.pupilScale();
        float pupilHeight = pupilRegion.height() * animation.pupilScale();

        poses.pushPose();
        getParentModel().head.translateAndRotate(poses);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        // Head front is z=-4 in model coordinates. Smaller z lies slightly farther outside,
        // but remains below the vanilla hat/outer skin layer at z=-4.5.
        float eyeTop = -8.0F + whiteRegion.y();
        float expansionX = (eyeWidth - whiteRegion.width()) * 0.5F;
        float expansionY = (eyeHeight - whiteRegion.height()) * 0.5F;
        eyeTop -= expansionY;
        float leftEyeX = whiteRegion.x() - 4.0F - expansionX;
        float rightEyeX = 4.0F - whiteRegion.x() - whiteRegion.width() - expansionX;
        float leftPupilX = pupilRegion.x() - 4.0F;
        float rightPupilX = 4.0F - pupilRegion.x() - pupilRegion.width();
        float pupilTop = -8.0F + pupilRegion.y();
        eyeBase(poses, out, eyeLight, scleraLight, leftEyeX, eyeTop, eyeWidth, eyeHeight,
                leftPupilX, pupilTop, pupilWidth, pupilHeight,
                animation.pupilX(), animation.pupilY(), leftColors.sclera(), leftColors.pupil(), overlay);
        eyeBase(poses, out, eyeLight, scleraLight, rightEyeX, eyeTop, eyeWidth, eyeHeight,
                rightPupilX, pupilTop, pupilWidth, pupilHeight,
                animation.pupilX(), animation.pupilY(), rightColors.sclera(), rightColors.pupil(), overlay);
        // Switching RenderType may end the previous BufferBuilder, so acquire the
        // skin consumer only after every white-texture vertex has been submitted.
        if (animation.leftLid() > 0.001F || animation.rightLid() > 0.001F) {
            VertexConsumer skinOut = buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
            eyelid(poses, skinOut, light, leftEyeX, eyeTop, eyeWidth, eyeHeight,
                    animation.leftLid(), whiteRegion.x(), whiteRegion.y(), overlay);
            eyelid(poses, skinOut, light, rightEyeX, eyeTop, eyeWidth, eyeHeight,
                    animation.rightLid(), 8 - whiteRegion.x() - whiteRegion.width(), whiteRegion.y(), overlay);
        }
        poses.popPose();
    }

    private static void eyeBase(PoseStack poses, VertexConsumer out, int light, int scleraLight, float left, float top,
                                float width, float height, float authoredPupilX, float authoredPupilY,
                                float pupilWidth, float pupilHeight, float lookX, float lookY,
                                int scleraColor, int pupilColor, int overlay) {
        quad(poses, out, scleraLight, left, top, width, height, -4.012F, scleraColor, overlay);
        float px = authoredPupilX + lookX;
        float py = authoredPupilY + lookY;
        // Movement may reveal at most 0.25 model pixel outside any edge. The
        // intersection renderer below then keeps at least 0.75 pixel visible.
        float minX = left - 0.25F, maxX = left + width - pupilWidth + 0.25F;
        float minY = top - 0.25F, maxY = top + height - pupilHeight + 0.25F;
        px = minX <= maxX ? net.minecraft.util.Mth.clamp(px, minX, maxX)
                : left + (width - pupilWidth) * 0.5F;
        py = minY <= maxY ? net.minecraft.util.Mth.clamp(py, minY, maxY)
                : top + (height - pupilHeight) * 0.5F;
        clippedQuad(poses, out, light, px, py, pupilWidth, pupilHeight, -4.024F,
                pupilColor, left, top, left + width, top + height, overlay);
    }

    private static void eyelid(PoseStack poses, VertexConsumer skinOut, int light,
                               float left, float top, float width, float height, float lid,
                               int skinX, int skinY, int overlay) {
        // At rest no lid geometry exists at all. During a blink the real row above
        // this eye is projected downward from the exact sclera top edge.
        if (lid > 0.001F) {
            float lidHeight = height * lid;
            int sourceY = Math.max(0, skinY - 1);
            texturedQuad(poses, skinOut, light, left, top - EYELID_TOP_OVERLAP,
                    width, lidHeight + EYELID_TOP_OVERLAP, -4.036F,
                    8 + skinX, 8 + sourceY, width, 1.0F, overlay);
        }
    }

    private static void texturedQuad(PoseStack poses, VertexConsumer out, int light,
                                     float x, float y, float width, float height, float z,
                                     float textureX, float textureY, float textureWidth, float textureHeight,
                                     int overlay) {
        var pose = poses.last();
        float u1 = textureX / 64.0F, v1 = textureY / 64.0F;
        float u2 = (textureX + textureWidth) / 64.0F, v2 = (textureY + textureHeight) / 64.0F;
        vertex(out, pose, x, y, z, u1, v1, 0xFFFFFFFF, light, overlay);
        vertex(out, pose, x, y + height, z, u1, v2, 0xFFFFFFFF, light, overlay);
        vertex(out, pose, x + width, y + height, z, u2, v2, 0xFFFFFFFF, light, overlay);
        vertex(out, pose, x + width, y, z, u2, v1, 0xFFFFFFFF, light, overlay);
    }

    private static void quad(PoseStack poses, VertexConsumer out, int light, float x, float y,
                             float width, float height, float z, int color, int overlay) {
        var pose = poses.last();
        vertex(out, pose, x, y, z, 0, 0, color, light, overlay);
        vertex(out, pose, x, y + height, z, 0, 1, color, light, overlay);
        vertex(out, pose, x + width, y + height, z, 1, 1, color, light, overlay);
        vertex(out, pose, x + width, y, z, 1, 0, color, light, overlay);
    }

    private static void clippedQuad(PoseStack poses, VertexConsumer out, int light,
                                    float x, float y, float width, float height, float z, int color,
                                    float clipLeft, float clipTop, float clipRight, float clipBottom,
                                    int overlay) {
        float x1 = Math.max(x, clipLeft), y1 = Math.max(y, clipTop);
        float x2 = Math.min(x + width, clipRight), y2 = Math.min(y + height, clipBottom);
        if (x2 <= x1 || y2 <= y1) return;
        quad(poses, out, light, x1, y1, x2 - x1, y2 - y1, z, color, overlay);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z,
                               float u, float v, int color, int light, int overlay) {
        out.addVertex(pose.pose(), x / 16.0F, y / 16.0F, z / 16.0F)
                .setColor(color).setUv(u, v).setOverlay(overlay)
                .setLight(light).setNormal(pose, 0, 0, -1);
    }
}
