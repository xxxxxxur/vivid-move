package com.vividmove.fabric.mixin;

import com.vividmove.fabric.HitFeedbackClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HumanoidModel.class, priority = 1200)
abstract class HumanoidModelHitReactionMixin<T extends LivingEntity> {
    @Shadow public ModelPart head;
    @Shadow public ModelPart body;
    @Shadow public ModelPart rightArm;
    @Shadow public ModelPart leftArm;
    @Shadow public ModelPart rightLeg;
    @Shadow public ModelPart leftLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void vividMove$applyKccChestReaction(T entity, float limbSwing, float limbSwingAmount,
                                                  float age, float yaw, float pitch, CallbackInfo ci) {
        HitFeedbackClient.apply(entity.getId(), body, head, leftArm, rightArm, leftLeg, rightLeg);
    }
}
