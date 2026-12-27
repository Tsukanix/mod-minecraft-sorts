package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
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
 * Colossie : il portait les chaînes du grand pont, et personne ne lui a dit de les poser. Il lance la sienne, se penche en arrière et ramène
 * sa prise. Un sort pendant qu'il tire casse la chaîne : il tombe à la renverse. Une autre chaîne que la sienne l'emmêle tout à fait.
 */
public final class PorteChaines extends WorldCreature {
	/** La forme est la longueur de chaîne sortie, en demi-blocs : le client en dessine autant de maillons. */
	static final int REACH = 10;

	private static final double WIDTH = 1.4;
	private static final int THROW = 5;
	private static final int WARN = 24;
	private static final int PULL = 34;
	private static final float HOOK = 2;
	private static final float SMASH = 5;
	private static final double SMASH_RADIUS = 2.6;
	private static final int SMASH_WARN = 20;
	private static final int FELL = 60;
	private static final int TANGLED = 80;
	private static final BlockParticleOption IRON = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState());

	private @Nullable LivingEntity caught;
	private int left;

	PorteChaines(EntityType<? extends PorteChaines> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.21).add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.7);
	}

	@Override
	public String model() {
		return "porte_chaines";
	}

	@Override
	protected String weakness() {
		return "silence_chains";
	}

	/** Tient-il quelqu'un au bout de sa chaîne ? */
	boolean pulling() {
		return caught != null;
	}

	@Override
	protected void always(ServerLevel level) {
		LivingEntity e = caught;
		if (e == null) {
			if (form() > 0 && gesture() != RaidPose.THRUST) {
				form(Math.max(0, form() - 3)); // la chaîne rentre
			}
			return;
		}
		double d = distanceTo(e);
		if (--left <= 0 || !e.isAlive() || e.level() != level || d > REACH + 4 || !hasLineOfSight(e)) {
			release();
			return;
		}
		face(e.position());
		form(Math.max(1, (int) Math.round(d * 2) - 1));
		if (d < 2.4) {
			release();
			smash();
			return;
		}
		Vec3 to = position().subtract(e.position()).multiply(1, 0, 1).normalize().scale(0.34);
		e.setDeltaMovement(to.x, Math.min(e.getDeltaMovement().y, e.onGround() ? 0.12 : 0), to.z);
		e.needsSync = true;
		if (e instanceof ServerPlayer p) {
			p.connection.send(new ClientboundSetEntityMotionPacket(p));
		}
		if (left % 5 == 0) {
			playSound(block(SoundEvents.CHAIN.stepSound()), 1.8F, 0.6F);
		}
	}

	private void release() {
		caught = null;
	}

	@Override
	protected void hunt(LivingEntity target) {
		if (caught != null) {
			getNavigation().stop();
			return;
		}
		double d = target.position().subtract(position()).horizontalDistance();
		if (rest >= 20 && d < 2.4 && Math.abs(target.getY() - getY()) < 2) {
			smash();
		} else if (rest >= 34 && d < REACH - 1.5 && onGround() && hasLineOfSight(target)) {
			cast(target);
		} else if (tickCount % 6 == 0 && (d > 7 || d < 3.5)) { // à bonne distance, il attend de pouvoir lancer
			getNavigation().moveTo(target, 1);
		}
	}

	private void cast(LivingEntity target) {
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		Danger.lane((ServerLevel) level(), position(), REACH, WIDTH, yaw, WARN, this);
		playSound(block(SoundEvents.CHAIN.placeSound()), 2, 0.5F);
		start(new Move(RaidPose.THRUST_READY, WARN, RaidPose.THRUST, THROW + 10, t -> {
			if (caught != null) {
				return;
			}
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t == 0) {
				playSound(SoundEvents.CROSSBOW_SHOOT, 1.6F, 0.5F);
				playSound(block(SoundEvents.CHAIN.breakSound()), 2, 0.6F);
			}
			if (t >= THROW) {
				form(Math.max(0, form() - 3));
				return;
			}
			double far = REACH * (t + 1.0) / THROW;
			form((int) (far * 2));
			Vec3 gap = target.position().subtract(position());
			double ahead = gap.x * way.x + gap.z * way.z;
			double side = Math.abs(gap.z * way.x - gap.x * way.z);
			if (target.isAlive() && ahead > 0 && ahead <= far + 0.4 && side < WIDTH / 2 + 0.3 && Math.abs(gap.y) < 2.5 && hasLineOfSight(target) && strike(target, HOOK, 0)) {
				caught = target;
				left = PULL;
				playSound(block(SoundEvents.CHAIN.hitSound()), 2, 0.5F);
			}
		}));
	}

	/** Sa tête, un maillon gros comme une roue, tombe devant lui. */
	private void smash() {
		Vec3 at = position().add(Vec3.directionFromRotation(0, getYRot()).scale(1.3));
		float yaw = getYRot();
		Danger.disc((ServerLevel) level(), at, SMASH_RADIUS, SMASH_WARN, this);
		start(new Move(RaidPose.SLAM_READY, SMASH_WARN, RaidPose.SLAM, 16, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t == 1) {
				playSound(SoundEvents.ANVIL_LAND, 1.2F, 0.6F);
				((ServerLevel) level()).sendParticles(IRON, at.x, at.y + 0.2, at.z, 20, 0.8, 0.1, 0.8, 0.1);
				caught(at, SMASH_RADIUS, 2).forEach(e -> strike(e, SMASH, 0));
			}
		}));
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		if (cast != null && !stunned()) {
			if (cast.spell().id().getPath().equals(weakness())) {
				fall(TANGLED);
			} else if (caught != null) { // il tirait de tout son poids
				fall(FELL);
			}
		}
		return super.taken(source, damage, cast);
	}

	private void fall(int ticks) {
		release();
		stun(ticks);
		playSound(block(SoundEvents.CHAIN.breakSound()), 2, 0.7F);
		playSound(SoundEvents.ANVIL_LAND, 1, 0.5F);
		((ServerLevel) level()).sendParticles(IRON, getX(), getY() + 1, getZ(), 30, 0.6, 0.6, 0.6, 0.15);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return block(SoundEvents.CHAIN.stepSound());
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(SoundEvents.CHAIN.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return block(SoundEvents.CHAIN.breakSound());
	}
}
