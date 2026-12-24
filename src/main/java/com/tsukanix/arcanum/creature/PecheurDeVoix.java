package com.tsukanix.arcanum.creature;

import java.util.Map;
import java.util.WeakHashMap;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.chat.Component;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Ondelune : depuis que plus personne ne chante d'un clocher à l'autre, il pêche les voix qui restent. Sa ligne prend celle de sa proie,
 * qui ne peut plus lancer de sort tant qu'elle est au bout. Le frapper, ou s'éloigner, la casse.
 */
public final class PecheurDeVoix extends WorldCreature {
	private static final double REACH = 11;
	private static final double WIDTH = 1.3;
	private static final int THROW = 6;
	private static final int HOLD = 50;
	private static final double SNAPS = 14;
	private static final float HOOK = 3;

	/** Qui est au bout de quelle ligne. */
	private static final Map<LivingEntity, PecheurDeVoix> HELD = new WeakHashMap<>();

	private @Nullable LivingEntity caught;
	private int left;

	PecheurDeVoix(EntityType<? extends PecheurDeVoix> type, Level level) {
		super(type, level);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.23).add(Attributes.STEP_HEIGHT, 1.1);
	}

	/** Sa voix est-elle au bout d'une ligne ? Il est prévenu, et garde sa mana. */
	public static boolean forbids(ServerPlayer p) {
		if (!holds(p)) {
			return false;
		}
		p.sendSystemMessage(Component.translatable("message.arcanum.voice_fisher.silent"), true);
		return true;
	}

	static boolean holds(LivingEntity e) {
		PecheurDeVoix by = HELD.get(e);
		return by != null && by.caught == e && by.isAlive() && !by.isRemoved();
	}

	@Override
	public String model() {
		return "pecheur_de_voix";
	}

	@Override
	protected String weakness() {
		return "frost_mines";
	}

	@Override
	protected void always(ServerLevel level) {
		LivingEntity e = caught;
		if (e == null) {
			return;
		}
		if (--left <= 0 || !e.isAlive() || e.level() != level || distanceTo(e) > SNAPS) {
			release();
			return;
		}
		Vec3 from = getEyePosition().add(0, 0.7, 0);
		Vec3 to = e.getEyePosition().add(0, -0.25, 0);
		for (int i = 0; i < 9; i++) { // la ligne, et la voix qui remonte dessus
			double k = (i + tickCount % 4 / 4.0) / 9;
			Vec3 p = to.lerp(from, k).add(0, -Math.sin(k * Math.PI) * 0.5, 0);
			level.sendParticles(SoftParticles.GLOW, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
	}

	private void release() {
		if (caught != null) {
			HELD.remove(caught, this);
			if (left > 0) {
				playSound(SoundEvents.CROSSBOW_SHOOT, 1, 1.7F);
			}
			caught = null;
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = distanceTo(target);
		if (caught != null) {
			getNavigation().stop();
		} else if (rest >= 50 && d < REACH - 1.5 && onGround() && hasLineOfSight(target)) {
			cast(target);
		} else if (tickCount % 8 == 0) {
			if (d < 4) { // un pêcheur garde ses distances
				Vec3 away = position().add(position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(5));
				getNavigation().moveTo(away.x, away.y, away.z, 1.1);
			} else if (d > REACH - 3) {
				getNavigation().moveTo(target, 1);
			} else {
				getNavigation().stop();
			}
		}
	}

	private void cast(LivingEntity target) {
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		Danger.lane((ServerLevel) level(), position(), REACH, WIDTH, yaw, 20, this);
		playSound(SoundEvents.FISHING_BOBBER_RETRIEVE, 1.4F, 0.6F);
		start(new Move(RaidPose.THRUST_READY, 20, RaidPose.THRUST, THROW + 10, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t == 0) {
				playSound(SoundEvents.FISHING_BOBBER_THROW, 1.4F, 0.6F);
			}
			if (t >= THROW || caught != null) {
				return;
			}
			ServerLevel level = (ServerLevel) level();
			double far = REACH * (t + 1) / THROW;
			Vec3 tip = getEyePosition().add(way.scale(far)).add(0, -0.4, 0);
			level.sendParticles(SoftParticles.GLOW, tip.x, tip.y, tip.z, 4, 0.12, 0.12, 0.12, 0);
			Vec3 gap = target.position().subtract(position());
			double ahead = gap.x * way.x + gap.z * way.z;
			double side = Math.abs(gap.z * way.x - gap.x * way.z);
			if (target.isAlive() && ahead > 0 && ahead <= far + 0.4 && side < WIDTH / 2 + 0.3 && Math.abs(gap.y) < 2.5 && hasLineOfSight(target) && strike(target, HOOK, 0)) {
				caught = target;
				left = HOLD;
				HELD.put(target, this);
				playSound(SoundEvents.ALLAY_AMBIENT_WITH_ITEM, 1.4F, 0.6F);
				if (target instanceof Player p) {
					p.sendSystemMessage(Component.translatable("message.arcanum.voice_fisher.caught"));
				}
			}
		}));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && source.getEntity() instanceof LivingEntity) {
			release();
		}
		return hurt;
	}

	@Override
	public void remove(RemovalReason reason) {
		release();
		super.remove(reason);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.DROWNED_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ALLAY_DEATH;
	}
}
