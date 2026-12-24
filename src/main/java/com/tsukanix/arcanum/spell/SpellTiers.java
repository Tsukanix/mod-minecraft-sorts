package com.tsukanix.arcanum.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Vague 13 : le tier de chaque sort, à <b>un seul endroit</b> (docs/PROMPT-EQUILIBRAGE.md §5). Les lancements par bâton,
 * les ingrédients de la table de rechargement, le butin des sanctuaires et les bâtons vierges du Colisée le lisent tous.
 *
 * <p>Classement demandé par Tsukanix, en dégâts réels (×2,5 compris) d'un lancement complet et bien visé :
 * <ul>
 * <li>1 (de base) : rapide et petit, 10 à 40 dégâts ; un soutien n'aide qu'une personne ;</li>
 * <li>2 (avancé) : zone moyenne, 40 à 100 dégâts ; un soutien peut aider tout un groupe ;</li>
 * <li>3 (majeur) : grande zone ou très longue portée, 100 à 300 dégâts, ou une mécanique qui décide du combat ;</li>
 * <li>4 (ultime) : la démesure. Il tue un Warden en plein centre, ou transforme le paysage.</li>
 * </ul>
 * Aucun soutien au-dessus du tier 2, l'Égide les dépasse tous ; sauf l'Arbre du monde, qui transforme le paysage.
 * Tout nouveau sort doit être ajouté ici : le test {@code spellStaffs} échoue sinon.
 */
public final class SpellTiers {
	public static final int MIN = 1;
	public static final int MAX = 4;

	private static final Map<String, Integer> TIERS = Map.ofEntries(
		// Tier 1 : de base
		Map.entry("ember", 1), Map.entry("rime", 1), Map.entry("scarlet_shot", 1), Map.entry("mana_bulwark", 1), Map.entry("apogee", 1),
		Map.entry("runic_grapple", 1), Map.entry("steel_fan", 1), Map.entry("water_lash", 1), Map.entry("wind_crescent", 1), Map.entry("snare_rune", 1),
		Map.entry("afterimage", 1), Map.entry("mirror_palm", 1), Map.entry("life_thread", 1),
		// Tier 2 : avancé
		Map.entry("starfall", 2), Map.entry("thunder_lance", 2), Map.entry("watchers", 2), Map.entry("amass", 2), Map.entry("ward", 2),
		Map.entry("abyss_orb", 2), Map.entry("raised_rampart", 2), Map.entry("frost_mines", 2), Map.entry("rune_mill", 2), Map.entry("ink_doubles", 2),
		Map.entry("clear_rain", 2), Map.entry("twin_gates", 2), Map.entry("gust", 2), Map.entry("bloom", 2), Map.entry("plunge", 2),
		Map.entry("wind_road", 2), Map.entry("oath_bell", 2), Map.entry("heartwood_grove", 2), Map.entry("copper_swarm", 2), Map.entry("silence_chains", 2),
		Map.entry("golden_stream", 2), Map.entry("first_dawn", 2),
		// Tier 3 : majeur
		Map.entry("rift", 3), Map.entry("sunpiercer", 3), Map.entry("stasis", 3), Map.entry("slow_hour", 3), Map.entry("cyclone", 3),
		Map.entry("void_maw", 3), Map.entry("thunder_dragon", 3), Map.entry("tidal_bore", 3), Map.entry("falcon_shell", 3), Map.entry("blade_dome", 3),
		Map.entry("sky_whale", 3),
		// Tier 4 : ultime
		Map.entry("stolen_sun", 4), Map.entry("stolen_moon", 4), Map.entry("singularity", 4), Map.entry("annihilation", 4), Map.entry("spectral_colossus", 4),
		Map.entry("titan_drill", 4), Map.entry("cosmic_goal", 4), Map.entry("stone_cohort", 4), Map.entry("zenith_column", 4), Map.entry("tempest_organ", 4),
		Map.entry("sealed_court", 4), Map.entry("star_sigils", 4), Map.entry("world_tree", 4));

	/**
	 * Sorts « bêta » (règle de Tsukanix, docs/histoire/regles.md) : leur histoire ou leurs structures ne sont pas encore
	 * dans le mod. Pour rendre un sort officiel, retirer son nom d'ici : le terme disparaît partout dans le jeu.
	 */
	public static final Set<String> BETA = Set.of("world_tree");

	/** Lancements d'un bâton neuf, par tier (1 à 4). */
	private static final int[] CHARGES = { 0, 20, 14, 8, 3 };

	private SpellTiers() {
	}

	/** Tier du sort (1 à 4), ou 0 s'il n'est pas classé (sort de test). */
	public static int of(Spell spell) {
		return TIERS.getOrDefault(spell.id().getPath(), 0);
	}

	/** Ce sort est-il encore « bêta » ? */
	public static boolean beta(Spell spell) {
		return BETA.contains(spell.id().getPath());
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
