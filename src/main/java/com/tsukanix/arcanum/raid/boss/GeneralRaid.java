package com.tsukanix.arcanum.raid.boss;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.arena.BattlefieldPlan;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.BossStage;
import com.tsukanix.arcanum.raid.PointsStage;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidDef;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.raid.RaidScore;
import com.tsukanix.arcanum.raid.RaidStage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** Le dernier raid : tenir trois fronts, abattre deux bannières, vaincre les deux lieutenants, puis rendre son nom au Général des cendres. */
public final class GeneralRaid {
	public static final RaidDef DEF = new RaidDef("battlefield",
		raid -> List.of(
			new PointsStage(raid, "raid.arcanum.general.fronts", MagmaRaid.feet(BattlefieldPlan.FRONTS), 20 * 14, 20 * 13, GeneralRaid::wave),
			new Targets(raid, "raid.arcanum.general.banners", true),
			new Targets(raid, "raid.arcanum.general.lieutenants", false)),
		raid -> new BossStage(raid, Component.translatable("raid.arcanum.general"), Component.translatable("raid.arcanum.general.last"),
			r -> r.spawn("ashen_general", Vec3.atBottomCenterOf(BattlefieldPlan.COMMAND), 5500, true, GeneralBrain.SIZE, GeneralBrain::new)),
		GeneralRaid::wave, "annihilation,singularity", RaidScore.Tracks.of("battlefield", 12, 4));

	private GeneralRaid() {
	}

	static void wave(Raid raid, int wave) {
		SiegeRaid.wave(raid, wave, "ash_soldier");
	}

	/** Une bannière plantée : elle attend qu'on l'abatte. */
	static final class Still extends RaidBrain {
		Still(RaidCreature body, Raid raid) {
			super(body, raid);
			body.setNoGravity(true);
		}

		@Override
		protected void always() {
			body.launch(Vec3.ZERO);
		}

		@Override
		protected void idle() {
		}
	}

	/** Deux cibles à vaincre, ensemble ou l'une après l'autre : les bannières (avec des vagues), puis les lieutenants. */
	private static final class Targets extends RaidStage {
		private final String title;
		private final boolean banners;
		private final List<RaidCreature> targets = new ArrayList<>();

		Targets(Raid raid, String title, boolean banners) {
			super(raid);
			this.title = title;
			this.banners = banners;
		}

		private int down() {
			return (int) targets.stream().filter(c -> c.isDeadOrDying() || c.isRemoved()).count();
		}

		@Override
		public Component title() {
			return Component.translatable(title, down());
		}

		@Override
		public void start() {
			targets.clear();
			for (int i = 0; i < 2; i++) {
				if (banners) {
					RaidCreature c = raid.spawn("war_banner", Vec3.atBottomCenterOf(BattlefieldPlan.BANNERS.get(i)), 240, true, 2, Still::new);
					c.setGlowingTag(true);
					targets.add(c);
				} else {
					boolean sword = i == 0;
					RaidCreature c = raid.spawn("ash_lieutenant", MagmaRaid.center(raid).add(sword ? -7 : 7, 0, -6), 420, true, 1.6, (b, r) -> new Lieutenant(b, r, sword));
					c.form(sword ? StatueBrain.SWORD : StatueBrain.HAMMER);
					targets.add(c);
				}
			}
		}

		@Override
		public boolean tick() {
			if (banners && ticks % 280 == 60) {
				wave(raid, 2);
			}
			return down() >= 2;
		}

		@Override
		public float progress() {
			return (float) targets.stream().mapToDouble(c -> c.isDeadOrDying() || c.isRemoved() ? 0 : c.getHealth() / c.getMaxHealth()).sum() / 2;
		}

		@Override
		public void clear() {
			targets.clear();
		}
	}

	/** Un lieutenant : l'un fend en ligne, l'autre frappe le sol. */
	private static final class Lieutenant extends RaidBrain {
		private final boolean sword;
		private float yaw;

		Lieutenant(RaidCreature body, Raid raid, boolean sword) {
			super(body, raid);
			this.sword = sword;
			this.rest = sword ? 0 : -24; // jamais les deux en même temps
		}

		@Override
		protected void idle() {
			ServerPlayer target = nearest();
			if (target == null || age < 40) {
				return;
			}
			if (flat(target.position(), body.position()) > (sword ? 7 : 3.5)) {
				walk(target.position(), 0.85);
			} else {
				face(yawTo(target.position()));
			}
			if (rest >= 30) {
				start(sword ? new Move("dash", 46, this::dash) : new Move("crush", 50, this::crush));
			}
		}

		private void dash(int t) {
			if (t == 0) {
				ServerPlayer p = random();
				yaw = p == null ? body.getYRot() : yawTo(p.position());
				face(yaw);
				body.gesture(RaidPose.THRUST_READY, 24);
				dangerLane(yaw, 14, 2.6, 24);
			} else if (t == 24) {
				body.gesture(RaidPose.THRUST, 12);
				sound(SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.6F);
				hitLane(yaw, 14, 2.6, 11, 0.5);
			} else if (t > 24 && t < 32) {
				body.launch(Vec3.directionFromRotation(0, yaw).scale(1.4));
			}
		}

		private void crush(int t) {
			if (t == 0) {
				body.gesture(RaidPose.SLAM_READY, 26);
				dangerDisc(body.position(), 6, 26);
			} else if (t == 26) {
				body.gesture(RaidPose.SLAM, 14);
				sound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.8F);
				ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xFF7A3A, 2.4F), body.position().add(0, 0.3, 0), new Vec3(0, 1, 0), 6, 50, 0);
				hitDisc(body.position(), 6, 12, 0.8, false);
			}
		}
	}

	static void order(Raid raid, String key) {
		raid.tell(Component.translatable("raid.arcanum.general." + key).withStyle(ChatFormatting.YELLOW));
	}
}
