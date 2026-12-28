package com.tsukanix.arcanum.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tsukanix.arcanum.client.lantern.LanternLights;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;

/** Les coffres, panneaux et particules près d'une lanterne portée ({@link LanternLights}). Les tronçons ont leur propre copie du monde, donc ne passent pas ici. */
@Mixin(LightCoordsUtil.class)
public abstract class LightCoordsUtilMixin {
	@ModifyReturnValue(method = "getLightCoords(Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/core/BlockPos;)I", at = @At("RETURN"))
	private static int arcanum$lanterns(int coords, BlockAndLightGetter level, BlockPos pos) {
		if (!(level instanceof ClientLevel)) {
			return coords;
		}
		int block = LightCoordsUtil.block(coords);
		int lit = LanternLights.level(block, pos);
		return lit == block ? coords : LightCoordsUtil.withBlock(coords, lit);
	}
}
