package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Haute-Sève : il veillait sur la forêt, et soigne encore tout ce qui y vit. Il charge ; quand un monstre proche est blessé, il s'arrête,
 * plante ses bois dans la terre et le soigne. Un sort l'interrompt.
 */
public final class CerfRacine extends WorldCreature {
	private static final double SPEED = 0.75;
	private static final int RUN = 14;
	private static final float GORE = 5;
	static final double HEALS = 9;
	private static final float SAP = 1.5F;

	private boolean hit;

	CerfRacine(EntityType<? extends CerfRacine> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	public String model() {
		return "cerf_racine";
	}

	@Override
	protected String weakness() {
		return "rune_mill";
	}

	private java.util.List<LivingEntity> hurtAround() {
		return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(HEALS), e -> e != this && e instanceof Enemy && !(e instanceof MiniBoss) && e.isAlive() && e.getHealth() < e.getMaxHealth());
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		if (cast != null && gesture() == RaidPose.CALL) {
			stun(40);
			playSound(SoundEvents.CREAKING_SWAY, 1, 0.7F);
		}
		return super.taken(source, damage, cast);
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = distanceTo(target);
		if (rest >= 30 && onGround()) {
			if (!hurtAround().isEmpty()) {
				heal();
				return;
			} else if (d < 11 && hasLineOfSight(target)) {
				charge(target);
				return;
			}
		}
		if (tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	private void heal() {
		playSound(SoundEvents.BONE_MEAL_USE, 1.4F, 0.6F);
		start(new Move(RaidPose.AIM, 14, RaidPose.CALL, 60, t -> {
			if (t % 10 != 0) {
				return;
			}
			ServerLevel level = (ServerLevel) level();
			for (LivingEntity e : hurtAround()) {
				e.heal(SAP);
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 6, 0.4, 0.5, 0.4, 0);
			}
			level.sendParticles(ParticleTypes.CHERRY_LEAVES, getX(), getY() + 2, getZ(), 6, 1, 0.4, 1, 0);
			playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 0.6F + t * 0.01F);
		}));
	}

	private void charge(LivingEntity target) {
		face(target.position());
		hit = false;
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		Danger.lane((ServerLevel) level(), position(), RUN * SPEED, 1.8, yaw, 16, this);
		playSound(SoundEvents.GOAT_PREPARE_RAM, 1, 0.8F);
		start(new Move(RaidPose.THRUST_READY, 16, RaidPose.THRUST, RUN + 6, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t >= RUN) {
				return;
			}
			setDeltaMovement(way.x * SPEED, Math.min(getDeltaMovement().y, 0), way.z * SPEED);
			if (!hit && target.isAlive() && getBoundingBox().inflate(0.4).intersects(target.getBoundingBox())) {
				hit = true;
				if (strike(target, GORE, 0)) {
					target.push(way.x * 0.6, 0.4, way.z * 0.6);
					target.needsSync = true;
				}
			}
		}));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.CREAKING_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.CREAKING_SWAY;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.CREAKING_DEATH;
	}
}
