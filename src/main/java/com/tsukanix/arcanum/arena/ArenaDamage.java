package com.tsukanix.arcanum.arena;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellDamage;
import com.tsukanix.arcanum.spell.SpellRegistry;
import com.tsukanix.arcanum.spell.SpellTiers;

/**
 * Équilibrage du Colisée : ce qu'un sort enlève à un autre combattant. Rien ici ne sert ailleurs que dans une partie.
 *
 * <p>{@link #TABLE} donne pour chaque sort la part de la vie (en %) qu'enlève un lancement complet et bien visé. C'est aussi
 * le plafond : un lancement n'enlève jamais plus à la même victime, feu, répliques et piliers compris ({@link Cast}). Un coup
 * vaut sa part du lancement complet : {@code base / complet}.
 *
 * <p>Sorts ultimes : le maximum seulement en plein centre, la moitié au quart du rayon, un dixième au bord ({@link #falloff}).
 */
public final class ArenaDamage {
	/** {@code percent} : part de la vie, et plafond ; {@code full} : dégâts de base d'un lancement complet, hors du Colisée. */
	record Rule(float percent, float full) {
	}

	static final Map<String, Rule> TABLE = Map.ofEntries(
		// Tier 1 : 15 à 22 % (+50 %, demande de Tsukanix)
		Map.entry("ember", new Rule(21, 15)),
		Map.entry("rime", new Rule(15, 9)), // 6 s dans le souffle
		Map.entry("scarlet_shot", new Rule(15, 13.5F)), // rafale de 3
		Map.entry("apogee", new Rule(20, 15)),
		Map.entry("plunge", new Rule(22, 21)),
		Map.entry("steel_fan", new Rule(18, 14)), // 7 lames
		Map.entry("water_lash", new Rule(15, 10)), // aller et retour
		Map.entry("wind_crescent", new Rule(16, 10)), // aller et retour, à pleine charge
		Map.entry("snare_rune", new Rule(15, 6)),
		// Tier 2 : 20 à 36 %
		Map.entry("silence_chains", new Rule(36, 24)), // 6 chaînes
		Map.entry("falcon_shell", new Rule(48, 26)),
		Map.entry("copper_swarm", new Rule(44, 32)), // 8 insectes
		Map.entry("storm_regalia", new Rule(42, 30)), // 5 bonds
		Map.entry("oath_bell", new Rule(45, 30)),
		Map.entry("rune_mill", new Rule(30, 24)), // 30 traits
		Map.entry("ink_doubles", new Rule(22, 20)), // 2 coups par double
		Map.entry("frost_mines", new Rule(24, 20)), // deux mines au plus par victime
		Map.entry("starfall", new Rule(26, 16)),
		Map.entry("thunder_lance", new Rule(28, 11)), // la lance et son éclair
		Map.entry("watchers", new Rule(36, 36)), // 3 écrasements
		Map.entry("amass", new Rule(25, 21)),
		Map.entry("abyss_orb", new Rule(27, 24)),
		Map.entry("raised_rampart", new Rule(20, 14)), // seulement si on pousse le mur
		// Tier 3 : 35 à 67 %
		Map.entry("blade_dome", new Rule(45, 24)), // 8 coupes
		Map.entry("rift", new Rule(67, 63)), // 3 traits
		Map.entry("thunder_dragon", new Rule(46, 18)),
		Map.entry("star_sigils", new Rule(42, 300)), // 60 étoiles sur 100
		Map.entry("cyclone", new Rule(38, 8)),
		Map.entry("void_maw", new Rule(38, 18)),
		Map.entry("golden_stream", new Rule(52, 9)),
		Map.entry("sunpiercer", new Rule(48, 48)), // 16 % par balle
		Map.entry("tidal_bore", new Rule(38, 21)), // 3 coups
		// Tier 4 : 75 à 90 % en plein centre
		Map.entry("stolen_sun", new Rule(90, 400)),
		Map.entry("annihilation", new Rule(85, 80)),
		Map.entry("singularity", new Rule(80, 42)),
		Map.entry("stolen_moon", new Rule(80, 40)),
		Map.entry("titan_drill", new Rule(90, 60)),
		Map.entry("cosmic_goal", new Rule(90, 132)), // le but, puis 8 ondes
		Map.entry("tempest_organ", new Rule(78, 81)), // 9 notes
		Map.entry("stone_cohort", new Rule(75, 64)), // 8 soldats au plus par victime
		Map.entry("sky_whale", new Rule(82, 72)), // le plongeon, puis la vague
		Map.entry("zenith_column", new Rule(85, 80)), // 8 coups dans le cœur
		Map.entry("horizon_cut", new Rule(88, 70)), // un seul coup, plein effet jusqu'à 24 blocs
		Map.entry("sealed_court", new Rule(80, 80)), // 4 lames au plus par victime
		Map.entry("spectral_colossus", new Rule(75, 60)));

