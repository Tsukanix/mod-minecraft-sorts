package com.tsukanix.arcanum.testmixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.WorldLoader;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;

/** Le serveur de test ignore exprès les dimensions des mods ; un vrai monde les charge. On les remet pour tester le Colisée. */
@Mixin(GameTestServer.class)
public abstract class GameTestServerMixin {
	@Redirect(method = "lambda$create$1", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/levelgen/WorldDimensions;bake(Lnet/minecraft/core/Registry;)Lnet/minecraft/world/level/levelgen/WorldDimensions$Complete;"))
	private static WorldDimensions.Complete arcanum$modDimensions(WorldDimensions dimensions, Registry<LevelStem> none, LevelSettings settings,
			WorldLoader.DataLoadContext context) {
		return dimensions.bake(context.datapackDimensions().lookupOrThrow(Registries.LEVEL_STEM));
	}
}
