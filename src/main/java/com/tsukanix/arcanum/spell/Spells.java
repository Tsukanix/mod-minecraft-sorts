package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.spell.impl.TestSpell;

/**
 * Enregistrement des sorts. Chaque équipe ajoute ici une ligne par sort.
 * Un livre est créé automatiquement pour chaque sort enregistré.
 */
public final class Spells {
	public static final Spell TEST = SpellRegistry.register(new TestSpell());

	private Spells() {
	}

	/** Force le chargement de la classe (et donc l'enregistrement des sorts). */
	public static void init() {
	}
}
