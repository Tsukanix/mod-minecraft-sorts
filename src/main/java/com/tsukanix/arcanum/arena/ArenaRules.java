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

	/** Sorts choisis par chaque joueur, par tier (index 1 à 4). */
	public static final int[] STAFFS = { 0, 4, 3, 2, 2 };
	/** Temps de recharge de chaque sort après son lancement, par tier (index 1 à 4). Remis à zéro à la réapparition, sauf le tier 4. */
	static final int[] COOLDOWNS = { 0, 20 * 2, 20 * 8, 20 * 20, 20 * 60 };
	/** Exceptions : l'Égide protège longtemps ; les trois autres décident d'un échange à elles seules. */
	static final java.util.Map<String, Integer> COOLDOWN_OF = java.util.Map.of("ward", 20 * 45, "oath_bell", 20 * 20, "silence_chains", 20 * 20, "first_dawn", 20 * 20);
	/** Tir écarlate : temps pour continuer la rafale avant que la recharge démarre, et temps entre deux tirs. */
	static final int BURST_TICKS = 20;
	static final int SHOT_GAP_TICKS = 3;
	/** Une chute ou le feu comptent pour le dernier joueur qui a touché la victime depuis ce temps. */
	static final int CREDIT_TICKS = 20 * 10;
	/** Vitesse V pour tous les combattants (demande de Tsukanix) : niveau de l'effet, à partir de 0. */
	static final int SPEED = 4;
	/** Ces sorts ne sont pas des attaques : ils ne lèvent pas la protection de réapparition. */
	static final java.util.Set<String> PEACEFUL = java.util.Set.of("bloom", "mana_bulwark", "ward", "runic_grapple", "afterimage", "mirror_palm", "life_thread", "first_dawn");
	/** Pommes d'or par vie. */
	static final int APPLES = 2;
	/** Vie maximale (2 par cœur) ; l'armure ne la double pas. */
	static final float HEALTH = 60;
	/** Soin lent : après ce temps sans dégâts, un point de vie (un demi-cœur) à chaque intervalle. */
	static final int HEAL_AFTER_TICKS = 20 * 8;
	static final int HEAL_EVERY_TICKS = 20;
	/** Égide : durée de la bulle (60 s hors du Colisée). */
	static final int WARD_TICKS = 20 * 12;
	/** Stase : gel (6 s hors du Colisée). */
	static final int STASIS_TICKS = 20 * 2;
	/** Bourrasque : distance de projection, en blocs (100 hors du Colisée). */
	static final double GUST_DISTANCE = 25;
	/** Colosse spectral : force de la Résistance de son lanceur, normale puis en garde (I et III ; II et V hors du Colisée). */
	static final int COLOSSUS_RESISTANCE = 0;
	static final int COLOSSUS_GUARD = 2;
	/** Esquive de l'armure d'archimage, en blocs (50 hors du Colisée). */
	static final double DODGE = 20;

	private ArenaRules() {
	}

	public static int staffs() {
		return java.util.Arrays.stream(STAFFS).sum();
	}

	/** Temps de recharge d'un sort en partie, en ticks. */
	public static int cooldown(com.tsukanix.arcanum.spell.Spell spell) {
		return COOLDOWN_OF.getOrDefault(spell.id().getPath(), COOLDOWNS[com.tsukanix.arcanum.spell.SpellTiers.of(spell)]);
	}
}
