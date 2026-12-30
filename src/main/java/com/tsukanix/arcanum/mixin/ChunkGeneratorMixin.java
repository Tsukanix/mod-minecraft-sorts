package com.tsukanix.arcanum.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.tsukanix.arcanum.city.CityGen;
import com.tsukanix.arcanum.city.Hautaccord;
import com.tsukanix.arcanum.ore.OreVeins;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** Hautaccord se pose avant les arbres et les structures du jeu, et garde sa place libre ; les minerais des mondes viennent en dernier. */
@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
	@Inject(method = "applyBiomeDecoration", at = @At("HEAD"), cancellable = true)
	private void arcanum$city(WorldGenLevel level, ChunkAccess chunk, StructureManager structures, CallbackInfo ci) {
		if (CityGen.before(level, chunk, structures)) {
			OreVeins.fill(level, chunk);
			ci.cancel();
		}
	}

	@Inject(method = "applyBiomeDecoration", at = @At("TAIL"))
	private void arcanum$walls(WorldGenLevel level, ChunkAccess chunk, StructureManager structures, CallbackInfo ci) {
		CityGen.after(level, chunk, structures);
		OreVeins.fill(level, chunk);
	}

	@Inject(method = "createStructuresForSets", at = @At("HEAD"), cancellable = true)
	private void arcanum$keepClear(List<Holder<StructureSet>> sets, HolderGetter.Provider registries, ChunkGeneratorStructureState state, StructureManager structures, ChunkAccess chunk,
			StructureTemplateManager templates, ResourceKey<Level> dimension, CallbackInfoReturnable<ChunkAccess> cir) {
		if (dimension == Level.OVERWORLD && Hautaccord.reserved(chunk.getPos().x(), chunk.getPos().z())) {
			cir.setReturnValue(chunk);
		}
	}
}
