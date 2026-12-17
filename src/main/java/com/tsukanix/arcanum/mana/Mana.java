package com.tsukanix.arcanum.mana;

import net.minecraft.server.level.ServerPlayer;

/**
 * Point d'accès unique à la mana. TEMPORAIRE : mana infinie en attendant le vrai système (issue #3).
 * Les sorts et le moteur passent déjà par ici, donc #3 n'aura qu'à remplir cette classe.
 */
public final class Mana {
	private Mana() {
	}

	public static boolean has(ServerPlayer player, float amount) {
		return true;
	}

	public static boolean trySpend(ServerPlayer player, float amount) {
		return true;
	}

	public static void refund(ServerPlayer player, float amount) {
	}
}
