package com.tsukanix.arcanum.spell.impl;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Reste de la Parure d'orage, absorbée par le Dragon de foudre (refonte des tiers). {@code LivingEntityMixin}, un fichier réservé, appelle
 * encore {@link #absorb} : quand sa ligne partira, cette classe partira aussi.
 */
public final class StormRegaliaSpell {
	private StormRegaliaSpell() {
	}

	/** Plus personne ne porte la parure : le coup passe tel quel. */
	public static float absorb(LivingEntity target, DamageSource source, float damage) {
		return damage;
	}
}
