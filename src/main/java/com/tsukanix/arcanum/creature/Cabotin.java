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
import net.minecraft.world.phys.Vec3;

/**
 * Liesse : un masque de théâtre qui a gardé ses jambes. Le masque qui rit fait semblant, le masque qui pleure bondit pour de vrai : on le lit
 * sur son visage, pas sur ses gestes.
 */
public final class Cabotin extends WorldCreature {
	/** Formes du modèle. */
	public static final int LAUGHS = 0;
	public static final int WEEPS = 1;

	private static final float LAND = 5;
	private static final double RADIUS = 1.7;
	private static final double FAR = 8;
	private static final int FLIGHT = 9;

	private int feints;

	Cabotin(EntityType<? extends Cabotin> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 18).add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.SAFE_FALL_DISTANCE, 12);
	}

	@Override
	public String model() {
		return "cabotin";
	}

	@Override
	protected String weakness() {
		return "steel_fan";
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = distanceTo(target);
		if (rest >= 16 && d < FAR && onGround() && hasLineOfSight(target)) {
			face(target.position());
			if (feints > 0 && random.nextInt(3) < feints) { // jamais plus de deux feintes de suite
				leap(target);
			} else {
				feint(target);
			}
		} else if (tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	/** Le même élan, mais il retombe à côté en riant. */
	private void feint(LivingEntity target) {
		feints++;
		form(LAUGHS);
		playSound(SoundEvents.WITCH_CELEBRATE, 0.7F, 1.6F);
		Vec3 side = target.position().subtract(position()).multiply(1, 0, 1).normalize().yRot((float) (random.nextBoolean() ? 1.3 : -1.3));
		start(new Move(RaidPose.SLAM_READY, 14, RaidPose.SHIFT, FLIGHT, t -> {
			if (t == 0) {
				setDeltaMovement(side.x * 0.45, 0.36, side.z * 0.45);
			}
		}));
	}

	/** Il bondit là où était sa cible. */
	private void leap(LivingEntity target) {
		feints = 0;
		form(WEEPS);
		Vec3 at = target.position();
		Vec3 way = at.subtract(position()).multiply(1, 0, 1);
		Danger.disc((ServerLevel) level(), at, RADIUS, 16 + FLIGHT, this);
		playSound(SoundEvents.VEX_AMBIENT, 0.9F, 0.5F);
		start(new Move(RaidPose.SLAM_READY, 16, RaidPose.SLAM, FLIGHT + 8, t -> {
			if (t < FLIGHT) {
				setDeltaMovement(way.x / FLIGHT, 0.42 - t * 0.09, way.z / FLIGHT);
			} else if (t == FLIGHT) {
				ServerLevel level = (ServerLevel) level();
				setDeltaMovement(0, -0.4, 0);
				playSound(SoundEvents.ARMOR_STAND_FALL, 1, 0.8F);
				level.sendParticles(SoftParticles.CLOUD, at.x, at.y + 0.1, at.z, 10, 0.7, 0.05, 0.7, 0.03);
				if (target.isAlive() && target.position().subtract(at).horizontalDistance() < RADIUS + 0.3 && Math.abs(target.getY() - at.y) < 1.8) {
					strike(target, LAND, 0);
				}
			} else if (t == FLIGHT + 7) {
				form(LAUGHS);
			}
		}));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.WITCH_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.SHIELD_BLOCK.value();
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ITEM_BREAK.value();
	}
}
