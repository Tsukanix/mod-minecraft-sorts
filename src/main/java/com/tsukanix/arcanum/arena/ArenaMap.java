package com.tsukanix.arcanum.arena;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.tsukanix.arcanum.Arcanum;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.BossEvent;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/**
 * Une carte d'Arcanum : sa dimension, son plan, son ciel et sa réparation. Chaque carte vit à part : un sort qui prend le
 * soleil ou casse le décor dans l'une ne change rien aux autres. La liste est dans {@link ArenaMaps}.
 */
public final class ArenaMap {
	/** Matinée : le soleil est à mi-hauteur. */
	static final long DAY = 3000;
	/** Après un Soleil volé, le soleil revient au bout de 20 s, en 3 s. */
	static final int SUN_RETURN_TICKS = 400;
	private static final int DAWN_TICKS = 60;
	private static final int TICKETS_PER_TICK = 16;

	public final String id;
	/** Nom affiché : celui de la carte d'origine pour une copie. */
	public final String name;
	public final ResourceKey<Level> key;
	public final ResourceKey<WorldClock> clock;
	public final ArenaPlan plan;
	public final ArenaRepair repair;
	/** La lave qui monte, ou null si cette carte n'en a pas. */
	public final @Nullable ArenaTide tide;
	/** Morceaux qui tombent, ou null. */
	public final @Nullable ArenaFalls falls;
	public final ArenaWinds winds;
	/** Heure normale de cette carte. */
	public volatile long hour;

	/** Heure (tick du jeu) où le soleil doit être revenu, ou 0. */
	long sunBack;
	private long dawnFrom;
	private @Nullable Build build;
	/** Demandée par une partie, un raid ou un entraînement : reste chargée jusqu'à {@link #release}. */
	private boolean held;

	ArenaMap(String id, ArenaPlan plan, long hour) {
		this(id, id, plan, hour);
	}

	/** {@code name} : la carte dont celle-ci est une copie (raids). */
	ArenaMap(String id, String name, ArenaPlan plan, long hour) {
		this.id = id;
		this.name = name;
		this.key = ResourceKey.create(Registries.DIMENSION, Arcanum.id(id));
		this.clock = ResourceKey.create(Registries.WORLD_CLOCK, Arcanum.id(id));
		this.plan = plan;
		this.tide = plan.tide().isEmpty() ? null : new ArenaTide(this);
		this.falls = plan.pieces() == 0 ? null : new ArenaFalls(this);
		this.winds = new ArenaWinds(this);
		this.repair = new ArenaRepair(plan, tide, falls);
		this.hour = hour;
	}

	/** Tronçons demandés peu à peu, puis vérifiés avec le plan. */
	private static final class Build {
		final ServerLevel level;
		List<ChunkPos> chunks = List.of();
		final Consumer<ServerLevel> then;
		final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(),
			BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
		final long start = System.nanoTime();
		/** Le plan se calcule à part : le premier calcul prend trop longtemps pour un tick. */
		final CompletableFuture<Void> plan;
		int asked;
		boolean checking;

		Build(ArenaMap map, ServerLevel level, Consumer<ServerLevel> then) {
			this.level = level;
			this.then = then;
			this.plan = CompletableFuture.runAsync(() -> {
				map.plan.chunks();
				if (map.tide != null) {
					map.tide.ready();
				}
			}, Util.backgroundExecutor());
		}
	}

	/** Cette carte dans ce serveur, ou null si le monde ne l'a pas. */
	public @Nullable ServerLevel level(MinecraftServer server) {
		return server.getLevel(key);
	}

	public boolean is(@Nullable Level level) {
		return level != null && level.dimension() == key;
	}

	// ------------------------------------------------------------------ construction

	/** Charge toute la carte (construite la première fois, réparée ensuite), puis appelle {@code then}. */
	public void prepare(ServerLevel level, Consumer<ServerLevel> then) {
		reset();
		build = new Build(this, level, then);
		held = true;
	}

	public boolean preparing() {
		return build != null;
	}

	public void cancel(MinecraftServer server) {
		if (build != null) {
			build.bar.removeAllPlayers();
			build = null;
		}
		release(server);
	}

	/** Plus personne n'en a besoin : les tronçons peuvent se décharger (sauvegardés par le jeu). */
	public void release(MinecraftServer server) {
		held = false;
		reset(); // la lave encore haute et les îles tombées s'arrangent à la prochaine préparation
		ServerLevel level = level(server);
		if (level != null && plan.ready()) {
			plan.chunks().forEach(p -> level.getChunkSource().removeTicketWithRadius(ArenaLevel.TICKET, p, 0));
		}
	}

