package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Haute-Sève : un buisson qui se souvient d'avoir tenu une maison debout. Il lance une liane au ras du sol ; qui se laisse prendre est tiré
 * jusqu'à lui. Un pas de côté, ou un saut, suffit.
 */
public final class GrimpeLierre extends WorldCreature {
	private static final double REACH = 9;
	private static final double WIDTH = 1.4;
	private static final int THROW = 6;
	private static final float SQUEEZE = 5;

	private boolean caught;

	GrimpeLierre(EntityType<? extends GrimpeLierre> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.23).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	public String model() {
		return "grimpe_lierre";
	}

	@Override
	protected String weakness() {
		return "ember";
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = distanceTo(target);
		if (rest >= 30 && d < REACH - 1 && onGround() && hasLineOfSight(target)) {
			whip(target);
		} else if (d > 5 && tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	private void whip(LivingEntity target) {
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		caught = false;
		Danger.lane((ServerLevel) level(), position(), REACH, WIDTH, yaw, 16, this);
		playSound(block(SoundEvents.VINE.stepSound()), 1.4F, 0.6F);
		start(new Move(RaidPose.THRUST_READY, 16, RaidPose.THRUST, THROW + 18, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			ServerLevel level = (ServerLevel) level();
			Vec3 gap = target.position().subtract(position());
			double ahead = gap.x * way.x + gap.z * way.z;
			if (t < THROW) {
				double far = REACH * (t + 1) / THROW;
				Vec3 tip = position().add(way.scale(far));
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.VINE.defaultBlockState()), tip.x, tip.y + 0.2, tip.z, 8, 0.3, 0.05, 0.3, 0.05);
				double side = Math.abs(gap.z * way.x - gap.x * way.z);
				if (!caught && target.isAlive() && ahead > 0 && ahead <= far + 0.4 && side < WIDTH / 2 + 0.3 && gap.y > -1 && gap.y < 0.6) { // au ras du sol : on saute par-dessus
					caught = true;
					playSound(block(SoundEvents.VINE.stepSound()), 1.6F, 1.2F);
				}
			} else if (caught && target.isAlive() && t < THROW + 12) {
				if (ahead > 1.6 && ahead < REACH + 2) {
					target.setDeltaMovement(-way.x * 0.55, 0.08, -way.z * 0.55);
					target.needsSync = true;
				} else if (ahead <= 1.6) {
					caught = false;
					target.setDeltaMovement(Vec3.ZERO);
					target.needsSync = true;
					strike(target, SQUEEZE, 0);
				}
			}
		}));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return block(SoundEvents.VINE.stepSound());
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
