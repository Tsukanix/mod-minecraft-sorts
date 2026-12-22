package com.tsukanix.arcanum.arena;

import java.lang.management.ManagementFactory;

import com.tsukanix.arcanum.Arcanum;

/** Les pauses de mémoire de Java pendant un tick : elles viennent de toute la suite de tests, pas de la carte mesurée. */
final class TickPause {
	private static long before;

	private TickPause() {
	}

	private static long total() {
		return ManagementFactory.getGarbageCollectorMXBeans().stream().filter(b -> !b.getName().contains("Concurrent")).mapToLong(b -> Math.max(0, b.getCollectionTime())).sum();
	}

	static void start() {
		before = total();
	}

	/** Durée du tick sans ces pauses ; un tick long est noté dans le journal avec sa part de pause. */
	static long without(long nanos) {
		long pause = (total() - before) * 1_000_000L;
		if (nanos > 40_000_000L) {
			Arcanum.LOGGER.info("[tick] {} ms, dont {} ms de pause mémoire", nanos / 1_000_000, pause / 1_000_000);
		}
		return Math.max(0, nanos - pause);
	}
}
