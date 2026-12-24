package com.tsukanix.arcanum.raid.boss;

import com.tsukanix.arcanum.arena.SkyIslesPlan;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Le nid de foudre : il ne bouge pas. Des éclairs tombent, des rayons tournent, des raies éclosent ; sa charge se coupe à temps. */
final class NestBrain extends RaidBrain {
	private static final double REACH = SkyIslesPlan.STAGE;
	private static final int SPOKES = 6;

	private int attacks;
	private float turn;

	NestBrain(RaidCreature body, Raid raid) {
		super(body, raid);
	}

	@Override
	protected void always() {
		body.launch(Vec3.ZERO);
		if (age % 6 == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, true, true, body.getX(), body.getY() + 3, body.getZ(), 4, 1.6, 0.8, 1.6, 0.2);
		}
	}

	@Override
	protected void idle() {
		if (nearest() == null || age < 50 || rest < 26) {
			return;
		}
		start(switch (attacks++ % 4) {
			case 0 -> new Move("volley", 66, this::volley);
			case 1 -> new Move("spokes", 78, this::spokes);
			case 2 -> new Move("hatch", 40, this::hatch);
			default -> new Move("charge", 82, true, this::charge);
		});
	}

	private void volley(int t) {
		if (t == 0) {
			body.gesture(RaidPose.AIM, 26);
		}
		if (t % 14 == 0 && t < 42) {
			for (ServerPlayer p : raid.standing()) {
				drop(new Vec3(p.getX(), Mth.floor(p.getY()), p.getZ()), 2.6, 7, 26, at -> LeviathanBrain.lightning(level, at));
			}
		}
	}

	/** Six rayons, deux fois : la seconde fois entre les premiers. */
	private void spokes(int t) {
		if (t == 0 || t == 36) {
			turn = t == 0 ? body.getRandom().nextFloat() * 60 : turn + 30;
			body.gesture(RaidPose.SLAM_READY, 30);
			for (int i = 0; i < SPOKES; i++) {
				Danger.lane(level, body.position(), REACH, 3, turn + i * 360F / SPOKES, 30, body);
			}
		} else if (t == 30 || t == 66) {
			body.gesture(RaidPose.SLAM, 10);
			sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 2, 0.8F);
			for (int i = 0; i < SPOKES; i++) {
				float yaw = turn + i * 360F / SPOKES;
				hitLane(yaw, REACH, 3, 8, 0.6);
				ParticleShapes.line(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xBFE8FF, 1.6F), body.position().add(0, 0.6, 0),
					body.position().add(Vec3.directionFromRotation(0, yaw).scale(REACH)).add(0, 0.6, 0), 0.6);
			}
		}
	}

	private void hatch(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 36);
			sound(SoundEvents.PHANTOM_AMBIENT, 2, 0.6F);
		} else if (t == 30) {
			SkyRaid.rays(raid, 2 + raid.players().size());
		}
	}

	private void charge(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 78);
			raid.tell(Component.translatable("raid.arcanum.leviathan.charge").withStyle(ChatFormatting.YELLOW));
			dangerDisc(body.position(), REACH - 4, 76);
		}
		if (t < 76 && t % 6 == 0) {
			sound(SoundEvents.BREEZE_CHARGE, 1.6F, 0.6F + t * 0.01F);
			ParticleShapes.sphere(level, ArcanumParticles.of(ArcanumParticles.GLOW, 0xBFE8FF, 1.8F), body.position().add(0, 3, 0), 5 - t * 0.05, 30);
		} else if (t == 76) {
			sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 3, 1);
			ParticleShapes.shockwave(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xBFE8FF, 2), body.position().add(0, 0.5, 0), 2, 60, 0.9);
			hitDisc(body.position(), REACH - 4, 14, 1.2, false);
		}
	}
}
