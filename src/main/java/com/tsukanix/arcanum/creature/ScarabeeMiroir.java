package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Midi : il pousse devant lui un disque d'or poli, comme d'autres poussent une boule. Ce qui le touche de face repart d'où c'est venu. Il se
 * découvre quand il s'est jeté en avant : le disque planté dans le sable, il tire dessus sans le ravoir tout de suite.
 */
public final class ScarabeeMiroir extends WorldCreature {
	private static final ParticleOptions RAY = ArcanumParticles.of(ArcanumParticles.PUFF, 0xFFE07A, 0.45F);
	private static final double REACH = 8;
	private static final double WIDTH = 1.8;
	private static final int RUSH = 9;
	private static final int STUCK = 46;
	private static final float BLOW = 5;
	private static final float SHIELDED = 0.1F;
	/** Ce qui revient : un éclat, sur l'endroit d'où le coup est parti, un instant plus tard. */
	private static final int BACK = 16;
	private static final double SPOT = 1.4;
	private static final float SHARD = 4;

	private @Nullable Vec3 answer;
	private int until;

	ScarabeeMiroir(EntityType<? extends ScarabeeMiroir> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 22).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
	}

	@Override
	public String model() {
		return "scarabee_miroir";
	}

	@Override
	protected String weakness() {
		return "snare_rune";
	}

	/** Tient-il encore son disque devant lui ? */
	boolean guarded() {
		return !stunned() && gesture() != RaidPose.THRUST;
	}

	/** Ce coup vient-il de face ? */
	private boolean ahead(Vec3 from) {
		Vec3 gap = from.subtract(position()).multiply(1, 0, 1);
		return gap.lengthSqr() > 0.01 && gap.normalize().dot(Vec3.directionFromRotation(0, yBodyRot)) > 0.35;
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		float hurt = super.taken(source, damage, cast);
		Entity by = source.getEntity();
		if (by == null || !guarded() || cast != null && cast.spell().id().getPath().equals(weakness()) || !ahead(by.position())) {
			return hurt;
		}
		ServerLevel level = (ServerLevel) level();
		playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 1.5F);
		Vec3 disc = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(0.9)).add(0, 0.8, 0);
		level.sendParticles(ParticleTypes.END_ROD, disc.x, disc.y, disc.z, 6, 0.2, 0.3, 0.2, 0.06);
		if (answer == null && by instanceof LivingEntity && distanceToSqr(by) > 9) {
			answer = by.position();
			until = tickCount + BACK;
			Danger.disc(level, answer, SPOT, BACK, this);
		}
		return hurt * SHIELDED;
	}

	@Override
	protected void always(ServerLevel level) {
		if (answer == null || tickCount < until) {
			return;
		}
		Vec3 to = answer.add(0, 0.8, 0);
		Vec3 from = getEyePosition();
		answer = null;
		double length = from.distanceTo(to);
		for (double d = 0; d < length; d += 0.35) {
			Vec3 p = from.lerp(to, d / length);
			level.sendParticles(RAY, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.END_ROD, to.x, to.y, to.z, 14, 0.4, 0.4, 0.4, 0.08);
		playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6F, 1.7F);
		for (LivingEntity e : caught(to.add(0, -0.8, 0), SPOT, 2)) {
			strike(e, SHARD, 0);
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = distanceTo(target);
		if (rest >= 44 && d < REACH - 1.5 && onGround() && hasLineOfSight(target)) {
			rush(target);
			return;
		}
		if (tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
		}
		Vec3 gap = target.position().subtract(position()); // il tourne lentement : on peut passer derrière
		float want = (float) Math.toDegrees(Math.atan2(-gap.x, gap.z));
		setYBodyRot(net.minecraft.util.Mth.approachDegrees(yBodyRot, want, 4));
	}

	/** Il se jette derrière son disque, qui se plante au bout. */
	private void rush(LivingEntity target) {
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		Danger.lane((ServerLevel) level(), position(), REACH, WIDTH, yaw, 22, this);
		playSound(block(SoundEvents.SAND.breakSound()), 1.4F, 0.6F);
		java.util.Set<LivingEntity> met = new java.util.HashSet<>();
		start(new Move(RaidPose.THRUST_READY, 22, RaidPose.THRUST, RUSH + STUCK, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			ServerLevel level = (ServerLevel) level();
			if (t < RUSH) {
				setDeltaMovement(way.x * 0.75, getDeltaMovement().y, way.z * 0.75);
				level.sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.2, getZ(), 3, 0.4, 0.1, 0.4, 0.02);
				for (LivingEntity e : caught(position().add(way.scale(0.7)), WIDTH / 2 + 0.2, 1.8)) {
					if (met.add(e) && strike(e, BLOW, 0)) {
						shove(e, way, 0.7);
					}
				}
			} else if (t == RUSH) {
				setDeltaMovement(0, getDeltaMovement().y, 0);
				playSound(block(SoundEvents.SAND.placeSound()), 1.6F, 0.5F);
				playSound(SoundEvents.ARMOR_EQUIP_GOLD.value(), 1.4F, 0.6F);
			} else if (t % 11 == 0) {
				playSound(block(SoundEvents.SAND.hitSound()), 1, 1.3F);
			}
		}));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.SILVERFISH_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.SHIELD_BLOCK.value();
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.SILVERFISH_DEATH;
	}
}
