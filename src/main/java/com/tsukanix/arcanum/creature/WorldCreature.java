package com.tsukanix.arcanum.creature;

import java.util.Optional;
import java.util.function.IntConsumer;

import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.infusion.Infusion;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.Holder;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Un monstre venu d'un des mondes. Il fait une attaque à la fois, toujours annoncée ({@link Move}) ; un sort le blesse mieux qu'une arme,
 * et le sort qui aide ({@link #weakness()}) mieux que tous les autres. Les gestes et la forme sont montrés par {@code CreatureAnimator}.
 */
public abstract class WorldCreature extends Monster {
	private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(WorldCreature.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> POSE_LENGTH = SynchedEntityData.defineId(WorldCreature.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> FORM = SynchedEntityData.defineId(WorldCreature.class, EntityDataSerializers.INT);

	/** Une arme sans magie. Une arme infusée le blesse comme un sort. */
	private static final float WEAPON = 0.5F;
	private static final float WEAK = 2;

	/**
	 * Une attaque : le geste d'annonce pendant {@code ready} ticks, puis {@code hit} appelée à chaque tick du coup, de 0 à {@code length} - 1.
	 */
	protected record Move(RaidPose warn, int ready, RaidPose pose, int length, IntConsumer hit) {
	}

	/** Côté client : tick où le geste a commencé. */
	public int poseStart;
	private @Nullable Move move;
	private int at;
	/** Ticks depuis la dernière attaque. */
	protected int rest;
	private int stunned;

	protected WorldCreature(EntityType<? extends WorldCreature> type, Level level) {
		super(type, level);
	}

	/** Nom de son modèle, connu du client. */
	public abstract String model();

	/** Se devine-t-il à peine ? */
	public boolean faint() {
		return false;
	}

	/** Nom du sort qui aide contre lui. */
	protected abstract String weakness();

	/** Il a une cible et rien en cours : s'approcher, ou commencer une attaque ({@link #start}). */
	protected abstract void hunt(LivingEntity target);

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(POSE, 0);
		data.define(POSE_LENGTH, 20);
		data.define(FORM, 0);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (key == POSE) {
			poseStart = tickCount;
		}
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7) {
			@Override
			public boolean canUse() {
				return getTarget() == null && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return getTarget() == null && super.canContinueToUse();
			}
		});
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	// ------------------------------------------------------------------ gestes

	/** Geste en cours. */
	public RaidPose gesture() {
		return RaidPose.of(entityData.get(POSE) & 0xFF);
	}

	/** Durée du geste en cours, en ticks. */
	public int gestureLength() {
		return entityData.get(POSE_LENGTH);
	}

	/** Variante du modèle. */
	public int form() {
		return entityData.get(FORM);
	}

	protected void form(int form) {
		entityData.set(FORM, form);
	}

	protected final void gesture(RaidPose pose, int ticks) {
		entityData.set(POSE_LENGTH, Math.max(1, ticks));
		entityData.set(POSE, (entityData.get(POSE) & ~0xFF) + 0x100 | pose.ordinal());
	}

	// ------------------------------------------------------------------ attaques

	protected final void start(Move next) {
		move = next;
		at = 0;
		getNavigation().stop();
		gesture(next.warn, next.ready);
	}

	/** Coupe l'attaque en cours. */
	protected final void cancel() {
		if (move != null) {
			move = null;
			rest = 0;
			gesture(RaidPose.NONE, 1);
		}
	}

	/** Est-il en train d'attaquer ? */
	public final boolean attacking() {
		return move != null;
	}

	/** Est-il en train d'annoncer un coup, sans l'avoir encore donné ? */
	protected final boolean preparing() {
		return move != null && at < move.ready;
	}

	/** Sonné : il ne fait rien pendant ce temps. */
	protected final void stun(int ticks) {
		move = null;
		rest = 0;
		stunned = ticks;
		getNavigation().stop();
		gesture(RaidPose.STUNNED, ticks);
	}

	/** Est-il sonné ? */
	public final boolean stunned() {
		return stunned > 0;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		always(level);
		if (stunned > 0) {
			getNavigation().stop();
			if (--stunned == 0) {
				gesture(RaidPose.NONE, 1);
			}
			return;
		}
		if (move == null) {
			rest++;
			LivingEntity target = getTarget();
			if (target != null && target.isAlive()) {
				getLookControl().setLookAt(target, 30, 30);
				hunt(target);
			}
			return;
		}
		getNavigation().stop();
		Move now = move;
		int hit = at++ - now.ready;
		if (hit == 0) {
			gesture(now.pose, now.length);
		}
		if (hit >= now.length) {
			cancel();
		} else if (hit >= 0) {
			now.hit.accept(hit);
		}
	}

	/** À chaque tick, même pendant une attaque. */
	protected void always(ServerLevel level) {
	}

	/** Mouillé : par un sort d'eau, la pluie ou un bassin. */
	protected final boolean wet() {
		return Combat.has(this, Mark.WET) || isInWaterOrRain();
	}

	/** Le bruit d'une matière du jeu ; celui d'un bouclier si elle n'a pas le sien. */
	public static SoundEvent block(Optional<Holder<SoundEvent>> sound) {
		return sound.map(Holder::value).orElse(SoundEvents.SHIELD_BLOCK.value());
	}

	/** Se tourne tout entier vers ce point, sans attendre. */
	protected final void face(Vec3 to) {
		float yaw = (float) Math.toDegrees(Math.atan2(-(to.x - getX()), to.z - getZ()));
		setYRot(yaw);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
	}

	/** Frappe cette cible. Vrai si le coup a porté. */
	protected final boolean strike(LivingEntity target, float damage, int burn) {
		if (!(level() instanceof ServerLevel level) || !target.hurtServer(level, damageSources().mobAttack(this), damage)) {
			return false; // paré, esquivé ou protégé : il ne brûle pas non plus
		}
		if (burn > 0) {
			target.igniteForSeconds(burn);
		}
		return true;
	}

	/** Jette cette cible dans cette direction. */
	protected static void shove(LivingEntity e, Vec3 way, double force) {
		e.setDeltaMovement(way.multiply(1, 0, 1).normalize().scale(force).add(0, 0.32, 0));
		e.needsSync = true;
		if (e instanceof net.minecraft.server.level.ServerPlayer p) {
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p));
		}
	}

	/** Ce qu'il a le droit de blesser : les joueurs en jeu, et sa cible. */
	protected final boolean prey(LivingEntity e) {
		return e != this && e.isAlive() && (e instanceof Player p ? !p.isSpectator() && !p.isCreative() : e == getTarget());
	}

	/** Ses proies dans ce disque, à moins de {@code high} blocs de haut ou de bas. */
	protected final java.util.List<LivingEntity> caught(Vec3 at, double radius, double high) {
		return level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(radius + 1, high + 1, radius + 1),
			e -> prey(e) && e.position().subtract(at).horizontalDistance() < radius + 0.3 && Math.abs(e.getY() - at.y) < high);
	}

	// ------------------------------------------------------------------ dégâts reçus

	/** Ce que ce coup lui fait vraiment, avant les règles du jeu. */
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		if (cast != null) {
			return cast.spell().id().getPath().equals(weakness()) ? damage * WEAK : damage;
		}
		if (!(source.getEntity() instanceof Player p) || source.is(DamageTypes.INDIRECT_MAGIC)) {
			return damage;
		}
		return Infusion.of(p.getMainHandItem()) != null ? damage : damage * WEAPON;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return super.hurtServer(level, source, taken(source, damage, Combat.casting()));
	}
}
