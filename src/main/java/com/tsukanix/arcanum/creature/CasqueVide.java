package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
 * Cendreval : une armure qui monte encore la garde, sans personne dedans. Fermée, tout sonne dessus. Elle lève sa visière pour souffler sa
 * cendre, et là, tout entre. Le givre rend le fer cassant : ensuite, elle ne protège plus rien.
 */
public final class CasqueVide extends WorldCreature {
	static final int SHUT = 0;
	static final int OPEN = 1;
	static final int BRITTLE = 2;

	private static final float SHELL = 0.4F;
	private static final int FROST = 120;
	private static final double REACH = 7;
	private static final double WIDTH = 2.4;
	private static final int LIFT = 26;
	private static final int BLOWS = 14;
	private static final int STAYS = 34;
	private static final float ASH = 5;
	private static final float FISTS = 6;
	private static final double FISTS_RADIUS = 2.2;
	private static final int FISTS_WARN = 22;
	private static final BlockParticleOption IRON = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState());

	private int frost;

	CasqueVide(EntityType<? extends CasqueVide> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.17).add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
	}

	@Override
	public String model() {
		return "casque_vide";
	}

	@Override
	protected String weakness() {
		return "rime";
	}

	@Override
	protected void always(ServerLevel level) {
		if (frost > 0) {
			frost--;
			if (tickCount % 4 == 0) {
				level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 1.4, getZ(), 2, 0.5, 0.5, 0.5, 0.01);
			}
		}
		form(frost > 0 ? BRITTLE : gesture() == RaidPose.CALL || gesture() == RaidPose.SHOOT ? OPEN : SHUT);
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		if (rest >= 20 && d < 2.3 && Math.abs(target.getY() - getY()) < 2) {
			fists();
		} else if (rest >= 34 && d < REACH - 1 && hasLineOfSight(target)) {
			blow(target);
		} else if (d > 1.6 && tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	/** La visière se lève. Dedans, il n'y a personne ; seulement de la vieille cendre, et une fleur. */
	private void blow(LivingEntity target) {
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		ServerLevel level = (ServerLevel) level();
		Danger.lane(level, position(), REACH, WIDTH, yaw, LIFT, this);
		playSound(SoundEvents.IRON_TRAPDOOR_OPEN, 1.6F, 0.5F);
		start(new Move(RaidPose.CALL, LIFT, RaidPose.SHOOT, BLOWS + STAYS, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t == 0) {
				playSound(SoundEvents.FIRE_EXTINGUISH, 1.4F, 0.5F);
			}
			if (t < BLOWS) {
				Vec3 at = position().add(0, 1.4, 0).add(way.scale(REACH * (t + 1) / BLOWS));
				level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 18, 0.7, 0.5, 0.7, 0.03);
				level.sendParticles(SoftParticles.CLOUD, at.x, at.y - 0.4, at.z, 4, 0.6, 0.3, 0.6, 0.01);
			}
			if (t == 3) {
				for (LivingEntity e : caught(position().add(way.scale(REACH / 2)), REACH / 2, 2.5)) {
					Vec3 gap = e.position().subtract(position());
					if (Math.abs(gap.z * way.x - gap.x * way.z) < WIDTH / 2 + 0.3 && strike(e, ASH, 0)) {
						shove(e, way, 0.5);
					}
				}
			} else if (t == BLOWS + STAYS - 2) {
				playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.6F, 0.5F);
			}
		}));
	}

	/** Ses deux gantelets, ensemble, sur le sol devant elle. */
	private void fists() {
		float yaw = getYRot();
		Vec3 at = position().add(Vec3.directionFromRotation(0, yaw).scale(1.4));
		Danger.disc((ServerLevel) level(), at, FISTS_RADIUS, FISTS_WARN, this);
		start(new Move(RaidPose.SLAM_READY, FISTS_WARN, RaidPose.SLAM, 18, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t == 1) {
				playSound(SoundEvents.ANVIL_LAND, 1, 0.7F);
				((ServerLevel) level()).sendParticles(SoftParticles.CLOUD, at.x, at.y + 0.2, at.z, 10, 0.9, 0.1, 0.9, 0.03);
				caught(at, FISTS_RADIUS, 2).forEach(e -> strike(e, FISTS, 0));
			}
		}));
	}

	/** Le fer gelé casse : plus rien ne protège. */
	boolean brittle() {
		return frost > 0;
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		float base = super.taken(source, damage, cast);
		if (cast != null && cast.spell().id().getPath().equals(weakness())) {
			if (frost == 0) {
				playSound(block(SoundEvents.GLASS.breakSound()), 1.4F, 0.6F);
				((ServerLevel) level()).sendParticles(IRON, getX(), getY() + 1.4, getZ(), 24, 0.5, 0.5, 0.5, 0.1);
			}
			frost = FROST;
			form(BRITTLE);
		}
		return base * (frost > 0 || form() == OPEN ? 1 : SHELL);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ARMOR_EQUIP_IRON.value();
	}

	@Override
	public float getVoicePitch() {
		return 0.6F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return form() == SHUT ? SoundEvents.IRON_GOLEM_DAMAGE : SoundEvents.ARMOR_EQUIP_IRON.value();
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.SHIELD_BREAK.value();
	}
}
