package com.tsukanix.arcanum.ore;

import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/** Les pays où un monde a laissé ses traces : son minerai et ses monstres se trouvent aux mêmes endroits. */
public final class WorldLands {
	private WorldLands() {
	}

	/** Liesse : plaines et savanes, là où il y a de la place pour jouer. */
	public static boolean feast(Holder<Biome> b) {
		return b.is(Biomes.PLAINS) || b.is(Biomes.SUNFLOWER_PLAINS) || b.is(BiomeTags.IS_SAVANNA);
	}

	/** Murval : les montagnes et leurs cols. */
	public static boolean wall(Holder<Biome> b) {
		return b.is(BiomeTags.IS_MOUNTAIN);
	}

	/** Haute-Sève : les forêts claires et la jungle. */
	public static boolean sap(Holder<Biome> b) {
		return b.is(BiomeTags.IS_FOREST) && !b.is(Biomes.DARK_FOREST) || b.is(BiomeTags.IS_JUNGLE);
	}
}
