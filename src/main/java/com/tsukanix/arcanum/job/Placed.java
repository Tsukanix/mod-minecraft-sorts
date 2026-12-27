package com.tsukanix.arcanum.job;

import java.util.List;

import com.mojang.serialization.Codec;
import com.tsukanix.arcanum.Arcanum;

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Les blocs posés par un joueur, pour les métiers : ils ne rapportent rien, un arbre ne s'abat pas à travers une maison en bois, et un
 * filon ne traverse pas un mur. Gardé avec chaque tronçon ; les plus vieux s'oublient au-delà de {@link #MAX}.
 */
public final class Placed {
	private static final int MAX = 4096;
	private static final AttachmentType<LongLinkedOpenHashSet> DATA = AttachmentRegistry.create(Arcanum.id("placed"),
		b -> b.persistent(Codec.LONG.listOf().xmap(LongLinkedOpenHashSet::new, List::copyOf)));

	private Placed() {
	}

	static void init() {
		// La classe chargée, l'attachement est déclaré avant le premier monde.
	}

	/** Un joueur vient de poser ce bloc. */
	public static void mark(ServerLevel level, BlockPos pos) {
		if (!counts(level.getBlockState(pos))) {
			return;
		}
		var chunk = level.getChunkAt(pos);
		LongLinkedOpenHashSet set = chunk.getAttachedOrElse(DATA, null);
		if (set == null) {
			set = new LongLinkedOpenHashSet();
		}
		set.addAndMoveToLast(pos.asLong());
		while (set.size() > MAX) {
			set.removeFirstLong();
		}
		chunk.setAttached(DATA, set);
		chunk.markUnsaved();
	}

	/** Seulement ce qu'un métier récolte : une maison de verre ou de laine ne coûte rien. */
	private static boolean counts(BlockState state) {
		return state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.LOGS) || state.is(BlockTags.MINEABLE_WITH_SHOVEL);
	}

	/** Posé par un joueur ? */
	static boolean is(ServerLevel level, BlockPos pos) {
		LongLinkedOpenHashSet set = level.getChunkAt(pos).getAttachedOrElse(DATA, null);
		return set != null && set.contains(pos.asLong());
	}

	/** Le bloc n'est plus là. Rend vrai s'il avait été posé par un joueur. */
	static boolean remove(ServerLevel level, BlockPos pos) {
		LongLinkedOpenHashSet set = level.getChunkAt(pos).getAttachedOrElse(DATA, null);
		if (set == null || !set.remove(pos.asLong())) {
			return false;
		}
		level.getChunkAt(pos).markUnsaved();
		return true;
	}
}
