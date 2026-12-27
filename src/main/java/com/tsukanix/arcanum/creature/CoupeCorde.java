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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Hautes-Brises : l'oiseau qui coupait les amarres. Il s'arrête au-dessus de sa proie, le temps de viser, tombe sur elle, la soulève et la
 * lâche, jamais plus haut qu'elle ne peut le supporter. Ensuite il se pose, essoufflé.
 */
public final class CoupeCorde extends WorldCreature {
	private static final double SPEED = 0.34;
	private static final double RING = 6;
	/** Aussi long que l'incantation d'une étoile : tant qu'il vise, il ne bouge plus. */
	private static final int AIMING = 46;
	private static final double HOVER = 4.6;
	private static final double GRIP = 2;
	private static final int FALL = 7;
	private static final int CLIMB = 34;
	private static final float PINCH = 3;
	private static final double HIGHEST = 8;
	private static final int WINDED = 60;

	private Vec3 spot = Vec3.ZERO;
	private @Nullable LivingEntity dropped;
	private int since;
	private double most;

	CoupeCorde(EntityType<? extends CoupeCorde> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 28).add(Attributes.SAFE_FALL_DISTANCE, 64);
	}

	@Override
	public String model() {
		return "coupe_corde";
	}

	@Override
	protected String weakness() {
		return "starfall";
	}

	/** Les blocs de chute que cette proie supporte sans mourir. */
	static double safe(LivingEntity prey) {
		return Math.min(HIGHEST, 1 + prey.getHealth());
	}

	@Override
	protected void always(ServerLevel level) {
		setNoGravity(!stunned());
		if (getFirstPassenger() instanceof LivingEntity held) {
			held.resetFallDistance();
		}
		if (dropped != null) { // même si elle roule au bas d'une falaise, ce n'est pas ce lâcher qui la tue
			dropped.fallDistance = Math.min(dropped.fallDistance, most);
			if (++since > 100 || !dropped.isAlive() || since > 4 && dropped.onGround()) {
				dropped = null;
			}
		}
		if (stunned() || isNoAi()) {
			return;
		}
		if (preparing()) {
			Flight.toward(this, spot.add(0, HOVER + Math.sin(tickCount * 0.2) * 0.12, 0), 0.6);
		} else if (!attacking() && getTarget() == null) {
			double up = Math.clamp((Flight.floor(this) + 4 + Math.sin(tickCount * 0.05) - getY()) * 0.08, -0.1, 0.12);
			setDeltaMovement(getDeltaMovement().multiply(0.92, 0, 0.92).add(0, up, 0));
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double gap = target.position().subtract(position()).horizontalDistance();
		if (rest >= 46 && gap < RING + 3 && hasLineOfSight(target) && !target.isPassenger()) {
			stoop(target);
			return;
		}
		double a = (tickCount + getId() * 23) * 0.055;
		Flight.toward(this, target.position().add(Math.cos(a) * RING, 5 + Math.sin(a * 1.7) * 0.6, Math.sin(a) * RING), SPEED);
		if (getDeltaMovement().horizontalDistance() > 0.05) {
			face(position().add(getDeltaMovement()));
		}
	}

	private void stoop(LivingEntity target) {
		ServerLevel level = (ServerLevel) level();
		spot = target.position();
		face(spot);
		Danger.disc(level, spot, GRIP, AIMING, this);
		playSound(SoundEvents.SHEARS_SNIP.value(), 1.6F, 0.6F);
		start(new Move(RaidPose.AIM, AIMING, RaidPose.THRUST, FALL + CLIMB, t -> {
			if (t < FALL) {
				if (t == 0) {
					playSound(SoundEvents.PHANTOM_SWOOP, 1.4F, 0.9F);
				}
				setDeltaMovement(spot.add(0, 2, 0).subtract(position()).scale(1.0 / (FALL - t)));
			} else if (t == FALL) {
				grab(level);
			} else if (getFirstPassenger() instanceof LivingEntity held) {
				double up = getY() - spot.y - held.getBbHeight();
				setDeltaMovement(0, Math.clamp(most - up, 0, 0.3), 0);
				if (t % 8 == 0) {
					playSound(SoundEvents.PHANTOM_FLAP, 1.2F, 0.8F);
				}
				if (t == FALL + CLIMB - 1) {
					drop();
				}
			} else { // elle s'est débattue
				stun(WINDED);
			}
		}));
	}

	private void grab(ServerLevel level) {
		playSound(SoundEvents.SHEARS_SNIP.value(), 1.8F, 0.9F);
		for (LivingEntity e : caught(spot, GRIP, 2.5)) {
			if (strike(e, PINCH, 0) && e.isAlive() && e.startRiding(this, true, true)) {
				most = safe(e);
				gesture(RaidPose.SLAM, CLIMB);
				level.sendParticles(SoftParticles.CLOUD, e.getX(), e.getY() + 0.2, e.getZ(), 14, 0.6, 0.1, 0.6, 0.05);
				return;
			}
		}
		stun(WINDED); // manqué : il se pose là où il est tombé
	}

	/** Ouvre les serres, puis se laisse tomber plus loin. */
	private void drop() {
		if (getFirstPassenger() instanceof LivingEntity held) {
			dropped = held;
			since = 0;
			held.stopRiding();
			held.resetFallDistance();
			Flight.push(held, Vec3.ZERO);
			playSound(SoundEvents.SHEARS_SNIP.value(), 1.8F, 1.3F);
		}
		stun(WINDED);
		setDeltaMovement(Vec3.directionFromRotation(0, getYRot()).scale(0.5).add(0, 0.2, 0));
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		if (cast != null && isVehicle()) {
			drop(); // touché par un sort, il lâche prise
		}
		return super.taken(source, damage, cast);
	}

	@Override
	protected void positionRider(Entity rider, Entity.MoveFunction move) {
		move.accept(rider, getX(), getY() - rider.getBbHeight() + 0.1, getZ());
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
		return new Vec3(getX(), getY() - rider.getBbHeight() + 0.1, getZ());
	}

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		return null; // il porte sa proie, elle ne le conduit pas
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.SHEARS_SNIP.value();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PARROT_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PHANTOM_DEATH;
	}
}
