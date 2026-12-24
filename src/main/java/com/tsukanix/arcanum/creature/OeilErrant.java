package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.raid.RaidPose;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Midi : une fenêtre ronde de tour de guet, partie sans sa tour. Il ne sait que regarder. Il fixe sa proie, puis la brûle ; mais s'il la perd
 * de vue pendant qu'il la fixe, il cligne, tout perdu, et descend à portée de main.
 */
public final class OeilErrant extends WorldCreature {
	private static final ParticleOptions RAY = ArcanumParticles.of(ArcanumParticles.PUFF, 0xFFE07A, 0.45F);
	private static final double HOVER = 2.4;
	private static final double SPEED = 0.13;
	private static final double FAR = 13;
	private static final int STARE = 44;
	/** Les derniers instants, il ne suit plus : c'est là qu'on s'écarte. */
	private static final int LOCK = 14;
	private static final float BURN = 5;
	private static final int LOST = 60;

	private @Nullable Vec3 spot;

	OeilErrant(EntityType<? extends OeilErrant> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 28);
	}

	@Override
	public String model() {
		return "oeil_errant";
	}

	@Override
	protected String weakness() {
		return "ink_doubles";
	}

	private double under() {
		BlockPos.MutableBlockPos p = blockPosition().mutable();
		for (int i = 0; i < 8; i++, p.move(0, -1, 0)) {
			var state = level().getBlockState(p);
			if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level(), p).isEmpty()) {
				return p.getY() + 1;
			}
		}
		return getY() - HOVER - 1;
	}

	@Override
	protected void always(ServerLevel level) {
		setNoGravity(!stunned());
		if (stunned() || isNoAi()) {
			return;
		}
		double up = Math.clamp((under() + HOVER + Math.sin(tickCount * 0.07) * 0.2 - getY()) * 0.12, -0.12, 0.16);
		Vec3 v = getDeltaMovement();
		setDeltaMovement(v.x * 0.88, up, v.z * 0.88);
		LivingEntity target = getTarget();
		if (preparing() && target != null) {
			if (!target.isAlive() || !hasLineOfSight(target)) {
				stun(LOST);
				playSound(SoundEvents.ENDER_EYE_DEATH, 1.6F, 0.6F);
				spot = null;
				return;
			}
			stare(level, target);
		}
	}

	private int stare;

	private void stare(ServerLevel level, LivingEntity target) {
		stare++;
		if (stare < STARE - LOCK) {
			face(target.position());
			spot = target.position().add(0, target.getBbHeight() * 0.5, 0);
		} else if (stare == STARE - LOCK && spot != null) {
			Danger.disc(level, spot.add(0, -target.getBbHeight() * 0.5, 0), 1.3, LOCK, this);
			playSound(SoundEvents.BEACON_POWER_SELECT, 1.2F, 1.9F);
		}
		if (spot != null && stare % 2 == 0) { // un fil de lumière : il a choisi
			Vec3 from = getEyePosition();
			for (int i = 1; i < 7; i++) {
				Vec3 p = from.lerp(spot, (i + stare % 8 / 8.0) / 7);
				level.sendParticles(RAY, p.x, p.y, p.z, 1, 0, 0, 0, 0);
			}
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		Vec3 gap = target.position().subtract(position()).multiply(1, 0, 1);
		double d = gap.length();
		face(target.position());
		if (rest >= 36 && d < FAR && hasLineOfSight(target)) {
			gaze();
			return;
		}
		if (d > 0.1) { // ni trop près ni trop loin, et toujours un peu de côté
			Vec3 to = gap.scale(1 / d);
			Vec3 v = to.scale(d > FAR - 4 ? SPEED : d < 6 ? -SPEED : 0).add(-to.z * 0.05, 0, to.x * 0.05);
			setDeltaMovement(v.x, getDeltaMovement().y + (horizontalCollision ? 0.2 : 0), v.z);
		}
	}

	private void gaze() {
		stare = 0;
		spot = null;
		playSound(SoundEvents.BEACON_AMBIENT, 1.4F, 1.8F);
		start(new Move(RaidPose.AIM, STARE, RaidPose.SHOOT, 16, t -> {
			if (t != 0 || spot == null) {
				return;
			}
			ServerLevel level = (ServerLevel) level();
			Vec3 from = getEyePosition();
			double length = from.distanceTo(spot);
			for (double k = 0.4; k < length; k += 0.22) {
				Vec3 p = from.lerp(spot, k / length);
				level.sendParticles(RAY, p.x, p.y, p.z, 2, 0.03, 0.03, 0.03, 0);
				if (k % 1 < 0.22) {
					level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.01);
				}
			}
			level.sendParticles(ParticleTypes.FLAME, spot.x, spot.y - 0.4, spot.z, 16, 0.5, 0.3, 0.5, 0.04);
			playSound(SoundEvents.FIRECHARGE_USE, 1.4F, 1.5F);
			for (LivingEntity e : caught(spot.add(0, -0.9, 0), 1.3, 2)) {
				strike(e, BURN, 3);
			}
		}));
	}

	@Override
	public boolean causeFallDamage(double distance, float factor, DamageSource source) {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.AMETHYST_BLOCK_CHIME;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(SoundEvents.GLASS.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return block(SoundEvents.GLASS.breakSound());
	}
}
