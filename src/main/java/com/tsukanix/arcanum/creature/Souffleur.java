package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;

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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Braséane : un soufflet vivant. Il se gonfle, puis crache du feu en cône. Mouillé, il tousse et ne crache plus. */
public final class Souffleur extends WorldCreature {
	private static final double RANGE = 6;
	/** Cosinus du demi-angle du cône (25 degrés). */
	private static final double CONE = 0.9;
	private static final float FLAME = 2;
	private static final int INHALE = 26;
	private static final int BREATH = 20;

	private boolean soaked;

	Souffleur(EntityType<? extends Souffleur> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 22).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	public String model() {
		return "souffleur";
	}

	@Override
	protected String weakness() {
		return "clear_rain";
	}

	@Override
	protected void always(ServerLevel level) {
		boolean now = wet();
		if (now && !soaked) { // la première goutte lui coupe le souffle
			playSound(SoundEvents.FIRE_EXTINGUISH, 1, 0.8F);
			level.sendParticles(SoftParticles.CLOUD, getX(), getY() + 1, getZ(), 12, 0.3, 0.3, 0.3, 0.05);
			if (attacking()) {
				stun(40);
			}
		}
		soaked = now;
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = distanceTo(target);
		if (rest >= 40 && d < RANGE - 0.5 && !soaked && hasLineOfSight(target)) {
			breathe(target);
		} else if (tickCount % 8 == 0) {
			if (d < 3 || soaked && d < 9) { // trop près, ou sans feu : il recule
				Vec3 away = position().add(position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(5));
				getNavigation().moveTo(away.x, away.y, away.z, 1.1);
			} else if (d > RANGE - 1.5) {
				getNavigation().moveTo(target, 1);
			} else {
				getNavigation().stop();
			}
		}
	}

	private void breathe(LivingEntity target) {
		face(target.position());
		Vec3 way = target.position().subtract(position()).multiply(1, 0, 1).normalize();
		Danger.lane((ServerLevel) level(), position(), RANGE, 2.6, getYRot(), INHALE, this);
		playSound(SoundEvents.BREEZE_INHALE, 1, 0.7F);
		start(new Move(RaidPose.AIM, INHALE, RaidPose.SHOOT, BREATH, t -> {
			ServerLevel level = (ServerLevel) level();
			Vec3 mouth = position().add(0, 0.85, 0).add(way.scale(0.9));
			if (t == 0) {
				playSound(SoundEvents.FIRECHARGE_USE, 1.2F, 0.6F);
			}
			for (int i = 0; i < 5; i++) {
				Vec3 v = way.add(random.nextGaussian() * 0.16, random.nextGaussian() * 0.07 + 0.03, random.nextGaussian() * 0.16).scale(0.42);
				level.sendParticles(i == 0 ? SoftParticles.SMOKE : SoftParticles.FLAME, mouth.x, mouth.y, mouth.z, 0, v.x, v.y, v.z, 1);
			}
			if (t % 5 != 2) {
				return;
			}
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, mouth).inflate(RANGE), e -> e != this && (e == target || e == getTarget()))) {
				Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
				if (to.length() < RANGE && Math.abs(e.getY() - getY()) < 2 && (to.length() < 1 || to.normalize().dot(way) > CONE) && hasLineOfSight(e)) {
					strike(e, FLAME, 3);
				}
			}
		}));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.BREEZE_IDLE_GROUND;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ARMOR_EQUIP_LEATHER.value();
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.BREEZE_DEFLECT;
	}
}
