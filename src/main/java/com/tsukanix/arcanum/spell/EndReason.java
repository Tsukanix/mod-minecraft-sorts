package com.tsukanix.arcanum.spell;

/** Pourquoi un sort actif s'est terminé. */
public enum EndReason {
	/** Fin normale (relâchement, ou le sort a appelé ctx.end()). */
	RELEASED,
	/** Plus assez de mana. */
	NO_MANA,
	/** maxChannelTicks atteint. */
	MAX_TIME,
	/** Annulé : relâché trop tôt, objet changé, ou déconnexion. */
	CANCELLED,
	/** Le lanceur est mort. */
	DIED
}
