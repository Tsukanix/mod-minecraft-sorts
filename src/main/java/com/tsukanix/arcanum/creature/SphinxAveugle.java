package com.tsukanix.arcanum.creature;

import java.util.Map;
import java.util.WeakHashMap;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Le petit boss de Midi. Le soleil lui a pris les yeux, il n'écoute plus que le sable. Il bondit sur le dernier bruit : un pas de course,
 * ou l'endroit où un sort est tombé. S'il se jette sur un bruit où il n'y a personne, ses pattes s'enfoncent et il ne sait plus rien.
 */
public final class SphinxAveugle extends MiniBoss {
	private static final double HEARS = 30;
	private static final double SPELL_FAR = 26;
	/** Au-delà de cette vitesse, en blocs par tick, le sable crisse. */
	private static final double QUIET = 0.075;
	private static final float SETTLED = 0.5F;
	private static final float SUNK = 1.5F;
	private static final int LISTEN = 30;
	private static final int LEAP = 9;
	private static final double PAWS = 4;
	private static final float SLAM = 20;
	private static final int STUCK = 130;
	private static final int PATIENCE = 110;
	private static final double SWEEP = 6;
	private static final float CLAW = 14;

	private static final Map<ServerPlayer, Vec3> LAST = new WeakHashMap<>();

	private @Nullable Vec3 noise;
	private int heard;
	private int silent;

	SphinxAveugle(EntityType<? extends SphinxAveugle> type, Level level) {
		super(type, level, BossEvent.BossBarColor.YELLOW);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 250).add(Attributes.MOVEMENT_SPEED, 0.16).add(Attributes.STEP_HEIGHT, 1.6)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	public String model() {
		return "sphinx_aveugle";
	}

	@Override
	protected String weakness() {
		return "";
	}

