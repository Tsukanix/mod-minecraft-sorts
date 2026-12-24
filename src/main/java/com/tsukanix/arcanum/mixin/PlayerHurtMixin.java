package com.tsukanix.arcanum.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.tsukanix.arcanum.spell.impl.LifeThreadSpell;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Fil de vie, pour un joueur : comme dans LivingEntityMixin (Player a sa propre version de cette méthode). */
@Mixin(Player.class)
public abstract class PlayerHurtMixin {
	@ModifyVariable(method = "actuallyHurt", at = @At("HEAD"), argsOnly = true)
	private float arcanum$sharedPain(float damage, ServerLevel level, DamageSource source) {
		return LifeThreadSpell.share((LivingEntity) (Object) this, level, source, damage);
	}
}
