package com.tsukanix.arcanum.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/**
 * La sauvegarde automatique du jeu écrit les fichiers de tous les joueurs dans un même tick : 135 ms mesurés à neuf, donc un petit gel
 * toutes les cinq minutes. À plusieurs, on en écrit un par tick. Le petit fichier {@code level.dat} (50 à 100 ms d'attente du disque)
 * s'écrit à côté du fil du serveur. Rien d'autre ne change : la commande {@code save-all}, le départ d'un
 * joueur et la fermeture du monde sauvent toujours tout de suite. Seul (le jeu peut alors être en pause), rien ne change non plus.
 */
public final class SoftSave {
	/** Vrai pendant la sauvegarde automatique (fil du serveur). */
	public static boolean auto;
	/** Non null dans le fil qui écrit {@code level.dat} à côté. */
	public static final ThreadLocal<Boolean> WRITER = new ThreadLocal<>();

	private SoftSave() {
	}

	/** Ce que la liste des joueurs sait faire en plus. */
	public interface Turn {
		void arcanum$saveOne();
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> ((Turn) server.getPlayerList()).arcanum$saveOne());
	}
}
