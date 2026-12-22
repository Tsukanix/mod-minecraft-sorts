package com.tsukanix.arcanum.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.tsukanix.arcanum.spell.impl.ManaBulwarkSpell;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Rempart de mana (demande de Tsukanix) : tant qu'il tient, aucun effet négatif ne prend sur son lanceur. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityEffectMixin {
	@Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
	private void arcanum$bulwark(MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> cir) {
		if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && ManaBulwarkSpell.guarded((LivingEntity) (Object) this)) {
			cir.setReturnValue(false);
		}
	}
}
