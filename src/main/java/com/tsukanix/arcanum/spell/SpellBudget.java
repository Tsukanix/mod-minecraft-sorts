package com.tsukanix.arcanum.spell;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.tsukanix.arcanum.Arcanum;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Budget anti-lag des modifications de blocs par les sorts (docs/PROMPT-OPTIMISATION.md, issue #29).
 *
 * <ul>
 * <li>Chaque joueur peut modifier {@link #PLAYER_BLOCKS_PER_TICK} blocs tout de suite par tick.</li>
 * <li>Au-delà, les changements vont dans une file, vidée à {@link #QUEUE_BLOCKS_PER_TICK} blocs par tick (tous joueurs).</li>
 * <li>La file est plafonnée à {@link #QUEUE_MAX} : au-delà, les changements sont refusés (le sort est trop gourmand).</li>
 * <li>Blocs qui tombent (FallingBlockEntity) : {@link #PLAYER_FALLS_PER_TICK} par joueur et par tick.</li>
 * </ul>
 * Toutes les constantes seront réglables par la config plus tard.
 */
public final class SpellBudget {
	public static final int PLAYER_BLOCKS_PER_TICK = 256;
	public static final int QUEUE_BLOCKS_PER_TICK = 2_000;
	public static final int QUEUE_MAX = 200_000;
	public static final int PLAYER_FALLS_PER_TICK = 16;

	private record Pending(UUID caster, ResourceKey<Level> dimension, BlockPos pos, BlockState state, int flags) {
	}

	private static final class Usage {
		long tick = -1;
		int blocks;
		int falls;
	}

	private static final Map<UUID, Usage> USAGE = new HashMap<>();
	private static final Deque<Pending> QUEUE = new ArrayDeque<>();
	/** Positions en file, par dimension, pour ne pas mettre deux fois le même bloc en attente. */
	private static final Map<ResourceKey<Level>, LongOpenHashSet> PENDING = new HashMap<>();
	private static long now;
	private static boolean warned;

	private SpellBudget() {
	}

	/** Branche la file des blocs en attente. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(SpellBudget::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			QUEUE.clear();
			PENDING.clear();
			USAGE.clear();
		});
	}

	private static Usage usage(ServerPlayer player) {
		Usage u = USAGE.computeIfAbsent(player.getUUID(), id -> new Usage());
		if (u.tick != now) {
			u.tick = now;
			u.blocks = 0;
			u.falls = 0;
		}
		return u;
	}

	static boolean tryUse(ServerPlayer player, int blocks) {
		Usage u = usage(player);
		if (u.blocks + blocks > PLAYER_BLOCKS_PER_TICK) {
			return false;
		}
		u.blocks += blocks;
		return true;
	}

	static boolean tryFall(ServerPlayer player) {
		Usage u = usage(player);
		if (u.falls >= PLAYER_FALLS_PER_TICK) {
			return false;
		}
		u.falls++;
		return true;
	}

	static boolean enqueue(ServerPlayer player, BlockPos pos, BlockState state, int flags) {
		if (QUEUE.size() >= QUEUE_MAX) {
			if (!warned) {
				warned = true;
				Arcanum.LOGGER.warn("File de blocs des sorts pleine ({}) : changements refusés. Un sort est trop gourmand.", QUEUE_MAX);
			}
			return false;
		}
		if (!PENDING.computeIfAbsent(player.level().dimension(), k -> new LongOpenHashSet()).add(pos.asLong())) {
			return false;
		}
		QUEUE.addLast(new Pending(player.getUUID(), player.level().dimension(), pos.immutable(), state, flags));
		return true;
	}

	/** Ce bloc attend-il déjà dans la file ? */
	static boolean isPending(ServerLevel level, BlockPos pos) {
		LongOpenHashSet set = PENDING.get(level.dimension());
		return set != null && set.contains(pos.asLong());
	}

	/** Nombre de changements en attente (debug, HUD). */
	public static int queued() {
		return QUEUE.size();
	}

	private static void tick(MinecraftServer server) {
		now++;
		if (QUEUE.isEmpty()) {
			warned = false;
			return;
		}
		int done = 0;
		while (done < QUEUE_BLOCKS_PER_TICK && !QUEUE.isEmpty()) {
			Pending p = QUEUE.pollFirst();
			LongOpenHashSet set = PENDING.get(p.dimension());
			if (set != null) {
				set.remove(p.pos().asLong());
			}
			ServerPlayer caster = server.getPlayerList().getPlayer(p.caster());
			done++;
			// Lanceur parti : ses changements en attente sont abandonnés. Sinon, revérifier (le monde a pu changer).
			if (caster == null || caster.level().dimension() != p.dimension() || !new SpellWorldEdits(caster).canEdit(p.pos())) {
				continue;
			}
			SpellWorldEdits.applyNow(caster, p.pos(), p.state(), p.flags());
		}
		if (USAGE.size() > 64) {
			USAGE.values().removeIf(u -> u.tick < now - 20);
		}
	}
}
