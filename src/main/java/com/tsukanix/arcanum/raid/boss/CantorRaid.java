package com.tsukanix.arcanum.raid.boss;

import java.util.List;

import com.tsukanix.arcanum.arena.ArenaTide;
import com.tsukanix.arcanum.arena.CathedralPlan;
import com.tsukanix.arcanum.raid.BossStage;
import com.tsukanix.arcanum.raid.PointsStage;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidDef;
import com.tsukanix.arcanum.raid.RaidScore;
import com.tsukanix.arcanum.raid.SequenceStage;
import com.tsukanix.arcanum.raid.WaveStage;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** Le raid de la Cathédrale : vider la nef avec trois vannes, repousser les noyés, accorder cinq cloches, puis Sébille Morn. */
public final class CantorRaid {
	/** Une étape longue : l'eau ne redescend que si on la fait redescendre. */
	static final int STAY = 20 * 60 * 30;

	public static final RaidDef DEF = new RaidDef("cathedral",
		raid -> List.of(
			new PointsStage(raid, "raid.arcanum.cantor.valves", MagmaRaid.feet(CathedralPlan.VALVES), 20 * 10, 20 * 14, CantorRaid::wave, CantorRaid::drain),
			new WaveStage(raid, 3, CantorRaid::wave),
			new SequenceStage(raid, Component.translatable("raid.arcanum.cantor.bells"), MagmaRaid.feet(CathedralPlan.BELLS), SoundEvents.BELL_BLOCK)),
		raid -> new BossStage(raid, Component.translatable("raid.arcanum.cantor"), Component.translatable("raid.arcanum.cantor.last"),
			r -> r.spawn("cantor", MagmaRaid.center(r).add(0, CantorBrain.HOVER, 0), 2800, true, 2.3, CantorBrain::new)),
		CantorRaid::wave, "tempest_organ", RaidScore.Tracks.of("cathedral", 12, 3));

	private CantorRaid() {
	}

	/** Chaque vanne ouverte fait baisser l'eau de la nef. */
	private static void drain(Raid raid, int done) {
		int step = Math.max(0, 2 - done);
		if (step == 0) {
			ArenaTide.lower(raid.level());
		} else {
			ArenaTide.raise(raid.level(), step, STAY, true);
		}
	}

	static void wave(Raid raid, int wave) {
		SiegeRaid.wave(raid, wave, "drowned_singer");
	}
}
