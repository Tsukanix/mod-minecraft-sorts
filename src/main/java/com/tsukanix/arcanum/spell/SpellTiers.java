package com.tsukanix.arcanum.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Vague 13 : le tier de chaque sort, à <b>un seul endroit</b> (docs/PROMPT-EQUILIBRAGE.md §5). Les lancements par bâton,
 * les ingrédients de la table de rechargement, le butin des sanctuaires et les bâtons vierges du Colisée le lisent tous.
 *
 * <p>Classement selon la zone d'effet et les dégâts (valeurs réelles, ×2,5 compris) :
 * <ul>
 * <li>1 (de base) : une cible ou une petite zone, moins de 40 dégâts ;</li>
 * <li>2 (avancé) : zone moyenne ou plusieurs projectiles, jusqu'à ~60 dégâts, ou une protection ;</li>
 * <li>3 (majeur) : grande zone, sort qui dure, contrôle de foule ;</li>
 * <li>4 (ultime) : change le paysage ou le ciel, dégâts de 100 et plus.</li>
 * </ul>
 * Tout nouveau sort doit être ajouté ici : le test {@code spellStaffs} échoue sinon.
 */
public final class SpellTiers {
	public static final int MIN = 1;
	public static final int MAX = 4;

	private static final Map<String, Integer> TIERS = Map.ofEntries(
		// Tier 1 : de base
		Map.entry("ember", 1), Map.entry("rime", 1), Map.entry("gust", 1), Map.entry("bloom", 1),
		Map.entry("scarlet_shot", 1), Map.entry("apogee", 1), Map.entry("plunge", 1), Map.entry("mana_bulwark", 1),
		Map.entry("runic_grapple", 1),
		Map.entry("steel_fan", 1), Map.entry("water_lash", 1), Map.entry("wind_crescent", 1), Map.entry("snare_rune", 1),
		Map.entry("afterimage", 1), Map.entry("mirror_palm", 1), Map.entry("life_thread", 1),
		// Tier 2 : avancé
		Map.entry("frost_mines", 2), Map.entry("rune_mill", 2), Map.entry("ink_doubles", 2), Map.entry("clear_rain", 2), Map.entry("twin_gates", 2),
		// (tier 3 : cinquième lot)
		Map.entry("silence_chains", 3), Map.entry("falcon_shell", 3), Map.entry("copper_swarm", 3), Map.entry("slow_hour", 3), Map.entry("storm_regalia", 3), Map.entry("wind_road", 3), Map.entry("oath_bell", 3), Map.entry("heartwood_grove", 3),
		// (tier 2, suite)
		Map.entry("starfall", 2), Map.entry("thunder_lance", 2), Map.entry("watchers", 2),
		Map.entry("amass", 2), Map.entry("abyss_orb", 2), Map.entry("ward", 2),
		Map.entry("raised_rampart", 2),
		// Tier 3 : majeur
		Map.entry("blade_dome", 3), Map.entry("rift", 3), Map.entry("stasis", 3), Map.entry("cyclone", 3),
		Map.entry("void_maw", 3), Map.entry("golden_stream", 3), Map.entry("thunder_dragon", 3),
		Map.entry("star_sigils", 3), // vague 14 : 100 étoiles à 200 blocs
		Map.entry("sunpiercer", 3), Map.entry("tidal_bore", 3),
		// Tier 4 : ultime
		Map.entry("singularity", 4), Map.entry("stolen_sun", 4), Map.entry("stolen_moon", 4), Map.entry("annihilation", 4),
		Map.entry("spectral_colossus", 4), Map.entry("titan_drill", 4),
		Map.entry("cosmic_goal", 4), Map.entry("tempest_organ", 4),
		Map.entry("stone_cohort", 4), Map.entry("first_dawn", 4), Map.entry("sky_whale", 4),
		Map.entry("zenith_column", 4), Map.entry("horizon_cut", 4), Map.entry("sealed_court", 4));

	/** Lancements d'un bâton neuf, par tier (1 à 4). */
	private static final int[] CHARGES = { 0, 20, 14, 8, 3 };

	private SpellTiers() {
	}

	/** Tier du sort (1 à 4), ou 0 s'il n'est pas classé (sort de test). */
	public static int of(Spell spell) {
		return TIERS.getOrDefault(spell.id().getPath(), 0);
	}

	/** Vague 14 (demande de Tsukanix) : les bâtons de tier 1 se lancent sans limite (pas de lancements, pas de recharge). */
	public static boolean unlimited(int tier) {
		return tier == 1;
	}

	/** Lancements d'un bâton neuf de ce tier (10 pour un sort non classé). */
	public static int charges(int tier) {
		return tier >= MIN && tier <= MAX ? CHARGES[tier] : 10;
	}

	/** Sorts d'un tier, dans l'ordre du registre. */
	public static List<Spell> spells(int tier) {
		List<Spell> list = new ArrayList<>();
		for (Spell s : SpellRegistry.all()) {
			if (of(s) == tier) {
				list.add(s);
			}
		}
		return list;
	}
}
