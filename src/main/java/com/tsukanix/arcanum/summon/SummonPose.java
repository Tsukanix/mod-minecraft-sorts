package com.tsukanix.arcanum.summon;

/** Ce que fait une créature invoquée : le client en déduit l'animation. */
public enum SummonPose {
	/** Soldat : sort de terre. */
	RISE,
	/** Soldat : à l'arrêt, lance plantée. */
	STAND,
	MARCH,
	/** Soldat : lance baissée, la charge arrive. */
	LANCES,
	CHARGE,
	/** Baleine : jaillit, à la verticale. */
	BREACH,
	SWIM,
	/** Baleine : tout s'arrête au sommet, elle bascule. */
	TURN,
	DIVE;

	private static final SummonPose[] ALL = values();

	static SummonPose of(int i) {
		return ALL[Math.clamp(i, 0, ALL.length - 1)];
	}
}
