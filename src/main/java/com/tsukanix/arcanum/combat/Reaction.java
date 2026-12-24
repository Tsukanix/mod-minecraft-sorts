package com.tsukanix.arcanum.combat;

import org.jspecify.annotations.Nullable;

/** Deux éléments qui se répondent sur la même cible. Le second sort consomme la marque du premier. */
public enum Reaction {
	/** Mouillé + foudre : la cible est secouée. */
	OVERLOAD(Mark.WET, 0xF4F07A),
	/** Gelé + choc ou acier : la glace éclate, la charge en cours est presque toujours interrompue. */
	SHATTER(Mark.CHILLED, 0xCFF4FF),
	/** Brûlure + vent : le feu reprend. */
	BLAZE(Mark.BURNING, 0xFF6A1E),
	/** Marqué + acier : coup précis. */
	EXECUTION(Mark.MARKED, 0xFF4A5A),
	/** Mouillé + givre : prise dans la glace, un court instant. */
	ICEBOUND(Mark.WET, 0x7FD0FF);

	/** La marque que la réaction consomme. */
	public final Mark uses;
	public final int color;

	Reaction(Mark uses, int color) {
		this.uses = uses;
		this.color = color;
	}

	/** La réaction d'un élément sur une cible qui porte cette marque, ou null. */
	public static @Nullable Reaction of(Mark mark, Element element) {
		return switch (mark) {
			case WET -> element == Element.STORM ? OVERLOAD : element == Element.FROST ? ICEBOUND : null;
			case CHILLED -> element == Element.FORCE || element == Element.STEEL ? SHATTER : null;
			case BURNING -> element == Element.WIND ? BLAZE : null;
			case MARKED -> element == Element.STEEL ? EXECUTION : null;
		};
	}
}
