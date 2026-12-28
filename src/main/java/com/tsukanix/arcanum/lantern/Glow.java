package com.tsukanix.arcanum.lantern;

import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.spell.Spell;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

/**
 * Ce que l'élément d'un sort donne à une lanterne : la couleur de sa lumière et un bienfait pour son porteur. Un nouveau sort n'a rien à
 * déclarer ici : son élément suffit.
 */
public enum Glow {
	FIRE(0xFF8A2A, MobEffects.FIRE_RESISTANCE),
	/** Une coquille de givre qui se reforme. */
	FROST(0x9FE7FF, MobEffects.ABSORPTION, 620, 600),
	WIND(0xB8FFE0, MobEffects.SPEED),
	STORM(0xFFF06A, MobEffects.HASTE),
	WATER(0x3FA0FF, MobEffects.WATER_BREATHING),
	/** Un demi-cœur à chaque passage : la durée ne laisse le temps que d'un seul soin. */
	LIFE(0x7CFF8A, MobEffects.REGENERATION, 60, 160),
	STAR(0xC4CEFF, MobEffects.NIGHT_VISION),
	VOID(0xA466FF, MobEffects.SLOW_FALLING),
	STEEL(0xE4ECF5, MobEffects.RESISTANCE),
	FORCE(0xFFC94D, MobEffects.STRENGTH);

	/** Ticks. Il en reste toujours plus de 200 : en dessous, l'écran clignote avec la vision nocturne. */
	private static final int STEADY_TICKS = 400;
	private static final int STEADY_EVERY = 160;

	/** Couleur de la lumière, 0xRRVVBB. */
	public final int color;
	/** Le bienfait, toujours au premier niveau. */
	public final Holder<MobEffect> effect;
	/** Durée du bienfait, et temps avant de le redonner, en ticks. */
	final int ticks;
	final int every;

	Glow(int color, Holder<MobEffect> effect) {
		this(color, effect, STEADY_TICKS, STEADY_EVERY);
	}

	Glow(int color, Holder<MobEffect> effect, int ticks, int every) {
		this.color = color;
		this.effect = effect;
		this.ticks = ticks;
		this.every = every;
	}

	/** Un bienfait continu revient tout de suite s'il manque ; les autres attendent leur tour. */
	boolean steady() {
		return ticks == STEADY_TICKS;
	}

	/** Ce que donne ce sort dans une lanterne. */
	public static Glow of(Spell spell) {
		return of(Element.of(spell));
	}

	/** Ce que donne cet élément dans une lanterne. */
	public static Glow of(Element element) {
		return switch (element) {
			case FIRE -> FIRE;
			case FROST -> FROST;
			case WIND -> WIND;
			case STORM -> STORM;
			case WATER -> WATER;
			case LIFE -> LIFE;
			case STAR -> STAR;
			case VOID -> VOID;
			case STEEL -> STEEL;
			case FORCE -> FORCE;
		};
	}
}
