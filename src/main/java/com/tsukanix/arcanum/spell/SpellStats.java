package com.tsukanix.arcanum.spell;

/**
 * Tous les chiffres d'un sort (docs/DESIGN-SORTS.md §3 et §8). Unités : ticks (20 = 1 s), blocs, mana.
 *
 * <ul>
 *   <li>{@code manaMin} : coût d'un TAP / PRIMED, coût d'ouverture d'un CHANNEL / STEER, coût à charge 0 d'un CHARGE.</li>
 *   <li>{@code manaMax} : coût à charge pleine d'un CHARGE (ignoré sinon).</li>
 *   <li>{@code manaPerTick} : coût par tick d'un CHANNEL / STEER pendant le maintien.</li>
 * </ul>
 * Une valeur à 0 veut dire « ne s'applique pas ».
 */
public record SpellStats(
	float manaMin, float manaMax, float manaPerTick,
	int cooldownTicks, int chargeTicks, int minChargeTicks,
	int castTicks, int maxChannelTicks, double range) {

	public static final SpellStats NONE = new SpellStats(0, 0, 0, 0, 0, 0, 0, 0, 0);

	/** Sort immédiat ({@link CastMode#TAP}). */
	public static SpellStats tap(float mana, int cooldownTicks, double range) {
		return new SpellStats(mana, mana, 0, cooldownTicks, 0, 0, 0, 0, range);
	}

	/** Sort chargé ({@link CastMode#CHARGE}) : le coût va de {@code manaMin} à {@code manaMax} selon la charge. */
	public static SpellStats charge(float manaMin, float manaMax, int chargeTicks, int minChargeTicks, int cooldownTicks, double range) {
		return new SpellStats(manaMin, manaMax, 0, cooldownTicks, chargeTicks, minChargeTicks, 0, 0, range);
	}

	/** Sort tenu ({@link CastMode#CHANNEL}, {@link CastMode#STEER}) : un coût d'ouverture, puis un coût par tick. */
	public static SpellStats channel(float openMana, float manaPerTick, int maxChannelTicks, int cooldownTicks, double range) {
		return new SpellStats(openMana, openMana, manaPerTick, cooldownTicks, 0, 0, 0, maxChannelTicks, range);
	}

	/** Sort préparé ({@link CastMode#PRIMED}) : à tenir pendant {@code castTicks}, puis il part seul. */
	public static SpellStats primed(float mana, int castTicks, int cooldownTicks, double range) {
		return new SpellStats(mana, mana, 0, cooldownTicks, 0, 0, castTicks, 0, range);
	}

	/** Coût d'un sort CHARGE pour une charge donnée (0 à 1). */
	public float chargeCost(float charge) {
		return manaMin + (manaMax - manaMin) * charge;
	}
}
