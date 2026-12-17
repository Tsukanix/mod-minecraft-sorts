package com.tsukanix.arcanum.spell;

import com.tsukanix.arcanum.spell.impl.BloomSpell;
import com.tsukanix.arcanum.spell.impl.EmberSpell;
import com.tsukanix.arcanum.spell.impl.GustSpell;
import com.tsukanix.arcanum.spell.impl.RimeSpell;
import com.tsukanix.arcanum.spell.impl.StolenSunSpell;
import com.tsukanix.arcanum.spell.impl.TestSpell;

/**
 * Enregistrement des sorts. Chaque équipe ajoute ici une ligne par sort.
 * Un livre est créé automatiquement pour chaque sort enregistré.
 */
public final class Spells {
	public static final Spell TEST = SpellRegistry.register(new TestSpell());

	// Vague 1 : élémentaires (équipe J, #12)
	public static final Spell EMBER = SpellRegistry.register(new EmberSpell());
	public static final Spell RIME = SpellRegistry.register(new RimeSpell());
	public static final Spell GUST = SpellRegistry.register(new GustSpell());
	public static final Spell BLOOM = SpellRegistry.register(new BloomSpell());

	// Ultime : idée de Tommy-Jean (équipe J)
	public static final Spell STOLEN_SUN = SpellRegistry.register(new StolenSunSpell());

	private Spells() {
	}

	/** Force le chargement de la classe (et donc l'enregistrement des sorts). */
	public static void init() {
	}
}
