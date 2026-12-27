package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Blancveille : un dormeur que la neige a bordé, sa pierre lui sert de tête de lit. Enfoui, il glisse sous sa proie et la neige le protège ; il se
 * dresse d'un coup, puis reste debout le temps de se rendormir. Une cloche le réveille pour de bon.
 */
public final class DortSousNeige extends WorldCreature {
	static final int BURIED = 0;
	static final int UP = 1;

	private static final double RADIUS = 2.2;
	private static final int TREMBLE = 26;
	private static final float RISE = 6;
	private static final float SWIPE = 4;
	private static final double REACH = 3.6;
	private static final int AWAKE = 110;
	private static final int RUNG = 70;
	private static final float QUILT = 0.25F;
	private static final EntityDimensions MOUND = EntityDimensions.scalable(1.5F, 0.6F);
	private static final BlockParticleOption SNOW = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState());

	private int awake;
	/** Là où il va se dresser. */
	private Vec3 under = Vec3.ZERO;
	private int shown;

	DortSousNeige(EntityType<? extends DortSousNeige> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
	}

	@Override
	public String model() {
		return "dort_sous_neige";
	}

	@Override
	protected String weakness() {
		return "oath_bell";
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		return form() == BURIED ? MOUND : super.getDefaultDimensions(pose);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (shown != form() + 1) {
			shown = form() + 1;
			refreshDimensions();
		}
	}

	@Override
	protected void always(ServerLevel level) {
		if (form() == BURIED) {
			if (preparing()) { // il finit de glisser sous elle
				Vec3 gap = under.subtract(position());
				setDeltaMovement(gap.x * 0.25, getDeltaMovement().y, gap.z * 0.25);
			}
			boolean moves = getDeltaMovement().horizontalDistanceSqr() > 0.0004;
			if (preparing() || moves && tickCount % 2 == 0) { // la neige se soulève sur son passage
				level.sendParticles(SNOW, getX(), getY() + 0.3, getZ(), preparing() ? 10 : 4, 0.5, 0.1, 0.5, 0.05);
			} else if (tickCount % 50 == 0) { // il respire
				level.sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.8, getZ(), 3, 0.1, 0.1, 0.1, 0.01);
				playSound(SoundEvents.FOX_SLEEP, 1.6F, 0.4F);
			}
		} else if (!attacking() && !stunned() && --awake <= 0) {
			form(BURIED);
			rest = 0;
			burst(level);
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		boolean level = Math.abs(target.getY() - getY()) < 2;
		if (form() == BURIED && rest >= 20 && d < 2.6 && level) {
			rise(target.position());
		} else if (form() == UP && rest >= 26 && d < REACH - 0.6 && level) {
			swipe(target);
		} else if (d > 0.8 && tickCount % 5 == 0) {
			getNavigation().moveTo(target, form() == BURIED ? 1.2 : 0.7);
		}
	}

	private void rise(Vec3 at) {
		under = at;
		Danger.disc((ServerLevel) level(), at, RADIUS, TREMBLE, this);
		playSound(SoundEvents.FOX_SLEEP, 2, 0.3F);
		start(new Move(RaidPose.SLAM_READY, TREMBLE, RaidPose.SLAM, 16, t -> {
			if (t != 0) {
				return;
			}
			wake(AWAKE);
			for (LivingEntity e : caught(at, RADIUS, 2)) {
				if (strike(e, RISE, 0)) {
					e.setDeltaMovement(e.getDeltaMovement().multiply(0.4, 0, 0.4).add(0, 0.75, 0));
					e.needsSync = true;
					if (e instanceof ServerPlayer p) {
						p.connection.send(new ClientboundSetEntityMotionPacket(p));
					}
				}
			}
		}));
	}

	private void swipe(LivingEntity target) {
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		Danger.lane((ServerLevel) level(), position(), REACH, 3.4, yaw, 22, this);
		start(new Move(RaidPose.SLASH_READY, 22, RaidPose.SLASH, 14, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t == 1) {
				playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.6F);
				caught(position().add(way.scale(REACH / 2)), REACH / 2, 2).forEach(e -> strike(e, SWIPE, 0));
			}
		}));
	}

	/** Enfoui, on lui marche dessus sans le sentir. */
	@Override
	public boolean isPushable() {
		return form() == UP && super.isPushable();
	}

	@Override
	protected void doPush(Entity e) {
		if (form() == UP) {
			super.doPush(e);
		}
	}

	private void wake(int ticks) {
		awake = ticks;
		if (form() == BURIED) {
			form(UP);
			burst((ServerLevel) level());
			playSound(SoundEvents.POLAR_BEAR_WARNING, 1.6F, 0.6F);
		}
	}

	private void burst(ServerLevel level) {
		playSound(block(SoundEvents.SNOW.breakSound()), 2, 0.5F);
		level.sendParticles(SNOW, getX(), getY() + 0.5, getZ(), 50, 0.7, 0.4, 0.7, 0.15);
		level.sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.5, getZ(), 12, 0.7, 0.3, 0.7, 0.04);
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		if (cast != null && cast.spell().id().getPath().equals(weakness()) && !stunned()) {
			wake(AWAKE);
			stun(RUNG);
		}
		return super.taken(source, damage, cast) * (form() == BURIED ? QUILT : 1);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.FOX_SLEEP;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return form() == BURIED ? block(SoundEvents.SNOW.hitSound()) : SoundEvents.POLAR_BEAR_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.POLAR_BEAR_DEATH;
	}
}