	/** Aucun lancement n'enlève plus, même avec le Pas lunaire. */
	static final float MAX_PERCENT = 90;
	/** Pas lunaire : +25 % (le double hors du Colisée). */
	public static final float MOON_STRIDE = 1.25F;
	/** « Plein centre », en blocs (moins pour un sort étroit). */
	static final double CENTER = 3;

	/** Un lancement : ce qu'il a déjà enlevé à chacun. */
	public static final class Cast {
		final Spell spell;
		private final Map<UUID, Float> dealt = new HashMap<>();

		Cast(Spell spell) {
			this.spell = spell;
		}

		/** Ce que ce lancement peut encore enlever à cette victime. */
		float room(UUID victim, float boost) {
			return Math.max(0, cap(spell, boost) - dealt.getOrDefault(victim, 0F));
		}

		void charge(UUID victim, float amount) {
			dealt.merge(victim, amount, Float::sum);
		}
	}

	private ArenaDamage() {
	}

	static Rule rule(Spell spell) {
		return TABLE.getOrDefault(spell.id().getPath(), new Rule(0, 1));
	}

	/** Plafond d'un lancement, en points de vie. */
	static float cap(Spell spell, float boost) {
		return ArenaRules.HEALTH * Math.min(MAX_PERCENT, rule(spell).percent * boost) / 100;
	}

	/** Un coup, d'après ses dégâts de base d'ailleurs. */
	static float hit(Spell spell, float base) {
		Rule r = rule(spell);
		float full = switch (spell.id().getPath()) {
			case "thunder_dragon" -> ArcanumConfig.thunderDragonDamage(); // réglable par l'hôte : seule la proportion compte ici
			default -> r.full;
		};
		return full <= 0 ? 0 : ArenaRules.HEALTH * r.percent / 100 * base / full;
	}

	/** Une part ({@code fraction}) d'un sort ultime, à {@code distance} de son centre. */
	static float blast(Spell spell, float fraction, double distance, double radius) {
		return ArenaRules.HEALTH * rule(spell).percent / 100 * fraction * falloff(distance, radius);
	}

	/** 1 en plein centre, 0,5 au quart du rayon, 0,1 au bord et au-delà. */
	public static float falloff(double distance, double radius) {
		double center = Math.min(CENTER, radius * 0.12);
		double quarter = radius * 0.25;
		if (distance <= center) {
			return 1;
		}
		if (distance <= quarter) {
			return (float) (1 - 0.5 * (distance - center) / (quarter - center));
		}
		return (float) Math.max(0.1, 0.5 - 0.4 * (distance - quarter) / (radius - quarter));
	}

	/** Le tableau complet : dégâts d'aujourd'hui, dégâts au Colisée, lancements pour tuer. */
	public static List<String> table() {
		List<String> lines = new ArrayList<>();
		lines.add("| Tier | Sort | Dégâts hors Colisée (lancement complet) | Dégâts au Colisée (sur 60) | Part de la vie | Lancements pour tuer |");
		lines.add("|---|---|---|---|---|---|");
		for (int tier = SpellTiers.MIN; tier <= SpellTiers.MAX; tier++) {
			for (Spell spell : SpellTiers.spells(tier)) {
				Rule r = rule(spell);
				lines.add(r.percent == 0 ? String.format(Locale.ROOT, "| %d | %s | – | 0 | – | – |", tier, spell.id().getPath())
					: String.format(Locale.ROOT, "| %d | %s | %.0f | %.1f | %.0f %% | %d |", tier, spell.id().getPath(),
						r.full * SpellDamage.DEFAULT_MULTIPLIER, cap(spell, 1), r.percent, (int) Math.ceil(100 / r.percent)));
			}
		}
		return lines;
	}

	static Spell spell(String path) {
		return SpellRegistry.get(com.tsukanix.arcanum.Arcanum.id(path));
	}
}
