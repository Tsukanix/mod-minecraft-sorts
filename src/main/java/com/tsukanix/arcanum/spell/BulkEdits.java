package com.tsukanix.arcanum.spell;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.city.Hautaccord;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Modifications de terrain <b>en masse</b> (vague 8b : Foreuse titan aussi large que le Soleil volé, glace de la Lune
 * volée) : des centaines de milliers de blocs sans geler le serveur.
 * <ul>
 * <li>au plus {@link #BUDGET_NANOS} de travail par tick, pour tous les travaux réunis ; le reste attend le tick suivant ;</li>
 * <li>les permissions (protection du spawn, mods de claims) sont demandées une seule fois par chunk ;</li>
 * <li>lecture directe dans le chunk déjà chargé (jamais de chargement ni de génération) ;</li>
 * <li>écriture sans mise à jour des voisins, sans objets, sans effets de bord ({@link #FLAGS}) : seul le client est prévenu
 * (paquets groupés par section), la lumière est recalculée par le jeu sur son propre fil ;</li>
 * <li>la Stase ne restaure pas ces blocs : il y en a trop. Un sort qui appelle {@link Writer#journal()} les note dans {@link BulkJournal},
 * dont l'arbre du monde se sert pour réparer.</li>
 * </ul>
 * Mêmes interdits que {@link SpellWorldEdits} : entités de bloc, blocs incassables, liste noire, option {@code terrain}.
 */
public final class BulkEdits {
	/** Temps de travail maximal par tick (tous travaux confondus). */
	public static final long BUDGET_NANOS = 15_000_000L;
	public static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
	private static final List<Job> JOBS = new ArrayList<>();

	/** Un travail découpé : il avance jusqu'à l'échéance donnée et dit s'il a fini. */
	public interface Job {
		/** @param deadline échéance en {@link System#nanoTime()} ; retourne true quand tout est fait */
		boolean step(long deadline);
	}

	private BulkEdits() {
	}

	/** Branche l'avancement des chantiers à chaque tick et leur abandon à l'arrêt du serveur. */
	public static void init() {
		BulkJournal.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> JOBS.clear());
	}

	/** Confie un grand chantier : il avance un peu à chaque tick, sans bloquer le serveur. */
	public static void submit(Job job) {
		JOBS.add(job);
	}

	/** Travail urgent : il passe avant ceux qui sont déjà là (l'onde de choc ne doit pas attendre). */
	static void submitFirst(Job job) {
		JOBS.addFirst(job);
	}

	/** Nombre de chantiers en cours. */
	public static int pending() {
		return JOBS.size();
	}

	private static void tick() {
		if (JOBS.isEmpty()) {
			return;
		}
		long deadline = System.nanoTime() + BUDGET_NANOS;
		Iterator<Job> it = JOBS.iterator();
		while (it.hasNext() && System.nanoTime() < deadline) {
			Job job = it.next();
			try {
				if (job.step(deadline)) {
					it.remove();
				}
			} catch (RuntimeException e) {
				Arcanum.LOGGER.error("Travail de terrain en masse arrêté", e);
				it.remove();
			}
		}
	}

	/** Lecture et écriture rapides pour un lanceur, avec les permissions mises en cache par chunk. */
	public static final class Writer {
		private final ServerPlayer caster;
		private final ServerLevel level;
		/** 0 = pas encore demandé, 1 = permis, 2 = refusé ou non chargé. */
		private final Long2ByteOpenHashMap gate = new Long2ByteOpenHashMap();
		private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
		private long chunkKey = Long.MIN_VALUE;
		private LevelChunk chunk;
		private int changed;
		private boolean journal;

		public Writer(ServerPlayer caster) {
			this.caster = caster;
			this.level = caster.level();
		}

		/** Note ce qui est changé, pour l'arbre du monde ({@link BulkJournal}). */
		public Writer journal() {
			journal = true;
			return this;
		}

		public ServerLevel level() {
			return level;
		}

		/** Blocs changés jusqu'ici. */
		public int changed() {
			return changed;
		}

		/** Le chunk de (x, z) est-il chargé et le lanceur a-t-il le droit d'y toucher ? Demandé une fois par chunk. */
		public boolean allowed(int x, int z) {
			long key = ChunkPos.pack(x >> 4, z >> 4);
			byte g = gate.get(key);
			if (g == 0) {
				probe.set(x, level.getSeaLevel(), z);
				boolean ok = ArcanumConfig.terrain() && !Hautaccord.near(level, x, z) && level.isLoaded(probe) && caster.mayBuild() && level.mayInteract(caster, probe)
					&& PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, caster, probe.immutable(),
						Blocks.STONE.defaultBlockState(), null);
				g = ok ? (byte) 1 : (byte) 2;
				gate.put(key, g);
			}
			return g == 1;
		}

		/** Oublie la réponse de {@link #allowed} pour ce tronçon (il vient de se charger). */
		public void forget(int chunkX, int chunkZ) {
			gate.remove(ChunkPos.pack(chunkX, chunkZ));
			chunkKey = Long.MIN_VALUE;
		}

		/** Bloc lu directement dans le chunk (chargé : vérifier {@link #allowed} d'abord). */
		public BlockState get(BlockPos pos) {
			long key = ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4);
			if (key != chunkKey || chunk == null) {
				chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
				chunkKey = key;
			}
			BlockState state = chunk == null ? Blocks.AIR.defaultBlockState() : chunk.getBlockState(pos);
			if (state.is(Blocks.BARRIER)) {
				Ramparts.struck(level, pos, caster); // un sort de masse atteint un mur levé
			}
			return state;
		}

		/** Un sort peut-il changer ce bloc en masse ? */
		public static boolean editable(BlockState state) {
			return !state.hasBlockEntity() && !SpellWorldEdits.isBlacklisted(state.getBlock()) && state.getBlock().defaultDestroyTime() >= 0;
		}

		/** Écriture rapide (déjà vérifiée avec {@link #allowed} et {@link #editable}). */
		public boolean set(BlockPos pos, BlockState state) {
			if (!level.isInWorldBounds(pos) || Wards.protects(level, pos)) { // vague 10 : Égide
				return false;
			}
			BlockState before = journal ? level.getBlockState(pos) : null;
			if (!level.setBlock(pos, state, FLAGS)) {
				return false;
			}
			if (journal) {
				BulkJournal.record(level, pos.asLong(), before, state);
			}
			changed++;
			return true;
		}
	}
}
