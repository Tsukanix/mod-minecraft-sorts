package com.tsukanix.arcanum.spell;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.arena.ArenaMaps;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Terre brûlée du Soleil volé (demande de Tommy-Jean, décembre 2026) : sur {@link #RADIUS} blocs autour du cratère, la
 * surface devient un désert calciné, et les bâtiments tombent en ruine.
 *
 * <p><b>Couches</b>, du centre vers l'extérieur (bord irrégulier entre {@link #EDGE_MIN} et {@link #RADIUS}) :
 * <ul>
 * <li>jusqu'à {@link #GLASS_RADIUS} : sol vitrifié (sable → verre, terre et pierre → roche noire, basalte, magma),
 * arbres vaporisés ;</li>
 * <li>jusqu'à {@link #SCORCH_RADIUS} : terre grossière et plaques de cendre, souches de basalte d'un bloc, troncs couchés ;</li>
 * <li>au-delà : terre morte, souches carbonisées de 1 à 3 blocs (bois de chêne noir écorcé), plus de troncs couchés.</li>
 * </ul>
 * Partout : plus d'herbe, de feuilles, de fleurs, de cultures, de lianes ni de neige. Le feu (feux au sol, braises de magma,
 * feux de camp qui fument) reste <b>dans le cratère et juste autour</b> : partout jusqu'au bord du cratère, de moins en
 * moins jusqu'à {@link #FIRE_RADIUS} blocs, plus rien au-delà (retour de Tommy-Jean). Il ne peut pas se propager : jamais
 * à moins de 2 blocs de ce qui brûle ; la plupart s'éteignent seuls, environ un sur cinq brûle pour toujours sur un bloc
 * de magma (sans tick : aucun coût).
 *
 * <p><b>Bâtiments</b> : les blocs construits (tout ce qui n'est ni du sol naturel, ni de la végétation, ni un tronc) sont
 * détruits par grappes de 3 × 3 × 3 (murs et toits effondrés, pas des trous isolés) : ~90 % près du cratère, ~10 % au
 * bord ; le haut et les blocs qui brûlent (planches, laine…) partent en premier. Restent intacts : minerais, eau et lave,
 * blocs incassables, blocs à inventaire (coffres, tonneaux…), bulles d'Égide et sanctuaires.
 *
 * <p><b>L'onde</b> (retour de Tommy-Jean) : la terre brûle <b>au passage du front de l'onde de choc</b>, qui part du centre
 * au moment de l'explosion et file à {@link #FRONT_SPEED} blocs par tick (50 blocs par seconde, ~20 s jusqu'au bord) :
 * derrière le front, le sol est brûlé ; devant, il est encore intact. Chaque colonne est traitée quand le front l'atteint
 * ({@link Wave}), dans le budget de {@link BulkEdits} (15 ms par tick), écritures sans mise à jour des voisins. Si le
 * budget ne suffit pas (beaucoup de tronçons chargés sur le cercle du front), le front visuel garde sa vitesse et le sol
 * rattrape son retard juste derrière (retard maximal noté dans le journal du serveur).
 *
 * <p>Seuls les tronçons chargés sont traités (jamais de chargement forcé) ; ceux qui se chargent plus tard (même des jours
 * après) le sont à leur premier chargement ; un tronçon qui se charge devant le front pendant l'onde attend le front. Les
 * zones (monde) et les tronçons déjà faits (tronçon) sont sauvegardés : la terre brûlée survit à un redémarrage. La
 * Stase ne la rembobine pas ; l'arbre du monde répare ce qui est près du centre ({@link BulkJournal}).
 */
public final class Wasteland {
	public static final int RADIUS = 1000;
	/** Le bord commence à s'effilocher ici (bruit) : la zone n'est pas un cercle parfait. */
	public static final int EDGE_MIN = 900;
	public static final int GLASS_RADIUS = 130;
	public static final int SCORCH_RADIUS = 450;
	/** Plus aucun feu, braise ni feu de camp au-delà (distance au centre de l'impact). */
	public static final int FIRE_RADIUS = 100;
	/** Vitesse du front de l'onde de choc, en blocs par tick : 2,5, soit 50 blocs par seconde. */
	public static final double FRONT_SPEED = 2.5;
	/** Bord du cratère (pour la ruine des bâtiments : ~90 % ici). */
	static final int CRATER = 68;
	/** Jusqu'ici, ce que la terre brûlée change est noté ({@link BulkJournal}) : l'arbre du monde peut le réparer. */
	static final int JOURNAL_RADIUS = 200;
	/** Cendre : poudre de béton grise et noire. */
	static final Block ASH_GRAY = Blocks.CONCRETE_POWDER.pick(DyeColor.GRAY);
	static final Block ASH_BLACK = Blocks.CONCRETE_POWDER.pick(DyeColor.BLACK);
	/** Hauteur maximale lue sous la surface d'une colonne (tours, falaises). */
	static final int MAX_SCAN = 96;

