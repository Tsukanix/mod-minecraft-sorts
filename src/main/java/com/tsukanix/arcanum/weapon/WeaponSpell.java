package com.tsukanix.arcanum.weapon;

import java.util.function.Consumer;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.skill.Tree;
import com.tsukanix.arcanum.spell.Spell;

import net.minecraft.server.level.ServerPlayer;

/**
 * Le sortilège propre à une arme, au sommet de son arbre. Il n'a pas de bâton, ne se met dans aucun objet, et ne compte pas parmi les sorts
 * du Bassin : seul celui qui connaît l'arme peut le faire. Son nom ne se traduit jamais.
 */
public final class WeaponSpell extends Spell {
	private final Tree tree;
	private final Element element;
	private final Consumer<Gesture> act;

	WeaponSpell(String id, Tree tree, Element element, Consumer<Gesture> act) {
		super(Arcanum.id(id));
		this.tree = tree;
		this.element = element;
		this.act = act;
	}

	/** L'arme qui le connaît. */
	public Tree tree() {
		return tree;
	}

	@Override
	public Element element() {
		return element;
	}

	int color() {
		return tree.color;
	}

	void cast(ServerPlayer p) {
		act.accept(Gesture.art(p, this));
	}
}
