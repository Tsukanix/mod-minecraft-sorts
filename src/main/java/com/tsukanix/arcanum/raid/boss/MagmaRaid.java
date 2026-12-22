package com.tsukanix.arcanum.raid.boss;

import java.util.List;

import com.tsukanix.arcanum.arena.ForgePlan;
import com.tsukanix.arcanum.raid.BossStage;
import com.tsukanix.arcanum.raid.EscortStage;
import com.tsukanix.arcanum.raid.PointsStage;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidDef;
import com.tsukanix.arcanum.raid.RaidScore;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Le raid de la Forge : trois soufflets, un wagonnet de glace, l'enclume vivante, puis Ildric Vane. */
public final class MagmaRaid {
	public static final RaidDef DEF = new RaidDef("forge",
		raid -> List.of(
			new PointsStage(raid, "raid.arcanum.magma.bellows", feet(ForgePlan.BELLOWS), 20 * 14, 20 * 14, MagmaRaid::wave),
			new EscortStage(raid, Component.translatable("raid.arcanum.magma.cart"), feet(ForgePlan.RAIL), "ice_cart", 1.5, 0.075, 20 * 13, MagmaRaid::wave, r -> r.choice = 1),
			new BossStage(raid, Component.translatable("raid.arcanum.creature.living_anvil"), null,
				r -> r.spawn("living_anvil", center(r), 520, true, 2.1, AnvilBrain::new))),
		raid -> new BossStage(raid, Component.translatable("raid.arcanum.magma"), Component.translatable("raid.arcanum.magma.last"),
			r -> r.spawn("magma_smith", center(r), 2200, true, 1.6, MagmaBrain::new)),
		MagmaRaid::wave, "titan_drill", RaidScore.Tracks.of("forge", 10, 3));

	private MagmaRaid() {
	}

	static List<Vec3> feet(List<BlockPos> points) {
		return points.stream().map(Vec3::atBottomCenterOf).toList();
	}

	static Vec3 center(Raid raid) {
		return Vec3.atBottomCenterOf(raid.map().plan.stage());
	}

	static void wave(Raid raid, int wave) {
		SiegeRaid.wave(raid, wave, "slag_worker");
	}
}
