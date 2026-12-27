package com.tsukanix.arcanum.infusion;

import java.util.Map;

import com.tsukanix.arcanum.spell.Spell;

/**
 * Le monde d'où vient chaque sort de tier 3 ou 4 : celui de sa ruine (docs/histoire/mondes.md) ou de son sage (origines.md). Les petits
 * sorts viennent du peuple, de partout à la fois.
 */
public final class SpellWorlds {
	/** Le monde sans nom, celui d'Ysaure et de l'améthyste. */
	public static final String NAMELESS = "nom";

	private static final Map<String, String> WORLDS = Map.ofEntries(
		Map.entry("blade_dome", "liesse"), Map.entry("cosmic_goal", "liesse"),
		Map.entry("stone_cohort", "murval"), Map.entry("stasis", "murval"),
		Map.entry("falcon_shell", "braseane"), Map.entry("titan_drill", "braseane"),
		Map.entry("zenith_column", "seve"), Map.entry("world_tree", "seve"),
		Map.entry("tidal_bore", "ondelune"), Map.entry("tempest_organ", "ondelune"), Map.entry("cyclone", "ondelune"),
		Map.entry("thunder_dragon", "brises"), Map.entry("sky_whale", "brises"), Map.entry("star_sigils", "brises"),
		Map.entry("stolen_moon", "blancveille"),
		Map.entry("sunpiercer", "midi"), Map.entry("slow_hour", "midi"), Map.entry("stolen_sun", "midi"),
		Map.entry("void_maw", "colossie"), Map.entry("spectral_colossus", "colossie"),
		Map.entry("rift", "marge"), Map.entry("sealed_court", "marge"), Map.entry("annihilation", "marge"),
		Map.entry("singularity", NAMELESS));

	private SpellWorlds() {
	}

	/** Le monde de ce sort, ou vide s'il vient du peuple. */
	public static String of(Spell spell) {
		return WORLDS.getOrDefault(spell.id().getPath(), "");
	}
}
