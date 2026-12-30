package com.vividmove.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** 26.2 reverse-Z eye pass, submitted after the player model with explicit face separation. */
public final class PlayerEyeRenderLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final float EYELID_TOP_OVERLAP = 0.125F;
    static final int EYE_ORDER = 1;
    static final float SCLERA_Z = -4.05F, PUPIL_Z = -4.10F, LID_Z = -4.15F;
    private static final net.minecraft.resources.Identifier WHITE =
            net.minecraft.resources.Identifier.fromNamespaceAndPath("vivid_move", "textures/particle/white_square.png");

    public PlayerEyeRenderLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) { super(parent); }

    @Override
    public void submit(PoseStack poses, SubmitNodeCollector nodes, int light,
                       AvatarRenderState state, float netHeadYaw, float headPitch) {
        var client = net.minecraft.client.Minecraft.getInstance();
        if (state.id == 0 || state.skin == null || client.level == null) return;
        if (!(client.level.getEntity(state.id) instanceof AbstractClientPlayer player) || player.isInvisible()) return;
        if (client.player != null && player != client.player && client.player.distanceToSqr(player) > 900.0D) return;
        var settings = PlayerEyeSettingsClient.forPlayer(player);
        if (!settings.enabled() || !getParentModel().head.visible) return;
        var whiteRegion = settings.sclera();
        var pupilRegion = settings.pupil();
        var skin = state.skin.body().texturePath();
        var leftColors = SkinPixelSampler.colors(skin, whiteRegion, pupilRegion);
        var rightColors = SkinPixelSampler.mirroredColors(skin, whiteRegion, pupilRegion);
        var animation = PlayerEyeAnimation.sample(player);
        int eyeLight = PlayerEyeAnimation.eyeLight(player, light, client.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        int scleraLight = VividMoveClientConfig.eyePupilOnlyBrightness() ? light : eyeLight;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        float eyeWidth = whiteRegion.width() * animation.scleraScale();
        float eyeHeight = whiteRegion.height() * animation.scleraScale();
        float pupilWidth = pupilRegion.width() * animation.pupilScale();
        float pupilHeight = pupilRegion.height() * animation.pupilScale();
        float eyeTop = -8.0F + whiteRegion.y() - (eyeHeight - whiteRegion.height()) * 0.5F;
        float expansionX = (eyeWidth - whiteRegion.width()) * 0.5F;
        float leftEyeX = whiteRegion.x() - 4.0F - expansionX;
        float rightEyeX = 4.0F - whiteRegion.x() - whiteRegion.width() - expansionX;
        float leftPupilX = pupilRegion.x() - 4.0F;
        float rightPupilX = 4.0F - pupilRegion.x() - pupilRegion.width();
        float pupilTop = -8.0F + pupilRegion.y();

        poses.pushPose();
        getParentModel().head.translateAndRotate(poses);
        var ordered = nodes.order(EYE_ORDER);
        ordered.submitCustomGeometry(poses, eyeMaterial(WHITE), (pose, out) -> {
            eye(pose, out, eyeLight, scleraLight, leftEyeX, eyeTop, eyeWidth, eyeHeight, leftPupilX, pupilTop,
                    pupilWidth, pupilHeight, animation.pupilX(), animation.pupilY(), leftColors.sclera(), leftColors.pupil(), overlay);
            eye(pose, out, eyeLight, scleraLight, rightEyeX, eyeTop, eyeWidth, eyeHeight, rightPupilX, pupilTop,
                    pupilWidth, pupilHeight, animation.pupilX(), animation.pupilY(), rightColors.sclera(), rightColors.pupil(), overlay);
        });
        if (animation.leftLid() > .001F || animation.rightLid() > .001F) {
            ordered.submitCustomGeometry(poses, eyeMaterial(skin), (pose, out) -> {
                lid(pose, out, light, leftEyeX, eyeTop, eyeWidth, eyeHeight, animation.leftLid(), whiteRegion.x(), whiteRegion.y(), overlay);
                lid(pose, out, light, rightEyeX, eyeTop, eyeWidth, eyeHeight, animation.rightLid(),
                        8 - whiteRegion.x() - whiteRegion.width(), whiteRegion.y(), overlay);
            });
        }
        poses.popPose();
    }

    static net.minecraft.client.renderer.rendertype.RenderType eyeMaterial(net.minecraft.resources.Identifier texture) {
        return RenderTypes.entityCutout(texture);
    }

    private static void eye(PoseStack.Pose pose, VertexConsumer out, int light, int scleraLight, float left, float top,
                            float width, float height, float pupilX, float pupilY, float pupilWidth,
                            float pupilHeight, float lookX, float lookY, int sclera, int pupil, int overlay) {
        quad(pose, out, scleraLight, left, top, width, height, SCLERA_Z, sclera, 0, 0, 1, 1, overlay);
        float px = net.minecraft.util.Mth.clamp(pupilX + lookX, left - .25F, left + width - pupilWidth + .25F);
        float py = net.minecraft.util.Mth.clamp(pupilY + lookY, top - .25F, top + height - pupilHeight + .25F);
        float x1 = Math.max(px, left), y1 = Math.max(py, top);
        float x2 = Math.min(px + pupilWidth, left + width), y2 = Math.min(py + pupilHeight, top + height);
        if (x2 > x1 && y2 > y1) quad(pose, out, light, x1, y1, x2 - x1, y2 - y1,
                PUPIL_Z, pupil, 0, 0, 1, 1, overlay);
    }

    private static void lid(PoseStack.Pose pose, VertexConsumer out, int light, float left, float top,
                            float width, float height, float amount, int skinX, int skinY, int overlay) {
        float h = height * amount;
        float u1 = (8 + skinX) / 64.0F, v1 = (8 + Math.max(0, skinY - 1)) / 64.0F;
        quad(pose, out, light, left, top - EYELID_TOP_OVERLAP, width, h + EYELID_TOP_OVERLAP,
                LID_Z, 0xFFFFFFFF, u1, v1, (8 + skinX + width) / 64.0F, v1 + 1.0F / 64.0F, overlay);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer out, int light, float x, float y,
                             float width, float height, float z, int color, float u1, float v1,
                             float u2, float v2, int overlay) {
        vertex(out, pose, x, y, z, u1, v1, color, light, overlay);
        vertex(out, pose, x, y + height, z, u1, v2, color, light, overlay);
        vertex(out, pose, x + width, y + height, z, u2, v2, color, light, overlay);
        vertex(out, pose, x + width, y, z, u2, v1, color, light, overlay);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z,
                               float u, float v, int color, int light, int overlay) {
        out.addVertex(pose.pose(), x / 16.0F, y / 16.0F, z / 16.0F).setColor(color).setUv(u, v)
                .setOverlay(overlay).setLight(light).setNormal(pose, 0, 0, -1);
    }
}
