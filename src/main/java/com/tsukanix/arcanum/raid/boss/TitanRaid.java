package com.tsukanix.arcanum.raid.boss;

import java.util.List;

import com.tsukanix.arcanum.arena.BridgePlan;
import com.tsukanix.arcanum.raid.BossStage;
import com.tsukanix.arcanum.raid.PointsStage;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidDef;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.raid.RaidScore;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Le raid du Pont : avancer sous les éboulis, tenir deux treuils, vaincre le geôlier, puis libérer Brume Oster, le Titan enchaîné. */
public final class TitanRaid {
	public static final RaidDef DEF = new RaidDef("bridge",
		raid -> List.of(
			new PointsStage(raid, "raid.arcanum.titan.crossing", MagmaRaid.feet(BridgePlan.CROSSING), 20 * 4, 20 * 16, TitanRaid::wave, TitanRaid::rubble),
			new PointsStage(raid, "raid.arcanum.titan.winches", MagmaRaid.feet(BridgePlan.WINCHES), 20 * 22, 20 * 13, TitanRaid::wave),
			new BossStage(raid, Component.translatable("raid.arcanum.creature.jailer"), null,
				r -> r.spawn("jailer", MagmaRaid.center(r), 760, true, 1.8, Jailer::new))),
		raid -> new BossStage(raid, Component.translatable("raid.arcanum.titan"), Component.translatable("raid.arcanum.titan.last"),
			r -> r.spawn("chained_titan", Vec3.atBottomCenterOf(BridgePlan.HEAD), 4500, true, TitanBrain.SIZE, TitanBrain::new)),
		TitanRaid::wave, "spectral_colossus,horizon_cut", RaidScore.Tracks.of("bridge", 12, 4));

	private TitanRaid() {
	}

	static void wave(Raid raid, int wave) {
		SiegeRaid.wave(raid, wave, "chain_guard");
	}

	static void stones(ServerLevel level, Vec3 at, int n, double spread) {
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TUFF.defaultBlockState()), true, true, at.x, at.y + 0.4, at.z, n, spread, 0.5, spread, 0.15);
	}

	/** Pendant la traversée, le géant remue et des pierres tombent. */
	private static void rubble(Raid raid, int done) {
		if (done == 0) {
			raid.tell(Component.translatable("raid.arcanum.titan.rubble").withStyle(ChatFormatting.YELLOW));
			RaidCreature c = raid.spawn("last_chain", Vec3.atBottomCenterOf(BridgePlan.HEAD), 100, true, 1, Rubble::new);
			c.setInvisible(true);
		} else if (done >= BridgePlan.CROSSING.size()) {
			raid.creatures().stream().filter(c -> c.brain() instanceof Rubble).toList().forEach(RaidCreature::discard);
		}
	}

	private static final class Rubble extends RaidBrain {
		Rubble(RaidCreature body, Raid raid) {
			super(body, raid);
			body.untouchable(true);
			body.setNoGravity(true);
		}

		@Override
		protected void idle() {
			body.launch(Vec3.ZERO);
			if (age % 44 != 0) {
				return;
			}
			for (ServerPlayer p : raid.standing()) {
				for (int i = 0; i < 2; i++) {
					double s = i * 3.5;
					fallStone(new Vec3(p.getX() + body.getRandom().nextGaussian() * s, BridgePlan.FLOOR, p.getZ() + body.getRandom().nextGaussian() * s));
				}
			}
		}

		private void fallStone(Vec3 at) {
			for (int k = 0; k < 28; k += 2) {
				double h = 18 * (1 - k / 28.0);
				later(k + 1, () -> stones(level, at.add(0, h, 0), 5, 0.4));
			}
			drop(at, 2.4, 8, 28, b -> {
				stones(level, b, 40, 1.3);
				level.playSound(null, b.x, b.y, b.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.8F, 1.3F);
			});
		}
	}

	/** Le geôlier : il fouette avec sa chaîne, tire quelqu'un à lui, et frappe le sol. */
	private static final class Jailer extends RaidBrain {
		private int attacks;
		private float yaw;

		Jailer(RaidCreature body, Raid raid) {
			super(body, raid);
		}

		@Override
		protected void idle() {
			ServerPlayer target = nearest();
			if (target == null || age < 40) {
				return;
			}
			if (flat(target.position(), body.position()) > 4) {
				walk(target.position(), 0.8);
			} else {
				face(yawTo(target.position()));
			}
			if (rest >= 24) {
				int n = attacks++ % 3;
				start(n == 0 ? new Move("lash", 46, this::lash) : n == 1 ? new Move("hook", 50, this::hook) : new Move("stomp", 46, this::stomp));
			}
		}

		private void chain(double length) {
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			for (double d = 1; d < length; d += 0.6) {
				Vec3 q = body.position().add(dir.scale(d)).add(0, 1.2, 0);
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()), true, true, q.x, q.y, q.z, 2, 0.1, 0.1, 0.1, 0);
			}
			sound(SoundEvents.CHAIN_PLACE, 3, 0.6F);
		}

		private void aim(int warn, double length, double width) {
			ServerPlayer p = random();
			yaw = p == null ? body.getYRot() : yawTo(p.position());
			face(yaw);
			dangerLane(yaw, length, width, warn);
		}

		private void lash(int t) {
			if (t == 0) {
				aim(24, 15, 3);
				body.gesture(RaidPose.SLASH_READY, 24);
			} else if (t == 24) {
				body.gesture(RaidPose.SLASH, 12);
				chain(15);
				hitLane(yaw, 15, 3, 11, 0.4);
			}
		}

		private void hook(int t) {
			if (t == 0) {
				aim(28, 20, 2);
				body.gesture(RaidPose.THRUST_READY, 28);
			} else if (t == 28) {
				body.gesture(RaidPose.THRUST, 12);
				chain(20);
				hitLane(yaw, 20, 2, 5, -1.6); // vers lui
			}
		}

		private void stomp(int t) {
			if (t == 0) {
				body.gesture(RaidPose.SLAM_READY, 24);
				dangerDisc(body.position(), 6, 24);
			} else if (t == 24) {
				body.gesture(RaidPose.SLAM, 14);
				sound(SoundEvents.GENERIC_EXPLODE.value(), 1.6F, 0.8F);
				stones(level, body.position(), 70, 3);
				hitDisc(body.position(), 6, 11, 0.5, false);
			}
		}
	}
}
