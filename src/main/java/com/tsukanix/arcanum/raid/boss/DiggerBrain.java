package com.tsukanix.arcanum.raid.boss;

import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Le fossoyeur : grands coups de pelle, terre jetée au loin, et il s'enfonce dans le sol pour ressortir sous quelqu'un. */
final class DiggerBrain extends RaidBrain {
	private int attacks;
	private float yaw;
	private Vec3 spot = Vec3.ZERO;

	DiggerBrain(RaidCreature body, Raid raid) {
		super(body, raid);
	}

	@Override
	protected void idle() {
		ServerPlayer target = nearest();
		if (target == null || age < 40) {
			return;
		}
		double d = flat(target.position(), body.position());
		if (d > 4) {
			walk(target.position(), 0.8);
		} else {
			face(yawTo(target.position()));
		}
		if (rest < 24) {
			return;
		}
		int n = attacks++ % 4;
		if (n == 3) {
			start(new Move("burrow", 76, this::burrow));
		} else if (n == 1 || d > 9) {
			start(new Move("clods", 60, this::clods));
		} else {
			start(new Move("shovel", 44, this::shovel));
		}
	}

	private void dirt(Vec3 at, int n, double spread) {
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState()), true, true, at.x, at.y + 0.3, at.z, n, spread, 0.3, spread, 0.2);
	}

	private void shovel(int t) {
		if (t == 0) {
			ServerPlayer p = nearest();
			yaw = p == null ? body.getYRot() : yawTo(p.position());
			face(yaw);
			body.gesture(RaidPose.SLAM_READY, 22);
			dangerLane(yaw, 9, 4, 22);
		} else if (t == 22) {
			body.gesture(RaidPose.SLAM, 14);
			sound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 1.2F);
			hitLane(yaw, 9, 4, 11, 0.9);
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			for (int i = 1; i <= 9; i++) {
				dirt(body.position().add(dir.scale(i)), 8, 0.8);
			}
		}
	}

	private void clods(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SLASH_READY, 14);
		} else if (t == 14) {
			body.gesture(RaidPose.SLASH, 12);
			sound(SoundEvents.SHOVEL_FLATTEN.value(), 2, 0.6F);
			for (ServerPlayer p : raid.standing()) {
				for (int i = 0; i < 3; i++) {
					Vec3 at = new Vec3(p.getX(), Mth.floor(p.getY()), p.getZ()).add(i == 0 ? 0 : body.getRandom().nextGaussian() * 3, 0, i == 0 ? 0 : body.getRandom().nextGaussian() * 3);
					drop(at, 2, 7, 26 + i * 5, b -> {
						dirt(b, 30, 1.2);
						level.playSound(null, b.x, b.y, b.z, SoundEvents.SHOVEL_FLATTEN.value(), SoundSource.HOSTILE, 1.4F, 0.6F);
					});
				}
			}
		}
	}

	private void burrow(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SHIFT, 20);
			sound(SoundEvents.WARDEN_DIG, 2, 1.2F);
		}
		if (t < 20) {
			dirt(body.position(), 10, 1);
		} else if (t == 20) {
			body.untouchable(true);
			body.setInvisible(true);
			ServerPlayer p = random();
			spot = p == null ? body.position() : new Vec3(p.getX(), Mth.floor(p.getY()), p.getZ());
			dangerDisc(spot, 4, 32);
		} else if (t < 52 && t % 2 == 0) {
			dirt(spot, 6, 2);
		} else if (t == 52) {
			body.teleportTo(spot.x, spot.y, spot.z);
			body.setInvisible(false);
			body.untouchable(false);
			body.gesture(RaidPose.SLAM, 16);
			dirt(spot, 60, 2);
			sound(SoundEvents.WARDEN_EMERGE, 2, 1.4F);
			hitDisc(spot, 4, 12, 1, false);
		}
	}
}
