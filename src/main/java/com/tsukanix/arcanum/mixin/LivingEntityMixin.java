package com.tsukanix.arcanum.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tsukanix.arcanum.effect.ArcanumEffects;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;

/**
 * Pas lunaire (Lune volée) : la glace (friction 0,98, glace bleue 0,989) tient comme un sol normal (0,6) sous les pieds.
 * Commun client et serveur : le joueur calcule lui-même son mouvement (il connaît ses propres effets).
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
}
