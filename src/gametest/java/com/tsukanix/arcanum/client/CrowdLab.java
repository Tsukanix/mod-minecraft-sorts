package com.tsukanix.arcanum.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.ArenaMaps;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellTiers;

import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Une vraie bataille à huit, devant un vrai client : huit faux joueurs en cercle au milieu d'une carte lancent sans arrêt des sorts sur
 * celui d'en face. Mesure les images par seconde et la durée des ticks. {@code crowd:carte}, dans {@link BlastLab}.
 */
final class CrowdLab {
	private static final int N = 8;
	private static final double RING = 13;
	private static final List<ServerPlayer> CREW = new ArrayList<>();
	private static final int[] HELD = new int[N];
	private static final int[] NEXT = new int[N];
	private static List<Spell> kit = List.of();
	private static List<Vec3> places = List.of();
	private static boolean fighting;
	private static int casts;

	private CrowdLab() {
	}

	static void run(String id) throws Exception {
		var map = ArenaMaps.byId(id);
		boolean[] ready = { false };
		BlastLab.server(s -> {
			spy(Thread.currentThread());
			map.prepare(map.level(s), l -> ready[0] = true);
			return null;
		});
		BlastLab.await(() -> ready[0], 180);
		BlastLab.dimension = "arcanum:" + id;
		BlastLab.server(s -> {
			BlastLab.player(s).setGameMode(GameType.SPECTATOR);
			return null;
		});
		var c = map.plan.stage();
		BlastLab.look(c.getX() + 0.5, c.getZ() + 30.5, c.getY() + 9, c.getX() + 0.5, c.getZ() + 0.5, c.getY() + 1);
		BlastLab.settle();
		String empty = measure(6);
		BlastLab.server(s -> {
			enter(s, map.level(s), Vec3.atBottomCenterOf(c));
			return null;
		});
		Thread.sleep(3000);
		String calm = measure(6);
		Arcanum.LOGGER.info("[labo] {} à huit, carte vide : {}", id, empty);
		Arcanum.LOGGER.info("[labo] {} à huit, sans sort : {}", id, calm);
		for (int[] tiers : new int[][] { { 1, 3 }, { 4, 5 } }) {
			List<Spell> some = new ArrayList<>();
			for (int t = tiers[0]; t <= tiers[1]; t++) {
				some.addAll(SpellTiers.spells(t));
			}
			some.removeIf(x -> x.id().getPath().equals("cosmic_goal")); // il emmène tout le monde ailleurs
			java.util.Collections.shuffle(some, new java.util.Random(7));
			BlastLab.server(s -> {
				kit = some;
				casts = 0;
				fighting = true;
				return null;
			});
			Thread.sleep(2000);
			String fight = measure(tiers[0] == 1 ? 40 : 60);
			BlastLab.shot("huit_" + id + "_tiers_" + tiers[0]);
			int n = BlastLab.server(s -> {
				StringBuilder saves = new StringBuilder(); // la sauvegarde automatique à cet instant, puis ses morceaux refaits un à un
				com.tsukanix.arcanum.world.SoftSave.auto = true;
				saves.append(" automatique ").append(ms(() -> s.saveEverything(true, false, false)));
				com.tsukanix.arcanum.world.SoftSave.auto = false;
				saves.append(" ; refait sans les joueurs ").append(ms(() -> s.saveAllChunks(true, false, false)));
				saves.append(" ; cartes seules ").append(ms(() -> s.getAllLevels().forEach(l -> l.save(null, false, l.noSave))));
				saves.append(" ; tous les joueurs ").append(ms(() -> s.getPlayerList().saveAll()));
				Arcanum.LOGGER.info("[labo] {} : sauvegarde en plein combat :{}", id, saves);
				fighting = false;
				CREW.forEach(p -> SpellCaster.interrupt(p));
				return casts;
			});
			Arcanum.LOGGER.info("[labo] {} à huit, sorts de tier {} à {} ({} lancés) : {}", id, tiers[0], tiers[1], n, fight);
			Thread.sleep(12_000);
		}
		BlastLab.server(s -> {
			List.copyOf(CREW).forEach(s.getPlayerList()::remove);
			CREW.clear();
			return null;
		});
		BlastLab.dimension = "minecraft:overworld";
	}

	private static String measure(int seconds) throws Exception {
		BlastLab.TICKS.clear();
		BlastLab.ticking = true;
		String fps = BlastLab.fps(seconds);
		BlastLab.ticking = false;
		return fps + " | ticks : " + BlastLab.ticks(0, BlastLab.TICKS.size());
	}

