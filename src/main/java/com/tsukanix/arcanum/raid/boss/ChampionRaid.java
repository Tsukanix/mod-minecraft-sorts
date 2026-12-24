package com.tsukanix.arcanum.raid.boss;

import java.util.List;

import com.tsukanix.arcanum.raid.BossStage;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidDef;
import com.tsukanix.arcanum.raid.RaidScore;
import com.tsukanix.arcanum.raid.WaveStage;

import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Le raid du Colisée : deux vagues de statues, un maître d'armes au choix du groupe, puis le Champion sans couronne. */
public final class ChampionRaid {
	public static final RaidDef DEF = new RaidDef("colosseum",
		raid -> List.of(new WaveStage(raid, 2, ChampionRaid::wave), new ChoiceStage(raid)),
		raid -> new BossStage(raid, Component.translatable("raid.arcanum.champion"), Component.translatable("raid.arcanum.champion.last"), ChampionRaid::champion),
		ChampionRaid::wave, "cosmic_goal", RaidScore.Tracks.of("colosseum", 8, 4));

	private ChampionRaid() {
	}

	static void wave(Raid raid, int wave) {
		int n = Math.min(40, 5 + wave * 2 + (raid.players().size() - 1) * 3);
		for (int i = 0; i < n; i++) {
			int weapon = i % 6 == 5 && wave > 1 ? StatueBrain.HAMMER : i % 3 == 2 ? StatueBrain.SPEAR : StatueBrain.SWORD;
			statue(raid, raid.spawnPoint(), weapon, weapon == StatueBrain.HAMMER ? 60 : 32, 1 + (weapon == StatueBrain.HAMMER ? 0.25 : 0));
		}
	}

	private static void statue(Raid raid, Vec3 at, int weapon, float health, double scale) {
		var random = raid.level().getRandom();
		Vec3 spread = at.add(random.nextDouble() * 3 - 1.5, 0, random.nextDouble() * 3 - 1.5);
		RaidCreature c = raid.spawn("statue", spread, health, false, scale, (body, r) -> new StatueBrain(body, r, weapon));
		if (c != null) {
			c.form(weapon);
		}
	}

	static RaidCreature champion(Raid raid) {
		return raid.spawn("champion", Vec3.atBottomCenterOf(raid.map().plan.stage()), 1200, true, 1.35, (body, r) -> new ChampionBrain(body, r, r.choice));
	}
}
