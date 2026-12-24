package com.tsukanix.arcanum.arena;

/** Les variantes du mode PVP. Les nombres sont les valeurs proposées par le menu : l'hôte peut les changer. */
public enum PvpMode {
	/** Chacun pour soi : le premier au nombre d'éliminations. */
	SOLO(false, 10, 0),
	/** Deux joueurs, et eux seuls. */
	DUEL(false, 5, 0),
	/** Deux camps : les éliminations s'ajoutent. */
	TEAMS(true, 15, 0),
	/** Deux camps, des vies comptées : le dernier camp debout gagne. */
	LAST(true, 0, 3),
	/** Deux camps : un point par seconde pour celui qui tient seul la colline. */
	HILL(true, 100, 0),
	/** Deux camps : prendre le drapeau adverse et le ramener chez soi. */
	FLAG(true, 3, 0);

	public final boolean teams;
	/** But proposé (0 : pas de but, seules les vies comptent). */
	public final int goal;
	/** Vies proposées (0 : sans fin). */
	public final int lives;

	PvpMode(boolean teams, int goal, int lives) {
		this.teams = teams;
		this.goal = goal;
		this.lives = lives;
	}

	public String id() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}

	/** La variante de ce nom, ou chacun pour soi. */
	public static PvpMode byId(String id) {
		for (PvpMode m : values()) {
			if (m.id().equals(id)) {
				return m;
			}
		}
		return SOLO;
	}
}
