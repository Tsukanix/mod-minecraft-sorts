package com.tsukanix.arcanum.world;

import java.util.concurrent.CompletableFuture;

import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.util.Util;

/**
 * La sauvegarde automatique du jeu écrit {@code level.dat} et les fichiers de tous les joueurs dans un même tick, et le serveur attend le
 * disque à chaque fois : 193 ms mesurés à neuf joueurs, donc un gel toutes les cinq minutes. Ici, le contenu est préparé dans le fil du
 * serveur (un joueur par tick), puis écrit à côté, dans l'ordre, de la même façon que le jeu. Rien d'autre ne change : la commande
 * {@code save-all}, la pause, le départ d'un joueur et la fermeture du monde attendent d'abord ces écritures, puis sauvent tout de suite.
 */
public final class SoftSave {
	/** Vrai pendant la sauvegarde automatique (fil du serveur). */
	public static boolean auto;
	private static final ThreadLocal<Boolean> WRITER = new ThreadLocal<>();
	/** La dernière écriture demandée ; chacune attend la précédente. */
	private static CompletableFuture<Void> last = CompletableFuture.completedFuture(null);

	private SoftSave() {
	}

	/** Ce que la liste des joueurs sait faire en plus. */
	public interface Turn {
		void arcanum$saveOne();
	}

	/** Une écriture sur le disque. */
	public interface Write {
		void run() throws Exception;
	}

	/** Sauvegarde un joueur à la fois, un par tick, au lieu de tous en même temps. */
	public static void init() {
		ServerTickEvents.START_SERVER_TICK.register(server -> ((Turn) server.getPlayerList()).arcanum$saveOne());
	}

	/** Vrai dans le fil qui écrit à côté. */
	public static boolean writer() {
		return WRITER.get() != null;
	}

	/** Écrit à côté, après les écritures déjà demandées. */
	public static synchronized void aside(String what, Write write) {
		last = last.thenRunAsync(() -> {
			WRITER.set(true);
			try {
				write.run();
			} catch (Exception e) {
				Arcanum.LOGGER.error("Sauvegarde automatique ratée : {}", what, e);
			} finally {
				WRITER.remove();
			}
		}, Util.ioPool());
	}

	/** Attend la fin des écritures à côté (sans effet s'il n'y en a pas). */
	public static void finish() {
		CompletableFuture<Void> now;
		synchronized (SoftSave.class) {
			now = last;
		}
		if (!writer() && !now.isDone()) {
			now.join();
		}
	}
}
