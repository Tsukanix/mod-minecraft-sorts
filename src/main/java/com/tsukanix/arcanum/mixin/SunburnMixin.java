package com.tsukanix.arcanum.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tsukanix.arcanum.ruin.Infestation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.world.entity.Mob;

/** Les occupants d'une ruine y restent de jour comme de nuit : le soleil ne les brûle pas. */
@Mixin(Mob.class)
public abstract class SunburnMixin {
	@ModifyReturnValue(method = "isSunBurnTick", at = @At("RETURN"))
	private boolean arcanum$ruinShade(boolean burns) {
		return burns && !Infestation.lives((Mob) (Object) this);
	}
}
