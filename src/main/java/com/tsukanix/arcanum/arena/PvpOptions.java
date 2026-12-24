package com.tsukanix.arcanum.arena;

/**
 * Réglages d'une partie PVP, choisis par l'hôte.
 *
 * @param map nom de la carte ({@link ArenaMaps})
 * @param goal éliminations, points ou drapeaux pour gagner, selon la variante (0 : seules les vies comptent)
 * @param lives vies de chacun (0 : sans fin)
 * @param friendlyFire en équipes : les alliés peuvent se blesser
 */
public record PvpOptions(PvpMode mode, String map, int goal, int lives, boolean friendlyFire) {
	public PvpOptions {
		goal = Math.clamp(goal, 0, 1000);
		lives = Math.clamp(lives, 0, 100);
		if (goal == 0 && lives == 0) { // sans but ni vies, la partie n'aurait pas de fin
			goal = Math.max(1, mode.goal);
			lives = mode.lives;
		}
	}

	public static PvpOptions of(PvpMode mode) {
		return new PvpOptions(mode, "colosseum", mode.goal, mode.lives, false);
	}

	public static PvpOptions solo(int kills) {
		return new PvpOptions(PvpMode.SOLO, "colosseum", kills, 0, false);
	}

	public static PvpOptions teams(int kills, boolean friendlyFire) {
		return new PvpOptions(PvpMode.TEAMS, "colosseum", kills, 0, friendlyFire);
	}

	public boolean teams() {
		return mode.teams;
	}
}