	/** Une zone de terre brûlée : centre de l'impact, graine du bruit, tick de l'impact (l'onde reprend après un redémarrage). */
	public record Zone(long id, int x, int y, int z, long start) {
		static final Codec<Zone> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.fieldOf("id").forGetter(Zone::id),
			Codec.INT.fieldOf("x").forGetter(Zone::x),
			Codec.INT.fieldOf("y").forGetter(Zone::y),
			Codec.INT.fieldOf("z").forGetter(Zone::z),
			Codec.LONG.optionalFieldOf("start", Long.MIN_VALUE / 2).forGetter(Zone::start)).apply(i, Zone::new)); // absent : zone d'avant, onde finie

		double distance(int bx, int bz) {
			double dx = bx - x;
			double dz = bz - z;
			return Math.sqrt(dx * dx + dz * dz);
		}

		/** Le tronçon touche-t-il la zone ? */
		boolean touches(int cx, int cz) {
			double nx = Math.max(Math.abs((cx << 4) + 8 - x) - 12, 0);
			double nz = Math.max(Math.abs((cz << 4) + 8 - z) - 12, 0);
			return nx * nx + nz * nz <= (double) RADIUS * RADIUS;
		}
	}

	/** Zones du monde (sauvegardées avec le monde). */
	public static final AttachmentType<List<Zone>> ZONES = AttachmentRegistry.create(Arcanum.id("wasteland_zones"),
		builder -> builder.persistent(Zone.CODEC.listOf()));
	/** Zones déjà appliquées à ce tronçon (sauvegardé avec le tronçon). */
	public static final AttachmentType<List<Long>> DONE = AttachmentRegistry.create(Arcanum.id("wasteland_done"),
		builder -> builder.persistent(Codec.LONG.listOf()));

	/** Tronçons chargés après coup, à traiter (on ne touche pas au monde pendant l'événement de chargement). */
	private static final Map<ServerLevel, ArrayDeque<Long>> LOADED = new HashMap<>();
	private static final Map<ServerLevel, LongOpenHashSet> QUEUED = new HashMap<>();
	/** Ondes en cours, par zone : la terre brûle au passage de leur front. */
	private static final Map<Long, Wave> WAVES = new HashMap<>();

	/** Statistiques (journal du serveur, tests). */
	private static long statChunks;
	private static long statBlocks;
	private static long statNanos;
	private static long statMaxNanos;

	private Wasteland() {
	}

	/** Brûle aussi les tronçons qui se chargent plus tard dans une zone déjà déclarée. */
	public static void init() {
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			List<Zone> zones = level.getAttached(ZONES);
			if (zones == null || zones.isEmpty()) {
				return;
			}
			int cx = chunk.getPos().x();
			int cz = chunk.getPos().z();
			List<Long> done = chunk.getAttached(DONE);
			for (Zone zone : zones) {
				if (zone.touches(cx, cz) && (done == null || !done.contains(zone.id()))) {
					long key = ChunkPos.pack(cx, cz);
					if (QUEUED.computeIfAbsent(level, l -> new LongOpenHashSet()).add(key)) {
						LOADED.computeIfAbsent(level, l -> new ArrayDeque<>()).add(key);
					}
					return;
				}
			}
		});
		Crater.init();
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			BulkEdits.submit(Wasteland::drainLoaded);
			for (ServerLevel level : server.getAllLevels()) {
				resume(level);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			LOADED.clear();
			QUEUED.clear();
			WAVES.clear();
		});
	}

	/**
	 * Nouvelle zone autour de l'impact : enregistrée dans le monde tout de suite, puis la terre brûle au passage du front de
	 * l'onde, qui part maintenant (même tick que l'explosion). Rien si l'option {@code stolenSun.wasteland} (ou
	 * {@code terrain}) est coupée.
	 */
	public static void create(ServerLevel level, BlockPos center) {
		if (!ArcanumConfig.stolenSunWasteland() || ArenaMaps.is(level)) { // dans le grand Colisée, tout se répare
			return;
		}
		Zone zone = new Zone(level.getRandom().nextLong(), center.getX(), center.getY(), center.getZ(), level.getGameTime());
		List<Zone> zones = new ArrayList<>();
		List<Zone> old = level.getAttached(ZONES);
		if (old != null) {
			zones.addAll(old);
		}
		zones.add(zone);
		level.setAttached(ZONES, zones);
		launch(level, zone);
		Arcanum.LOGGER.info("Terre brûlée : nouvelle zone de {} blocs autour de {}, l'onde part ({} blocs/s)", RADIUS,
			center.toShortString(), (int) (FRONT_SPEED * 20));
	}

	private static void launch(ServerLevel level, Zone zone) {
		Wave wave = new Wave(level, zone, zone.start(), null, null);
		WAVES.put(zone.id(), wave);
		BulkEdits.submitFirst(wave);
	}

	/** Partie relancée pendant une onde : elle reprend là où elle en est, à partir de l'heure de l'impact sauvegardée. */
	private static void resume(ServerLevel level) {
		List<Zone> zones = level.getAttached(ZONES);
		if (zones == null) {
			return;
		}
		for (Zone zone : zones) {
			double front = (level.getGameTime() - zone.start()) * FRONT_SPEED;
			if (front >= 0 && front < RADIUS + 50 && ArcanumConfig.stolenSunWasteland()) {
				launch(level, zone);
				Arcanum.LOGGER.info("Terre brûlée : l'onde reprend à {} blocs de {}, {}, {}", (int) front, zone.x(), zone.y(), zone.z());
			}
		}
	}

	/** Des tronçons chargés après coup attendent-ils d'être brûlés ? */
	public static boolean waiting() {
		for (LongOpenHashSet set : QUEUED.values()) {
			if (!set.isEmpty()) {
				return true;
			}
		}
		return false;
	}

	/** Ce tronçon attend-il ? On ne l'envoie pas aux joueurs avant : ils ne doivent pas le voir encore vert. */
	public static boolean waiting(LevelChunk chunk) {
		LongOpenHashSet set = chunk.getLevel() instanceof ServerLevel level ? QUEUED.get(level) : null;
		return set != null && set.contains(ChunkPos.pack(chunk.getPos().x(), chunk.getPos().z()));
	}

	/** Coffre posé sur un bloc d'améthyste, ou ce bloc : un sanctuaire, que rien ne touche. */
	static boolean sanctuary(LevelChunk chunk, BlockPos pos) {
		BlockState s = chunk.getBlockState(pos);
		return s.is(Blocks.CHEST) && chunk.getBlockState(pos.below()).is(Blocks.AMETHYST_BLOCK)
			|| s.is(Blocks.AMETHYST_BLOCK) && chunk.getBlockState(pos.above()).is(Blocks.CHEST);
	}

	/** Distance du point du tronçon le plus proche du centre de la zone. */
	static double chunkNear(Zone zone, int cx, int cz) {
		int x0 = cx << 4;
		int z0 = cz << 4;
		double dx = Math.max(Math.max(x0 - zone.x(), zone.x() - (x0 + 15)), 0);
		double dz = Math.max(Math.max(z0 - zone.z(), zone.z() - (z0 + 15)), 0);
		return Math.sqrt(dx * dx + dz * dz);
	}

	/**
	 * L'onde : à chaque tick, son front est à {@code (tick - départ) × FRONT_SPEED} blocs du centre. Les tronçons chargés
	 * que le front atteint entrent en travail ; chacun brûle ses colonnes (rangées par distance) dès que le front les a
	 * dépassées, puis ses troncs couchés, feux et feux de camp quand le front l'a traversé en entier. Les tronçons non chargés
	 * au passage du front attendent leur chargement. Tout tient dans le budget de {@link BulkEdits} : en cas de manque, les
	 * colonnes les plus proches du centre passent d'abord et le sol rattrape le front.
	 */
	static final class Wave implements BulkEdits.Job {
		final ServerLevel level;
		final Zone zone;
		final long start;
		/** Tests : seulement cette boîte, sans troncs couchés ni feux, et rien n'est marqué fait. */
		final BlockPos clipMin;
		final BlockPos clipMax;
		private final long[] order;
		private final double[] near;
		private int next;
		private final List<ChunkWork> active = new ArrayList<>();
		private final LongOpenHashSet activeKeys = new LongOpenHashSet();
		private final long t0 = System.nanoTime();
		private final long blocks0 = statBlocks;
		private int chunks;
		private double behind;
		private double maxBehind;
		private double maxBehindAt;

		Wave(ServerLevel level, Zone zone, long start, BlockPos clipMin, BlockPos clipMax) {
			this.level = level;
			this.zone = zone;
			this.start = start;
			this.clipMin = clipMin;
			this.clipMax = clipMax;
			List<double[]> cells = new ArrayList<>();
			if (clipMin != null) {
				for (int cx = clipMin.getX() >> 4; cx <= clipMax.getX() >> 4; cx++) {
					for (int cz = clipMin.getZ() >> 4; cz <= clipMax.getZ() >> 4; cz++) {
						cells.add(new double[] { chunkNear(zone, cx, cz), ChunkPos.pack(cx, cz) });
					}
				}
			} else {
				int r = (RADIUS >> 4) + 2;
				int ccx = zone.x() >> 4;
				int ccz = zone.z() >> 4;
				for (int dx = -r; dx <= r; dx++) {
					for (int dz = -r; dz <= r; dz++) {
						if (zone.touches(ccx + dx, ccz + dz)) {
							cells.add(new double[] { chunkNear(zone, ccx + dx, ccz + dz), ChunkPos.pack(ccx + dx, ccz + dz) });
						}
					}
				}
			}
			cells.sort((a, b) -> Double.compare(a[0], b[0]));
			order = new long[cells.size()];
			near = new double[cells.size()];
			for (int i = 0; i < order.length; i++) {
				near[i] = cells.get(i)[0];
				order[i] = (long) cells.get(i)[1];
			}
		}

		/** Rayon du front maintenant. */
		double front() {
			return Math.max(0L, level.getGameTime() - start) * FRONT_SPEED;
		}

		/** Retard du sol sur le front au dernier tick (blocs). */
		double behind() {
			return behind;
		}

		boolean owns(long key) {
			return activeKeys.contains(key);
		}

		boolean inClip(int x, int z) {
			return clipMin == null || (x >= clipMin.getX() && x <= clipMax.getX() && z >= clipMin.getZ() && z <= clipMax.getZ());
		}

		int topY() {
			return clipMin == null ? Integer.MAX_VALUE : clipMax.getY();
		}

		@Override
		public boolean step(long deadline) {
			double front = front();
			while (next < order.length && near[next] <= front) {
				long key = order[next++];
				LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
				if (chunk == null) {
					continue; // brûlera à son chargement
				}
				if (clipMin == null) {
					List<Long> done = chunk.getAttached(DONE);
					if (done != null && done.contains(zone.id())) {
						continue;
					}
				}
				active.add(new ChunkWork(this, chunk, key));
				activeKeys.add(key);
			}
			Iterator<ChunkWork> it = active.iterator();
			while (it.hasNext() && System.nanoTime() < deadline) {
				ChunkWork w = it.next();
				if (w.advance(front, deadline) != 0) {
					it.remove();
					activeKeys.remove(w.key);
				}
			}
			double lagging = front;
			for (ChunkWork w : active) {
				lagging = Math.min(lagging, w.pending());
			}
			behind = Math.max(0.0, front - lagging);
			if (behind > maxBehind) {
				maxBehind = behind;
				maxBehindAt = front;
			}
			if (next >= order.length && active.isEmpty()) {
				if (clipMin == null) {
					WAVES.remove(zone.id(), this);
					Arcanum.LOGGER.info("Terre brûlée : onde finie en {} s, {} tronçons chargés brûlés ({} blocs), retard maximal du sol"
						+ " sur le front {} blocs (front à {} blocs) ; les autres brûleront à leur chargement",
						(System.nanoTime() - t0) / 1_000_000_000L, chunks, statBlocks - blocks0, (int) Math.ceil(maxBehind),
						(int) maxBehindAt);
					logStats();
				}
				return true;
			}
			return false;
		}
	}

	/** Un tronçon que le front traverse : ses colonnes, rangées par distance au centre. */
	private static final class ChunkWork {
		final Wave wave;
		final LevelChunk chunk;
		final long key;
		final int cx;
		final int cz;
		final Pass pass;
		final int[] cols = new int[256];
		final double[] ds = new double[256];
		int ptr;
		long nanos;

		ChunkWork(Wave wave, LevelChunk chunk, long key) {
			this.wave = wave;
			this.chunk = chunk;
			this.key = key;
			this.cx = chunk.getPos().x();
			this.cz = chunk.getPos().z();
			long t = System.nanoTime();
			this.pass = new Pass(wave.level, wave.zone.id());
			pass.findSanctuaries(cx, cz);
			Integer[] idx = new Integer[256];
			double[] d = new double[256];
			for (int i = 0; i < 256; i++) {
				idx[i] = i;
				d[i] = wave.zone.distance((cx << 4) + (i & 15), (cz << 4) + (i >> 4));
			}
			Arrays.sort(idx, (a, b) -> Double.compare(d[a], d[b]));
			for (int i = 0; i < 256; i++) {
				cols[i] = idx[i];
				ds[i] = d[idx[i]];
			}
			pass.journal = wave.clipMin == null && ds[0] <= JOURNAL_RADIUS;
			nanos = System.nanoTime() - t;
		}

		/** Prochaine colonne à brûler (distance au centre). */
		double pending() {
			return ptr < 256 ? ds[ptr] : Double.MAX_VALUE;
		}

		/** 1 : fini ; 0 : en cours ; -1 : tronçon déchargé entre-temps (il brûlera en entier à son prochain chargement). */
		int advance(double front, long deadline) {
			if (wave.level.getChunkSource().getChunkNow(cx, cz) != chunk) {
				return -1;
			}
			if (wave.clipMin == null && Crater.pending(wave.level, key)) {
				return 0; // d'abord le cratère, ensuite on vitrifie son fond
			}
			long t = System.nanoTime();
			while (ptr < 256 && ds[ptr] <= front) {
				int c = cols[ptr];
				int x = (cx << 4) + (c & 15);
				int z = (cz << 4) + (c >> 4);
				if (wave.inClip(x, z)) {
					pass.scorchColumn(wave.zone, chunk, x, z, ds[ptr], wave.topY());
				}
				ptr++;
				if ((ptr & 15) == 0 && System.nanoTime() >= deadline) {
					break;
				}
			}
			nanos += System.nanoTime() - t;
			if (ptr < 256) {
				return 0;
			}
			if (wave.clipMin == null) {
				long t2 = System.nanoTime();
				pass.finishChunk(wave.zone, chunk);
				nanos += System.nanoTime() - t2;
				markDone(wave.zone, chunk, pass, nanos);
				wave.chunks++;
			}
			return 1;
		}
	}
	/** Travail permanent : les tronçons de zone chargés après coup. */
	private static boolean drainLoaded(long deadline) {
		for (Map.Entry<ServerLevel, ArrayDeque<Long>> e : LOADED.entrySet()) {
			ServerLevel level = e.getKey();
			ArrayDeque<Long> queue = e.getValue();
			LongOpenHashSet queued = QUEUED.get(level);
			Long key;
			while ((key = queue.poll()) != null) {
				if (queued != null) {
					queued.remove(key.longValue());
				}
				LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
				List<Zone> zones = level.getAttached(ZONES);
				if (chunk != null && zones != null) {
					int cx = chunk.getPos().x();
					int cz = chunk.getPos().z();
					for (Zone zone : zones) {
						if (!zone.touches(cx, cz)) {
							continue;
						}
						// Onde en cours : un tronçon devant le front l'attend (elle le prendra s'il est encore chargé), un
						// tronçon qu'elle traverse est à elle.
						Wave wave = WAVES.get(zone.id());
						if (wave != null && wave.level == level && (wave.owns(key) || chunkNear(zone, cx, cz) > wave.front())) {
							continue;
						}
						applyIfNeeded(level, zone, chunk);
					}
				}
				if (System.nanoTime() >= deadline) {
					return false;
				}
			}
		}
		return false; // ne se termine jamais (arrêté avec le serveur)
	}

	private static void applyIfNeeded(ServerLevel level, Zone zone, LevelChunk chunk) {
		List<Long> done = chunk.getAttached(DONE);
		if (done != null && done.contains(zone.id())) {
			return;
		}
		if (!ArcanumConfig.stolenSunWasteland() || ArenaMaps.is(level)) { // dans le grand Colisée, tout se répare
			return; // option coupée : le tronçon sera fait si on la remet
		}
		long t0 = System.nanoTime();
		Pass pass = new Pass(level, zone.id());
		pass.scorchChunk(zone, chunk);
		markDone(zone, chunk, pass, System.nanoTime() - t0);
	}

	/** Le tronçon est fait pour cette zone (sauvegardé avec lui) ; statistiques. */
	private static void markDone(Zone zone, LevelChunk chunk, Pass pass, long took) {
		List<Long> done = chunk.getAttached(DONE);
		List<Long> marked = new ArrayList<>();
		if (done != null) {
			marked.addAll(done);
		}
		marked.add(zone.id());
		chunk.setAttached(DONE, marked);
		statChunks++;
		statBlocks += pass.changed;
		statNanos += took;
		statMaxNanos = Math.max(statMaxNanos, took);
		if (statChunks % 500 == 0) {
			logStats();
		}
	}

	private static void logStats() {
		if (statChunks == 0) {
			return;
		}
		Arcanum.LOGGER.info("Terre brûlée : {} tronçons, {} blocs, {} µs en moyenne par tronçon, {} µs au plus", statChunks, statBlocks,
			statNanos / statChunks / 1000L, statMaxNanos / 1000L);
	}

	/** Pour les tests : tronçons faits et durée moyenne par tronçon (µs). */
	static long[] stats() {
		return new long[] { statChunks, statBlocks, statChunks == 0 ? 0 : statNanos / statChunks / 1000L, statMaxNanos / 1000L };
	}

	// ------------------------------------------------------------------ tests

	/**
	 * Tests : brûle les colonnes d'une boîte comme si elles étaient à {@code distance} blocs de l'impact (sans bord
	 * irrégulier), troncs couchés et feux compris. Retourne le nombre de blocs changés.
	 */
	static int scorchBox(ServerLevel level, BlockPos min, BlockPos max, double distance, long seed, boolean fires) {
		Pass pass = new Pass(level, seed);
		for (int x = min.getX(); x <= max.getX(); x++) {
			for (int z = min.getZ(); z <= max.getZ(); z++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
				if (chunk != null) {
					pass.column(chunk, x, z, distance, max.getY());
				}
			}
		}
		pass.settle();
		pass.fallenLogs();
		if (fires) {
			pass.fires(min, max, distance, (x, z) -> distance);
		}
		return pass.changed;
	}

	/**
	 * Tests : une onde qui part maintenant de {@code center}, limitée aux colonnes de la boîte (rien d'autre n'est touché,
	 * rien n'est sauvegardé).
	 */
	static Wave testWave(ServerLevel level, BlockPos center, BlockPos min, BlockPos max) {
		Wave wave = new Wave(level, new Zone(0x7E57L, center.getX(), center.getY(), center.getZ(), level.getGameTime()), level.getGameTime(), min, max);
		BulkEdits.submit(wave);
		return wave;
	}

	/** Tests : pose un feu au sol s'il ne peut rien enflammer autour (false sinon). */
	static boolean tryFire(ServerLevel level, BlockPos pos, boolean permanent) {
		Pass pass = new Pass(level, 0L);
		return pass.fire(pos, permanent);
	}

	// ------------------------------------------------------------------ le travail sur un tronçon

	/** Distance d'une colonne au centre de l'impact. */
	interface Distance {
		double at(int x, int z);
	}

	/** Chance de feu, de braise ou de feu de camp : 1 jusqu'au bord du cratère, puis de moins en moins, 0 à {@link #FIRE_RADIUS}. */
	static double fireChance(double d) {
		if (d <= CRATER) {
			return 1.0;
		}
		return d >= FIRE_RADIUS ? 0.0 : (FIRE_RADIUS - d) / (FIRE_RADIUS - CRATER);
	}

	private static final class Pass {
		final ServerLevel level;
		final long seed;
		final BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		/** Souches posées : (x, y du haut, z, bois). */
		final List<int[]> stumps = new ArrayList<>();
		final List<int[]> sanctuaries = new ArrayList<>();
		/** Blocs restés debout qui peuvent ne plus tenir (torches, portes, rails, panneaux, sable…). */
		final LongArrayFIFOQueue loose = new LongArrayFIFOQueue();
		int changed;
		/** Ce passage est noté pour l'arbre du monde. */
		boolean journal;

		Pass(ServerLevel level, long seed) {
			this.level = level;
			this.seed = seed;
		}

		/** Tout le tronçon d'un coup (tronçon chargé après le passage du front). */
		void scorchChunk(Zone zone, LevelChunk chunk) {
			int cx = chunk.getPos().x();
			int cz = chunk.getPos().z();
			findSanctuaries(cx, cz);
			for (int lx = 0; lx < 16; lx++) {
				for (int lz = 0; lz < 16; lz++) {
					int x = (cx << 4) + lx;
					int z = (cz << 4) + lz;
					scorchColumn(zone, chunk, x, z, zone.distance(x, z), Integer.MAX_VALUE);
				}
			}
			finishChunk(zone, chunk);
		}

		/** Une colonne (sanctuaires déjà trouvés) : bord effiloché, sanctuaire, puis le travail. */
		void scorchColumn(Zone zone, LevelChunk chunk, int x, int z, double d, int maxY) {
			double edge = EDGE_MIN + (RADIUS - EDGE_MIN) * noise(x / 96.0, z / 96.0, seed ^ 0xED6EL);
			if (d > edge) {
				return;
			}
			// Bord effiloché : sur les 60 derniers blocs, de moins en moins de colonnes touchées.
			if (d > edge - 60 && rnd(hash(seed ^ 0xF4DEL, x, 0, z)) < (d - (edge - 60)) / 60.0) {
				return;
			}
			if (inSanctuary(x, z)) {
				return;
			}
			column(chunk, x, z, d, maxY);
		}

		/** Quand toutes les colonnes du tronçon sont faites : troncs couchés, feux (près du cratère), feu de camp. */
		void finishChunk(Zone zone, LevelChunk chunk) {
			int cx = chunk.getPos().x();
			int cz = chunk.getPos().z();
			settle();
			for (HangingEntity e : level.getEntitiesOfClass(HangingEntity.class,
					new AABB(cx << 4, level.getMinY(), cz << 4, (cx << 4) + 16, level.getMaxY() + 1, (cz << 4) + 16).inflate(1), e -> !e.survives())) {
				e.discard(); // cadre ou tableau dont le mur est tombé : sans rien laisser
			}
			fallenLogs();
			double dc = chunkNear(zone, cx, cz);
			fires(new BlockPos(cx << 4, 0, cz << 4), new BlockPos((cx << 4) + 15, 0, (cz << 4) + 15), dc, zone::distance);
			campfire(dc, cx, cz);
		}

		/** Ce qui ne tient plus disparaît tout de suite, sans objet. */
		void settle() {
			changed += NoDrops.settle(level, loose);
		}

		/** Sanctuaires (coffre posé sur un bloc d'améthyste) de ce tronçon et des voisins chargés : jamais touchés. */
		private void findSanctuaries(int cx, int cz) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					LevelChunk c = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
					if (c == null) {
						continue;
					}
					for (Map.Entry<BlockPos, BlockEntity> e : c.getBlockEntities().entrySet()) {
						BlockPos p = e.getKey();
						if (c.getBlockState(p).is(Blocks.CHEST) && c.getBlockState(p.below()).is(Blocks.AMETHYST_BLOCK)) {
							sanctuaries.add(new int[] { p.getX(), p.getZ() });
						}
					}
				}
			}
		}

		private boolean inSanctuary(int x, int z) {
			for (int[] s : sanctuaries) {
				if (Math.abs(x - s[0]) <= 4 && Math.abs(z - s[1]) <= 4) {
					return true;
				}
			}
			return false;
		}

		// ---------- une colonne ----------

		void column(LevelChunk chunk, int x, int z, double d, int maxY) {
			int top = Math.min(maxY, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15));
			int min = Math.max(level.getMinY(), top - MAX_SCAN);
			int[] logs = new int[16];
			int logCount = 0;
			int[] built = new int[32];
			int builtCount = 0;
			int ground = Integer.MIN_VALUE;
			int stop = min;
			for (int y = top; y >= min; y--) {
				BlockState s = get(chunk, x, y, z);
				if (s.isAir()) {
					continue;
				}
				if (!s.getFluidState().isEmpty()) {
					stop = y; // eau, lave, bloc noyé : la colonne s'arrête là
					break;
				}
				if (s.is(BlockTags.LOGS)) {
					if (logCount == logs.length) {
						logs = Arrays.copyOf(logs, logCount * 2);
					}
					logs[logCount++] = y;
					continue;
				}
				if (isGround(s, chunk, x, y, z)) {
					ground = y;
					stop = y;
					break;
				}
				if (isVegetation(s)) {
					if (editable(s)) {
						set(x, y, z, Blocks.AIR.defaultBlockState());
					}
					continue;
				}
				if (editable(s)) {
					if (builtCount == built.length) {
						built = Arrays.copyOf(built, builtCount * 2);
					}
					built[builtCount++] = y;
				} else if (s.hasBlockEntity()) {
					loose.enqueue(BlockPos.asLong(x, y, z)); // panneau, lit, bannière : il part si son support part
				}
			}

			// Arbres : souche de 0 à 3 blocs (tronc continu depuis le sol), le reste disparaît.
			int stumpHeight = d < GLASS_RADIUS ? 0 : d < SCORCH_RADIUS ? 1 : 1 + (int) (rnd(hash(seed ^ 0x57A3L, x, 0, z)) * 3);
			BlockState wood = (d < SCORCH_RADIUS ? Blocks.BASALT : Blocks.STRIPPED_DARK_OAK_LOG).defaultBlockState()
				.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
			int stumpTop = Integer.MIN_VALUE;
			if (logCount > 0) {
				Arrays.sort(logs, 0, logCount);
				int expected = stop + 1;
				for (int i = 0; i < logCount; i++) {
					int y = logs[i];
					BlockState s = get(chunk, x, y, z);
					if (!editable(s)) {
						continue;
					}
					boolean trunk = ground != Integer.MIN_VALUE && y == expected && y - ground <= stumpHeight;
					if (trunk) {
						expected++;
						set(x, y, z, wood);
						stumpTop = y;
					} else {
						set(x, y, z, Blocks.AIR.defaultBlockState());
					}
				}
			}
			if (stumpTop != Integer.MIN_VALUE) {
				stumps.add(new int[] { x, stumpTop, z, d < SCORCH_RADIUS ? 0 : 1, (int) d });
			}

			// Bâtiments : grappes 3 × 3 × 3 effondrées, plus près du cratère, en hauteur et pour ce qui brûle.
			double p = ruinChance(d);
			for (int i = 0; i < builtCount; i++) {
				int y = built[i];
				BlockState s = get(chunk, x, y, z);
				double chance = p + Math.min(0.15, Math.max(0, y - stop) * 0.015);
				if (s.ignitedByLava()) {
					chance = chance * 1.3 + 0.05;
				}
				double v = rnd(hash(seed ^ 0xB1D6L, Math.floorDiv(x, 3), Math.floorDiv(y, 3), Math.floorDiv(z, 3)));
				if (v < chance) {
					if (set(x, y, z, Blocks.AIR.defaultBlockState())) {
						// Au bord du tronçon : le voisin, peut-être déjà traité, tenait peut-être à ce bloc.
						int lx = x & 15;
						int lz = z & 15;
						if (lx == 0 || lx == 15) {
							loose.enqueue(BlockPos.asLong(lx == 0 ? x - 1 : x + 1, y, z));
						}
						if (lz == 0 || lz == 15) {
							loose.enqueue(BlockPos.asLong(x, y, lz == 0 ? z - 1 : z + 1));
						}
					}
				} else if (NoDrops.fragile(s)) {
					loose.enqueue(BlockPos.asLong(x, y, z));
				}
			}

			if (ground != Integer.MIN_VALUE) {
				scorchGround(chunk, x, ground, z, d);
			}
		}

		/** ~90 % au bord du cratère, ~10 % à 1000 blocs (courbe douce). */
		static double ruinChance(double d) {
			double t = Math.max(0, Math.min(1, (d - CRATER) / (RADIUS - CRATER)));
			t = t * t * (3 - 2 * t);
			return 0.9 - 0.8 * t;
		}

		private void scorchGround(LevelChunk chunk, int x, int y, int z, double d) {
			BlockState s = get(chunk, x, y, z);
			if (!editable(s)) {
				return;
			}
			double r = rnd(hash(seed ^ 0x6A0DL, x, y, z));
			boolean soil = isSoil(s);
			if (d < GLASS_RADIUS) {
				if (s.is(BlockTags.SAND)) {
					set(x, y, z, Blocks.GLASS.defaultBlockState());
					BlockState below = get(chunk, x, y - 1, z);
					if (below.is(BlockTags.SAND) && editable(below)) {
						set(x, y - 1, z, Blocks.GLASS.defaultBlockState());
					}
				} else if (soil || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.GRAVEL) || s.is(Blocks.SNOW_BLOCK)) {
					// Braises de magma : seulement dans le cratère et juste autour (de moins en moins jusqu'à FIRE_RADIUS).
					BlockState out = r < 0.04 * fireChance(d) ? Blocks.MAGMA_BLOCK.defaultBlockState()
						: r < 0.26 ? Blocks.BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y)
						: r < 0.85 ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
					if (soil || r < 0.6) {
						set(x, y, z, out);
					}
				}
				return;
			}
			if (s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)) {
				set(x, y, z, Blocks.DIRT.defaultBlockState());
				return;
			}
			if (!soil) {
				return;
			}
			double ash = noise(x / 11.0, z / 11.0, seed ^ 0xA5AL);
			if (d < SCORCH_RADIUS) {
				if (ash > 0.66) {
					set(x, y, z, (r < 0.5 ? ASH_GRAY : ASH_BLACK).defaultBlockState());
				} else if (!s.is(Blocks.COARSE_DIRT)) {
					set(x, y, z, Blocks.COARSE_DIRT.defaultBlockState());
				}
			} else {
				if (ash > 0.78) {
					set(x, y, z, ASH_GRAY.defaultBlockState());
				} else if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.MYCELIUM) || s.is(Blocks.MOSS_BLOCK)
						|| s.is(Blocks.DIRT_PATH) || s.is(Blocks.FARMLAND)) {
					set(x, y, z, (r < 0.45 ? Blocks.COARSE_DIRT : Blocks.DIRT).defaultBlockState());
				}
			}
		}

		// ---------- troncs couchés, feux, braises fumantes ----------

		void fallenLogs() {
			for (int[] st : stumps) {
				double chance = st[3] == 0 ? 0.12 : 0.28;
				long h = hash(seed ^ 0xFA11L, st[0], st[1], st[2]);
				if (rnd(h) >= chance) {
					continue;
				}
				Direction dir = Direction.from2DDataValue((int) ((h >>> 20) & 3));
				int length = 2 + (int) ((h >>> 24) % 3);
				BlockState wood = (st[3] == 0 ? Blocks.BASALT : Blocks.STRIPPED_DARK_OAK_LOG).defaultBlockState()
					.setValue(RotatedPillarBlock.AXIS, dir.getAxis());
				int sx = st[0] + dir.getStepX() * 2;
				int sz = st[2] + dir.getStepZ() * 2;
				int y = Integer.MIN_VALUE;
				List<int[]> cells = new ArrayList<>();
				for (int i = 0; i < length; i++) {
					int x = sx + dir.getStepX() * i;
					int z = sz + dir.getStepZ() * i;
					LevelChunk c = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
					if (c == null) {
						break;
					}
					int gy = c.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1;
					if (y == Integer.MIN_VALUE) {
						y = gy;
					}
					if (gy != y || !get(c, x, gy, z).isAir() || !isGround(get(c, x, gy - 1, z), c, x, gy - 1, z)) {
						break;
					}
					cells.add(new int[] { x, z });
				}
				if (cells.size() >= 2) {
					for (int[] cell : cells) {
						set(cell[0], y, cell[1], wood);
					}
				}
			}
		}

		/**
		 * Quelques feux dans la boîte (un tronçon), seulement dans le cratère et juste autour : chaque emplacement tiré est
		 * gardé avec la chance {@link #fireChance} de sa propre distance. {@code d} : point le plus proche de la boîte.
		 */
		void fires(BlockPos min, BlockPos max, double d, Distance dist) {
			if (d >= FIRE_RADIUS) {
				return;
			}
			int count = 2;
			int w = max.getX() - min.getX() + 1;
			int l = max.getZ() - min.getZ() + 1;
			int placed = 0;
			for (int tries = 0; tries < count * 4 && placed < count; tries++) {
				long h = hash(seed ^ 0xF1AEL, min.getX() + tries, tries, min.getZ());
				int x = min.getX() + (int) Math.floorMod(h, (long) w);
				int z = min.getZ() + (int) Math.floorMod(h >>> 16, (long) l);
				if (rnd(h >>> 4) >= fireChance(dist.at(x, z))) {
					continue;
				}
				LevelChunk c = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
				if (c == null) {
					continue;
				}
				int y = c.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1;
				if (fire(new BlockPos(x, y, z), rnd(h >>> 8) < 0.2)) {
					placed++;
				}
			}
		}

		/**
		 * Un feu au sol, seulement si rien ne peut brûler autour (2 blocs de côté, de 1 sous le sol à 5 au-dessus) : il ne
		 * peut donc pas se propager. Permanent : le sol devient magma et le feu n'a pas de tick (il ne bouge plus, coût nul).
		 * Sinon le jeu le fait vivre (tick programmé) et il s'éteint seul en ~10–30 s.
		 */
		boolean fire(BlockPos pos, boolean permanent) {
			BlockPos below = pos.below();
			if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir() || Wards.protects(level, pos)) {
				return false;
			}
			BlockState ground = level.getBlockState(below);
			if (!ground.isFaceSturdy(level, below, Direction.UP) || ground.ignitedByLava()) {
				return false;
			}
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					for (int dy = -1; dy <= 5; dy++) {
						m.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
						if (!level.isLoaded(m) || level.getBlockState(m).ignitedByLava()) {
							return false;
						}
					}
				}
			}
			if (permanent && editable(ground) && isGround(ground, null, below.getX(), below.getY(), below.getZ())) {
				set(below.getX(), below.getY(), below.getZ(), Blocks.MAGMA_BLOCK.defaultBlockState());
			}
			if (!set(pos.getX(), pos.getY(), pos.getZ(), Blocks.FIRE.defaultBlockState())) {
				return false;
			}
			if (!permanent) {
				level.scheduleTick(pos, Blocks.FIRE, 30 + (int) Math.floorMod(hash(seed, pos.getX(), pos.getY(), pos.getZ()), 30L));
			}
			return true;
		}

		/**
		 * Près du cratère, un tronçon sur trois fume : feu de camp allumé (il ne propage rien) sur une souche s'il y en a,
		 * sinon sur le sol ; de plus en plus rare jusqu'à {@link #FIRE_RADIUS} blocs, plus rien au-delà.
		 */
		void campfire(double d, int cx, int cz) {
			if (d >= FIRE_RADIUS || rnd(hash(seed ^ 0xCA3FL, cx, 0, cz)) >= 0.3 * fireChance(d)) {
				return;
			}
			BlockPos pos;
			if (!stumps.isEmpty()) {
				int[] st = stumps.get((int) Math.floorMod(hash(seed, cx, 1, cz), (long) stumps.size()));
				pos = new BlockPos(st[0], st[1] + 1, st[2]);
			} else {
				LevelChunk c = level.getChunkSource().getChunkNow(cx, cz);
				if (c == null) {
					return;
				}
				long h = hash(seed ^ 0xCA4FL, cx, 2, cz);
				int x = (cx << 4) + (int) Math.floorMod(h, 16L);
				int z = (cz << 4) + (int) Math.floorMod(h >>> 8, 16L);
				pos = new BlockPos(x, c.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1, z);
				BlockPos below = pos.below();
				if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) || level.getBlockState(below).ignitedByLava()) {
					return;
				}
			}
			if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir() || Wards.protects(level, pos)) {
				return;
			}
			if (level.setBlock(pos, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), Block.UPDATE_CLIENTS)) {
				changed++;
			}
		}

		// ---------- lecture et écriture ----------

		private BlockState get(LevelChunk chunk, int x, int y, int z) {
			m.set(x, y, z);
			if (chunk == null || (x >> 4) != chunk.getPos().x() || (z >> 4) != chunk.getPos().z()) {
				return level.isLoaded(m) ? level.getBlockState(m) : Blocks.AIR.defaultBlockState();
			}
			return chunk.getBlockState(m);
		}

		private boolean set(int x, int y, int z, BlockState state) {
			BlockPos pos = new BlockPos(x, y, z);
			if (!level.isInWorldBounds(pos) || Wards.protects(level, pos)) {
				return false;
			}
			BlockState before = journal ? level.getBlockState(pos) : null;
			if (!level.setBlock(pos, state, BulkEdits.FLAGS)) {
				return false;
			}
			if (journal) {
				BulkJournal.record(level, pos.asLong(), before, state);
			}
			changed++;
			return true;
		}

		// ---------- classement des blocs ----------

		private static boolean editable(BlockState s) {
			return BulkEdits.Writer.editable(s);
		}

		static boolean isSoil(BlockState s) {
			return s.is(BlockTags.DIRT) || s.is(BlockTags.GRASS_BLOCKS) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.MYCELIUM)
				|| s.is(Blocks.COARSE_DIRT) || s.is(Blocks.ROOTED_DIRT) || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.MUD) || s.is(Blocks.DIRT_PATH)
				|| s.is(Blocks.FARMLAND);
		}

		/**
		 * Sol naturel : terre, sable, pierre, gravier, argile, terre cuite, grès, neige et glace en bloc, minerais, et ce que
		 * la terre brûlée elle-même pose (roche noire, basalte, magma, poudre de béton ; le verre seulement posé sur du sol).
		 */
		private boolean isGround(BlockState s, LevelChunk chunk, int x, int y, int z) {
			if (isSoil(s) || s.is(BlockTags.SUBSTRATE_OVERWORLD) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.TERRACOTTA)
					|| s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE)
					|| s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.ICE) || s.is(Blocks.PACKED_ICE)
					|| s.is(Blocks.BLUE_ICE) || s.is(Blocks.CALCITE) || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.BEDROCK)
					|| s.is(Blocks.OBSIDIAN) || s.is(Blocks.BLACKSTONE) || s.is(Blocks.BASALT) || s.is(Blocks.MAGMA_BLOCK)
					|| s.is(ASH_GRAY) || s.is(ASH_BLACK)) {
				return true;
			}
			String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
			if (path.endsWith("_ore") || path.equals("ancient_debris")) {
				return true;
			}
			if (s.is(Blocks.GLASS) && chunk != null) {
				BlockState below = get(chunk, x, y - 1, z);
				return below.is(BlockTags.SAND) || below.is(Blocks.GLASS) || below.is(BlockTags.BASE_STONE_OVERWORLD);
			}
			return false;
		}

		/** Végétation : feuilles, herbes, fleurs, cultures, pousses, lianes, neige posée, cactus, bambous, champignons géants… */
		static boolean isVegetation(BlockState s) {
			if (s.is(BlockTags.LEAVES) || s.is(BlockTags.REPLACEABLE_BY_TREES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS)
					|| s.is(BlockTags.CROPS) || s.is(Blocks.SNOW) || s.is(Blocks.FIRE)) {
				return true;
			}
			if (s.canBeReplaced() && s.getFluidState().isEmpty()) {
				return true;
			}
			return s.is(Blocks.CACTUS) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.BAMBOO) || s.is(Blocks.BAMBOO_SAPLING)
				|| s.is(Blocks.PUMPKIN) || s.is(Blocks.MELON) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK)
				|| s.is(Blocks.MUSHROOM_STEM) || s.is(Blocks.MANGROVE_ROOTS) || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.COCOA)
				|| s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.AZALEA) || s.is(Blocks.FLOWERING_AZALEA) || s.is(Blocks.BIG_DRIPLEAF)
				|| s.is(Blocks.BIG_DRIPLEAF_STEM) || s.is(Blocks.SMALL_DRIPLEAF) || s.is(Blocks.HANGING_ROOTS) || s.is(Blocks.BROWN_MUSHROOM)
				|| s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.CAVE_VINES) || s.is(Blocks.CAVE_VINES_PLANT);
		}
	}

	// ------------------------------------------------------------------ hasard et bruit (déterministes)

	static long hash(long seed, int x, int y, int z) {
		long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
		h ^= h >>> 33;
		h *= 0xFF51AFD7ED558CCDL;
		h ^= h >>> 33;
		h *= 0xC4CEB9FE1A85EC53L;
		h ^= h >>> 33;
		return h;
	}

	/** De 0 (inclus) à 1 (exclu). */
	static double rnd(long h) {
		return (h >>> 11) * 0x1.0p-53;
	}

	/** Bruit de valeurs lissé, de 0 à 1. */
	static double noise(double x, double z, long seed) {
		int x0 = (int) Math.floor(x);
		int z0 = (int) Math.floor(z);
		double tx = x - x0;
		double tz = z - z0;
		tx = tx * tx * (3 - 2 * tx);
		tz = tz * tz * (3 - 2 * tz);
		double a = rnd(hash(seed, x0, 0, z0));
		double b = rnd(hash(seed, x0 + 1, 0, z0));
		double c = rnd(hash(seed, x0, 0, z0 + 1));
		double d = rnd(hash(seed, x0 + 1, 0, z0 + 1));
		return (a + (b - a) * tx) * (1 - tz) + (c + (d - c) * tx) * tz;
	}
}
