package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.PunchyRenderCompat;
import com.zigythebird.playeranim.accessors.IAvatarAnimationState;
import com.zigythebird.playeranim.animation.AvatarAnimManager;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PunchyPlayerModelMixin {
    @Unique
    private static final ThreadLocal<AvatarAnimManager> VIVID_MOVE$PUNCHY_ANIMATION =
            new ThreadLocal<>();

    @Inject(method = "translateToHand(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At("HEAD"))
    private void vividMove$restorePunchyHandTransform(AvatarRenderState state, HumanoidArm arm,
                                                      PoseStack poses, CallbackInfo ci) {
        if (!PunchyRenderCompat.isFirstPersonRenderActive()) return;
        IAvatarAnimationState animationState = (IAvatarAnimationState) state;
        AvatarAnimManager manager = animationState.playerAnimLib$getAnimManager();
        if (manager == null) return;
        VIVID_MOVE$PUNCHY_ANIMATION.set(manager);
        animationState.playerAnimLib$setAnimManager(null);
    }

    @Inject(method = "translateToHand(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At("RETURN"))
    private void vividMove$restoreVividMoveAnimation(AvatarRenderState state, HumanoidArm arm,
                                                     PoseStack poses, CallbackInfo ci) {
        AvatarAnimManager manager = VIVID_MOVE$PUNCHY_ANIMATION.get();
        if (manager == null) return;
        ((IAvatarAnimationState) state).playerAnimLib$setAnimManager(manager);
        VIVID_MOVE$PUNCHY_ANIMATION.remove();
    }
}
