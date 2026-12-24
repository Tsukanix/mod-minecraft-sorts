package com.tsukanix.arcanum.spell;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tsukanix.arcanum.Arcanum;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Blocs provisoires des sorts : chaque bloc posé ici est <b>toujours</b> remis comme avant.
 * <ul>
 * <li>au bout de sa durée, ou plus tôt avec {@link #restore} ;</li>
 * <li>à l'arrêt du serveur ;</li>
 * <li>après un arrêt brutal : la liste est enregistrée avec le monde, et le bloc est remis dès que son tronçon est chargé.</li>
 * </ul>
 * Un bloc changé entre-temps par autre chose (joueur, autre sort) n'est pas touché. Rien n'est jamais chargé exprès.
 * Pas de journal : la Stase ne doit pas faire revenir un bloc provisoire.
 */
public final class TempBlocks {
	/** {@code placed} : ce qu'on a posé ; {@code before} : ce qu'il faut remettre ; {@code until} : heure du monde. */
	private record Entry(BlockPos pos, BlockState placed, BlockState before, long until) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
			BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
			BlockState.CODEC.fieldOf("placed").forGetter(Entry::placed),
			BlockState.CODEC.fieldOf("before").forGetter(Entry::before),
			Codec.LONG.fieldOf("until").forGetter(Entry::until)).apply(i, Entry::new));
	}

	/** Une liste par dimension, enregistrée avec elle. */
	private static final class Data extends SavedData {
		static final SavedDataType<Data> TYPE = new SavedDataType<>(Arcanum.id("temp_blocks"), Data::new,
			Entry.CODEC.listOf().xmap(Data::new, d -> List.copyOf(d.entries.values())), DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
		final Map<BlockPos, Entry> entries = new HashMap<>();

		Data() {
		}

		/** Relu d'une session précédente : plus aucun sort ne s'en occupe, tout est à remettre. */
		Data(List<Entry> saved) {
			for (Entry e : saved) {
				entries.put(e.pos(), new Entry(e.pos(), e.placed(), e.before(), Long.MIN_VALUE));
			}
		}
	}

	private TempBlocks() {
	}

	/** Branche la remise des blocs provisoires, aussi à l'arrêt du serveur. */
	public static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> tick(level, false));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> server.getAllLevels().forEach(level -> tick(level, true)));
	}

	private static Data data(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(Data.TYPE);
	}

	/**
	 * Pose un bloc provisoire pour {@code ticks}. Les permissions sont celles du {@code writer} ; seul un endroit vide (air,
	 * herbe, neige fine) est accepté, jamais un liquide. Faux si refusé.
	 */
	public static boolean place(BulkEdits.Writer writer, BlockPos pos, BlockState state, int ticks) {
		ServerLevel level = writer.level();
		if (level.isOutsideBuildHeight(pos) || !writer.allowed(pos.getX(), pos.getZ()) || !level.isLoaded(pos)) {
			return false;
		}
		BlockState before = writer.get(pos);
		if (!before.canBeReplaced() || !before.getFluidState().isEmpty() || before.hasBlockEntity() || holds(level, pos)
				|| !writer.set(pos, state)) {
			return false;
		}
		track(level, pos, state, before, ticks);
		return true;
	}

	/** Un bloc déjà changé par un sort (ex. {@code ctx.edits().set}) sera remis dans {@code ticks}. */
	public static void track(ServerLevel level, BlockPos pos, BlockState placed, BlockState before, int ticks) {
		Data d = data(level);
		BlockPos p = pos.immutable();
		Entry old = d.entries.get(p);
		// Déjà provisoire : on garde l'état d'origine, seule la durée change.
		d.entries.put(p, new Entry(p, placed, old != null ? old.before() : before, level.getGameTime() + ticks));
		d.setDirty();
	}

	/** Ce bloc est-il provisoire en ce moment ? */
	public static boolean holds(ServerLevel level, BlockPos pos) {
		return data(level).entries.containsKey(pos);
	}

	/** Blocs provisoires de cette dimension (tests). */
	public static int count(ServerLevel level) {
		return data(level).entries.size();
	}

	/** Remet ce bloc tout de suite. Si son tronçon n'est plus chargé, il sera remis à son retour. */
	public static void restore(ServerLevel level, BlockPos pos) {
		Data d = data(level);
		Entry e = d.entries.get(pos);
		if (e == null) {
			return;
		}
		if (putBack(level, e)) {
			d.entries.remove(e.pos());
		} else {
			d.entries.put(e.pos(), new Entry(e.pos(), e.placed(), e.before(), Long.MIN_VALUE));
		}
		d.setDirty();
	}

	private static void tick(ServerLevel level, boolean all) {
		Data d = data(level);
		if (d.entries.isEmpty()) {
			return;
		}
		long now = level.getGameTime();
		for (Iterator<Entry> it = new ArrayList<>(d.entries.values()).iterator(); it.hasNext();) {
			Entry e = it.next();
			if ((all || now >= e.until()) && putBack(level, e)) {
				d.entries.remove(e.pos());
				d.setDirty();
			}
		}
	}

	private static boolean putBack(ServerLevel level, Entry e) {
		if (!level.isLoaded(e.pos())) {
			return false;
		}
		if (level.getBlockState(e.pos()).equals(e.placed())) {
			level.setBlock(e.pos(), e.before(), BulkEdits.FLAGS);
		}
		return true;
	}
}
