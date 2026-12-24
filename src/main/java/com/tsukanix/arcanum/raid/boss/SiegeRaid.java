package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.raid.BossStage;
import com.tsukanix.arcanum.raid.PointStage;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidDef;
import com.tsukanix.arcanum.raid.RaidScore;
import com.tsukanix.arcanum.raid.RaidStage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Le raid de la Citadelle : forcer la porte, tenir la cour, saboter deux trébuchets sur quatre, puis Odon Brack. */
public final class SiegeRaid {
	public static final RaidDef DEF = new RaidDef("citadel",
		raid -> List.of(
			new PointStage(raid, Component.translatable("raid.arcanum.siege.gate"), ground(raid, -52, 0), 6, 20 * 30, 20 * 12, SiegeRaid::archers),
			new PointStage(raid, Component.translatable("raid.arcanum.siege.court"), Vec3.atBottomCenterOf(raid.map().plan.stage()), 12, 20 * 90, 20 * 16, SiegeRaid::wave),
			new EngineStage(raid)),
		raid -> new BossStage(raid, Component.translatable("raid.arcanum.siege"), Component.translatable("raid.arcanum.siege.last"), SiegeRaid::boss),
		SiegeRaid::wave, "stone_cohort", RaidScore.Tracks.of("citadel", 11, 3));

	/** Les quatre engins de la carte (x, z) : deux dans le camp, deux dans la haute cour. */
	static final int[][] ENGINES = {{-68, -44}, {-68, 44}, {48, -48}, {52, 52}};

	private SiegeRaid() {
	}

	/** Le sol à cet endroit : la première place libre en montant. */
	static Vec3 ground(Raid raid, int x, int z) {
		var plan = raid.map().plan;
		int y = plan.center().getY() - 4;
		while (y < plan.ceiling() && !(plan.at(x, y, z).isAir() && plan.at(x, y + 1, z).isAir() && !plan.at(x, y - 1, z).isAir())) {
			y++;
		}
		return new Vec3(x + 0.5, y, z + 0.5);
	}

	static @org.jspecify.annotations.Nullable RaidCreature soldier(Raid raid, String model, Vec3 at, int weapon) {
		var random = raid.level().getRandom();
		RaidCreature c = raid.spawn(model, at.add(random.nextDouble() * 2 - 1, 0, random.nextDouble() * 2 - 1), weapon == StatueBrain.HAMMER ? 65 : 34, false, 1,
			(body, r) -> new StatueBrain(body, r, weapon));
		if (c != null) {
			c.form(weapon);
		}
		return c;
	}

	static void archers(Raid raid, int wave) {
		int n = Math.min(14, 3 + wave + raid.players().size());
		for (int i = 0; i < n; i++) {
			soldier(raid, "defender", raid.spawnPoint(), i % 3 == 0 ? StatueBrain.SWORD : StatueBrain.BOW);
		}
	}

	static void wave(Raid raid, int wave) {
		wave(raid, wave, "defender");
	}

	/** Une vague de soldats de ce modèle : épées, lances, arbalètes et quelques marteaux. */
	static void wave(Raid raid, int wave, String model) {
		int n = Math.min(24, 4 + wave + raid.players().size() * 2);
		for (int i = 0; i < n; i++) {
			soldier(raid, model, raid.spawnPoint(), i % 7 == 6 ? StatueBrain.HAMMER : i % 4 == 3 ? StatueBrain.BOW : i % 4 == 2 ? StatueBrain.SPEAR : StatueBrain.SWORD);
		}
	}

	static RaidCreature boss(Raid raid) {
		return raid.spawn("siege_tower", Vec3.atBottomCenterOf(raid.map().plan.stage()), 1800, true, 2.6, SiegeBrain::new);
	}

	/** Quatre treuils à saboter, deux suffisent. Les engins restants tireront pendant le boss ({@link Raid#choice}, un bit par engin). */
	private static final class EngineStage extends RaidStage {
		private final List<RaidCreature> winches = new ArrayList<>();

		private static final class Still extends RaidBrain {
			Still(RaidCreature body, Raid raid) {
				super(body, raid);
			}

			@Override
			protected void idle() {
			}
		}

		EngineStage(Raid raid) {
			super(raid);
		}

		@Override
		public Component title() {
			return Component.translatable("raid.arcanum.siege.engines", Math.min(2, broken()));
		}

		private int broken() {
			return (int) winches.stream().filter(c -> c.isDeadOrDying() || c.isRemoved()).count();
		}

		@Override
		public void start() {
			winches.clear();
			for (int[] e : ENGINES) {
				RaidCreature c = raid.spawn("winch", ground(raid, e[0], e[1] + (e[1] > 0 ? -5 : 5)), 160, true, 1.6, Still::new);
				c.setGlowingTag(true);
				winches.add(c);
			}
			raid.tell(Component.translatable("raid.arcanum.siege.choose").withStyle(ChatFormatting.YELLOW));
		}

		@Override
		public boolean tick() {
			if (ticks % 300 == 100) {
				wave(raid, 1);
			}
			if (broken() < 2) {
				return false;
			}
			raid.choice = 0;
			for (int i = 0; i < winches.size(); i++) {
				if (!winches.get(i).isDeadOrDying() && !winches.get(i).isRemoved()) {
					raid.choice |= 1 << i;
				}
			}
			return true;
		}

		@Override
		public float progress() {
			return broken() / 2F;
		}

		@Override
		public void clear() {
			winches.clear();
		}
	}
}
