package com.tsukanix.arcanum.raid.boss;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** L'enclume vivante : elle bondit sur un joueur, résonne (sauter l'onde), et crache des étincelles en croix. */
final class AnvilBrain extends RaidBrain {
	private static final int SPARKS = 0xFFB04A;

	private int attacks;
	private Vec3 spot = Vec3.ZERO;

	AnvilBrain(RaidCreature body, Raid raid) {
		super(body, raid);
	}

	@Override
	protected void idle() {
		ServerPlayer target = nearest();
		if (target == null || age < 40) {
			return;
		}
		if (flat(target.position(), body.position()) > 4) {
			walk(target.position(), 0.7);
		} else {
			face(yawTo(target.position()));
		}
		if (rest < 26) {
			return;
		}
		start(switch (attacks++ % 4) {
			case 0, 2 -> new Move("leap", 50, this::leap);
			case 1 -> new Move("ring", 56, this::ring);
			default -> new Move("cross", 52, this::cross);
		});
	}

	private void leap(int t) {
		if (t == 0) {
			ServerPlayer p = random();
			spot = p == null ? body.position() : p.position();
			face(yawTo(spot));
			body.gesture(RaidPose.SLAM_READY, 22);
			dangerDisc(spot, 4.5, 36);
			sound(SoundEvents.ANVIL_USE, 1.4F, 0.6F);
		} else if (t >= 22 && t < 36) {
			Vec3 d = spot.subtract(body.position());
			int left = 37 - t;
			body.launch(new Vec3(d.x / left, t == 22 ? 0.6 : body.getDeltaMovement().y, d.z / left));
		} else if (t == 36) {
			body.launch(Vec3.ZERO);
			body.gesture(RaidPose.SLAM, 12);
			sound(SoundEvents.ANVIL_LAND, 2, 0.5F);
			sparks(spot, 4);
			hitDisc(spot, 4.5, 11, 1, false);
		}
	}

	/** Trois coups de cloche, puis une onde rasante : il suffit de sauter. */
	private void ring(int t) {
		if (t == 0) {
			dangerDisc(body.position(), 11, 36);
		}
		if (t < 36 && t % 12 == 0) {
			sound(SoundEvents.ANVIL_PLACE, 1.6F, 0.7F + t * 0.012F);
		} else if (t == 36) {
			body.gesture(RaidPose.SLAM, 14);
			sound(SoundEvents.BELL_BLOCK, 2, 0.5F);
			hitDisc(body.position(), 11, 9, 0.8, true);
		}
		if (t >= 36 && t < 44) {
			ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, SPARKS, 1.8F), body.position().add(0, 0.3, 0), new Vec3(0, 1, 0), (t - 35) * 1.4, 40, 0);
		}
	}

	private void cross(int t) {
		if (t == 0) {
			face(yawTo(spot = nearest() == null ? spot : nearest().position()));
			body.gesture(RaidPose.SLAM_READY, 30);
			for (int i = 0; i < 4; i++) {
				dangerLane(body.getYRot() + 90 * i, 14, 2.4, 30);
			}
		} else if (t == 30) {
			body.gesture(RaidPose.SLAM, 12);
			sound(SoundEvents.FIRECHARGE_USE, 1.8F, 0.8F);
			for (int i = 0; i < 4; i++) {
				float yaw = body.getYRot() + 90 * i;
				hitLane(yaw, 14, 2.4, 9, 0.6);
				Vec3 dir = Vec3.directionFromRotation(0, yaw);
				for (int r = 1; r < 14; r += 2) {
					Vec3 p = body.position().add(dir.scale(r));
					level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, SPARKS, 1.6F), true, true, p.x, p.y + 0.5, p.z, 5, 0.6, 0.3, 0.6, 0.1);
				}
			}
		}
	}

	private void sparks(Vec3 at, double radius) {
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, SPARKS, 1.6F), true, true, at.x, at.y + 0.4, at.z, 40, radius * 0.4, 0.2, radius * 0.4, 0.25);
		ParticleShapes.circle(level, ArcanumParticles.of(ArcanumParticles.GLOW, SPARKS, 2), at.add(0, 0.3, 0), new Vec3(0, 1, 0), radius, 30, 0);
	}
}
