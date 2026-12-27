package com.tsukanix.arcanum.creature;

import java.util.Comparator;

import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Un mineur. Il porte une cage de minerais allumés : tant qu'elle brille, les siens autour de lui sont protégés. Elle prend les coups à sa
 * place ; quand elle casse, elle s'éteint et il reste sonné.
 */
public final class PorteCage extends Heir {
	/** Ce qui reste d'un coup reçu à l'abri de la cage. */
	static final float LEFT = 0.3F;
	static final double SHELTER = 7;
	/** Ce que la cage encaisse avant de casser. */
	static final float CAGE = 14;
	private static final int BROKEN = 1;
	private static final double RADIUS = 2.8;
	private static final float DAMAGE = 6;

	private float cage = CAGE;

	PorteCage(EntityType<? extends PorteCage> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
	}

	/** Celui dont la cage protège cet Héritier, ou null. */
	static @Nullable PorteCage near(Heir e) {
		return e.level().getEntitiesOfClass(PorteCage.class, e.getBoundingBox().inflate(SHELTER), c -> c.lit() && c.isAlive() && c.distanceTo(e) <= SHELTER).stream()
			.min(Comparator.comparingDouble(c -> c.distanceToSqr(e))).orElse(null);
	}

	boolean lit() {
		return cage > 0;
	}

	@Override
	public String model() {
		return "porte_cage";
	}

	@Override
	protected String weakness() {
		return "steel_fan";
	}

	/** On voit d'où vient la protection : un fil de lumière va de la cage à celui qu'on frappe. */
	void shelter(Heir friend) {
		ServerLevel level = (ServerLevel) level();
		Vec3 from = position().add(0, 1.3, 0);
		Vec3 to = friend.position().add(0, 1.1, 0);
		for (int i = 0; i <= 12; i++) {
			Vec3 p = from.lerp(to, i / 12.0);
			level.sendParticles(SoftParticles.WITCH, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		friend.playSound(block(SoundEvents.AMETHYST_BLOCK.hitSound()), 1.4F, 0.7F);
	}

	@Override
	protected void hunt(LivingEntity target) {
		if (rest >= 40 && distanceTo(target) < RADIUS + 0.2) {
			slam();
		} else {
			keep(target, 0, 1.8, 1);
		}
	}

	private void slam() {
		Danger.disc((ServerLevel) level(), position(), RADIUS, 26, this);
		playSound(block(SoundEvents.CHAIN.placeSound()), 1.4F, 0.5F);
		start(new Move(RaidPose.SLAM_READY, 26, RaidPose.SLAM, 16, t -> {
			if (t != 2) {
				return;
			}
			ServerLevel level = (ServerLevel) level();
			level.sendParticles(SoftParticles.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.2, getZ(), 14, 1.2, 0.1, 1.2, 0.02);
			playSound(SoundEvents.ANVIL_LAND, 0.8F, 0.7F);
			for (LivingEntity e : caught(position(), RADIUS, 2)) {
				if (strike(e, DAMAGE, 0)) {
					shove(e, e.position().subtract(position()), 0.5);
				}
			}
		}));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (!lit() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.getEntity() instanceof Heir) {
			return super.hurtServer(level, source, damage);
		}
		cage -= taken(source, damage, Combat.casting());
		boolean hurt = super.hurtServer(level, source, 0.01F); // la cage a tout pris : il chancelle, sans saigner
		level.sendParticles(SoftParticles.WITCH, getX(), getY() + 1.2, getZ(), 12, 0.4, 0.4, 0.4, 0.05);
		playSound(block(SoundEvents.AMETHYST_BLOCK.hitSound()), 1.4F, lit() ? 0.6F + 0.6F * (1 - cage / CAGE) : 1.4F);
		if (!lit()) {
			form(BROKEN);
			stun(100);
			playSound(block(SoundEvents.AMETHYST_CLUSTER.breakSound()), 2, 0.6F);
			playSound(block(SoundEvents.CHAIN.breakSound()), 2, 0.6F);
			level.sendParticles(SoftParticles.END_ROD, getX(), getY() + 1.2, getZ(), 40, 0.4, 0.4, 0.4, 0.15);
		}
		return hurt;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putFloat("cage", cage);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		cage = in.getFloatOr("cage", CAGE);
		form(lit() ? 0 : BROKEN);
	}
}
