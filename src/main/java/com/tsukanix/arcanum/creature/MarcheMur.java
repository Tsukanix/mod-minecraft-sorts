package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Murval : une pierre de rempart qui a gardé l'habitude de tenir. Il grimpe, s'accroche au-dessus de sa cible, puis se laisse tomber de tout
 * son poids. À terre, il ne sait que mordre.
 */
public final class MarcheMur extends WorldCreature {
	private static final float BITE = 3;
	private static final float FALL = 7;
	private static final double RADIUS = 1.8;
	/** Hauteur d'où il se laisse tomber. */
	private static final double HIGH = 2;
	private static final int WARN = 16;
	private static final int LONGEST = 40;

	private boolean landed;

	MarcheMur(EntityType<? extends MarcheMur> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 22).add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.SAFE_FALL_DISTANCE, 64);
	}

	@Override
	public String model() {
		return "marche_mur";
	}

	@Override
	protected String weakness() {
		return "runic_grapple";
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return new WallClimberNavigation(this, level);
	}

	@Override
	public boolean onClimbable() {
		return horizontalCollision && !attacking() && !stunned();
	}

	@Override
	protected void hunt(LivingEntity target) {
		Vec3 gap = target.position().subtract(position());
		if (-gap.y > HIGH && gap.horizontalDistance() < 3.5 && rest >= 10) {
			drop(target);
		} else if (Math.abs(gap.y) < 1.5 && gap.horizontalDistance() < 1.9 && rest >= 24) {
			bite(target);
		} else if (tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	private void bite(LivingEntity target) {
		face(target.position());
		start(new Move(RaidPose.SLASH_READY, 10, RaidPose.SLASH, 8, t -> {
			if (t == 0 && target.isAlive() && distanceTo(target) < 2.4) {
				strike(target, BITE, 0);
				playSound(SoundEvents.GRINDSTONE_USE, 0.5F, 1.4F);
			}
		}));
	}

	/** Il lâche prise : l'ombre d'abord, la pierre ensuite. */
	private void drop(LivingEntity target) {
		Vec3 at = target.position();
		Vec3 way = at.subtract(position()).multiply(1, 0, 1);
		landed = false;
		Danger.disc((ServerLevel) level(), at, RADIUS, WARN + 6, this);
		playSound(SoundEvents.GRINDSTONE_USE, 0.8F, 0.6F);
		setNoGravity(true); // il tient encore pendant l'annonce
		setDeltaMovement(Vec3.ZERO);
		start(new Move(RaidPose.SLAM_READY, WARN, RaidPose.SLAM, LONGEST, t -> {
			if (t == 0) {
				setNoGravity(false);
				setDeltaMovement(way.x / 6, -0.3, way.z / 6);
			} else if (!landed && t < 7) {
				setDeltaMovement(way.x / 6, getDeltaMovement().y - 0.12, way.z / 6);
			}
			if (!landed && t > 1 && onGround()) {
				landed = true;
				land(target);
			}
		}));
	}

	private void land(LivingEntity target) {
		ServerLevel level = (ServerLevel) level();
		playSound(block(SoundEvents.DEEPSLATE.breakSound()), 1.4F, 0.6F);
		level.sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.1, getZ(), 14, 0.8, 0.05, 0.8, 0.04);
		if (target.isAlive() && target.position().subtract(position()).horizontalDistance() < RADIUS + 0.3 && Math.abs(target.getY() - getY()) < 1.6) {
			strike(target, FALL, 0);
		}
		stun(24); // le choc le laisse sonné : c'est le moment
	}

	@Override
	protected void always(ServerLevel level) {
		if (isNoGravity() && !preparing()) {
			setNoGravity(false); // coupé pendant l'annonce : il tombe quand même
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return block(SoundEvents.DEEPSLATE.stepSound());
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(SoundEvents.DEEPSLATE.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return block(SoundEvents.DEEPSLATE.breakSound());
	}

	@Override
	protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
		playSound(block(SoundEvents.DEEPSLATE.stepSound()), 0.4F, 1.3F);
	}
}
