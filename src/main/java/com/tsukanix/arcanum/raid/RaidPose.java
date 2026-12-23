package com.tsukanix.arcanum.raid;

/** Les gestes d'une créature de raid. Le serveur choisit, le client anime ({@code RaidAnimator}). Ajouter à la fin seulement. */
public enum RaidPose {
	NONE,
	/** Annonce d'un coup droit, puis le coup. */
	THRUST_READY, THRUST,
	/** Coupe de côté : annonce, puis le coup. */
	SLASH_READY, SLASH,
	SLASH_BACK_READY, SLASH_BACK,
	/** Les deux bras au-dessus de la tête, puis au sol. */
	SLAM_READY, SLAM,
	/** Appelle, chante, rassemble ses forces. */
	CALL,
	/** Sonné : genou à terre. */
	STUNNED,
	/** Change d'arme ou de phase. */
	SHIFT,
	/** Tombe. */
	FALL,
	/** Arme pointée au loin. */
	AIM, SHOOT;

	private static final RaidPose[] ALL = values();

	/** Le geste de ce numéro, reçu du réseau ; {@link #NONE} s'il n'existe pas. */
	public static RaidPose of(int i) {
		return i < 0 || i >= ALL.length ? NONE : ALL[i];
	}
}
