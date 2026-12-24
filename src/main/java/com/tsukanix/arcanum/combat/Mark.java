package com.tsukanix.arcanum.combat;

/** Ce qu'un sort laisse sur sa cible pendant quelques secondes, et qu'un autre sort peut faire réagir. */
public enum Mark {
	/** Brûlure : 4 s. */
	BURNING(80, 0xFF8A2A),
	/** Gelé : 4 s. */
	CHILLED(80, 0x9FE7FF),
	/** Mouillé : 5 s (ou tant que la cible est dans l'eau ou sous la pluie). */
	WET(100, 0x3F86FF),
	/** Marqué par une étoile : 5 s. */
	MARKED(100, 0xFFE27A);

	public final int ticks;
	public final int color;

	Mark(int ticks, int color) {
		this.ticks = ticks;
		this.color = color;
	}
}
