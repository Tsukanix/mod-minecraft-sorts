package com.tsukanix.arcanum.mixin;

import com.tsukanix.arcanum.summon.Summon;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;

/** Les créatures d'un sort laissent passer les tirs de leur propre camp, au lieu de les faire rebondir. */
@Mixin(Projectile.class)
public abstract class ProjectileMixin {
	@Inject(method = "canHitEntity", at = @At("HEAD"), cancellable = true)
	private void arcanum$throughOwnSummons(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (entity instanceof Summon s && s.letsThrough((Projectile) (Object) this)) {
			cir.setReturnValue(false);
		}
	}
}
