package com.tsukanix.arcanum.mixin;

import com.tsukanix.arcanum.arena.ArenaTide;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;

/** Sur une carte à lave montante, rien ne coule tout seul : un mur percé par un sort n'inonde pas la carte. */
@Mixin(FlowingFluid.class)
public abstract class FlowingFluidMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void arcanum$still(ServerLevel level, BlockPos pos, BlockState state, FluidState fluid, CallbackInfo ci) {
		if (ArenaTide.of(level) != null) {
			ci.cancel();
		}
	}
}
