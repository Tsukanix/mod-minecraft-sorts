package com.tsukanix.arcanum.creature;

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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Braséane : un crabe de scorie. Il brûle ce qu'il touche, sauf quand il est mouillé. */
public final class Scorion extends WorldCreature {
	private static final float PINCH = 4;
	private static final int BURN = 3;
	private static final double REACH = 2.3;

	Scorion(EntityType<? extends Scorion> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 16).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.ARMOR, 0)
			.add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
	}

	@Override
	public String model() {
		return "scorion";
	}

	@Override
	protected String weakness() {
		return "water_lash";
	}

	@Override
	protected void hunt(LivingEntity target) {
		if (rest >= 14 && distanceTo(target) < REACH) {
			face(target.position());
			start(new Move(RaidPose.SLASH_READY, 10, RaidPose.SLASH, 8, t -> {
				if (t == 0) {
					playSound(SoundEvents.CROSSBOW_LOADING_END.value(), 0.8F, 0.7F);
					if (target.isAlive() && distanceTo(target) < REACH + 0.6) {
						strike(target, PINCH, wet() ? 0 : BURN);
					}
				}
			}));
		} else if (tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	@Override
	public void playerTouch(Player player) {
		super.playerTouch(player);
		if (level() instanceof ServerLevel && isAlive() && !wet() && !player.isOnFire() && !player.hasInfiniteMaterials()) {
			player.igniteForSeconds(BURN);
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide() && random.nextInt(8) == 0) {
			level().addParticle(isInWaterOrRain() ? SoftParticles.CLOUD : SoftParticles.SMALL_FLAME, getRandomX(0.4), getY() + 0.6, getRandomZ(0.4), 0, 0.03, 0);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.LAVA_POP;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.SHULKER_HURT_CLOSED;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.TURTLE_EGG_BREAK;
	}
}
