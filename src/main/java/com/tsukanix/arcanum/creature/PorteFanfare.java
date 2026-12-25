package com.tsukanix.arcanum.creature;

import java.util.List;

import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** Liesse : un tambour qui marche encore au pas. Son roulement rend les monstres autour plus rapides ; un sort reçu à temps le fait taire. */
public final class PorteFanfare extends WorldCreature {
	private static final double HEARD = 12;
	private static final int SWIFT = 120;
	private static final int ROLL_EVERY = 170;
	private static final float BATON = 4;
	private static final double REACH = 2.6;

	private int rollAt = 30;

	PorteFanfare(EntityType<? extends PorteFanfare> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
	}

	@Override
	public String model() {
		return "porte_fanfare";
	}

	@Override
	protected String weakness() {
		return "thunder_lance";
	}

	private List<Mob> band() {
		return level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(HEARD), m -> m instanceof Enemy && m != this && !(m instanceof MiniBoss) && m.isAlive());
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = distanceTo(target);
		if (rest >= 14 && tickCount >= rollAt && !band().isEmpty()) {
			roll();
		} else if (rest >= 18 && d < REACH) {
			baton(target);
		} else if (tickCount % 8 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	private void roll() {
		rollAt = tickCount + ROLL_EVERY;
		start(new Move(RaidPose.CALL, 34, RaidPose.SHIFT, 12, t -> {
			if (t != 0) {
				return;
			}
			ServerLevel level = (ServerLevel) level();
			playSound(SoundEvents.RAVAGER_ROAR, 0.7F, 1.6F);
			for (Mob m : band()) {
				m.addEffect(new MobEffectInstance(MobEffects.SPEED, SWIFT, 1), this);
				level.sendParticles(ParticleTypes.NOTE, m.getX(), m.getY() + m.getBbHeight() + 0.3, m.getZ(), 3, 0.3, 0.1, 0.3, 1);
			}
		}));
	}

	@Override
	protected void always(ServerLevel level) {
		if (preparing() && gesture() == RaidPose.CALL && tickCount % 3 == 0) {
			playSound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1.6F, tickCount % 6 == 0 ? 0.7F : 0.9F);
			level.sendParticles(ParticleTypes.NOTE, getX(), getY() + 1.7, getZ(), 1, 0.4, 0.2, 0.4, 1);
		}
	}

	private void baton(LivingEntity target) {
		face(target.position());
		start(new Move(RaidPose.SLASH_READY, 13, RaidPose.SLASH, 9, t -> {
			if (t == 0) {
				playSound(SoundEvents.NOTE_BLOCK_SNARE.value(), 1.2F, 0.7F);
				if (target.isAlive() && distanceTo(target) < REACH + 0.5) {
					strike(target, BATON, 0);
				}
			}
		}));
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		if (cast != null && preparing() && gesture() == RaidPose.CALL) { // la peau du tambour a sauté
			stun(40);
			playSound(SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 1.4F, 0.5F);
		}
		return super.taken(source, damage, cast);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.NOTE_BLOCK_BASEDRUM.value();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ARMOR_STAND_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ARMOR_STAND_BREAK;
	}
}
