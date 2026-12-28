package com.tsukanix.arcanum.combat;

import java.util.Map;

import com.tsukanix.arcanum.spell.Spell;

import org.jspecify.annotations.Nullable;

/** L'élément d'un sort : il décide du bruit de l'impact, de la marque laissée sur la cible et des réactions ({@link Reaction}). */
public enum Element {
	FIRE("item.firecharge.use", 1.1F, 0xFF7A1A),
	FROST("block.glass.break", 1.2F, 0x9FE7FF),
	WIND("entity.breeze.wind_burst", 1.1F, 0xBFF0D8),
	STORM("entity.lightning_bolt.impact", 1.5F, 0xFFE23A),
	WATER("entity.generic.splash", 1.0F, 0x2F8BFF),
	LIFE("block.amethyst_block.hit", 1.3F, 0x6BD66B),
	STAR("block.amethyst_block.break", 0.9F, 0xB8C4FF),
	VOID("entity.warden.attack_impact", 0.8F, 0x8A3FE0),
	STEEL("entity.player.attack.crit", 0.9F, 0xC2CAD4),
	FORCE("entity.player.attack.knockback", 0.7F, 0xC9935A);

	final String sound;
	final float pitch;
	/** Sa couleur, pour ce qui porte un élément sans porter un sort (flèches élémentaires). */
	public final int color;

	Element(String sound, float pitch, int color) {
		this.sound = sound;
		this.pitch = pitch;
		this.color = color;
	}

	private static final Map<String, Element> SPELLS = Map.ofEntries(
		Map.entry("ember", FIRE), Map.entry("rime", FROST), Map.entry("gust", WIND), Map.entry("bloom", LIFE),
		Map.entry("scarlet_shot", STEEL), Map.entry("apogee", FORCE), Map.entry("plunge", WIND), Map.entry("mana_bulwark", LIFE),
		Map.entry("starfall", STAR), Map.entry("thunder_lance", STORM), Map.entry("watchers", FORCE), Map.entry("amass", FORCE),
		Map.entry("abyss_orb", WATER), Map.entry("ward", LIFE),
		Map.entry("blade_dome", STEEL), Map.entry("rift", STEEL), Map.entry("stasis", STAR), Map.entry("cyclone", WIND),
		Map.entry("void_maw", VOID), Map.entry("golden_stream", WATER), Map.entry("thunder_dragon", STORM),
		Map.entry("star_sigils", STAR), Map.entry("sunpiercer", FIRE),
		Map.entry("stolen_sun", FIRE), Map.entry("stolen_moon", FROST), Map.entry("annihilation", VOID),
		Map.entry("singularity", VOID), Map.entry("spectral_colossus", STEEL), Map.entry("titan_drill", FORCE),
		Map.entry("cosmic_goal", FORCE),
		Map.entry("runic_grapple", STEEL), Map.entry("raised_rampart", FORCE), Map.entry("tidal_bore", WATER),
		Map.entry("tempest_organ", STORM),
		Map.entry("steel_fan", STEEL), Map.entry("water_lash", WATER), Map.entry("wind_crescent", WIND), Map.entry("snare_rune", FORCE),
		Map.entry("afterimage", STORM), Map.entry("mirror_palm", FORCE), Map.entry("life_thread", LIFE), Map.entry("frost_mines", FROST),
		Map.entry("rune_mill", FIRE), Map.entry("ink_doubles", VOID), Map.entry("clear_rain", WATER), Map.entry("twin_gates", STAR),
		Map.entry("silence_chains", STEEL), Map.entry("falcon_shell", FIRE), Map.entry("copper_swarm", STEEL), Map.entry("slow_hour", STAR), Map.entry("wind_road", WIND), Map.entry("oath_bell", FORCE), Map.entry("heartwood_grove", LIFE),
		Map.entry("stone_cohort", FORCE), Map.entry("first_dawn", LIFE), Map.entry("sky_whale", WATER),
		Map.entry("zenith_column", FIRE), Map.entry("sealed_court", VOID), Map.entry("world_tree", LIFE));

	/** Élément du sort : celui qu'il déclare ({@link Spell#element()}), sinon celui de cette table. */
	public static Element of(Spell spell) {
		Element own = spell.element();
		return own != null ? own : SPELLS.getOrDefault(spell.id().getPath(), FORCE);
	}

	/** Marque laissée sur la cible, ou null. */
	public @Nullable Mark mark() {
		return switch (this) {
			case FIRE -> Mark.BURNING;
			case FROST -> Mark.CHILLED;
			case WATER -> Mark.WET;
			case STAR -> Mark.MARKED;
			default -> null;
		};
	}
}
