package com.tsukanix.arcanum.raid.boss;

import java.util.List;

import com.tsukanix.arcanum.arena.SkyIslesPlan;
import com.tsukanix.arcanum.raid.BossStage;
import com.tsukanix.arcanum.raid.PointsStage;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidDef;
import com.tsukanix.arcanum.raid.RaidScore;

import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Le raid des Îles célestes : redresser quatre girouettes en volant d'île en île, réparer deux ancres, vider le nid de foudre, puis le Léviathan. */
public final class SkyRaid {
	public static final RaidDef DEF = new RaidDef("sky_isles",
		raid -> List.of(
			new PointsStage(raid, "raid.arcanum.leviathan.vanes", MagmaRaid.feet(SkyIslesPlan.VANES), 20 * 9, 20 * 15, SkyRaid::wave),
			new PointsStage(raid, "raid.arcanum.leviathan.anchors", MagmaRaid.feet(SkyIslesPlan.ANCHORS), 20 * 22, 20 * 13, SkyRaid::wave),
			new BossStage(raid, Component.translatable("raid.arcanum.creature.storm_nest"), null,
				r -> r.spawn("storm_nest", MagmaRaid.center(r), 560, true, 2.2, NestBrain::new))),
		raid -> new BossStage(raid, Component.translatable("raid.arcanum.leviathan"), Component.translatable("raid.arcanum.leviathan.last"),
			r -> r.spawn("leviathan", MagmaRaid.center(r).add(0, 14, -52), 2000, true, LeviathanBrain.SIZE, LeviathanBrain::new)),
		SkyRaid::wave, "star_sigils,sky_whale", RaidScore.Tracks.of("sky_isles", 11, 3));

	private SkyRaid() {
	}

	static void wave(Raid raid, int wave) {
		rays(raid, Math.min(18, 3 + wave + raid.players().size() * 2));
	}

	/** Des raies de nuage : elles volent, donc aucune ne reste bloquée sur une autre île. */
	static void rays(Raid raid, int n) {
		var random = raid.level().getRandom();
		for (int i = 0; i < n; i++) {
			Vec3 at = raid.spawnPoint().add(random.nextDouble() * 8 - 4, 5 + random.nextDouble() * 4, random.nextDouble() * 8 - 4);
			boolean storm = i % 3 == 2;
			ray(raid, at, storm);
		}
	}

	private static void ray(Raid raid, Vec3 at, boolean storm) {
		var c = raid.spawn("cloud_ray", at, 30, false, 1.3, (b, r) -> new RayBrain(b, r, storm));
		if (c != null) {
			c.form(storm ? 1 : 0);
		}
	}
}
