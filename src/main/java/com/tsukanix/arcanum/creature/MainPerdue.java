package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
 * Colossie : la main d'une statue que les géants n'ont pas finie. Son dos est de pierre, sa paume non. Elle bondit et s'abat ; une paume
 * levée au bon moment la retourne comme un scarabée.
 */
public final class MainPerdue extends WorldCreature {
	static final int WALKS = 0;
	static final int FLAT = 1;

	private static final double RADIUS = 2.2;
	private static final double LEAP = 7;
	private static final int REAR = 22;
	private static final int FLIGHT = 9;
	private static final int STAYS = 44;
	private static final float CRUSH = 6;
	private static final float BACK = 0.6F;
	private static final float PALM = 2;
	private static final int TURNED = 80;
	/** La paume-miroir est levée pendant ses premiers ticks. */
	private static final int PALM_OPEN = 18;
	private static final BlockParticleOption DUST = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.POLISHED_ANDESITE.defaultBlockState());

	private boolean turned;

	MainPerdue(EntityType<? extends MainPerdue> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.4).add(Attributes.SAFE_FALL_DISTANCE, 24);
	}

	@Override
	public String model() {
		return "main_perdue";
	}

	@Override
	protected String weakness() {
		return "mirror_palm";
	}

	/** Sur le dos, la paume en l'air. */
	boolean turned() {
		return turned && stunned();
	}

	@Override
	protected void always(ServerLevel level) {
		if (turned && !stunned()) {
			turned = false;
			playSound(block(SoundEvents.STONE.placeSound()), 1.4F, 0.6F);
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		if (rest >= 26 && d < LEAP && onGround() && Math.abs(target.getY() - getY()) < 3 && hasLineOfSight(target)) {
			leap(target.position());
		} else if (d > 1 && tickCount % 5 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	private void leap(Vec3 at) {
		face(at);
		float yaw = getYRot();
		Danger.disc((ServerLevel) level(), at, RADIUS, REAR + FLIGHT, this);
		playSound(block(SoundEvents.STONE.stepSound()), 2, 0.5F);
		start(new Move(RaidPose.SLAM_READY, REAR, RaidPose.SLAM, FLIGHT + STAYS, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t < FLIGHT) {
				Vec3 gap = at.subtract(position()).multiply(1.0 / (FLIGHT - t), 0, 1.0 / (FLIGHT - t));
				setDeltaMovement(gap.x, t < 4 ? 0.5 : -0.55, gap.z);
			} else if (t == FLIGHT) {
				setDeltaMovement(0, -0.6, 0);
				crush();
			} else if (t == FLIGHT + STAYS - 1) {
				form(WALKS);
			}
		}));
	}

	private void crush() {
		ServerLevel level = (ServerLevel) level();
		form(FLAT);
		playSound(SoundEvents.MACE_SMASH_GROUND, 1.6F, 0.8F);
		playSound(block(SoundEvents.STONE.breakSound()), 2, 0.5F);
		level.sendParticles(DUST, getX(), getY() + 0.2, getZ(), 40, 1, 0.1, 1, 0.12);
		level.sendParticles(SoftParticles.CLOUD, getX(), getY() + 0.2, getZ(), 12, 1.2, 0.1, 1.2, 0.03);
		for (LivingEntity e : caught(position(), RADIUS, 2.5)) {
			if (e instanceof ServerPlayer p && palmUp(p)) {
				clap(level);
				return; // paume contre paume : personne n'est blessé
			}
			strike(e, CRUSH, 0);
		}
	}

	/** Mirror Palm est-elle levée en ce moment ? */
	static boolean palmUp(ServerPlayer p) {
		SpellContext now = SpellCaster.active(p);
		if (mirror(now)) {
			return true;
		}
		for (SpellContext c : SpellCaster.background(p)) {
			if (mirror(c)) {
				return true;
			}
		}
		return false;
	}

	private static boolean mirror(@Nullable SpellContext c) {
		return c != null && c.spell().id().getPath().equals("mirror_palm") && c.activeTicks() < PALM_OPEN;
	}

	/** La claque : elle se retrouve sur le dos. */
	void clap(ServerLevel level) {
		form(WALKS);
		turned = true;
		stun(TURNED);
		playSound(SoundEvents.TRIDENT_HIT_GROUND, 2, 0.7F);
		playSound(SoundEvents.MACE_SMASH_AIR, 2, 1.3F);
		level.sendParticles(SoftParticles.GLOW, getX(), getY() + 1, getZ(), 24, 0.6, 0.4, 0.6, 0.08);
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		if (cast != null && cast.spell().id().getPath().equals(weakness()) && !stunned()) {
			clap((ServerLevel) level());
		}
		return super.taken(source, damage, cast) * (turned() ? PALM : form() == FLAT ? 1 : BACK);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return block(SoundEvents.STONE.stepSound());
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return turned() ? block(SoundEvents.BONE_BLOCK.breakSound()) : block(SoundEvents.STONE.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return block(SoundEvents.STONE.breakSound());
	}
}
