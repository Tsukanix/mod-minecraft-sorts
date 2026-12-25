package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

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
 * Murval : un bélier de siège à qui personne n'a dit que la porte était ouverte. De face, presque rien ne le blesse ; il fonce tout droit, dépasse
 * sa cible et montre son dos.
 */
public final class BelierDeTuf extends WorldCreature {
	private static final float GORE = 6;
	private static final double SPEED = 0.8;
	private static final int RUN = 16;
	private static final double LANE = 1.8;
	/** Ce qui passe à travers le front. */
	private static final float FRONT = 0.2F;
	/** Demi-angle blindé, en cosinus : un peu plus d'un tiers de tour. */
	private static final double SHIELD = 0.35;

	private boolean hit;

	BelierDeTuf(EntityType<? extends BelierDeTuf> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 28).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
	}

	@Override
	public String model() {
		return "belier_de_tuf";
	}

	@Override
	protected String weakness() {
		return "amass";
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		float hurt = super.taken(source, damage, cast);
		Vec3 from = source.getSourcePosition();
		if (from == null || stunned() || cast != null && cast.spell().id().getPath().equals(weakness())) {
			return hurt; // Amass le soulève : son front ne sert plus à rien
		}
		return shielded(from) ? hurt * FRONT : hurt;
	}

	/** Ce point est-il devant son front ? */
	boolean shielded(Vec3 from) {
		Vec3 to = from.subtract(position()).multiply(1, 0, 1).normalize();
		return to.dot(Vec3.directionFromRotation(0, yBodyRot)) > SHIELD;
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = distanceTo(target);
		if (rest >= 36 && d < 12 && onGround() && hasLineOfSight(target)) {
			charge(target);
		} else if (tickCount % 6 == 0) {
			getNavigation().moveTo(target, d < 5 ? 0.7 : 1);
		}
	}

	private void charge(LivingEntity target) {
		face(target.position());
		hit = false;
		float yaw = getYRot();
		Vec3 way = target.position().subtract(position()).multiply(1, 0, 1).normalize();
		Danger.lane((ServerLevel) level(), position(), RUN * SPEED, LANE, yaw, 18, this);
		playSound(SoundEvents.GOAT_PREPARE_RAM, 1.2F, 0.6F);
		start(new Move(RaidPose.THRUST_READY, 18, RaidPose.THRUST, RUN + 10, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t >= RUN) {
				return; // il s'arrête, dos à sa cible
			}
			if (t > 1 && horizontalCollision && !level().noCollision(this, getBoundingBox().move(way.scale(0.5)).move(0, 0.9, 0))) {
				playSound(SoundEvents.GOAT_RAM_IMPACT, 1.4F, 0.6F);
				stun(50);
				return;
			}
			setDeltaMovement(way.x * SPEED, Math.min(getDeltaMovement().y, 0), way.z * SPEED);
			((ServerLevel) level()).sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.1, getZ(), 2, 0.3, 0.05, 0.3, 0.02);
			if (!hit && target.isAlive() && getBoundingBox().inflate(0.4).intersects(target.getBoundingBox())) {
				hit = true;
				playSound(SoundEvents.GOAT_RAM_IMPACT, 1.2F, 0.8F);
				if (strike(target, GORE, 0)) {
					target.push(way.x * 0.9, 0.35, way.z * 0.9);
					target.needsSync = true;
				}
			}
		}));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.GOAT_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(SoundEvents.TUFF.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return block(SoundEvents.TUFF.breakSound());
	}
}
