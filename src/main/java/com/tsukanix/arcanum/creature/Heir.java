package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.ruin.Camps;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Un Héritier (docs/histoire/secte.md) : quelqu'un d'ordinaire, avec peu de vie et des gestes lents. Il compte sur les autres : en
 * frapper un les prévient tous, et une cage de minerais tout près le protège ({@link PorteCage}).
 */
public abstract class Heir extends WorldCreature {
	/** Le camp qu'il garde ({@link Camps}), ou rien. */
	private String camp = "";

	protected Heir(EntityType<? extends Heir> type, Level level) {
		super(type, level);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		targetSelector.addGoal(0, new HurtByTargetGoal(this, Heir.class).setAlertOthers());
	}

	/** Il tient ce camp : il ne s'en éloigne pas, ne disparaît pas, et s'il tombe personne ne le remplace. */
	public final void guard(String id, BlockPos home, int radius) {
		camp = id;
		setHomeTo(home, radius);
		setPersistenceRequired();
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!isRemoved() && reason.shouldDestroy() && !camp.isEmpty() && level() instanceof ServerLevel server) {
			Camps.fell(server, camp, this);
		}
		super.remove(reason);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putString("camp", camp);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		camp = in.getStringOr("camp", "");
	}

	/** Reste entre {@code near} et {@code far} blocs de sa cible. */
	protected final void keep(LivingEntity target, double near, double far, double speed) {
		if (tickCount % 8 != 0) {
			return;
		}
		double d = distanceTo(target);
		if (d < near) {
			flee(target.position(), speed);
		} else if (d > far || !hasLineOfSight(target)) {
			getNavigation().moveTo(target, speed);
		} else {
			getNavigation().stop();
		}
	}

	/** S'éloigne de ce point, sans quitter les siens ; dos au mur, il part de côté. */
	protected final void flee(Vec3 from, double speed) {
		Vec3 away = position().subtract(from).multiply(1, 0, 1).normalize();
		for (float turn : new float[] {0, 0.9F, -0.9F, 1.8F, -1.8F}) {
			Vec3 to = position().add(away.yRot(turn).scale(7));
			if ((!hasHome() || isWithinHome(to)) && getNavigation().moveTo(to.x, to.y, to.z, speed)) {
				return;
			}
		}
	}

	/** Dit cette phrase à ceux qui sont tout près. */
	protected final void say(Component line, double reach) {
		for (ServerPlayer p : ((ServerLevel) level()).players()) {
			if (p.distanceToSqr(this) < reach * reach) {
				p.sendSystemMessage(Component.translatable("message.arcanum.heirs.says", getDisplayName(), line));
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.getEntity() instanceof Heir) {
			return false; // serrés les uns contre les autres, ils ne se blessent pas
		}
		PorteCage guard = this instanceof PorteCage ? null : PorteCage.near(this);
		if (guard != null) {
			guard.shelter(this);
		}
		return super.hurtServer(level, source, guard == null ? damage : damage * PorteCage.LEFT);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.VILLAGER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PILLAGER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.8F + random.nextFloat() * 0.1F;
	}
}
