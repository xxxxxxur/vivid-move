package com.vividmove.fabric.mixin;

import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(QuadrupedModel.class)
public interface QuadrupedModelAccessor {
    @Accessor("head") ModelPart vividMove$getHead();
    @Accessor("body") ModelPart vividMove$getBody();
    @Accessor("leftFrontLeg") ModelPart vividMove$getLeftFrontLeg();
    @Accessor("rightFrontLeg") ModelPart vividMove$getRightFrontLeg();
    @Accessor("leftHindLeg") ModelPart vividMove$getLeftHindLeg();
    @Accessor("rightHindLeg") ModelPart vividMove$getRightHindLeg();
}
