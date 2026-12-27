package com.tsukanix.arcanum.mixin;

import com.tsukanix.arcanum.job.Farmer;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Un champ gardé par un fermier ne se piétine pas. */
@Mixin(FarmlandBlock.class)
public class FarmBlockMixin {
	@Inject(method = "turnToBaseBlock", at = @At("HEAD"), cancellable = true)
	private void arcanum$keepField(@Nullable Entity by, BlockState state, Level level, BlockPos pos, CallbackInfo ci) {
		if (by != null && Farmer.guarded(level, pos)) {
			ci.cancel();
		}
	}
}
