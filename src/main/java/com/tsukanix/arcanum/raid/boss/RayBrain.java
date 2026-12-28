package com.tsukanix.arcanum.raid.boss;

import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.raid.Raid;
import com.tsukanix.arcanum.raid.RaidBrain;
import com.tsukanix.arcanum.raid.RaidCreature;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Une raie de nuage : elle tourne au-dessus de sa cible, puis fonce tout droit (ou lance la foudre, si elle est d'orage). */
final class RayBrain extends RaidBrain {
	private static final int BREATHER = 45;
	private final boolean storm;
	private final double side;
	private Vec3 aim = Vec3.ZERO;
	private boolean bitten;
	/** Sa foudre est partie : elle descend souffler, à portée d'une épée. */
	private boolean spent;

	RayBrain(RaidCreature body, Raid raid, boolean storm) {
		super(body, raid);
		this.storm = storm;
		this.side = body.getRandom().nextDouble() * Math.PI * 2;
		body.setNoGravity(true);
		body.noPhysics = true;
		rest = -body.getRandom().nextInt(40);
	}

	private void fly(Vec3 to, double speed) {
		Vec3 way = to.subtract(body.position());
		Vec3 v = way.scale(0.12);
		body.launch(v.length() > speed ? v.normalize().scale(speed) : v);
	}

	@Override
	protected void idle() {
		ServerPlayer target = nearest();
		if (target == null) {
			body.launch(Vec3.ZERO);
			return;
		}
		double a = side + age * 0.045;
		boolean low = spent && rest < BREATHER;
		double r = low ? 2.4 : 7;
		fly(target.position().add(Math.cos(a) * r, (low ? 0.8 : 3.6) + Math.sin(age * 0.08 + side) * (low ? 0.2 : 0.7), Math.sin(a) * r), 0.55);
		face(yawTo(target.position()));
		if (rest > (spent ? BREATHER + 20 : 50) && body.distanceToSqr(target) < 14 * 14) {
			start(storm ? new Move("bolt", 34, this::bolt) : new Move("dive", 40, this::dive));
		}
	}

	private void dive(int t) {
		ServerPlayer p = nearest();
		if (t == 0) {
			bitten = false;
			body.gesture(RaidPose.SLASH_READY, 18);
			sound(SoundEvents.PHANTOM_SWOOP, 1.2F, 1.2F);
		}
		if (t < 18) {
			body.launch(body.getDeltaMovement().scale(0.7));
			if (p != null && t < 14) {
				aim = p.position().add(0, 0.6, 0).subtract(body.position()).normalize();
				face(yawTo(p.position()));
			}
		} else if (t < 32) {
			if (t == 18) {
				body.gesture(RaidPose.SLASH, 14);
			}
			body.launch(aim.scale(0.95));
			if (!bitten && p != null && p.position().add(0, 0.9, 0).distanceTo(body.position().add(0, 0.6, 0)) < 1.9) {
				bitten = raid.hit(body, p, 5, aim, 0.7);
			}
		} else {
			body.launch(new Vec3(0, 0.3, 0));
		}
	}

	private void bolt(int t) {
		body.launch(body.getDeltaMovement().scale(0.8));
		ServerPlayer p = nearest();
		if (t == 0 && p != null) {
			spent = true;
			body.gesture(RaidPose.AIM, 26);
			drop(new Vec3(p.getX(), Mth.floor(p.getY()), p.getZ()), 2.2, 6, 26, at -> {
				LeviathanBrain.lightning(level, at);
				level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 1, 1.4F);
			});
		}
		if (t % 4 == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, body.getX(), body.getY() + 0.6, body.getZ(), 3, 0.6, 0.2, 0.6, 0.1);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xBFE8FF, 1.2F), body.getX(), body.getY() + 0.6, body.getZ(), 1, 0.5, 0.2, 0.5, 0);
		}
	}
}
