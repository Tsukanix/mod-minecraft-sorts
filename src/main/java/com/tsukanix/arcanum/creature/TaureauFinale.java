package com.tsukanix.arcanum.creature;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Le petit boss de Liesse. On lui avait promis que la finale s'arrêterait quand il aurait gagné. Il charge sans fin, trois fois de suite ;
 * s'il rencontre un mur, ses cornes y restent plantées, et c'est le moment de frapper.
 */
public final class TaureauFinale extends MiniBoss {
	private static final double SPEED = 1.05;
	private static final int RUN = 26;
	private static final double LANE = 3.6;
	private static final float GORE = 26;
	private static final float STOMP = 18;
	private static final double STOMP_RADIUS = 5;
	private static final int STUCK = 110;
	private static final float HIDE = 0.7F;
	private static final float OPEN = 1.6F;
	private static final int IN_A_ROW = 3;

	/** Charges déjà faites dans la série en cours. */
	private int charges;
	private final Set<LivingEntity> gored = new HashSet<>();

	TaureauFinale(EntityType<? extends TaureauFinale> type, Level level) {
		super(type, level, BossEvent.BossBarColor.YELLOW);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 250).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	public String model() {
		return "taureau_finale";
	}

	@Override
	protected String weakness() {
		return "";
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		return super.taken(source, damage, cast) * (stunned() ? OPEN : HIDE);
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		boolean series = charges > 0 && charges < IN_A_ROW;
		if (rest >= (series ? 8 : 34)) {
			if (d < 4 && !series) {
				stomp();
				return;
			} else if (d < 26 && onGround() && hasLineOfSight(target)) {
				charge(target, series ? 16 : 30);
				return;
			}
		}
		if (tickCount % 8 == 0 && !series && d > 7) {
			getNavigation().moveTo(target, 1);
		}
	}

	private List<LivingEntity> hit(double around) {
		return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(around),
			e -> e != this && (e instanceof Player p ? !p.isSpectator() && !p.isCreative() : e == getTarget()));
	}

	/** Tout droit, même si la cible n'y est plus. */
	private void charge(LivingEntity target, int warn) {
		charges = charges >= IN_A_ROW ? 1 : charges + 1;
		gored.clear();
		face(target.position());
		Vec3 way = target.position().subtract(position()).multiply(1, 0, 1).normalize();
		float yaw = getYRot();
		Danger.lane((ServerLevel) level(), position(), RUN * SPEED, LANE, yaw, warn, this);
		playSound(SoundEvents.RAVAGER_STUNNED, 2, 0.8F);
		start(new Move(RaidPose.THRUST_READY, warn, RaidPose.THRUST, RUN + 6, t -> {
			ServerLevel level = (ServerLevel) level();
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t == 0) {
				playSound(SoundEvents.RAVAGER_ROAR, 2, 0.8F);
			}
			if (t > 1 && t < RUN && horizontalCollision && blocked(way)) {
				planted(level, way);
				return;
			}
			if (t < RUN) {
				setDeltaMovement(way.x * SPEED, Math.min(getDeltaMovement().y, 0), way.z * SPEED);
				level.sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.2, getZ(), 4, 0.8, 0.1, 0.8, 0.02);
				if (t % 4 == 0) {
					playSound(SoundEvents.RAVAGER_STEP, 2, 0.7F);
				}
				for (LivingEntity e : hit(0.5)) {
					if (gored.add(e) && strike(e, GORE, 0)) {
						e.push(way.x * 1.2, 0.6, way.z * 1.2);
						e.needsSync = true;
					}
				}
			} else if (t == RUN) {
				setDeltaMovement(way.scale(0.4));
			}
		}));
	}

	/** Un vrai mur, plus haut que ses genoux, et pas seulement une marche ou un joueur. */
	private boolean blocked(Vec3 way) {
		return !level().noCollision(this, getBoundingBox().move(way.scale(0.6)).move(0, 1.2, 0));
	}

	private void planted(ServerLevel level, Vec3 way) {
		charges = 0;
		setDeltaMovement(Vec3.ZERO);
		stun(STUCK);
		playSound(SoundEvents.ANVIL_LAND, 2, 0.5F);
		playSound(SoundEvents.RAVAGER_STUNNED, 2, 0.6F);
		Vec3 at = position().add(way.scale(1.8));
		level.sendParticles(SoftParticles.EXPLOSION, at.x, at.y + 1.4, at.z, 3, 0.5, 0.4, 0.5, 0);
		level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 1.6, at.z, 30, 0.6, 0.6, 0.6, 0.3);
	}

	/** Trop près : il se cabre et retombe. */
	private void stomp() {
		Danger.disc((ServerLevel) level(), position(), STOMP_RADIUS, 26, this);
		playSound(SoundEvents.RAVAGER_AMBIENT, 2, 0.6F);
		start(new Move(RaidPose.SLAM_READY, 26, RaidPose.SLAM, 14, t -> {
			if (t != 0) {
				return;
			}
			ServerLevel level = (ServerLevel) level();
			playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 0.8F);
			level.sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.2, getZ(), 50, 2.4, 0.1, 2.4, 0.08);
			for (LivingEntity e : hit(STOMP_RADIUS)) {
				if (e.position().subtract(position()).horizontalDistance() < STOMP_RADIUS + 0.3 && Math.abs(e.getY() - getY()) < 2) {
					strike(e, STOMP, 0);
				}
			}
		}));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.RAVAGER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.RAVAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.RAVAGER_DEATH;
	}
}
