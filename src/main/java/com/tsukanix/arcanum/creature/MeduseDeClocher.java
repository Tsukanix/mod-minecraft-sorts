package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Ondelune : une cloche que la mer a gardée. Elle flotte au-dessus de sa proie, puis sonne : qui est encore dessous est frappé et reste
 * étourdi. Interrompue pendant qu'elle prend son élan, elle tombe.
 */
public final class MeduseDeClocher extends WorldCreature {
	private static final double HOVER = 1.7;
	private static final double DRIFT = 0.13;
	private static final double RADIUS = 4;
	private static final int SWING = 28;
	private static final float TOLL = 4;
	private static final int DAZED = 40;
	private static final int FALLEN = 50;

	MeduseDeClocher(EntityType<? extends MeduseDeClocher> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.SAFE_FALL_DISTANCE, 64);
	}

	@Override
	public String model() {
		return "meduse_de_clocher";
	}

	@Override
	protected String weakness() {
		return "afterimage";
	}

	/** Le sol ou l'eau sous elle, ou elle-même si le vide est trop profond. */
	private double under() {
		BlockPos.MutableBlockPos p = blockPosition().mutable();
		for (int i = 0; i < 8; i++, p.move(0, -1, 0)) {
			var state = level().getBlockState(p);
			if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level(), p).isEmpty()) {
				return p.getY() + 1;
			}
		}
		return getY() - HOVER - 1; // rien dessous : elle redescend doucement
	}

	@Override
	protected void always(ServerLevel level) {
		setNoGravity(!stunned());
		if (stunned() || isNoAi()) {
			return;
		}
		LivingEntity target = getTarget();
		double floor = target != null && target.position().subtract(position()).horizontalDistance() < 6 ? Math.max(under(), target.getY()) : under();
		double up = Math.clamp((floor + HOVER + Math.sin(tickCount * 0.09) * 0.25 - getY()) * 0.12, -0.12, 0.16);
		Vec3 v = getDeltaMovement();
		setDeltaMovement(v.x * 0.9, up, v.z * 0.9);
	}

	@Override
	protected void hunt(LivingEntity target) {
		Vec3 gap = target.position().subtract(position()).multiply(1, 0, 1);
		if (rest >= 40 && gap.length() < RADIUS - 1.2 && Math.abs(target.getY() - getY()) < 4) {
			toll();
		} else if (gap.length() > 0.8) {
			Vec3 v = gap.normalize().scale(Math.min(DRIFT, gap.length() * 0.1));
			setDeltaMovement(v.x, getDeltaMovement().y + (horizontalCollision ? 0.18 : 0), v.z);
			face(target.position());
		}
	}

	/** Le balancement, de plus en plus fort, puis le coup de cloche. */
	private void toll() {
		ServerLevel level = (ServerLevel) level();
		Vec3 at = new Vec3(getX(), under(), getZ());
		Danger.disc(level, at, RADIUS, SWING, this);
		playSound(block(SoundEvents.CHAIN.placeSound()), 1.2F, 0.7F);
		start(new Move(RaidPose.SLAM_READY, SWING, RaidPose.SLAM, 14, t -> {
			if (t != 0) {
				return;
			}
			playSound(SoundEvents.BELL_BLOCK, 2.4F, 0.6F);
			playSound(SoundEvents.BELL_RESONATE, 1.2F, 0.8F);
			for (int i = 0; i < 36; i++) { // le son se voit : un anneau qui s'ouvre
				double a = i * Math.PI / 18;
				level.sendParticles(SoftParticles.GLOW, at.x + Math.cos(a) * 0.8, at.y + 0.3, at.z + Math.sin(a) * 0.8, 0, Math.cos(a) * 0.35, 0.01, Math.sin(a) * 0.35, 1);
			}
			for (LivingEntity e : caught(at, RADIUS, 3.5)) {
				if (strike(e, TOLL, 0)) {
					e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, DAZED, 3), this);
				}
			}
		}));
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		if (cast != null && preparing()) {
			stun(FALLEN);
			playSound(block(SoundEvents.CHAIN.breakSound()), 1.4F, 0.7F);
		}
		return super.taken(source, damage, cast);
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.AMETHYST_BLOCK_CHIME;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(SoundEvents.COPPER_BULB.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.BELL_BLOCK;
	}
}
