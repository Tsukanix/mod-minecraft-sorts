package com.tsukanix.arcanum.arena;

/** Les réglages du Colisée, tous ici (règles de Tommy-Jean, équipement de Tsukanix). Changer un nombre suffit. */
public final class ArenaRules {
	/** Éliminations pour gagner, si l'hôte n'en donne pas. */
	public static final int KILLS = 10;
	/** Temps pour choisir ses sorts dans la loge : ni dégâts ni sorts. */
	public static final int PREP_TICKS = 20 * 30;
	/** Au bout de ce temps, le meilleur score gagne. */
	public static final int FIGHT_TICKS = 20 * 60 * 15;
	/** Attente après une mort. */
	public static final int RESPAWN_TICKS = 20 * 3;
	/** Protection après une réapparition. */
	public static final int SHIELD_TICKS = 20 * 3;
	/** Écran de victoire avant que chacun rentre. */
	public static final int VICTORY_TICKS = 20 * 10;

	/** Bâtons vierges donnés à chaque joueur, par tier (index 1 à 4). */
	static final int[] STAFFS = { 0, 4, 3, 2, 2 };
	/** Lancements d'un bâton de tier 4 par vie ; 0 : ceux de son tier, comme hors du Colisée. */
	static final int TIER_4_CASTS = 0;
	/** Pommes d'or par vie. */
	static final int APPLES = 64;
	/** Vie maximale (2 par cœur) ; l'armure ne la double pas. */
	static final float HEALTH = 60;
	/** Esquive de l'armure d'archimage, en blocs (50 hors du Colisée). */
	static final double DODGE = 20;

	private ArenaRules() {
	}

	static int staffs() {
		return java.util.Arrays.stream(STAFFS).sum();
	}
}
