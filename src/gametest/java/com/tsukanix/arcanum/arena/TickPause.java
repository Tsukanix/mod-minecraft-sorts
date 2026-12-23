package com.tsukanix.arcanum.arena;

import java.lang.management.ManagementFactory;

import com.tsukanix.arcanum.Arcanum;

/**
 * Ce qui, dans un tick mesuré, ne vient pas de la carte : les pauses de mémoire de Java (toute la suite de tests), la sauvegarde
 * automatique du monde (toutes les cartes de la suite d'un coup : 71 ms mesurés) et l'attente du
 * processeur quand d'autres jeux tournent sur le PC. Un tick long parce qu'il calcule reste long.
 */
final class TickPause {
	/** Windows compte le calcul d'un fil par pas de 15,6 ms. */
	private static final long GRAIN = 15_700_000L;
	private static final long LONG = 40_000_000L;
	private static long before;
	private static long busy;
	private static long saving;
	private static long saved;

	static {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.BEFORE_SAVE.register((s, flush, force) -> saving = System.nanoTime());
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.AFTER_SAVE.register((s, flush, force) -> saved += System.nanoTime() - saving);
	}

	private TickPause() {
	}

	private static long total() {
		return ManagementFactory.getGarbageCollectorMXBeans().stream().filter(b -> !b.getName().contains("Concurrent")).mapToLong(b -> Math.max(0, b.getCollectionTime())).sum();
	}

	private static long cpu() {
		return ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
	}

	static void start() {
		TickSpy.start();
		before = total();
		busy = cpu();
		saved = 0;
	}

	/** Durée du tick sans ces pauses ; un tick long est noté dans le journal avec ce qui l'explique. */
	static long without(long nanos) {
		long pause = (total() - before) * 1_000_000L;
		long work = cpu() - busy;
		long own = Math.max(0, nanos - pause - saved);
		if (nanos <= LONG) {
			return own;
		}
		Arcanum.LOGGER.info("[tick] {} ms : {} ms de calcul, {} ms de pause mémoire, {} ms de sauvegarde du monde, le reste d'attente", nanos / 1_000_000, work / 1_000_000, pause / 1_000_000, saved / 1_000_000);
		TickSpy.tell(6);
		return Math.min(own, work + GRAIN);
	}
}