	private static void enter(MinecraftServer server, ServerLevel level, Vec3 middle) {
		List<Vec3> at = new ArrayList<>();
		for (int i = 0; i < N; i++) {
			double a = Math.PI * 2 * i / N;
			at.add(middle.add(Math.cos(a) * RING, 0.1, Math.sin(a) * RING));
			CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "mage" + i), false);
			ServerPlayer p = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
			Connection line = new Connection(PacketFlow.SERVERBOUND);
			new EmbeddedChannel(line);
			server.getPlayerList().placeNewPlayer(line, p, cookie);
			p.setGameMode(GameType.SURVIVAL);
			p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
			Mana.setInfinite(p, true);
			CREW.add(p);
			HELD[i] = -1 - i * 5; // pas tous en même temps
			NEXT[i] = i * 5;
		}
		places = at;
		if (!hooked) {
			hooked = true;
			ServerTickEvents.START_SERVER_TICK.register(CrowdLab::tick);
		}
		for (int i = 0; i < N; i++) {
			aim(level, i);
		}
	}

	private static boolean hooked;

	private static void aim(ServerLevel level, int i) {
		Vec3 at = places.get(i);
		Vec3 way = places.get((i + N / 2) % N).subtract(at);
		CREW.get(i).teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)), 4, true);
	}

	private static void tick(MinecraftServer server) {
		if (CREW.isEmpty()) {
			return;
		}
		for (int i = 0; i < CREW.size(); i++) {
			ServerPlayer p = CREW.get(i);
			p.setHealth(p.getMaxHealth());
			if (server.getTickCount() % 60 == i * 7 && p.position().distanceTo(places.get(i)) > 4) {
				aim(p.level(), i);
			}
			if (!fighting) {
				continue;
			}
			if (HELD[i] >= 0) {
				if (++HELD[i] > 30 || !SpellCaster.isActive(p)) {
					if (kit.get(NEXT[i] % kit.size()).mode() != CastMode.TAP) {
						SpellCaster.release(p, false);
					}
					HELD[i] = -15;
					NEXT[i]++;
				}
			} else if (++HELD[i] == 0) {
				Spell spell = kit.get(NEXT[i] % kit.size());
				if (SpellCaster.press(p, spell)) {
					casts++;
				} else {
					NEXT[i]++;
					HELD[i] = -5;
				}
			}
		}
	}

	/** Les sorts en cours, pour expliquer un tick lent. */
	static String doing() {
		StringBuilder s = new StringBuilder();
		for (int i = 0; i < CREW.size() && fighting; i++) {
			s.append(String.format(Locale.ROOT, "%s(%d) ", kit.get(NEXT[i] % kit.size()).id().getPath(), HELD[i]));
		}
		return s.toString();
	}

	private static String ms(Runnable work) {
		long from = System.nanoTime();
		work.run();
		return (System.nanoTime() - from) / 100_000 / 10.0 + " ms";
	}

	/** Ce que faisait le serveur pendant le tick en cours : sa pile, regardée toutes les demi-millisecondes. */
	private static final java.util.Map<String, Integer> SEEN = new java.util.concurrent.ConcurrentHashMap<>();
	private static Thread spy;

	private static void spy(Thread server) {
		if (spy != null) {
			return;
		}
		spy = new Thread(() -> {
			long tick = 0;
			while (server.isAlive()) {
				java.util.concurrent.locks.LockSupport.parkNanos(500_000L);
				if (tick != BlastLab.tickStart) {
					tick = BlastLab.tickStart;
					SEEN.clear();
				}
				if (System.nanoTime() - tick < 12_000_000L) {
					continue; // seulement les ticks déjà longs, pour ne pas ralentir les autres
				}
				StackTraceElement[] stack = server.getStackTrace();
				StringBuilder path = new StringBuilder();
				int kept = 0;
				for (int i = stack.length - 1; i >= 0 && kept < 14; i--) {
					String name = stack[i].getClassName().substring(stack[i].getClassName().lastIndexOf('.') + 1) + '.' + stack[i].getMethodName();
					if (kept > 0 || name.equals("MinecraftServer.tickServer")) {
						kept++;
						path.append(" > ").append(name);
					}
				}
				if (kept > 0) {
					SEEN.merge(path + " ... " + stack[0].getMethodName(), 1, Integer::sum);
				}
			}
		}, "labo-espion");
		spy.setDaemon(true);
		spy.setPriority(Thread.MAX_PRIORITY);
		spy.start();
	}

	/** Un tick lent vient de finir : ce qui l'a rempli après ses 12 premières millisecondes. */
	static void tell() {
		SEEN.entrySet().stream().sorted(java.util.Map.Entry.<String, Integer>comparingByValue().reversed()).limit(14)
			.forEach(e -> Arcanum.LOGGER.info("[espion] {} fois{}", e.getValue(), e.getKey()));
	}
}
