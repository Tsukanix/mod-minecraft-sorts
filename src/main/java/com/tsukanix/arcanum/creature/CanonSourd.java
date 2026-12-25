package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Le petit boss de Cendreval : un canon qui s'est levé et marche encore vers un front qui n'existe plus. Il a des chiffons dans les oreilles :
 * personne n'a pu lui dire que c'était fini. Son boulet est énorme et lent. Une parade, un coup ou un sort, et le boulet lui revient.
 */
public final class CanonSourd extends MiniBoss {
	/** Le fer du tube. */
	private static final float IRON = 0.4F;
	/** Assommé par son propre boulet. */
	private static final float RUNG = 1.5F;
	private static final float OWN = 45;
	private static final int DAZED = 130;

	static final float SHOT = 24;
	static final double SHOT_RADIUS = 3;
	private static final double SPEED = 0.62;
	private static final int FUSE = 44;
	private static final double RANGE = 34;
	private static final float SHELLS = 14;
	private static final double SHELL_RADIUS = 2.6;
	private static final int SHELL_FLIGHT = 40;
	private static final int SHELL_GAP = 9;
	private static final float STOMP = 16;
	private static final double STOMP_RADIUS = 4.6;
	private static final BlockParticleOption DIRT = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState());

	private int turn;
	/** Le boulet est en train de toucher quelqu'un : si on nous rend le coup maintenant, c'est une parade. */
	private boolean landing;
	private boolean parried;
	private boolean own;

	CanonSourd(EntityType<? extends CanonSourd> type, Level level) {
		super(type, level, BossEvent.BossBarColor.WHITE);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 250).add(Attributes.MOVEMENT_SPEED, 0.17).add(Attributes.STEP_HEIGHT, 1.6)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	public String model() {
		return "canon_sourd";
	}

	@Override
	protected String weakness() {
		return "";
	}

	/** La bouche du tube. */
	private Vec3 muzzle() {
		return position().add(Vec3.directionFromRotation(0, getYRot()).scale(2.6)).add(0, 2.4, 0);
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		if (rest >= 30 && d < STOMP_RADIUS - 0.8) {
			stomp();
		} else if (rest >= 40 && d < RANGE - 4 && hasLineOfSight(target)) {
			if (turn++ % 3 == 2) {
				mortar(target);
			} else {
				fire(target);
			}
		} else if (d > 9 && tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	/** Le grand tir : la mèche brûle, le boulet part, tout droit et sans se presser. */
	private void fire(LivingEntity target) {
		ServerLevel level = (ServerLevel) level();
		face(target.position());
		playSound(SoundEvents.TNT_PRIMED, 3, 0.5F);
		Vec3[] at = new Vec3[1];
		start(new Move(RaidPose.AIM, FUSE - 14, RaidPose.SHOOT, 44, t -> {
			if (at[0] == null) { // il ne vise plus : quatorze ticks de mèche, puis le vol
				at[0] = target.position();
				face(at[0]);
				double far = at[0].subtract(position()).horizontalDistance();
				int time = (int) Math.max(4, at[0].distanceTo(muzzle()) / SPEED);
				Danger.lane(level, position(), far, 2, getYRot(), 14 + time, this);
				Danger.disc(level, at[0], SHOT_RADIUS, 14 + time, this);
			}
			if (t < 14) {
				Vec3 tail = position().subtract(Vec3.directionFromRotation(0, getYRot()).scale(2.2)).add(0, 3, 0);
				level.sendParticles(ParticleTypes.FLAME, tail.x, tail.y, tail.z, 2, 0.05, 0.05, 0.05, 0.03);
			} else if (t == 14) {
				Vec3 from = muzzle();
				boom(level, from);
				Boulet b = new Boulet(CreatureSpawns.BOULET, level);
				b.launch(this, from, at[0], (int) Math.max(4, at[0].distanceTo(from) / SPEED), 0);
				level.addFreshEntity(b);
			}
		}));
	}

	/** Le tube vers le ciel : trois boulets montent, trois cercles, dans l'ordre. */
	private void mortar(LivingEntity target) {
		ServerLevel level = (ServerLevel) level();
		face(target.position());
		playSound(SoundEvents.TNT_PRIMED, 3, 0.8F);
		start(new Move(RaidPose.THRUST_READY, 26, RaidPose.THRUST, SHELL_GAP * 3 + 12, t -> {
			if (t % SHELL_GAP != 0 || t / SHELL_GAP > 2) {
				return;
			}
			Vec3 to = target.position(); // là où elle est maintenant : il suffit de ne pas s'arrêter
			Danger.disc(level, to, SHELL_RADIUS, SHELL_FLIGHT, this);
			Vec3 from = position().add(0, 5, 0);
			boom(level, from);
			Boulet b = new Boulet(CreatureSpawns.BOULET, level);
			b.launch(this, from, to, SHELL_FLIGHT, 12);
			level.addFreshEntity(b);
		}));
	}

	private void boom(ServerLevel level, Vec3 at) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 3, 0.5F);
		level.sendParticles(SoftParticles.CLOUD, at.x, at.y, at.z, 24, 0.6, 0.5, 0.6, 0.12);
		level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 24, 0.3, 0.3, 0.3, 0.12);
	}

	private void stomp() {
		ServerLevel level = (ServerLevel) level();
		Danger.disc(level, position(), STOMP_RADIUS, 28, this);
		playSound(SoundEvents.RAVAGER_ROAR, 2, 0.5F);
		start(new Move(RaidPose.SLAM_READY, 28, RaidPose.SLAM, 20, t -> {
			if (t == 2) {
				quake(level, position(), STOMP_RADIUS);
				caught(position(), STOMP_RADIUS, 3).forEach(e -> {
					if (strike(e, STOMP, 0)) {
						shove(e, e.position().subtract(position()), 1);
					}
				});
			}
		}));
	}

	private void quake(ServerLevel level, Vec3 at, double radius) {
		level.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, getSoundSource(), 2.5F, 0.6F);
		for (int i = 0; i < 20; i++) {
			double a = i * Math.PI / 10;
			level.sendParticles(DIRT, at.x + Math.cos(a) * radius * 0.7, at.y + 0.3, at.z + Math.sin(a) * radius * 0.7, 6, 0.4, 0.3, 0.4, 0.15);
		}
		level.sendParticles(SoftParticles.CLOUD, at.x, at.y + 0.4, at.z, 18, radius * 0.4, 0.3, radius * 0.4, 0.05);
	}

	/** Quelqu'un est-il sur la trajectoire de ce boulet ? */
	boolean meets(Vec3 at) {
		return !caught(at.subtract(0, 1, 0), 0.9, 1.8).isEmpty();
	}

	/** Le boulet tombe ici. Rend vrai si une parade l'a arrêté. */
	boolean landed(Vec3 at, boolean big) {
		ServerLevel level = (ServerLevel) level();
		double radius = big ? SHOT_RADIUS : SHELL_RADIUS;
		quake(level, at, radius);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 2, 0.8F);
		parried = false;
		landing = true;
		try {
			for (LivingEntity e : caught(at, radius, 3)) {
				if (strike(e, big ? SHOT : SHELLS, 0)) {
					shove(e, e.position().subtract(at), 0.8);
				}
			}
		} finally {
			landing = false;
		}
		return parried;
	}

	/** Son boulet lui est revenu : le tube sonne comme une cloche. Il a presque entendu quelque chose. */
	void rung(@Nullable LivingEntity by) {
		ServerLevel level = (ServerLevel) level();
		cancel();
		own = true;
		try {
			hurtServer(level, by == null ? damageSources().generic() : damageSources().indirectMagic(by, by), OWN);
		} finally {
			own = false;
		}
		level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 2.4, getZ(), 6, 1.2, 0.6, 1.2, 0);
		playSound(SoundEvents.BELL_BLOCK, 5, 0.4F);
		playSound(SoundEvents.BELL_RESONATE, 3, 0.5F);
		if (isAlive()) {
			stun(DAZED);
		}
	}

	@Override
	protected void always(ServerLevel level) {
		super.always(level);
		if (stunned() && tickCount % 4 == 0) {
			Vec3 m = muzzle();
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, m.x, m.y - 0.6, m.z, 1, 0.2, 0.1, 0.2, 0.02);
		}
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		if (own) {
			return damage;
		}
		if (landing && source.getEntity() instanceof Player) {
			parried = true; // le renvoi de la parade ne compte pas : c'est le boulet entier qui revient
			return 0;
		}
		float base = super.taken(source, damage, cast);
		return stunned() ? base * RUNG : base * IRON;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.RAVAGER_AMBIENT;
	}

	@Override
	public float getVoicePitch() {
		return 0.4F;
	}

	@Override
	protected float getSoundVolume() {
		return 2;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return stunned() ? SoundEvents.BELL_BLOCK : SoundEvents.IRON_GOLEM_DAMAGE;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.BELL_RESONATE;
	}
}
