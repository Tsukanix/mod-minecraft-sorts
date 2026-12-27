package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.particle.SoftParticles;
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
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Blancveille : l'allumeur de lanternes qui a perdu sa rue. Tant qu'il cache sa flamme, on le devine à peine et les coups le traversent. Il doit
 * l'ouvrir pour frapper, et reste alors allumé un moment. Le feu la rallume malgré lui.
 */
public final class Lanternier extends WorldCreature {
	static final int DARK = 0;
	static final int LIT = 1;

	private static final double RADIUS = 4.5;
	private static final int OPENING = 30;
	private static final float GLARE = 5;
	private static final int DAZZLED = 50;
	/** Allumé après son propre éclair, ou par le feu d'un autre. */
	private static final int AFTER = 80;
	private static final int RELIT = 160;
	private static final int CAUGHT = 50;
	private static final float THROUGH = 0.4F;

	private int light;

	Lanternier(EntityType<? extends Lanternier> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 22).add(Attributes.MOVEMENT_SPEED, 0.25);
	}

	@Override
	public String model() {
		return "lanternier";
	}

	@Override
	protected String weakness() {
		return "ember";
	}

	@Override
	public boolean faint() {
		return form() == DARK;
	}

	@Override
	protected void always(ServerLevel level) {
		if (form() == DARK) {
			if (tickCount % 12 == 0) { // un peu de neige dérangée : qui regarde bien le suit
				level.sendParticles(SoftParticles.SNOWFLAKE, getX(), getY() + 0.1, getZ(), 2, 0.25, 0.05, 0.25, 0.01);
			}
			return;
		}
		if (tickCount % 5 == 0) {
			Vec3 lamp = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(0.7));
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, lamp.x, lamp.y + 1.5, lamp.z, 1, 0.1, 0.1, 0.1, 0.01);
		}
		if (!attacking() && --light <= 0) {
			form(DARK);
			playSound(SoundEvents.CANDLE_EXTINGUISH, 1.5F, 0.6F);
			level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.6, getZ(), 12, 0.3, 0.3, 0.3, 0.02);
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		Vec3 gap = target.position().subtract(position()).multiply(1, 0, 1);
		if (form() == LIT) { // vu, il cherche le noir : il recule
			if (tickCount % 10 == 0 && gap.lengthSqr() > 0.01) {
				Vec3 away = position().subtract(gap.normalize().scale(6));
				getNavigation().moveTo(away.x, away.y, away.z, 1.1);
			}
		} else if (rest >= 30 && gap.length() < RADIUS - 1.5 && Math.abs(target.getY() - getY()) < 3) {
			open();
		} else if (tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	/** Ses mains s'écartent, la lumière sort, et l'éclair aveugle ce qui est resté devant. */
	private void open() {
		ServerLevel level = (ServerLevel) level();
		light(AFTER);
		Danger.disc(level, position(), RADIUS, OPENING, this);
		start(new Move(RaidPose.SLAM_READY, OPENING, RaidPose.SLAM, 14, t -> {
			if (t != 0) {
				return;
			}
			playSound(SoundEvents.SOUL_ESCAPE.value(), 2, 0.7F);
			playSound(block(SoundEvents.GLASS.placeSound()), 1.6F, 1.5F);
			for (int i = 0; i < 40; i++) {
				double a = i * Math.PI / 20;
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.2, getZ(), 0, Math.cos(a) * 0.3, 0.01, Math.sin(a) * 0.3, 1);
			}
			for (LivingEntity e : caught(position(), RADIUS, 3)) {
				if (strike(e, GLARE, 0)) {
					e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, DAZZLED), this);
				}
			}
		}));
	}

	private void light(int ticks) {
		if (form() == DARK) {
			playSound(SoundEvents.FLINTANDSTEEL_USE, 1.4F, 0.7F);
		}
		form(LIT);
		light = Math.max(light, ticks);
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		if (cast != null && Element.of(cast.spell()) == Element.FIRE) {
			if (form() == DARK) {
				stun(CAUGHT); // pris en pleine lumière
			}
			light(RELIT);
		}
		return super.taken(source, damage, cast) * (form() == DARK ? THROUGH : 1);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return block(SoundEvents.LANTERN.stepSound());
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(SoundEvents.LANTERN.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return block(SoundEvents.LANTERN.breakSound());
	}
}
