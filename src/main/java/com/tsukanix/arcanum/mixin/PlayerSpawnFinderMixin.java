package com.tsukanix.arcanum.mixin;

import java.util.concurrent.CompletableFuture;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.tsukanix.arcanum.city.Hautaccord;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.PlayerSpawnFinder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Le jeu cherche une place sous le ciel : à Hautaccord, on s'éveille dans le hall de la tour, pas sur son toit. */
@Mixin(PlayerSpawnFinder.class)
public abstract class PlayerSpawnFinderMixin {
	@Inject(method = "findSpawn", at = @At("HEAD"), cancellable = true)
	private static void arcanum$insideTower(ServerLevel level, BlockPos suggestion, CallbackInfoReturnable<CompletableFuture<Vec3>> cir) {
		if (Hautaccord.exists() && level.dimension() == Level.OVERWORLD && suggestion.equals(Hautaccord.spot("apparition"))) {
			cir.setReturnValue(CompletableFuture.completedFuture(Vec3.atBottomCenterOf(suggestion)));
		}
	}
}
