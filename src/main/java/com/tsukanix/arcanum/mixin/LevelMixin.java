package com.tsukanix.arcanum.mixin;

import com.tsukanix.arcanum.arena.ArenaLevel;
import com.tsukanix.arcanum.arena.ArenaRepair;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Grand Colisée : note chaque bloc changé pour le réparer, et pas de météo dans l'arène. */
@Mixin(Level.class)
public abstract class LevelMixin {
	@Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"))
	private void arcanum$noteDamage(BlockPos pos, BlockState state, int flags, int limit, CallbackInfoReturnable<Boolean> cir) {
		// Un feu qui vieillit reste du feu : il ne repousse pas la réparation.
		if ((Object) this instanceof ServerLevel level && ArenaLevel.is(level) && level.getBlockState(pos).getBlock() != state.getBlock()) {
			ArenaRepair.touch(level, pos.getX(), pos.getZ());
		}
	}

	@Inject(method = "canHaveWeather", at = @At("HEAD"), cancellable = true)
	private void arcanum$clearSky(CallbackInfoReturnable<Boolean> cir) {
		if (ArenaLevel.is((Level) (Object) this)) {
			cir.setReturnValue(false);
		}
	}
}
