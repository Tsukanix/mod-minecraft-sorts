package com.tsukanix.arcanum.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tsukanix.arcanum.weapon.LightBowItem;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

/** L'arc court et l'arc long ont leur propre chute de flèche. */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {
	@ModifyReturnValue(method = "getDefaultGravity", at = @At("RETURN"))
	private double arcanum$bowFall(double gravity) {
		return gravity * LightBowItem.fall((AbstractArrow) (Object) this);
	}
}
