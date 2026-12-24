package com.tsukanix.arcanum.mixin;

import com.tsukanix.arcanum.arena.ArenaTide;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.LavaFluid;

/** Sur une carte à lave montante, la lave n'allume pas de feu autour d'elle. */
@Mixin(LavaFluid.class)
public abstract class LavaFluidMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void arcanum$noFire(ServerLevel level, BlockPos pos, FluidState fluid, RandomSource random, CallbackInfo ci) {
		if (ArenaTide.of(level) != null) {
			ci.cancel();
		}
	}
}
