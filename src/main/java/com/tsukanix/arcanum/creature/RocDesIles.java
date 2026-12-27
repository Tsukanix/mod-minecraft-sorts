package com.tsukanix.arcanum.creature;

import java.util.HashSet;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Le petit boss des Hautes-Brises : l'oiseau qui portait les îles. Là-haut, presque rien ne l'atteint. Il fond sur sa proie, serres en
 * avant ; s'il la manque, ses serres restent prises dans le sol, les deux ailes étalées. Une aile trop frappée perd ses plumes de foudre.
 * Quand les deux sont nues, il ne s'envole plus.
 */
public final class RocDesIles extends MiniBoss {
	/** Sa forme dit quelles ailes ont perdu leurs plumes. */
	static final int RIGHT = 1;
	static final int LEFT = 2;
	static final int BARE = RIGHT | LEFT;

	private static final float HIGH_UP = 0.45F;
	private static final float BODY = 0.6F;
	private static final float WING = 1.6F;
	private static final float GROUNDED = 1.2F;
	private static final float WING_LIFE = 55;

	private static final double HOVER = 8;
	private static final double RING = 10;
	private static final double SPEED = 0.5;
	private static final int STUCK = 120;

	private static final int RAIN_READY = 14;
	private static final int BOLT_READY = 26;
	private static final int BOLT_GAP = 6;
	private static final double BOLT = 2;
	private static final float SHOCK = 16;

	private static final int STARE = 38;
	private static final int PLUNGE = 9;
	private static final double CLAWS = 3.2;
	private static final float TALONS = 22;

	private static final double GUST_LENGTH = 11;
	private static final double GUST_WIDTH = 7;
	private static final float GUST = 9;
	private static final double HOP = 4;
	private static final float STAMP = 18;

	private final float[] wing = {WING_LIFE, WING_LIFE};
	private Vec3 spot = Vec3.ZERO;
	private int turn;
	private int stuck;

