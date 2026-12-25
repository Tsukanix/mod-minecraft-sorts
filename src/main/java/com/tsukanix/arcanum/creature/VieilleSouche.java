package com.tsukanix.arcanum.creature;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 * Le petit boss de Haute-Sève. Tout l'arbre est parti, elle est restée, et elle boit pour lui. Tant qu'une de ses quatre racines tient, elle se
 * soigne et presque rien ne l'entame. Les quatre coupées, elle s'affaisse un moment.
 */
public final class VieilleSouche extends MiniBoss {
	private static final int ROOTS = 4;
	private static final double SPREAD = 5;
	private static final float BARK = 0.3F;
	private static final float BARE = 1.5F;
	private static final float SAP = 0.8F;
	private static final int DOWN = 160;
	/** Avant de replanter ses racines, debout. */
	private static final int REGROW = 60;
	private static final float SPIKE = 20;
	private static final double SPIKE_RADIUS = 2;
	private static final float SWEEP = 24;
	private static final double SWEEP_RADIUS = 5.5;

	private final List<Racine> roots = new ArrayList<>();
	private int since = REGROW;
	private boolean planted;

	VieilleSouche(EntityType<? extends VieilleSouche> type, Level level) {
		super(type, level, BossEvent.BossBarColor.GREEN);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 250).add(Attributes.MOVEMENT_SPEED, 0.14).add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	public String model() {
		return "vieille_souche";
	}

	@Override
	protected String weakness() {
		return "";
	}

	/** Racines encore debout. */
	int rooted() {
		roots.removeIf(r -> !r.isAlive() || r.isRemoved());
		return roots.size();
	}

	List<Racine> roots() {
		return roots;
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		return super.taken(source, damage, cast) * (rooted() > 0 ? BARK : stunned() ? BARE : 1);
	}

	@Override
	protected void always(ServerLevel level) {
		super.always(level);
		int n = rooted();
		roots.forEach(Racine::tend);
		if (n > 0) {
			if (tickCount % 20 == 0 && getHealth() < getMaxHealth()) {
				heal(SAP * n);
				for (Racine r : roots) { // on voit la sève remonter, donc on sait quoi couper
					Vec3 way = position().subtract(r.position());
					for (int i = 1; i < 6; i++) {
						Vec3 p = r.position().add(way.scale(i / 6.0));
						level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.x, p.y + 0.4, p.z, 1, 0.1, 0.1, 0.1, 0);
					}
				}
			}
		} else if (planted) {
			planted = false;
			since = 0;
			stun(DOWN);
			playSound(SoundEvents.CREAKING_DEATH, 2, 0.5F);
			level.sendParticles(ParticleTypes.CHERRY_LEAVES, getX(), getY() + 3, getZ(), 60, 1.6, 0.8, 1.6, 0);
		} else if (!stunned()) {
			since++;
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		if (!planted && since >= REGROW && onGround()) {
			plant();
		} else if (rest >= 34 && d < SWEEP_RADIUS - 0.5) {
			sweep();
		} else if (rest >= 34 && d < 22) {
			spikes(target);
		} else if (rooted() == 0 && d > 4 && tickCount % 8 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	private void plant() {
		playSound(block(SoundEvents.ROOTED_DIRT.placeSound()), 2, 0.5F);
		start(new Move(RaidPose.CALL, 24, RaidPose.SHIFT, 10, t -> {
			if (t != 0) {
				return;
			}
			ServerLevel level = (ServerLevel) level();
			double turn = random.nextDouble() * Math.PI;
			for (int i = 0; i < ROOTS; i++) {
				double a = turn + i * Math.PI * 2 / ROOTS;
				BlockPos at = ground(level, getX() + Math.cos(a) * SPREAD, getZ() + Math.sin(a) * SPREAD);
				if (at == null) {
					continue;
				}
				Racine r = new Racine(CreatureSpawns.RACINE, level);
				r.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, random.nextFloat() * 360, 0);
				level.addFreshEntity(r);
				roots.add(r);
				burst(level, r.position());
			}
			planted = !roots.isEmpty();
			since = planted ? 0 : REGROW / 2; // pas de place : elle réessaie plus tard
		}));
	}

	private @Nullable BlockPos ground(ServerLevel level, double x, double z) {
		for (int y = 3; y >= -4; y--) {
			BlockPos p = BlockPos.containing(x, getY() + y, z);
			if (level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
				return p;
			}
		}
		return null;
	}

	private void burst(ServerLevel level, Vec3 at) {
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), at.x, at.y + 0.3, at.z, 30, 0.6, 0.4, 0.6, 0.1);
		level.playSound(null, at.x, at.y, at.z, block(SoundEvents.ROOTED_DIRT.breakSound()), getSoundSource(), 1.6F, 0.6F);
	}

	/** Trois pointes l'une après l'autre, là où était sa cible : il faut continuer à marcher. */
	private void spikes(LivingEntity target) {
		face(target.position());
		playSound(SoundEvents.CREAKING_ACTIVATE, 2, 0.6F);
		Vec3[] at = new Vec3[3];
		start(new Move(RaidPose.AIM, 14, RaidPose.SHOOT, 60, t -> {
			ServerLevel level = (ServerLevel) level();
			if (t % 14 == 0 && t / 14 < at.length) {
				at[t / 14] = target.position();
				Danger.disc(level, target.position(), SPIKE_RADIUS, 20, this);
			}
			if (t >= 20 && (t - 20) % 14 == 0 && (t - 20) / 14 < at.length) {
				Vec3 p = at[(t - 20) / 14];
				burst(level, p);
				level.sendParticles(ParticleTypes.CRIT, p.x, p.y + 1, p.z, 16, 0.4, 0.8, 0.4, 0.1);
				hit(p, SPIKE_RADIUS, SPIKE);
			}
		}));
	}

	private void sweep() {
		Danger.disc((ServerLevel) level(), position(), SWEEP_RADIUS, 26, this);
		playSound(SoundEvents.CREAKING_SWAY, 2, 0.5F);
		start(new Move(RaidPose.SLASH_READY, 26, RaidPose.SLASH, 16, t -> {
			if (t == 2) {
				((ServerLevel) level()).sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.4, getZ(), 40, 2.6, 0.2, 2.6, 0.06);
				playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.5F);
				hit(position(), SWEEP_RADIUS, SWEEP);
			}
		}));
	}

	private void hit(Vec3 at, double radius, float damage) {
		for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(radius + 1),
				e -> e != this && (e instanceof Player p ? !p.isSpectator() && !p.isCreative() : e == getTarget()))) {
			if (e.position().subtract(at).horizontalDistance() < radius + 0.3 && Math.abs(e.getY() - at.y) < 2.2) {
				strike(e, damage, 0);
			}
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.CREAKING_AMBIENT;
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
