package com.tsukanix.arcanum.creature;

import java.util.List;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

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
 * Le petit boss de Braséane. Sa coque en fusion arrête la moitié des coups, et tout brûle autour de lui. L'eau durcit la coque ; durcie, elle
 * casse ; cassée, le cœur est à nu un moment, puis la coque refond.
 */
public final class HautFourneau extends MiniBoss {
	/** Formes du modèle. */
	public static final int MOLTEN = 0;
	public static final int HARD = 1;
	public static final int BROKEN = 2;

	/** Eau qu'il faut : un tick mouillé compte 1, un coup d'un sort d'eau {@link #SPLASH}. */
	private static final int SOAK = 50;
	private static final int SPLASH = 18;
	/** Dégâts qui cassent la coque durcie. */
	private static final float SHELL = 35;
	private static final int HARD_TIME = 240;
	private static final int BROKEN_TIME = 140;
	private static final float SLAM = 26;
	private static final float POUR = 18;
	private static final float BLAST = 20;
	private static final double AURA = 3.2;

	private float soaked;
	private float shell;
	private int formUntil;
	private int blastAt = 200;

	HautFourneau(EntityType<? extends HautFourneau> type, Level level) {
		super(type, level, BossEvent.BossBarColor.RED);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 250).add(Attributes.MOVEMENT_SPEED, 0.23).add(Attributes.STEP_HEIGHT, 1.6)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 40);
	}

	@Override
	public String model() {
		return "haut_fourneau";
	}

	@Override
	protected String weakness() {
		return "";
	}

	// ------------------------------------------------------------------ la coque

	@Override
	protected void always(ServerLevel level) {
		super.always(level);
		switch (form()) {
			case MOLTEN -> {
				soaked = wet() ? soaked + 1 : Math.max(0, soaked - 0.1F);
				if (soaked >= SOAK) {
					harden(level);
				} else if (tickCount % 10 == 0) {
					for (LivingEntity e : near(AURA)) {
						e.igniteForSeconds(2);
					}
					level.sendParticles(SoftParticles.FLAME, getX(), getY() + 0.3, getZ(), 10, 1.4, 0.2, 1.4, 0.02);
				}
			}
			case HARD, BROKEN -> {
				if (tickCount >= formUntil) {
					form(MOLTEN);
					soaked = 0;
					playSound(SoundEvents.BUCKET_FILL_LAVA, 2, 0.6F);
					level.sendParticles(SoftParticles.LAVA, getX(), getY() + 2, getZ(), 30, 1, 1, 1, 0.1);
				}
			}
			default -> form(MOLTEN);
		}
	}

	private void harden(ServerLevel level) {
		form(HARD);
		formUntil = tickCount + HARD_TIME;
		shell = SHELL;
		cancel();
		playSound(SoundEvents.FIRE_EXTINGUISH, 2, 0.5F);
		playSound(SoundEvents.LAVA_EXTINGUISH, 2, 0.6F);
		level.sendParticles(SoftParticles.CAMPFIRE_COSY_SMOKE, getX(), getY() + 2, getZ(), 40, 1, 1.4, 1, 0.05);
	}

	private void shatter(ServerLevel level) {
		form(BROKEN);
		formUntil = tickCount + BROKEN_TIME;
		stun(BROKEN_TIME - 20);
		playSound(SoundEvents.ANVIL_DESTROY, 2, 0.6F);
		level.sendParticles(SoftParticles.EXPLOSION, getX(), getY() + 2, getZ(), 4, 0.8, 0.8, 0.8, 0);
		level.sendParticles(SoftParticles.LARGE_SMOKE, getX(), getY() + 2, getZ(), 30, 1, 1.2, 1, 0.1);
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		float real = super.taken(source, damage, cast);
		if (form() == MOLTEN) {
			if (cast != null && Element.of(cast.spell()) == Element.WATER) {
				soaked += SPLASH;
			}
			return real * 0.5F;
		} else if (form() == HARD && source.getEntity() instanceof Player) {
			shell -= real;
			if (shell <= 0 && level() instanceof ServerLevel level) {
				shatter(level);
			}
			return real;
		}
		return form() == BROKEN ? real * 1.5F : real;
	}

	// ------------------------------------------------------------------ les attaques

	private List<LivingEntity> near(double radius) {
		return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius), e -> (e instanceof Player p ? !p.isSpectator() && !p.isCreative() : e == getTarget())
			&& flat(e.position(), position()) < radius + 0.4);
	}

	private static double flat(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = flat(target.position(), position());
		boolean tired = form() == HARD; // durcie, la coque le gêne
		if (rest >= (tired ? 34 : 18) && Math.abs(target.getY() - getY()) < 5) {
			if (form() == MOLTEN && tickCount >= blastAt && d < 9) {
				blast();
				return;
			} else if (d < 4.5) {
				slam(target);
				return;
			} else if (d < 13 && form() == MOLTEN && hasLineOfSight(target)) {
				pour(target);
				return;
			}
		}
		if (tickCount % 8 == 0) {
			getNavigation().moveTo(target, tired ? 0.7 : 1);
		}
	}

	/** Les deux poings au sol, là où était la cible. */
	private void slam(LivingEntity target) {
		face(target.position());
		Vec3 at = position().add(target.position().subtract(position()).multiply(1, 0, 1).normalize().scale(2.6));
		Danger.disc((ServerLevel) level(), at, 3.4, 26, this);
		playSound(SoundEvents.IRON_GOLEM_REPAIR, 1.6F, 0.5F);
		start(new Move(RaidPose.SLAM_READY, 26, RaidPose.SLAM, 16, t -> {
			if (t != 0) {
				return;
			}
			ServerLevel level = (ServerLevel) level();
			playSound(SoundEvents.ANVIL_LAND, 1.6F, 0.5F);
			level.sendParticles(SoftParticles.EXPLOSION, at.x, at.y + 0.3, at.z, 2, 0.6, 0.1, 0.6, 0);
			level.sendParticles(SoftParticles.LARGE_SMOKE, at.x, at.y + 0.2, at.z, 22, 1.6, 0.1, 1.6, 0.08);
			for (LivingEntity e : near(8)) {
				if (flat(e.position(), at) < 3.7 && Math.abs(e.getY() - getY()) < 2.5) {
					strike(e, SLAM, form() == MOLTEN ? 4 : 0);
				}
			}
		}));
	}

	/** Une coulée de métal, droit devant. */
	private void pour(LivingEntity target) {
		face(target.position());
		Vec3 way = target.position().subtract(position()).multiply(1, 0, 1).normalize();
		Danger.lane((ServerLevel) level(), position(), 13, 3, getYRot(), 28, this);
		playSound(SoundEvents.LAVA_AMBIENT, 2, 0.6F);
		start(new Move(RaidPose.AIM, 28, RaidPose.SHOOT, 16, t -> {
			ServerLevel level = (ServerLevel) level();
			double reach = 2 + t * 1.1; // la coulée avance
			if (t == 0) {
				playSound(SoundEvents.BUCKET_EMPTY_LAVA, 2, 0.6F);
			}
			Vec3 front = position().add(way.scale(Math.min(13, reach)));
			level.sendParticles(SoftParticles.LAVA, front.x, front.y + 0.3, front.z, 8, 0.8, 0.15, 0.8, 0.05);
			level.sendParticles(SoftParticles.FLAME, front.x, front.y + 0.2, front.z, 10, 0.9, 0.1, 0.9, 0.03);
			for (LivingEntity e : near(13)) {
				Vec3 rel = e.position().subtract(position());
				double along = rel.x * way.x + rel.z * way.z;
				if (Math.abs(along - reach) < 1.2 && Math.abs(rel.x * way.z - rel.z * way.x) < 1.8 && Math.abs(rel.y) < 1.6) {
					strike(e, POUR, 5);
				}
			}
		}));
	}

	/** Il ouvre toutes ses portes : le seul coup qu'un peu d'eau peut empêcher. */
	private void blast() {
		blastAt = tickCount + 300;
		Danger.disc((ServerLevel) level(), position(), 7.5, 50, this);
		playSound(SoundEvents.BREEZE_INHALE, 2, 0.4F);
		start(new Move(RaidPose.CALL, 50, RaidPose.SHIFT, 14, t -> {
			if (t != 0) {
				return;
			}
			ServerLevel level = (ServerLevel) level();
			playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.6F);
			for (int i = 0; i < 72; i++) {
				double a = i * Math.PI / 36;
				level.sendParticles(SoftParticles.FLAME, getX() + Math.cos(a), getY() + 0.4, getZ() + Math.sin(a), 0, Math.cos(a) * 0.55, 0.02, Math.sin(a) * 0.55, 1);
			}
			for (LivingEntity e : near(7.5)) {
				strike(e, BLAST, 6);
			}
		}));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide() && form() != HARD && tickCount % 3 == 0) {
			for (int s = -1; s <= 1; s += 2) { // les deux cheminées
				Vec3 at = position().add(new Vec3(s * 0.45, 4.3, 0).yRot((float) Math.toRadians(-yBodyRot)));
				level().addParticle(SoftParticles.LARGE_SMOKE, at.x, at.y, at.z, 0, 0.06, 0);
			}
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.BLASTFURNACE_FIRE_CRACKLE;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return form() == HARD ? SoundEvents.SHIELD_BLOCK.value() : SoundEvents.IRON_GOLEM_DAMAGE;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ANVIL_DESTROY;
	}
}
