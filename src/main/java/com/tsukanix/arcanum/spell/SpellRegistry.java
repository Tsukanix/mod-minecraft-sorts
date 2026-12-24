package com.tsukanix.arcanum.spell;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.resources.Identifier;

/** Liste de tous les sorts du mod, dans l'ordre d'enregistrement. */
public final class SpellRegistry {
	private static final Map<Identifier, Spell> SPELLS = new LinkedHashMap<>();
	/** Sorts fondus dans un autre : ancien nom, sort gardé. Les anciens mondes et leurs bâtons continuent de marcher. */
	private static final Map<Identifier, Identifier> RENAMED = Map.of(
		Arcanum.id("horizon_cut"), Arcanum.id("rift"),
		Arcanum.id("storm_regalia"), Arcanum.id("thunder_dragon"));

	private SpellRegistry() {
	}

	/** Ajoute un sort. Deux sorts du même nom sont une erreur de programmation : on s'arrête tout de suite. */
	public static <T extends Spell> T register(T spell) {
		if (SPELLS.putIfAbsent(spell.id(), spell) != null) {
			throw new IllegalStateException("Sort déjà enregistré : " + spell.id());
		}
		return spell;
	}

	/** Le sort de cet identifiant (ou de celui qui l'a remplacé), ou null. */
	public static Spell get(Identifier id) {
		return SPELLS.get(RENAMED.getOrDefault(id, id));
	}

	/** Sorts fondus dans un autre : ancien nom, sort gardé. */
	public static Map<Identifier, Identifier> renamed() {
		return RENAMED;
	}

	/** Tous les sorts, sort de test compris (vue non modifiable). */
	public static Collection<Spell> all() {
		return Collections.unmodifiableCollection(SPELLS.values());
	}
}
