package com.tsukanix.arcanum.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tsukanix.arcanum.effect.ArcanumEffects;
import com.tsukanix.arcanum.spell.NoDrops;
import com.tsukanix.arcanum.spell.Wards;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;

/**
 * Pas lunaire (Lune volée) : la glace (friction 0,98, glace bleue 0,989) tient comme un sol normal (0,6) sous les pieds.
 * Commun client et serveur : le joueur calcule lui-même son mouvement (il connaît ses propres effets).
 *
 * <p>Vague 10 : Égide. Dans une bulle de protection, aucune créature ne subit de dégâts (voir {@link Wards}).
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@ModifyExpressionValue(method = "travelInAir", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getFriction()F"))
	private float arcanum$moonStride(float friction) {
		if (friction > 0.6F && ((LivingEntity) (Object) this).hasEffect(ArcanumEffects.MOON_STRIDE)) {
			return 0.6F;
		}
		return friction;
	}

	/**
	 * Vague 12 (demande de Tsukanix) : tant que le lanceur de la Lune volée a le Pas lunaire, les dégâts qu'il inflige
	 * aux autres sont doublés (coups, sorts, projectiles : toute source dont il est l'auteur).
	 */
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float arcanum$moonFury(float damage, ServerLevel level, DamageSource source) {
		// Combat : parade, garde, esquive (docs/COMBAT.md). D'abord : un coup arrêté ne coûte rien au Rempart de mana.
		damage = com.tsukanix.arcanum.combat.Defense.incoming((LivingEntity) (Object) this, source, damage);
		if (source.getEntity() instanceof LivingEntity attacker && attacker != (Object) this && attacker.hasEffect(ArcanumEffects.MOON_STRIDE)) {
			damage *= com.tsukanix.arcanum.arena.Colosseum.moonStride(attacker, (LivingEntity) (Object) this, 2F);
		}
		damage = com.tsukanix.arcanum.spell.impl.OathBellSpell.take((LivingEntity) (Object) this, source, damage);
		damage = com.tsukanix.arcanum.spell.impl.StormRegaliaSpell.absorb((LivingEntity) (Object) this, source, damage);
		damage = com.tsukanix.arcanum.gear.MageArmor.rune((LivingEntity) (Object) this, source, damage);
		// Vague 14 : Rempart de mana (60 % absorbés, coup mortel évité contre de la mana).
		return com.tsukanix.arcanum.spell.impl.ManaBulwarkSpell.absorb((LivingEntity) (Object) this, source, damage);
	}

	/** Fil de vie : une part des dégâts vraiment subis va au soigneur (PlayerHurtMixin fait de même pour un joueur). */
	@ModifyVariable(method = "actuallyHurt", at = @At("HEAD"), argsOnly = true)
	private float arcanum$sharedPain(float damage, ServerLevel level, DamageSource source) {
		return com.tsukanix.arcanum.spell.impl.LifeThreadSpell.share((LivingEntity) (Object) this, level, source, damage);
	}

	/** Soleil volé : une créature tuée par l'onde (ou par le feu et la chute qui suivent) ne laisse ni objet ni expérience. */
	@Inject(method = "dropAllDeathLoot", at = @At("HEAD"), cancellable = true)
	private void arcanum$noDrops(ServerLevel level, DamageSource source, CallbackInfo ci) {
		if (NoDrops.silencesDeath((LivingEntity) (Object) this, source)) {
			ci.cancel();
		}
	}

	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void arcanum$ward(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
		boolean bell = com.tsukanix.arcanum.spell.impl.OathBellSpell.takeStopped();
		if (com.tsukanix.arcanum.combat.Defense.takeStopped() || bell) {
			cir.setReturnValue(false);
			return;
		}
		// Vague 13 : armure d'archimage complète = pas de dégâts de chute (saut et esquive de 50 blocs).
		if (source.is(net.minecraft.tags.DamageTypeTags.IS_FALL) && com.tsukanix.arcanum.gear.ArchmageArmor.wearsFullSet((LivingEntity) (Object) this)) {
			cir.setReturnValue(false);
			return;
		}
		if (source.is(net.minecraft.tags.DamageTypeTags.IS_FALL) && (Object) this instanceof net.minecraft.server.level.ServerPlayer p && damage >= p.getHealth()
			&& com.tsukanix.arcanum.progress.Relics.caught(p)) {
			cir.setReturnValue(false);
			return;
		}
		if (Wards.shields((LivingEntity) (Object) this, source)) {
			cir.setReturnValue(false);
		}
	}
}
