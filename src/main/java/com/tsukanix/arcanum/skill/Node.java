package com.tsukanix.arcanum.skill;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * Les places d'un arbre, les mêmes pour tous : un tronc de trois compétences, deux branches de quatre, une option de mana à côté de chaque
 * branche, et un sommet qui s'ouvre quand une branche est finie. On garde en mémoire leur nom, jamais leur rang.
 */
public enum Node {
	TRUNK1(null, 0, 5),
	TRUNK2(TRUNK1, 0, 4),
	TRUNK3(TRUNK2, 0, 3),
	LEFT1(TRUNK3, -1, 2),
	LEFT2(LEFT1, -2, 1),
	LEFT3(LEFT2, -2, 0),
	LEFT4(LEFT3, -1, -1),
	/** Option de mana de la branche de gauche : jamais nécessaire pour avancer. */
	LEFT_MANA(LEFT2, -3, 1),
	RIGHT1(TRUNK3, 1, 2),
	RIGHT2(RIGHT1, 2, 1),
	RIGHT3(RIGHT2, 2, 0),
	RIGHT4(RIGHT3, 1, -1),
	/** Option de mana de la branche de droite. */
	RIGHT_MANA(RIGHT3, 3, 0),
	/** S'ouvre quand une des deux branches est finie. */
	SUMMIT(null, 0, -2);

	private static final List<Node> LEFT = List.of(LEFT1, LEFT2, LEFT3, LEFT4);
	private static final List<Node> RIGHT = List.of(RIGHT1, RIGHT2, RIGHT3, RIGHT4);

	private final @Nullable Node before;
	/** Sa place dans le dessin de l'arbre : colonne (0 = le tronc) et ligne (le sommet est en haut). */
	public final int column;
	public final int row;

	Node(@Nullable Node before, int column, int row) {
		this.before = before;
		this.column = column;
		this.row = row;
	}

	/** Nom gardé dans la sauvegarde et dans les clés de langue. */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** La place de ce nom, ou null (compétence retirée du jeu depuis). */
	public static @Nullable Node byId(String id) {
		for (Node n : values()) {
			if (n.id().equals(id)) {
				return n;
			}
		}
		return null;
	}

	/** La compétence à prendre avant celle-ci ; null pour la première et pour le sommet. */
	public @Nullable Node before() {
		return before;
	}

	/** Une option de mana ? */
	public boolean mana() {
		return this == LEFT_MANA || this == RIGHT_MANA;
	}

	/** Peut-on la prendre, avec ces compétences déjà prises ? */
	boolean open(Tree tree, Set<Node> taken) {
		if (taken.contains(this) || !tree.offers(this)) {
			return false;
		}
		return this == SUMMIT ? finished(tree, LEFT, taken) || finished(tree, RIGHT, taken) : before == null || taken.contains(before);
	}

	/** Une compétence que le jeu n'offre pas encore ne bloque pas la fin de sa branche. */
	private static boolean finished(Tree tree, List<Node> branch, Set<Node> taken) {
		return branch.stream().allMatch(n -> taken.contains(n) || !tree.offers(n));
	}
}
