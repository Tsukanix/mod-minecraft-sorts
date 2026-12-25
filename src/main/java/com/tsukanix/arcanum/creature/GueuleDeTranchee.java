package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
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
 * Cendreval : une tranchée qui a pris goût aux soldats. Elle rampe sous la terre, s'ouvre à plat autour de sa proie, puis se referme comme un
 * piège à loup. Elle ne sent que ce qui marche : si sa proie s'envole, elle bâille vers le ciel et attend. Rien de mieux pour lui tomber dedans.
 */
public final class GueuleDeTranchee extends WorldCreature {
	static final int BURIED = 0;
	static final int OPEN = 1;
	static final int CLENCHED = 2;

	private static final float EARTH = 0.3F;
	private static final float THROAT = 1.5F;
	private static final double RADIUS = 2.2;
	private static final int GAPE = 28;
	private static final int STAYS = 50;
	private static final float BITE = 7;
	private static final int CHOKES = 100;
	/** Une proie plus haute que cela ne touche plus terre, pour elle. */
	private static final double SKY = 3;
	private static final int YAWN = 60;
	private static final EntityDimensions LOW = EntityDimensions.scalable(1.8F, 0.5F);
	private static final BlockParticleOption DIRT = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState());

	private int shown;

	GueuleDeTranchee(EntityType<? extends GueuleDeTranchee> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	public String model() {
		return "gueule_de_tranchee";
	}

	@Override
	protected String weakness() {
		return "plunge";
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		return form() == CLENCHED ? super.getDefaultDimensions(pose) : LOW;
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
		RaidPose g = gesture();
		form(stunned() || g == RaidPose.SLAM_READY || g == RaidPose.CALL || g == RaidPose.SHIFT ? OPEN : g == RaidPose.SLAM ? CLENCHED : BURIED);
		if (form() == BURIED && getDeltaMovement().horizontalDistanceSqr() > 0.001 && tickCount % 3 == 0) { // un sillon qui avance
			level.sendParticles(DIRT, getX(), getY() + 0.2, getZ(), 6, 0.7, 0.05, 0.7, 0.05);
			if (tickCount % 12 == 0) {
				playSound(block(SoundEvents.GRAVEL.stepSound()), 1, 0.5F);
			}
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		Vec3 gap = target.position().subtract(position());
		double d = gap.horizontalDistance();
		if (gap.y > SKY && !target.onGround()) {
			if (d < 14) {
				yawn(target);
			}
		} else if (rest >= 30 && d < 2 && Math.abs(gap.y) < 1.6) {
			bite();
		} else if (tickCount % 4 == 0) {
			getNavigation().moveTo(target.getX(), target.getY(), target.getZ(), 1);
		}
	}

	private void bite() {
		ServerLevel level = (ServerLevel) level();
		float yaw = getYRot();
		Danger.disc(level, position(), RADIUS, GAPE, this);
		playSound(block(SoundEvents.GRAVEL.breakSound()), 2, 0.5F);
		level.sendParticles(DIRT, getX(), getY() + 0.3, getZ(), 50, 1.2, 0.1, 1.2, 0.15);
		start(new Move(RaidPose.SLAM_READY, GAPE, RaidPose.SLAM, STAYS, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t != 1) {
				return;
			}
			playSound(SoundEvents.EVOKER_FANGS_ATTACK, 2, 0.5F);
			playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.8F, 0.6F);
			level.sendParticles(DIRT, getX(), getY() + 1.2, getZ(), 40, 0.6, 0.6, 0.6, 0.2);
			for (LivingEntity e : caught(position(), RADIUS, 2)) {
				if (strike(e, BITE, 0)) {
					shove(e, e.position().subtract(position()).lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, yaw) : e.position().subtract(position()), 0.7); // elle recrache
				}
			}
		}));
	}

	/** Sa proie est au ciel : elle ouvre tout grand, et suit des yeux qu'elle n'a pas. */
	private void yawn(LivingEntity target) {
		playSound(SoundEvents.HOGLIN_AMBIENT, 1.6F, 0.4F);
		start(new Move(RaidPose.CALL, 10, RaidPose.SHIFT, YAWN, t -> {
			if (t > 6 && target.onGround()) {
				cancel();
			}
		}));
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		float base = super.taken(source, damage, cast);
		int form = form();
		if (cast != null && cast.spell().id().getPath().equals(weakness())) { // avalé de travers
			stun(CHOKES);
			form(OPEN);
			playSound(SoundEvents.HOGLIN_HURT, 2, 0.4F);
			return base;
		}
		return base * (form == OPEN ? THROAT : form == CLENCHED ? 1 : EARTH);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return block(SoundEvents.GRAVEL.stepSound());
	}

	@Override
	public float getVoicePitch() {
		return 0.6F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(form() == BURIED ? SoundEvents.GRAVEL.hitSound() : SoundEvents.WOOD.breakSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.HOGLIN_DEATH;
	}
}
