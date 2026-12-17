package com.tsukanix.arcanum.spell;

/** Les six façons de lancer un sort (docs/DESIGN-SORTS.md §2.3). */
public enum CastMode {
	/** Part à l'appui. */
	TAP,
	/** La charge monte pendant le maintien ; le sort part au relâchement. */
	CHARGE,
	/** Actif tant qu'on maintient, coûte de la mana à chaque tick. */
	CHANNEL,
	/** Comme CHANNEL, l'effet suit le regard ; peut continuer seul après le relâchement. */
	STEER,
	/** Il faut maintenir pendant castTicks ; le sort part seul à la fin. */
	PRIMED,
	/** Plusieurs phases, avec le clic gauche (SECONDARY). */
	SEQUENCE
}
