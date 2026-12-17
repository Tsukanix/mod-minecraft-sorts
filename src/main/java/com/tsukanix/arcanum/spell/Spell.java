package com.tsukanix.arcanum.spell;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Un sort. Version 0 : un sort se lance d'un coup, sans mana ni temps de recharge.
 * Les modes (appui / maintien / canalisé), le coût et le cooldown viendront avec l'issue #2.
 *
 * Pour créer un sort : un fichier dans spell/impl/ qui hérite de Spell,
 * puis une ligne dans {@link Spells#init()}.
 */
public abstract class Spell {
	private final Identifier id;

	protected Spell(Identifier id) {
		this.id = id;
	}

	public Identifier id() {
		return id;
	}

	/** Clé de traduction du nom du sort : spell.arcanum.&lt;nom&gt; */
	public String translationKey() {
		return "spell." + id.getNamespace() + "." + id.getPath();
	}

	/** Appelé côté serveur uniquement, quand le joueur lance le sort. */
	public abstract void cast(ServerLevel level, ServerPlayer caster);
}