	RocDesIles(EntityType<? extends RocDesIles> type, Level level) {
		super(type, level, BossEvent.BossBarColor.WHITE);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 250).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.STEP_HEIGHT, 1.6)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.SAFE_FALL_DISTANCE, 64);
	}

	@Override
	public String model() {
		return "roc_des_iles";
	}

	@Override
	protected String weakness() {
		return "";
	}

	/** Ne peut-il plus s'envoler ? */
	boolean bare() {
		return form() == BARE;
	}

	// ------------------------------------------------------------------ dégâts

	/** L'aile du côté d'où vient ce coup : 0 à droite, 1 à gauche ; -1 par devant ou par derrière. */
	private int side(@Nullable Vec3 from) {
		if (from == null) {
			return -1;
		}
		Vec3 way = Vec3.directionFromRotation(0, yBodyRot);
		Vec3 gap = from.subtract(position()).multiply(1, 0, 1).normalize();
		double left = gap.x * way.z - gap.z * way.x;
		return Math.abs(left) < 0.6 ? -1 : left > 0 ? 1 : 0;
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		float base = super.taken(source, damage, cast);
		if (bare()) {
			return base * GROUNDED;
		}
		if (!stunned()) {
			return base * HIGH_UP;
		}
		int side = side(cast != null ? cast.caster().position() : source.getEntity() != null ? source.getEntity().position() : source.getSourcePosition());
		if (side < 0) {
			return base * BODY;
		}
		ServerLevel level = (ServerLevel) level();
		Vec3 at = position().add(sideways(side).scale(3)).add(0, 1.6, 0);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 24, 1.2, 0.5, 1.2, 0.4);
		if ((form() & 1 << side) == 0 && (wing[side] -= base * WING) <= 0) {
			form(form() | 1 << side);
			playSound(SoundEvents.TRIDENT_THUNDER.value(), 2, 1.4F);
			level.sendParticles(SoftParticles.GLOW, at.x, at.y, at.z, 50, 1.8, 0.6, 1.8, 0.15);
			level.sendParticles(SoftParticles.CLOUD, at.x, at.y, at.z, 30, 1.8, 0.6, 1.8, 0.08);
		}
		return base * WING;
	}

	/** Vers son aile droite (0) ou gauche (1). */
	private Vec3 sideways(int side) {
		Vec3 way = Vec3.directionFromRotation(0, yBodyRot);
		return new Vec3(way.z, 0, -way.x).scale(side == 1 ? 1 : -1);
	}

	// ------------------------------------------------------------------ vol

	@Override
	protected void always(ServerLevel level) {
		super.always(level);
		setNoGravity(!stunned() && !bare());
		if (stuck > 0 && --stuck == 0 && !bare()) {
			leave(level);
		} else if (stuck == 24 && !bare()) {
			Danger.disc(level, position(), 5, 24, this);
		}
		if (stunned() || bare() || isNoAi()) {
			return;
		}
		if (preparing() && gesture() == RaidPose.THRUST_READY) {
			Flight.toward(this, spot.add(0, HOVER + 1, 0), 0.8);
		} else if (!attacking() && getTarget() == null) {
			double up = Math.clamp((Flight.floor(this) + HOVER - getY()) * 0.06, -0.12, 0.16);
			setDeltaMovement(getDeltaMovement().multiply(0.94, 0, 0.94).add(0, up, 0));
		} else if (attacking() && gesture() != RaidPose.THRUST) {
			setDeltaMovement(getDeltaMovement().multiply(0.9, 0.8, 0.9));
		}
	}

	/** Il s'arrache : le vent de ses ailes repousse tout le monde. */
	private void leave(ServerLevel level) {
		playSound(SoundEvents.ENDER_DRAGON_FLAP, 3, 0.6F);
		level.sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.3, getZ(), 60, 3, 0.2, 3, 0.25);
		for (LivingEntity e : caught(position(), 5, 3)) {
			Flight.push(e, e.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.9).add(0, 0.4, 0));
		}
		setDeltaMovement(0, 0.8, 0);
	}

	@Override
	protected void hunt(LivingEntity target) {
		double gap = target.position().subtract(position()).horizontalDistance();
		if (bare()) {
			walk(target, gap);
			return;
		}
		if (rest >= 30 && gap < RING + 6 && getY() - target.getY() > 3) {
			if (turn++ % 2 == 0) {
				rain(target);
			} else {
				plunge(target);
			}
			return;
		}
		double a = (tickCount + getId() * 31) * 0.035;
		Flight.toward(this, target.position().add(Math.cos(a) * RING, HOVER + Math.sin(a * 1.3), Math.sin(a) * RING), SPEED);
		if (getDeltaMovement().horizontalDistance() > 0.05) {
			face(position().add(getDeltaMovement()));
		}
		if (tickCount % 22 == 0) {
			playSound(SoundEvents.ENDER_DRAGON_FLAP, 2, 0.7F);
		}
	}

	/** Ses plumes tombent en foudre, l'une après l'autre ; une aile nue n'en donne plus. */
	private void rain(LivingEntity target) {
		face(target.position());
		playSound(SoundEvents.PHANTOM_AMBIENT, 3, 0.5F);
		int count = form() == 0 ? 7 : 4;
		Vec3[] at = new Vec3[count];
		Set<LivingEntity> met = new HashSet<>();
		start(new Move(RaidPose.AIM, RAIN_READY, RaidPose.SHOOT, count * BOLT_GAP + BOLT_READY + 4, t -> {
			ServerLevel level = (ServerLevel) level();
			for (int i = 0; i < count; i++) {
				int own = t - i * BOLT_GAP;
				if (own == 0) {
					double a = getRandom().nextDouble() * Math.PI * 2;
					double far = i % 3 == 0 ? 0 : 2.5 + getRandom().nextDouble() * 2.5; // une sur trois est pour la proie
					at[i] = target.position().add(Math.cos(a) * far, 0, Math.sin(a) * far);
					Danger.disc(level, at[i], BOLT, BOLT_READY, this);
				} else if (own == BOLT_READY) {
					bolt(level, at[i], met);
				}
			}
		}));
	}

	private void bolt(ServerLevel level, Vec3 at, Set<LivingEntity> met) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, getSoundSource(), 1.4F, 1.4F);
		for (int i = 0; i < 16; i++) { // un trait, un peu cassé
			double k = Math.sin(i * 2.4) * 0.35 * i / 16;
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x + k, at.y + i * 0.5, at.z - k, 3, 0.05, 0.2, 0.05, 0.02);
			level.sendParticles(SoftParticles.GLOW, at.x + k, at.y + i * 0.5, at.z - k, 1, 0.02, 0.1, 0.02, 0);
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.2, at.z, 20, BOLT / 2, 0.1, BOLT / 2, 0.3);
		for (LivingEntity e : caught(at, BOLT, 3)) {
			if (met.add(e)) {
				strike(e, SHOCK, 0);
			}
		}
	}

	/** Il fixe un endroit, et tombe dessus de tout son poids. */
	private void plunge(LivingEntity target) {
		spot = target.position();
		face(spot);
		Danger.disc((ServerLevel) level(), spot, CLAWS, STARE, this);
		playSound(SoundEvents.PHANTOM_SWOOP, 3, 0.4F);
		start(new Move(RaidPose.THRUST_READY, STARE, RaidPose.THRUST, PLUNGE + 16, t -> {
			if (t < PLUNGE) {
				setDeltaMovement(spot.subtract(position()).scale(1.0 / (PLUNGE - t)));
				return;
			}
			if (t > PLUNGE) { // il tient sa proie un instant, puis remonte
				setDeltaMovement(0, 0.5, 0);
				return;
			}
			ServerLevel level = (ServerLevel) level();
			playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 0.7F);
			level.sendParticles(SoftParticles.CLOUD, spot.x, spot.y + 0.2, spot.z, 50, 2, 0.1, 2, 0.12);
			boolean got = false;
			for (LivingEntity e : caught(spot, CLAWS, 3)) {
				if (strike(e, TALONS, 0)) {
					got = true;
					Flight.push(e, e.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.8).add(0, 0.55, 0));
				}
			}
			if (!got) { // les serres se plantent dans le sol
				setDeltaMovement(Vec3.ZERO);
				stun(STUCK);
				stuck = STUCK;
				playSound(block(SoundEvents.GRAVEL.breakSound()), 2, 0.5F);
				playSound(SoundEvents.PHANTOM_HURT, 3, 0.4F);
			}
		}));
	}

	// ------------------------------------------------------------------ au sol, pour de bon

	private void walk(LivingEntity target, double gap) {
		if (rest >= 26 && gap < GUST_LENGTH - 2) {
			if (turn++ % 2 == 0 || gap > HOP + 3) {
				gust(target);
			} else {
				stamp(target);
			}
		} else if (gap > 3 && tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	/** Un grand coup de ses ailes nues : ce qui est devant s'envole à sa place. */
	private void gust(LivingEntity target) {
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		Danger.lane((ServerLevel) level(), position(), GUST_LENGTH, GUST_WIDTH, yaw, 30, this);
		playSound(SoundEvents.BREEZE_INHALE, 3, 0.5F);
		start(new Move(RaidPose.SLASH_READY, 30, RaidPose.SLASH, 16, t -> {
			if (t != 3) {
				return;
			}
			ServerLevel level = (ServerLevel) level();
			playSound(SoundEvents.ENDER_DRAGON_FLAP, 3, 0.5F);
			playSound(SoundEvents.WIND_CHARGE_BURST.value(), 2, 0.6F);
			for (int i = 1; i <= GUST_LENGTH; i++) {
				Vec3 p = position().add(way.scale(i));
				level.sendParticles(SoftParticles.CLOUD, p.x, p.y + 0.8, p.z, 8, GUST_WIDTH / 4, 0.5, GUST_WIDTH / 4, 0.1);
			}
			for (LivingEntity e : caught(position(), GUST_LENGTH, 3)) {
				Vec3 to = e.position().subtract(position());
				if (to.x * way.x + to.z * way.z > -1 && Math.abs(to.z * way.x - to.x * way.z) < GUST_WIDTH / 2 + 0.3 && strike(e, GUST, 0)) {
					Flight.push(e, way.scale(1.1).add(0, 0.6, 0));
				}
			}
		}));
	}

	/** Un bond court, les deux pattes ensemble. */
	private void stamp(LivingEntity target) {
		face(target.position());
		Vec3 at = target.position();
		Danger.disc((ServerLevel) level(), at, HOP, 30, this);
		playSound(SoundEvents.PHANTOM_AMBIENT, 3, 0.4F);
		start(new Move(RaidPose.SLAM_READY, 30, RaidPose.SLAM, 20, t -> {
			if (t < 8) {
				Vec3 gap = at.subtract(position()).multiply(1.0 / (8 - t), 0, 1.0 / (8 - t));
				setDeltaMovement(gap.x, t < 3 ? 0.42 : getDeltaMovement().y, gap.z);
			} else if (t == 8) {
				playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.8F);
				((ServerLevel) level()).sendParticles(SoftParticles.CLOUD, at.x, at.y + 0.2, at.z, 40, 2, 0.1, 2, 0.1);
				for (LivingEntity e : caught(at, HOP, 2.5)) {
					strike(e, STAMP, 0);
				}
			}
		}));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.PHANTOM_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PHANTOM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PHANTOM_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.5F;
	}
}
