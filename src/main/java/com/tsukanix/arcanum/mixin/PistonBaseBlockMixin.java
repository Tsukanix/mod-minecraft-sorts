package com.tsukanix.arcanum.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.tsukanix.arcanum.city.Hautaccord;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Un piston posé dehors ne tire pas les murs de Hautaccord. */
@Mixin(PistonBaseBlock.class)
public abstract class PistonBaseBlockMixin {
	@Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
	private static void arcanum$holdCity(BlockState state, Level level, BlockPos pos, Direction push, boolean destroy, Direction facing, CallbackInfoReturnable<Boolean> cir) {
		if (!state.isAir() && Hautaccord.guards(level, pos)) {
			cir.setReturnValue(false);
		}
	}
}
