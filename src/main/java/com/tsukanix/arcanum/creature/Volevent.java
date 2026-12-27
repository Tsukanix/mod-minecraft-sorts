package com.tsukanix.arcanum.creature;

import java.util.HashSet;
import java.util.Set;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Hautes-Brises : un cerf-volant dont plus personne ne tient la ficelle. Il tourne trop vite pour qu'on le vise, puis pique droit devant
 * lui. Déchiré, il ne sait plus monter ; s'il se jette dans un mur, il se froisse.
 */
public final class Volevent extends WorldCreature {
	static final int TORN = 1;

	private static final double SPEED = 0.46;
	private static final double RING = 6;
	private static final int LEAN = 22;
	private static final int DIVE = 11;
	private static final double LENGTH = 13;
	private static final float SLAP = 5;
	private static final int CRUMPLED = 40;

	Volevent(EntityType<? extends Volevent> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 22).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 28).add(Attributes.SAFE_FALL_DISTANCE, 64);
	}

	@Override
	public String model() {
		return "volevent";
	}

	@Override
	protected String weakness() {
		return "scarlet_shot";
	}

	@Override
	protected void always(ServerLevel level) {
		setNoGravity(!stunned());
		if (form() != TORN && getHealth() <= getMaxHealth() / 2) {
			form(TORN);
			playSound(block(SoundEvents.WOOL.breakSound()), 1.6F, 0.7F);
			level.sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.7, getZ(), 12, 0.4, 0.4, 0.4, 0.05);
		}
		if (stunned() || isNoAi()) {
			return;
		}
		if (preparing()) {
			setDeltaMovement(getDeltaMovement().scale(0.6));
		} else if (!attacking() && getTarget() == null) { // sans personne à taquiner, il flotte
			double up = Math.clamp((Flight.floor(this) + 2.5 + Math.sin(tickCount * 0.07) - getY()) * 0.08, -0.1, 0.12);
			setDeltaMovement(getDeltaMovement().multiply(0.92, 0, 0.92).add(0, up, 0));
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double gap = target.position().subtract(position()).horizontalDistance();
		if (rest >= 44 && gap > 3 && gap < LENGTH - 4 && hasLineOfSight(target)) {
			dive(target);
			return;
		}
		boolean torn = form() == TORN;
		double a = (tickCount + getId() * 17) * (torn ? 0.07 : 0.115);
		Vec3 to = target.position().add(Math.cos(a) * RING, (torn ? 1.2 : 3.2) + Math.sin(a * 2.3), Math.sin(a) * RING);
		Flight.toward(this, to, torn ? SPEED * 0.6 : SPEED);
		if (getDeltaMovement().horizontalDistance() > 0.05) {
			face(position().add(getDeltaMovement()));
		}
	}

	/** Il se cabre, puis traverse tout droit, au ras du sol. */
	private void dive(LivingEntity target) {
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		Vec3 from = new Vec3(getX(), target.getY(), getZ());
		double high = Math.max(0.4, getY() - target.getY());
		Danger.lane((ServerLevel) level(), from, LENGTH, 2, yaw, LEAN, this);
		playSound(SoundEvents.PHANTOM_FLAP, 1.4F, 1.6F);
		Set<LivingEntity> met = new HashSet<>();
		start(new Move(RaidPose.THRUST_READY, LEAN, RaidPose.THRUST, DIVE + 3, t -> {
			if (t == 0) {
				playSound(SoundEvents.PHANTOM_SWOOP, 1.4F, 1.5F);
			}
			double u = Math.min(1, (t + 1.0) / DIVE);
			double y = Mth.lerp(Math.min(1, u * 3), high, 0.4) + Math.max(0, u - 0.8) * 9;
			setDeltaMovement(from.add(way.scale(LENGTH * u)).add(0, y, 0).subtract(position()));
			face(position().add(way));
			if (horizontalCollision) {
				stun(CRUMPLED);
				playSound(block(SoundEvents.BAMBOO_WOOD.breakSound()), 1.4F, 0.8F);
				return;
			}
			((ServerLevel) level()).sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.6, getZ(), 2, 0.2, 0.2, 0.2, 0.01);
			for (LivingEntity e : caught(position(), 1.4, 2)) {
				if (met.add(e) && strike(e, SLAP, 0)) {
					Flight.push(e, way.scale(0.55).add(0, 0.38, 0));
				}
			}
		}));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.PHANTOM_FLAP;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(SoundEvents.WOOL.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return block(SoundEvents.WOOL.breakSound());
	}
}
