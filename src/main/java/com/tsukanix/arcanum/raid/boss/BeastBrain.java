package com.tsukanix.arcanum.raid.boss;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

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

/** La bête de sable : elle charge tout droit, frappe le sol autour d'elle, et crache des boules de sable. Contre un pilier, elle s'assomme. */
final class BeastBrain extends RaidBrain {
	private final Set<UUID> struck = new HashSet<>();
	private int attacks;
	private float yaw;

	BeastBrain(RaidCreature body, Raid raid) {
		super(body, raid);
	}

	private void sand(Vec3 at, int n, double spread) {
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), true, true, at.x, at.y + 0.4, at.z, n, spread, 0.4, spread, 0.2);
	}

	@Override
	protected void idle() {
		ServerPlayer target = nearest();
		if (target == null || age < 40) {
			return;
		}
		double d = flat(target.position(), body.position());
		if (d > 4) {
			walk(target.position(), 0.9);
		} else {
			face(yawTo(target.position()));
		}
		if (rest < 22) {
			return;
		}
		int n = attacks++ % 3;
		if (n == 0) {
			start(new Move("charge", 74, this::charge));
		} else if (n == 1 && d < 7) {
			start(new Move("pound", 46, this::pound));
		} else {
			start(new Move("spit", 50, this::spit));
		}
	}

	private void charge(int t) {
		if (t == 0) {
			ServerPlayer p = random();
			yaw = p == null ? body.getYRot() : yawTo(p.position());
			face(yaw);
			struck.clear();
			body.gesture(RaidPose.SHIFT, 28);
			sound(SoundEvents.RAVAGER_ROAR, 2, 0.7F);
			dangerLane(yaw, 22, 4, 28);
		} else if (t >= 28 && t < 50) {
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			if (t > 31 && body.horizontalCollision) {
				sand(body.position().add(dir.scale(2)), 60, 1);
				sound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.7F);
				body.launch(Vec3.ZERO);
				stun(80); // attirée contre un pilier : c'est l'ouverture
				return;
			}
			body.launch(new Vec3(dir.x, body.getDeltaMovement().y, dir.z));
			sand(body.position(), 8, 0.8);
			for (ServerPlayer p : raid.standing()) {
				if (flat(p.position(), body.position()) < 2.6 && Math.abs(p.getY() - body.getY()) < 3 && struck.add(p.getUUID())) {
					raid.hit(body, p, 12, dir, 1.2);
				}
			}
		} else if (t == 50) {
			body.launch(Vec3.ZERO);
		}
	}

	private void pound(int t) {
		if (t == 0) {
			body.gesture(RaidPose.SLAM_READY, 24);
			dangerDisc(body.position(), 6, 24);
		} else if (t == 24) {
			body.gesture(RaidPose.SLAM, 14);
			sound(SoundEvents.GENERIC_EXPLODE.value(), 1.6F, 0.9F);
			sand(body.position(), 80, 3);
			hitDisc(body.position(), 6, 11, 1, false);
		}
	}

	private void spit(int t) {
		if (t == 0) {
			body.gesture(RaidPose.CALL, 16);
		} else if (t == 16) {
			sound(SoundEvents.LLAMA_SPIT, 2, 0.5F);
			for (ServerPlayer p : raid.standing()) {
				for (int i = 0; i < 3; i++) {
					double s = i == 0 ? 0 : 3;
					Vec3 at = new Vec3(p.getX() + body.getRandom().nextGaussian() * s, Mth.floor(p.getY()), p.getZ() + body.getRandom().nextGaussian() * s);
					drop(at, 2.2, 7, 26 + i * 5, b -> {
						sand(b, 30, 1.2);
						level.playSound(null, b.x, b.y, b.z, SoundEvents.DECORATED_POT_SHATTER.value(), SoundSource.HOSTILE, 1.4F, 0.5F);
					});
				}
			}
		}
	}
}
