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

	/** Ondelune : la mer et les rivières. */
	public static boolean tide(Holder<Biome> b) {
		return b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_RIVER);
	}

	/** Midi : les déserts et les terres rouges. */
	public static boolean noon(Holder<Biome> b) {
		return b.is(Biomes.DESERT) || b.is(BiomeTags.IS_BADLANDS);
	}

	/** Ondelune à pied sec : ses eaux et leurs plages. */
	public static boolean shore(Holder<Biome> b) {
		return tide(b) || b.is(BiomeTags.IS_BEACH);
	}

	/** Hautes-Brises : les sommets et les collines battues par le vent. */
	public static boolean wind(Holder<Biome> b) {
		return b.is(BiomeTags.IS_MOUNTAIN) || b.is(BiomeTags.IS_HILL);
	}

	/** Blancveille : la neige et la glace. */
	public static boolean vigil(Holder<Biome> b) {
		return b.value().getBaseTemperature() < 0.15F && !b.is(BiomeTags.IS_OCEAN);
	}

	/** Colossie : les collines venteuses. */
	public static boolean giant(Holder<Biome> b) {
		return b.is(BiomeTags.IS_HILL) || b.is(Biomes.WINDSWEPT_HILLS);
	}

	/** Marge : les bois sombres, les jardins pâles et leurs marais. */
	public static boolean ink(Holder<Biome> b) {
		return b.is(Biomes.DARK_FOREST) || b.is(Biomes.PALE_GARDEN) || b.is(Biomes.SWAMP);
	}

	/** Cendreval : les plaines et les prés, d'anciens champs de bataille où l'herbe a repoussé. */
	public static boolean cinder(Holder<Biome> b) {
		return b.is(Biomes.PLAINS) || b.is(Biomes.SUNFLOWER_PLAINS) || b.is(Biomes.MEADOW);
	}
}
