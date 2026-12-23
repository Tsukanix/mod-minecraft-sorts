package com.tsukanix.arcanum.spell;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.resources.Identifier;

/** Liste de tous les sorts du mod, dans l'ordre d'enregistrement. */
public final class SpellRegistry {
	private static final Map<Identifier, Spell> SPELLS = new LinkedHashMap<>();

	private SpellRegistry() {
	}

	/** Ajoute un sort. Deux sorts du même nom sont une erreur de programmation : on s'arrête tout de suite. */
	public static <T extends Spell> T register(T spell) {
		if (SPELLS.putIfAbsent(spell.id(), spell) != null) {
			throw new IllegalStateException("Sort déjà enregistré : " + spell.id());
		}
		return spell;
	}

	/** Le sort de cet identifiant, ou null. */
	public static Spell get(Identifier id) {
		return SPELLS.get(id);
	}

	/** Tous les sorts, sort de test compris (vue non modifiable). */
	public static Collection<Spell> all() {
		return Collections.unmodifiableCollection(SPELLS.values());
	}
}
