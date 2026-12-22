package com.tsukanix.arcanum.arena;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.item.SpellStaffItem;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellContext;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.BossEvent;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/**
 * La dimension du grand Colisée (mode {@code /arcanum pvp}) : construction, ciel et règles du lieu. Aucun monde du joueur
 * n'est touché.
 *
 * <p><b>Ciel</b> : la dimension a sa propre horloge ({@link #CLOCK}), arrêtée le matin. Les sorts du soleil et de la lune
 * passent par {@link #clock} et {@link #time} : ils déplacent l'heure de l'arène, jamais celle du monde de l'hôte.
 */
public final class ArenaLevel {
	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, Arcanum.id("colosseum"));
	public static final ResourceKey<WorldClock> CLOCK = ResourceKey.create(Registries.WORLD_CLOCK, Arcanum.id("colosseum"));
	public static final TicketType TICKET = Registry.register(BuiltInRegistries.TICKET_TYPE, Arcanum.id("colosseum"),
		new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING));
	/** Matinée : le soleil est à mi-hauteur. */
	static final long DAY = 3000;
	/** Après un Soleil volé, le soleil revient au bout de 20 s, en 3 s. */
	static final int SUN_RETURN_TICKS = 400;
	private static final int DAWN_TICKS = 60;
	private static final int TICKETS_PER_TICK = 16;

	/** Heure (tick du jeu) où le soleil doit être revenu, ou 0. */
	private static long sunBack;
	private static long dawnFrom;
	private static @Nullable Build build;

	/** Tronçons demandés peu à peu, puis vérifiés avec le plan. */
	private static final class Build {
		final ServerLevel level;
		List<ChunkPos> chunks = List.of();
		final Consumer<ServerLevel> then;
		final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("message.arcanum.pvp.building", 0),
			BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
		final long start = System.nanoTime();
		/** Le plan se calcule à part : le premier calcul prend trop longtemps pour un tick. */
		final java.util.concurrent.CompletableFuture<Void> plan = java.util.concurrent.CompletableFuture.runAsync(ColosseumPlan::warm, net.minecraft.util.Util.backgroundExecutor());
		int asked;
		boolean checking;

		Build(ServerLevel level, Consumer<ServerLevel> then) {
			this.level = level;
			this.then = then;
		}
	}

	private ArenaLevel() {
	}

	public static void init() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Arcanum.id("colosseum"), ColosseumGenerator.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(ArenaLevel::tick);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			sunBack = 0;
			if (server.getLevel(KEY) == null) {
				Arcanum.LOGGER.warn("Dimension du Colisée absente de ce monde : /arcanum pvp n'est pas disponible");
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			build = null;
			ArenaRepair.clear();
		});
		// Rien ne traîne dans l'arène : un bâton jeté revient à son joueur, le reste disparaît.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (!is(level)) {
				return;
			}
			if (entity instanceof ItemEntity item) {
				boolean staff = item.getItem().getItem() instanceof SpellStaffItem || item.getItem().getItem() instanceof BlankStaffItem;
				if (staff && item.getItem().has(ArenaKit.MATCH_ITEM) && item.getOwner() instanceof ServerPlayer owner) {
					owner.getInventory().add(item.getItem().copy());
				}
				level.getServer().schedule(level.getServer().wrapRunnable(item::discard));
			} else if (entity instanceof ExperienceOrb) {
				level.getServer().schedule(level.getServer().wrapRunnable(entity::discard));
			}
		});
	}

	public static boolean is(@Nullable Level level) {
		return level != null && level.dimension() == KEY;
	}

	// ------------------------------------------------------------------ ciel

	/** Ce monde a-t-il un soleil et une lune que les sorts peuvent prendre ? */
	public static boolean hasSky(Level level) {
		return level.dimension() == Level.OVERWORLD || is(level);
	}

	/** L'horloge qui fait tourner le ciel de ce monde. */
	public static Holder<WorldClock> clock(ServerLevel level) {
		return level.registryAccess().getOrThrow(is(level) ? CLOCK : WorldClocks.OVERWORLD);
	}

	public static long time(Level level) {
		return is(level) ? level.getDefaultClockTime() : level.getOverworldClockTime();
	}

	/** Le Soleil volé vient de tomber : dans l'arène, un autre soleil se lèvera. */
	public static void sunFell(ServerLevel level) {
		if (is(level)) {
			sunBack = level.getGameTime() + SUN_RETURN_TICKS;
			dawnFrom = -1;
		}
	}

	/** Le ciel est-il déjà pris par un autre joueur (ou le soleil pas encore revenu) ? Dans l'arène seulement. */
	public static boolean skyBusy(ServerPlayer caster, Spell spell) {
		if (!is(caster.level()) || !takesSky(spell)) {
			return false;
		}
		if (sunBack > 0) {
			return true;
		}
		for (ServerPlayer p : caster.level().players()) {
			if (p != caster && takingSky(p)) {
				return true;
			}
		}
		return false;
	}

	/** Ce joueur a-t-il un sort du ciel en cours, en main ou en combo derrière un autre sort ? */
	private static boolean takingSky(ServerPlayer p) {
		SpellContext active = SpellCaster.active(p);
		return active != null && takesSky(active.spell()) || SpellCaster.background(p).stream().anyMatch(c -> takesSky(c.spell()));
	}

	/** Un même lanceur ne vole pas le soleil et la lune en même temps : les deux règlent l'heure du monde. */
	public static boolean ownSkyBusy(ServerPlayer caster, Spell spell) {
		return takesSky(spell) && takingSky(caster);
	}

	private static boolean takesSky(Spell spell) {
		String id = spell.id().getPath();
		return id.equals("stolen_sun") || id.equals("stolen_moon");
	}

	private static void tickSky(ServerLevel level) {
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
					dawnFrom = time(level);
				}
				double k = 1 - left / (double) DAWN_TICKS;
				long to = dawnFrom - Math.floorMod(dawnFrom, 24000L) + 24000L + DAY;
				clocks.setTotalTicks(clock, dawnFrom + Math.round((to - dawnFrom) * k * k * (3 - 2 * k)));
				return;
			}
			sunBack = 0;
		}
		for (ServerPlayer p : level.players()) {
			if (takingSky(p)) {
				return; // la Lune volée tient le ciel, et rendra le jour elle-même
			}
		}
		if (time(level) != DAY) {
			clocks.setTotalTicks(clock, DAY);
			clocks.setPaused(clock, true);
		}
	}

	// ------------------------------------------------------------------ construction

	/** Charge toute l'arène (construite la première fois, réparée ensuite), puis appelle {@code then}. */
	static void prepare(ServerLevel level, Consumer<ServerLevel> then) {
		build = new Build(level, then);
	}

	static boolean preparing() {
		return build != null;
	}

	static void cancel(MinecraftServer server) {
		if (build != null) {
			build.bar.removeAllPlayers();
			build = null;
		}
		release(server);
	}

	/** Fin de partie : les tronçons peuvent se décharger (sauvegardés par le jeu). */
	static void release(MinecraftServer server) {
		ServerLevel level = server.getLevel(KEY);
		if (level != null && ColosseumPlan.ready()) {
			ColosseumPlan.chunks().forEach(p -> level.getChunkSource().removeTicketWithRadius(TICKET, p, 0));
		}
	}

	private static void tick(MinecraftServer server) {
		ServerLevel level = server.getLevel(KEY);
		if (level == null) {
			return;
		}
		if (build != null) {
			tickBuild(build);
		}
		if (build != null || !level.players().isEmpty() || Colosseum.active()) {
			tickSky(level);
			ArenaRepair.tick(level, build != null);
		}
	}

	private static void tickBuild(Build b) {
		if (!b.plan.isDone()) {
			return;
		}
		b.plan.join(); // une erreur du plan s'arrête ici, pas en silence
		if (b.chunks.isEmpty()) {
			b.chunks = ColosseumPlan.chunks();
		}
		for (int i = 0; i < TICKETS_PER_TICK && b.asked < b.chunks.size(); i++) {
			b.level.getChunkSource().addTicketWithRadius(TICKET, b.chunks.get(b.asked++), 0);
		}
		int ready = 0;
		for (ChunkPos p : b.chunks) {
			ready += b.level.getChunkSource().getChunkNow(p.x(), p.z()) != null ? 1 : 0;
		}
		if (!b.checking && ready == b.chunks.size()) {
			b.checking = true;
			b.chunks.forEach(p -> ArenaRepair.now(p.x(), p.z()));
			return; // réparée à partir du tick en cours
		}
		if (b.level.getServer().getTickCount() % 5 == 0) {
			b.level.getServer().getPlayerList().getPlayers().forEach(b.bar::addPlayer);
			b.bar.setProgress(ready / (float) b.chunks.size());
			b.bar.setName(Component.translatable("message.arcanum.pvp.building", ready * 100 / b.chunks.size()));
		}
		if (b.checking && ArenaRepair.idle()) {
			Arcanum.LOGGER.info("Colisée prêt : {} tronçons en {} ms, {} blocs réparés", b.chunks.size(), (System.nanoTime() - b.start) / 1_000_000,
				ArenaRepair.fixed());
			b.bar.removeAllPlayers();
			build = null;
			b.then.accept(b.level);
		}
	}

	/** Message quand le ciel est pris. */
	public static Component skyMessage() {
		return Component.translatable("message.arcanum.pvp.sky_busy").withStyle(ChatFormatting.GOLD);
	}
}
