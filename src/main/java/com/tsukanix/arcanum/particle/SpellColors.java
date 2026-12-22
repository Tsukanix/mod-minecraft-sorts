package com.tsukanix.arcanum.particle;

import java.util.Map;


/**
 * Couleur de chaque sort (docs/DESIGN-SORTS.md §7, colonne « Couleur »), pour les particules.
 * Tout est côté serveur : la poussière colorée est envoyée aux clients par {@code sendParticles}.
 */
public final class SpellColors {
	/** Couleur par défaut si l'id est inconnu : blanc. */
	public static final int DEFAULT = 0xFFFFFF;

	private static final Map<String, Integer> COLORS = Map.ofEntries(
		Map.entry("ember", 0xFF7A1A),
		Map.entry("rime", 0x9FE7FF),
		Map.entry("gust", 0xDDEFE6),
		Map.entry("bloom", 0x6BD66B),
		Map.entry("starfall", 0xFFD95A),
		Map.entry("void_maw", 0x2B0F3A),
		Map.entry("singularity", 0xB58CFF),
		Map.entry("cyclone", 0xB8C7CC),
		Map.entry("abyss_orb", 0x2F6BFF),
		Map.entry("stasis", 0xE8E0C8),
		Map.entry("rift", 0xD0101C),
		Map.entry("blade_dome", 0x7A0F1E),
		Map.entry("watchers", 0xC9A6FF),
		Map.entry("thunder_lance", 0xF4F07A),
		Map.entry("apogee", 0xFFB347),
		Map.entry("plunge", 0x8CD3A0),
		Map.entry("star_sigils", 0xAFC8FF),
		Map.entry("scarlet_shot", 0xE0203A),
		Map.entry("amass", 0x5A4A3A),
		Map.entry("cataclysm", 0x000000),
		Map.entry("stolen_sun", 0xFFB000),
		Map.entry("annihilation", 0x9B30FF),
		Map.entry("golden_stream", 0xF5DC3C),
		// Vague 8
		Map.entry("thunder_dragon", 0xFFD700),
		Map.entry("spectral_colossus", 0xB57BFF),
		Map.entry("titan_drill", 0x3CFF7A),
		Map.entry("stolen_moon", 0x9CC8FF),
		// Vague 10
		Map.entry("ward", 0x5CE6F0),
		Map.entry("mana_bulwark", 0x7AA8FF),
		Map.entry("sunpiercer", 0xFF6A1E),
		// Vague 16
		Map.entry("cosmic_goal", 0xFF7A8C),
		// Premier lot des nouveaux sorts
		Map.entry("runic_grapple", 0xFFB347),
		Map.entry("raised_rampart", 0xFFC46B),
		Map.entry("tidal_bore", 0x3FB4D0),
		Map.entry("tempest_organ", 0x7FD6FF),
		// Deuxième lot, tier 1
		Map.entry("steel_fan", 0x8FB8FF),
		Map.entry("water_lash", 0x3FA9F5),
		Map.entry("wind_crescent", 0xB8FFE0),
		Map.entry("snare_rune", 0xA66BFF),
		// Troisième lot
		Map.entry("afterimage", 0x5CC8FF),
		Map.entry("mirror_palm", 0xFFD36B),
		Map.entry("life_thread", 0xFFE79A),
		Map.entry("frost_mines", 0x9FE3FF),
		Map.entry("rune_mill", 0xFF7A1A),
		Map.entry("ink_doubles", 0x6B4BD8),
		Map.entry("clear_rain", 0x7FB4D9),
		Map.entry("twin_gates", 0xFFD98A),
		Map.entry("silence_chains", 0xE0364C),
		Map.entry("falcon_shell", 0xFF6A2B),
		Map.entry("copper_swarm", 0xC8743C),
		Map.entry("slow_hour", 0xF3E3B3),
		Map.entry("storm_regalia", 0x8FE3FF),
		Map.entry("wind_road", 0xCFF7EE),
		Map.entry("oath_bell", 0xC79A4B),
		Map.entry("heartwood_grove", 0x7CFFB0),
		// Ultimes des raids
		Map.entry("stone_cohort", 0x8FE8FF),
		Map.entry("first_dawn", 0xFFE8B8), Map.entry("sky_whale", 0x4FB7D9),
		Map.entry("zenith_column", 0xFF9A3D), Map.entry("horizon_cut", 0xFF2D3F), Map.entry("sealed_court", 0xB9A8FF));

	private SpellColors() {
	}

	/** Couleur RGB (0xRRGGBB) du sort, par son id sans espace de noms (ex. « ember »). */
	public static int of(String spellId) {
		return COLORS.getOrDefault(spellId, DEFAULT);
	}

	/** Poussière colorée d'une couleur RGB. {@code scale} : taille, de 0.01 à 4 (1 = taille normale). */
	public static ArcanumParticleOptions dust(int rgb, float scale) {
		// Vague 11 : lueur lisse (ArcanumParticles.GLOW) au lieu de la poussière de Minecraft, même mouvement.
		return ArcanumParticles.of(ArcanumParticles.GLOW, rgb, Math.max(0.01F, Math.min(4.0F, scale)));
	}

	/** Poussière colorée à la couleur du sort (ex. {@code dust("ember", 1.2F)}). */
	public static ArcanumParticleOptions dust(String spellId, float scale) {
		return dust(of(spellId), scale);
	}
}