	/** Un joueur vient de lancer un sort : cela s'entend là où il vise. */
	public static void cast(ServerPlayer p) {
		if (!(p.level() instanceof ServerLevel level)) {
			return;
		}
		Vec3 eye = p.getEyePosition();
		Vec3 end = level.clip(new net.minecraft.world.level.ClipContext(eye, eye.add(p.getLookAngle().scale(SPELL_FAR)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
			net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getLocation();
		for (SphinxAveugle s : level.getEntitiesOfClass(SphinxAveugle.class, p.getBoundingBox().inflate(HEARS))) {
			boolean struck = s.getBoundingBox().inflate(1.5).clip(eye, end).isPresent();
			s.hear(struck ? p.position() : end, true); // touché, il sait d'où cela vient ; un sort lancé ailleurs le trompe
		}
	}

	/** Il entend. Un sort couvre le bruit des pas pendant une seconde. */
	void hear(Vec3 at, boolean loud) {
		if (loud || heard <= 0) {
			noise = new Vec3(at.x, getY(), at.z);
			heard = loud ? 24 : 0;
		}
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		return super.taken(source, damage, cast) * (stunned() ? SUNK : SETTLED);
	}

	@Override
	protected void always(ServerLevel level) {
		super.always(level);
		heard--;
		for (ServerPlayer p : level.players()) {
			Vec3 now = p.position();
			Vec3 before = LAST.put(p, now);
			if (prey(p) && distanceToSqr(p) < HEARS * HEARS && before != null) {
				double moved = now.subtract(before).horizontalDistance();
				if (moved > QUIET && moved < 4 || Math.abs(now.y - before.y) > 0.3) {
					hear(now, false);
				}
			}
		}
		LivingEntity t = getTarget();
		if (t != null && !(t instanceof ServerPlayer) && tickCount % 10 == 0) {
			hear(t.position(), false); // une bête ne sait pas se taire
		}
		if (stunned() && tickCount % 9 == 0) {
			sand(level, position(), 8, 1.6);
		}
	}

	private static void sand(ServerLevel level, Vec3 at, int n, double wide) {
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), at.x, at.y + 0.3, at.z, n, wide, 0.2, wide, 0.1);
	}

	@Override
	protected void hunt(LivingEntity target) {
		silent = noise == null ? silent + 1 : 0;
		if (noise != null) {
			face(noise);
			double d = noise.subtract(position()).horizontalDistance();
			if (rest >= 34 && d < 18) {
				leap(noise);
			} else if (d >= 18 && tickCount % 6 == 0) {
				getNavigation().moveTo(noise.x, noise.y, noise.z, 1);
			}
			if (rest < 34) {
				noise = null; // il n'écoute que ce qui bruit encore
			}
		} else if (silent > PATIENCE && rest >= 34) {
			sweep();
		}
	}

	/** Il s'accroupit, bondit sur le bruit, et y tombe de tout son poids. */
	private void leap(Vec3 at) {
		noise = null;
		silent = 0;
		Vec3 from = position();
		Vec3 way = at.subtract(from).multiply(1, 0, 1);
		Vec3 land = from.add(way.scale(Math.max(0, way.length() - 2) / Math.max(0.1, way.length()))); // les pattes sur le bruit, pas le ventre
		ServerLevel ground = (ServerLevel) level();
		Danger.disc(ground, at, PAWS, LISTEN + LEAP - 2, this);
		playSound(SoundEvents.RAVAGER_AMBIENT, 2, 0.5F);
		start(new Move(RaidPose.SLAM_READY, LISTEN, RaidPose.SLAM, LEAP + 26, t -> {
			ServerLevel level = (ServerLevel) level();
			face(at);
			if (t < LEAP) {
				Vec3 gap = land.subtract(position());
				double up = t < 3 ? 0.55 : t > 5 ? -0.55 : 0;
				setDeltaMovement(gap.x / (LEAP - t), up, gap.z / (LEAP - t));
				if (t == 0) {
					playSound(SoundEvents.RAVAGER_ROAR, 1.6F, 0.7F);
					sand(level, position(), 40, 1.6);
				}
			} else if (t == LEAP) {
				setDeltaMovement(0, -0.4, 0);
				playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.6F);
				playSound(block(SoundEvents.SAND.breakSound()), 2, 0.5F);
				sand(level, at, 120, PAWS / 2);
				level.sendParticles(SoftParticles.CLOUD, at.x, at.y + 0.4, at.z, 20, PAWS / 2, 0.2, PAWS / 2, 0.04);
				boolean met = false;
				for (LivingEntity e : caught(at, PAWS, 3)) {
					met = true;
					if (strike(e, SLAM, 0)) {
						shove(e, e.position().subtract(at), 0.8);
					}
				}
				if (!met) {
					stun(STUCK);
					playSound(SoundEvents.RAVAGER_STUNNED, 2, 0.6F);
				}
			}
		}));
	}

	/** Plus un bruit depuis trop longtemps : il cherche à tâtons autour de lui. */
	private void sweep() {
		silent = 0;
		Danger.disc((ServerLevel) level(), position(), SWEEP, 28, this);
		playSound(SoundEvents.CAMEL_AMBIENT, 2, 0.5F);
		start(new Move(RaidPose.SLASH_READY, 28, RaidPose.SLASH, 20, t -> {
			if (t != 3) {
				return;
			}
			playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.5F);
			ServerLevel level = (ServerLevel) level();
			for (int i = 0; i < 24; i++) {
				double a = i * Math.PI / 12;
				sand(level, position().add(Math.cos(a) * SWEEP * 0.8, 0, Math.sin(a) * SWEEP * 0.8), 5, 0.4);
			}
			for (LivingEntity e : caught(position(), SWEEP, 3)) {
				if (strike(e, CLAW, 0)) {
					shove(e, e.position().subtract(position()), 0.8);
				}
			}
		}));
	}

	@Override
	public boolean causeFallDamage(double distance, float factor, DamageSource source) {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.CAMEL_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(SoundEvents.STONE.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.RAVAGER_DEATH;
	}
}
