package com.tsukanix.arcanum.arena;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.LockSupport;

import com.tsukanix.arcanum.Arcanum;

/** Dit ce qui remplit un tick lent : la pile du fil du serveur, regardée toutes les demi-millisecondes dès que le tick a duré 12 ms. */
public final class TickSpy {
	private static final long PATIENCE = 12_000_000L;
	private static final int DEPTH = 14;
	private static final Map<String, Integer> SEEN = new ConcurrentHashMap<>();
	private static volatile long began;
	private static Thread spy;

	private TickSpy() {
	}

	/** Début d'un tick, dans le fil du serveur. */
	public static void start() {
		began = System.nanoTime();
		Thread server = Thread.currentThread();
		if (spy == null || !spy.isAlive()) {
			spy = new Thread(() -> watch(server), "arcanum-espion");
			spy.setDaemon(true);
			spy.setPriority(Thread.MAX_PRIORITY);
			spy.start();
		}
	}

	private static void watch(Thread server) {
		long tick = 0;
		while (server.isAlive()) {
			LockSupport.parkNanos(500_000L);
			if (tick != began) {
				tick = began;
				SEEN.clear();
			}
			if (System.nanoTime() - tick < PATIENCE) {
				continue; // seulement les ticks déjà longs, pour ne pas ralentir les autres
			}
			StackTraceElement[] stack = server.getStackTrace();
			StringBuilder path = new StringBuilder();
			int kept = 0;
			for (int i = stack.length - 1; i >= 0 && kept < DEPTH; i--) {
				String name = stack[i].getClassName().substring(stack[i].getClassName().lastIndexOf('.') + 1) + '.' + stack[i].getMethodName();
				if (kept > 0 && (name.startsWith("GameTest") || name.startsWith("CopyOnWrite"))) {
					continue; // la mécanique des essais, toujours la même
				}
				if (kept > 0 || name.equals("MinecraftServer.tickServer")) {
					kept++;
					path.append(" > ").append(name);
				}
			}
			if (kept > 0) {
				SEEN.merge(path + " ... " + stack[0].getMethodName(), 1, Integer::sum);
			}
		}
	}

	/** Un tick lent vient de finir : ce qui l'a rempli après ses 12 premières millisecondes. */
	public static void tell(int lines) {
		SEEN.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(lines)
			.forEach(e -> Arcanum.LOGGER.info("[espion] {} fois{}", e.getValue(), e.getKey()));
		SEEN.clear();
	}
}
