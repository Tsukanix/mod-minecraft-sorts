package com.tsukanix.arcanum.arena;

/**
 * Ce qui change d'un mode de Colisée à l'autre ; le déroulement ({@link ArenaMatch}) et l'équipement ({@link ArenaKit})
 * sont les mêmes.
 *
 * @param lives vies par joueur, ou 0 : réapparitions sans fin
 * @param killGoal éliminations pour gagner, ou 0
 * @param fightTicks durée au plus du combat
 * @param respawnTicks attente en spectateur avant de réapparaître
 * @param staffs bâtons vierges par tier (index 1 à 4)
 * @param apples pommes d'or
 * @param health vie maximale fixe pendant la partie, ou 0 : doublée par l'armure complète
 * @param dodge distance de l'esquive de l'armure d'archimage
 * @param colosseum grande arène ({@link ArenaLevel}) : loge d'attente, points d'apparition fixes, barrière, retour en cours
 *        de partie, position et état du joueur rendus à l'identique
 */
public record ArenaRules(int lives, int killGoal, int fightTicks, int respawnTicks, int[] staffs, int apples, float health,
		double dodge, boolean colosseum) {
	public static final int DEFAULT_KILLS = 10;

	/** {@code /arcanum colisee} : les règles de Tsukanix. */
	public static ArenaRules classic(int lives) {
		return new ArenaRules(lives, 0, ArenaMatch.FIGHT_TICKS, 0, new int[] { 0, 4, 3, 2, 2 }, 64, 0, 50, false);
	}

	/** {@code /arcanum pvp} : les règles de Tommy-Jean, dans la grande arène. */
	public static ArenaRules pvp(int kills) {
		return new ArenaRules(0, kills, 20 * 60 * 15, 20 * 3, new int[] { 0, 4, 3, 2, 1 }, 0, 60, 20, true);
	}

	public boolean endless() {
		return lives == 0;
	}
}
