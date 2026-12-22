package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.spell.SpellContext;

/** Accès des tests aux détails du premier lot des nouveaux sorts. */
public final class LotOneAccess {
	private LotOneAccess() {
	}

	public static int rightNotes(SpellContext ctx) {
		return TempestOrganSpell.rightNotes(ctx);
	}
}
