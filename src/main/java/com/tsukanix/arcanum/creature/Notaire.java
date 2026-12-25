package com.tsukanix.arcanum.creature;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;

import net.minecraft.network.chat.Component;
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
 * Le chef d'un quartier général, un ancien élève de l'Accord et le seul vrai mage des Héritiers. Il a deux sorts : la Thunder Lance, un
 * long couloir, et Starfall, une étoile là où l'on se tient. On ne le tue pas : battu, il dit un dernier mot, laisse sa liste et s'en va.
 */
public final class Notaire extends Heir {
	private static final double LANCE = 20;
	private static final double WIDTH = 2.2;
	private static final float LANCE_DAMAGE = 8;
	private static final double STAR = 3.4;
	private static final float STAR_DAMAGE = 9;
	private static final int STAR_TICKS = 36;
	/** Le temps de sa dernière phrase, puis il n'est plus là. */
	private static final int LEAVING = 70;

	private boolean met;
	private boolean halfway;
	private int leaving;
	private boolean star;

	Notaire(EntityType<? extends Notaire> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 140).add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.FOLLOW_RANGE, 28).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
	}

	@Override
	public String model() {
		return "notaire";
	}

	@Override
	protected String weakness() {
		return "silence_chains";
	}

	/** Il a perdu et s'en va. */
	public boolean beaten() {
		return leaving > 0;
	}

	@Override
	protected void always(ServerLevel level) {
		if (leaving > 0) {
			getNavigation().stop();
			if (--leaving == 0) {
				level.sendParticles(SoftParticles.LARGE_SMOKE, getX(), getY() + 1, getZ(), 40, 0.4, 0.8, 0.4, 0.03);
				playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.4F, 0.7F);
				discard();
			}
		} else if (!met && getTarget() instanceof LivingEntity t && distanceTo(t) < 18) {
			met = true;
			line("first");
		}
	}

	private void line(String key) {
		say(Component.translatable("message.arcanum.heirs.chief." + key), 48);
		playSound(SoundEvents.EVOKER_AMBIENT, 1.4F, 0.8F);
	}

	@Override
	protected void hunt(LivingEntity target) {
		if (leaving > 0) {
			return;
		}
		if (rest >= (halfway ? 26 : 40) && distanceTo(target) < LANCE - 2 && hasLineOfSight(target)) {
			star = !star; // l'un puis l'autre : on apprend vite l'ordre
			if (star) {
				lance(target);
			} else {
				stars(target);
			}
		} else {
			keep(target, 6, 12, 1);
		}
	}

	private void lance(LivingEntity target) {
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		Danger.lane((ServerLevel) level(), position(), LANCE, WIDTH, yaw, 30, this);
		playSound(SoundEvents.TRIDENT_THUNDER.value(), 0.6F, 1.6F);
		start(new Move(RaidPose.THRUST_READY, 30, RaidPose.THRUST, 16, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t != 1) {
				return;
			}
			ServerLevel level = (ServerLevel) level();
			for (double k = 1; k < LANCE; k += 0.5) {
				Vec3 p = position().add(way.scale(k)).add(0, 1.1, 0);
				level.sendParticles(SoftParticles.ELECTRIC_SPARK, p.x, p.y, p.z, 3, 0.25, 0.25, 0.25, 0.05);
			}
			playSound(SoundEvents.TRIDENT_THUNDER.value(), 1.4F, 1.1F);
			for (LivingEntity e : caught(position(), LANCE, 3)) {
				Vec3 gap = e.position().subtract(position());
				if (gap.x * way.x + gap.z * way.z > 0 && Math.abs(gap.z * way.x - gap.x * way.z) < WIDTH / 2 + 0.3) {
					strike(e, LANCE_DAMAGE, 0);
				}
			}
		}));
	}

	/** Une étoile sur sa cible ; après la moitié du combat, deux autres de chaque côté. */
	private void stars(LivingEntity target) {
		ServerLevel level = (ServerLevel) level();
		List<Vec3> at = new ArrayList<>(List.of(target.position()));
		if (halfway) {
			Vec3 side = target.position().subtract(position()).multiply(1, 0, 1).normalize().yRot((float) Math.PI / 2).scale(STAR * 2);
			at.add(target.position().add(side));
			at.add(target.position().subtract(side));
		}
		at.forEach(p -> Danger.disc(level, p, STAR, STAR_TICKS, this));
		playSound(SoundEvents.BEACON_ACTIVATE, 1.4F, 1.4F);
		start(new Move(RaidPose.CALL, STAR_TICKS, RaidPose.SLAM, 18, t -> {
			if (t != 0) {
				return;
			}
			for (Vec3 p : at) {
				for (int i = 0; i < 14; i++) {
					level.sendParticles(SoftParticles.END_ROD, p.x, p.y + i * 0.7, p.z, 2, 0.1, 0.2, 0.1, 0.01);
				}
				level.sendParticles(SoftParticles.EXPLOSION, p.x, p.y + 0.5, p.z, 3, 1, 0.2, 1, 0);
				level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 1, 1.2F);
			}
			for (LivingEntity e : caught(position(), LANCE + STAR * 3, 6)) { // deux étoiles ne frappent pas deux fois
				if (at.stream().anyMatch(p -> e.position().subtract(p).horizontalDistance() < STAR + 0.2)) {
					strike(e, STAR_DAMAGE, 0);
				}
			}
		}));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, damage);
		}
		if (leaving > 0) {
			return false;
		}
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && !halfway && isAlive() && leaving == 0 && getHealth() < getMaxHealth() / 2) {
			halfway = true;
			line("half");
		}
		return hurt;
	}

	/** Le coup qui l'aurait tué : il pose tout, et parle. */
	@Override
	public void die(DamageSource source) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(level() instanceof ServerLevel)) {
			super.die(source);
			return;
		}
		if (leaving > 0) {
			return;
		}
		setHealth(1);
		stun(LEAVING + 20);
		leaving = LEAVING;
		setTarget(null);
		line("last");
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putBoolean("met", met);
		out.putBoolean("halfway", halfway);
		out.putInt("leaving", leaving);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		met = in.getBooleanOr("met", false);
		halfway = in.getBooleanOr("halfway", false);
		leaving = in.getIntOr("leaving", 0);
	}
}
