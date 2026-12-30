package com.vividmove.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vividmove.fabric.PunchyRenderCompat;
import com.zigythebird.playeranim.accessors.IMutableModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PunchyPlayerModelMixin {
    @Inject(method = "translateToHand", at = @At("HEAD"))
    private void vividMove$restorePunchyHandTransform(HumanoidArm arm, PoseStack poses,
                                                      CallbackInfo ci) {
        if (PunchyRenderCompat.isFirstPersonRenderActive()) {
            ((IMutableModel) this).playerAnimLib$setAnimation(null);
        }
    }
}
