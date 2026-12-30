package com.vividmove.mixin;

import com.vividmove.combat.AttackContext;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Level.class)
abstract class LevelAttackSoundMixin {
    @Inject(method = "playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void vividMove$oneAttackSoundPerSwing(Player listener, double x, double y, double z,
                                                   SoundEvent sound, SoundSource source,
                                                   float volume, float pitch, CallbackInfo ci) {
        if (AttackContext.suppressAttackSounds() && vividMove$isAttackSound(sound)) ci.cancel();
    }

    @Inject(method = "playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;)V",
            at = @At("HEAD"), cancellable = true)
    private void vividMove$oneNoDamageSoundPerSwing(Player listener, double x, double y, double z,
                                                     SoundEvent sound, SoundSource source, CallbackInfo ci) {
        if (AttackContext.suppressAttackSounds() && vividMove$isAttackSound(sound)) ci.cancel();
    }

    private static boolean vividMove$isAttackSound(SoundEvent sound) {
        return sound == SoundEvents.PLAYER_ATTACK_STRONG || sound == SoundEvents.PLAYER_ATTACK_WEAK
                || sound == SoundEvents.PLAYER_ATTACK_CRIT || sound == SoundEvents.PLAYER_ATTACK_KNOCKBACK
                || sound == SoundEvents.PLAYER_ATTACK_SWEEP || sound == SoundEvents.PLAYER_ATTACK_NODAMAGE;
    }
}
