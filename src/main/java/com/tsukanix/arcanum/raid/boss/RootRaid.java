package com.tsukanix.arcanum.raid.boss;

import java.util.List;

import com.tsukanix.arcanum.arena.WorldTreesPlan;
import com.tsukanix.arcanum.raid.BossStage;
import com.tsukanix.arcanum.raid.DefenseStage;
import com.tsukanix.arcanum.raid.PointsStage;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidDef;
import com.tsukanix.arcanum.raid.RaidScore;
import com.tsukanix.arcanum.raid.SequenceStage;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** Le raid de la Forêt : purifier les sources sur trois étages, protéger un jeune arbre, l'énigme des lanternes, puis Liriane Aube. */
public final class RootRaid {
	public static final RaidDef DEF = new RaidDef("world_trees",
		raid -> List.of(
			new PointsStage(raid, "raid.arcanum.root.springs", MagmaRaid.feet(WorldTreesPlan.SPRINGS), 20 * 12, 20 * 14, RootRaid::wave),
			new DefenseStage(raid, 3, RootRaid::wave),
			new SequenceStage(raid, Component.translatable("raid.arcanum.root.lanterns"), MagmaRaid.feet(WorldTreesPlan.LANTERNS), SoundEvents.NOTE_BLOCK_FLUTE.value())),
		raid -> new BossStage(raid, Component.translatable("raid.arcanum.root"), Component.translatable("raid.arcanum.root.last"),
			r -> r.spawn("rootheart", MagmaRaid.center(r), 2600, true, 2.6, RootBrain::new)),
		RootRaid::wave, "zenith_column", RaidScore.Tracks.of("world_trees", 12, 3));

	private RootRaid() {
	}

	static void wave(Raid raid, int wave) {
		SiegeRaid.wave(raid, wave, "thornling");
	}
}