	/** Fait vivre (ou non) toute la carte, pas seulement autour des joueurs. */
	public void simulate(ServerLevel level, boolean on) {
		BlockPos c = plan.center();
		double far = 0;
		for (BlockPos p : plan.spawns()) {
			far = Math.max(far, Math.sqrt(p.distSqr(c)));
		}
		// Les deux derniers rangs d'un billet ne font pas vivre les créatures ; le Léviathan prend son élan 45 blocs derrière un camp.
		int radius = (int) (far / 16) + 7;
		if (on) {
			level.getChunkSource().addTicketWithRadius(ArenaLevel.SIMULATION, ChunkPos.containing(c), radius);
		} else {
			level.getChunkSource().removeTicketWithRadius(ArenaLevel.SIMULATION, ChunkPos.containing(c), radius);
		}
	}

	/** Le serveur s'arrête. */
	void clear() {
		build = null;
		held = false;
		sunBack = 0;
		reset();
		repair.clear();
	}

	private void reset() {
		if (tide != null) {
			tide.reset();
		}
		if (falls != null) {
			falls.reset();
		}
		winds.clear();
	}

	void tick(MinecraftServer server) {
		ServerLevel level = level(server);
		if (level == null) {
			return;
		}
		if (build != null) {
			tickBuild(build);
		}
		if (held || !level.players().isEmpty()) {
			tickSky(level);
			if (tide != null && build == null) {
				tide.tick(level);
			}
			if (falls != null && build == null) {
				falls.tick(level);
			}
			if (!plan.winds().isEmpty()) {
				winds.tick(level);
			}
			repair.tick(level, build != null);
		}
	}

	private void tickBuild(Build b) {
		if (!b.plan.isDone()) {
			return;
		}
		b.plan.join(); // une erreur du plan s'arrête ici, pas en silence
		if (b.chunks.isEmpty()) {
			b.chunks = plan.chunks();
		}
		for (int i = 0; i < TICKETS_PER_TICK && b.asked < b.chunks.size(); i++) {
			b.level.getChunkSource().addTicketWithRadius(ArenaLevel.TICKET, b.chunks.get(b.asked++), 0);
		}
		int ready = 0;
		for (ChunkPos p : b.chunks) {
			ready += b.level.getChunkSource().getChunkNow(p.x(), p.z()) != null ? 1 : 0;
		}
		if (!b.checking && ready == b.chunks.size()) {
			b.checking = true;
			b.chunks.forEach(p -> repair.now(p.x(), p.z()));
			return; // réparée à partir du tick en cours
		}
		if (b.level.getServer().getTickCount() % 5 == 0) {
			b.level.getServer().getPlayerList().getPlayers().forEach(b.bar::addPlayer);
			b.bar.setProgress(ready / (float) b.chunks.size());
			b.bar.setName(Component.translatable("message.arcanum.map.building", Component.translatable("map.arcanum." + name), ready * 100 / b.chunks.size()));
		}
		if (b.checking && repair.idle()) {
			Arcanum.LOGGER.info("Carte {} prête : {} tronçons en {} ms, {} blocs réparés", id, b.chunks.size(), (System.nanoTime() - b.start) / 1_000_000,
				repair.fixed());
			b.bar.removeAllPlayers();
			build = null;
			b.then.accept(b.level);
		}
	}

	// ------------------------------------------------------------------ ciel

	Holder<WorldClock> clock(ServerLevel level) {
		return level.registryAccess().getOrThrow(clock);
	}

	/** Le Soleil volé vient de tomber : un autre soleil se lèvera. */
	void sunFell(ServerLevel level) {
		sunBack = level.getGameTime() + SUN_RETURN_TICKS;
		dawnFrom = -1;
	}

	private void tickSky(ServerLevel level) {
		var clocks = level.getServer().clockManager();
		Holder<WorldClock> clock = clock(level);
		long now = level.getGameTime();
		if (sunBack > 0) {
			long left = sunBack - now;
			if (left > DAWN_TICKS) {
				return;
			}
			if (left > 0) {
				if (dawnFrom < 0) {
					dawnFrom = level.getDefaultClockTime();
				}
				double k = 1 - left / (double) DAWN_TICKS;
				long to = dawnFrom - Math.floorMod(dawnFrom, 24000L) + 24000L + hour;
				clocks.setTotalTicks(clock, dawnFrom + Math.round((to - dawnFrom) * k * k * (3 - 2 * k)));
				return;
			}
			sunBack = 0;
		}
		for (ServerPlayer p : level.players()) {
			if (ArenaLevel.takingSky(p)) {
				return; // la Lune volée tient le ciel, et rendra le jour elle-même
			}
		}
		if (level.getDefaultClockTime() != hour) {
			clocks.setTotalTicks(clock, hour);
			clocks.setPaused(clock, true);
		}
	}
}
