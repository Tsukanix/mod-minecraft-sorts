package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Le petit boss de Colossie : un enfant de géant, dix blocs de haut, resté derrière avec sa maison à traîner. En haut, tout glisse sur sa
 * tunique ; en bas, ses genoux sont déjà écorchés. Assez de coups dans les jambes, et il tombe assis et pleure.
 */
public final class Orphelin extends MiniBoss {
	static final int STANDS = 0;
	static final int SITS = 1;

	/** Jusqu'où montent ses jambes. */
	static final double LEGS = 4.2;
	private static final double AIM = 96;
	/** Ce que ses genoux supportent avant de lâcher. */
	private static final float KNEES = 45;
	private static final float HIGH = 0.35F;
	private static final float SITTING = 1.5F;
	private static final int CRIES = 150;

	private static final float BUMP = 14;
	private static final double BUMP_RADIUS = 4.5;
	private static final int BUMP_WARN = 24;
	private static final float ROCK = 18;
	static final double ROCK_RADIUS = 3;
	private static final int ROCK_WARN = 34;
	private static final int ROCK_FLIGHT = 18;
	private static final float STOMP = 20;
	private static final double STOMP_RADIUS = 5;
	private static final float HOP = 16;
	private static final double HOP_RADIUS = 3.2;
	private static final double HOP_STEP = 5.5;
	private static final int HOP_TIME = 16;
	private static final int HOPS = 3;

	private static final EntityDimensions LOW = EntityDimensions.scalable(4, 6.6F);
	private static final BlockParticleOption DUST = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ANDESITE.defaultBlockState());
	private static final BlockParticleOption BONE = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());

	private float knees = KNEES;
	private int turn;
	private boolean crying;
	private int shown;

	Orphelin(EntityType<? extends Orphelin> type, Level level) {
		super(type, level, BossEvent.BossBarColor.YELLOW);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 250).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.STEP_HEIGHT, 2.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.SAFE_FALL_DISTANCE, 40);
	}

	@Override
	public String model() {
		return "orphelin";
	}

	@Override
	protected String weakness() {
		return "";
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		return form() == SITS ? LOW : super.getDefaultDimensions(pose);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (shown != form() + 1) {
			shown = form() + 1;
			refreshDimensions();
		}
	}

	/** Ce coup arrive-t-il dans ses jambes ? On suit le projectile, sinon le regard ; un sort qui court au sol touche les jambes. */
	private boolean low(DamageSource source, @Nullable SpellContext cast) {
		Entity from = cast != null ? cast.caster() : source.getEntity();
		Entity direct = source.getDirectEntity();
		if (direct != null && direct != from) {
			return direct.getY() - getY() < LEGS;
		}
		if (from == null) {
			return false;
		}
		Vec3 eye = from.getEyePosition();
		return getBoundingBox().inflate(0.3).clip(eye, eye.add(from.getLookAngle().scale(AIM))).map(p -> p.y - getY() < LEGS).orElse(true);
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		float base = super.taken(source, damage, cast);
		if (form() == SITS) {
			return base * SITTING;
		}
		if (gesture() == RaidPose.FALL || !(level() instanceof ServerLevel level)) {
			return base;
		}
		if (!low(source, cast)) {
			playSound(block(SoundEvents.STONE.hitSound()), 2, 0.5F);
			return base * HIGH;
		}
		playSound(block(SoundEvents.BONE_BLOCK.breakSound()), 2, 0.6F);
		Vec3 front = Vec3.directionFromRotation(0, yBodyRot);
		level.sendParticles(BONE, getX() + front.x, getY() + 1.8, getZ() + front.z, 16, 0.8, 0.2, 0.8, 0.1);
		if ((knees -= base) <= 0) {
			tumble(level);
		}
		return base;
	}

	/** Ses jambes lâchent : il tombe assis. Qui frappait ses genoux est juste dessous. */
	private void tumble(ServerLevel level) {
		knees = KNEES;
		cancel();
		setDeltaMovement(Vec3.ZERO);
		Danger.disc(level, position(), BUMP_RADIUS, BUMP_WARN, this);
		playSound(SoundEvents.VILLAGER_HURT, 3, 0.45F);
		start(new Move(RaidPose.FALL, BUMP_WARN, RaidPose.STUNNED, 4, t -> {
			if (t == 0) {
				form(SITS);
				quake(position(), BUMP_RADIUS, BUMP, 0.5);
			} else if (t == 2) {
				crying = true;
				stun(CRIES);
			}
		}));
	}

	@Override
	protected void always(ServerLevel level) {
		super.always(level);
		if (!crying) {
			return;
		}
		if (!stunned()) {
			crying = false;
			form(STANDS);
			knees = KNEES;
			playSound(SoundEvents.VILLAGER_NO, 3, 0.45F);
			return;
		}
		if (tickCount % 3 == 0) { // de vraies larmes, grosses comme des seaux
			Vec3 way = Vec3.directionFromRotation(0, yBodyRot);
			for (int s = -1; s <= 1; s += 2) {
				level.sendParticles(ParticleTypes.FALLING_WATER, getX() + way.x * 1.4 + way.z * s * 0.6, getY() + 4.6, getZ() + way.z * 1.4 - way.x * s * 0.6, 3, 0.12, 0.1, 0.12, 0);
			}
		}
		if (tickCount % 30 == 0) {
			playSound(SoundEvents.VILLAGER_HURT, 2.4F, 0.4F + random.nextFloat() * 0.08F);
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		if (rest >= 34 && d < STOMP_RADIUS - 0.5) {
			stomp();
		} else if (rest >= 34 && d < 32 && hasLineOfSight(target)) {
			if (turn++ % 3 == 2 && d < 18 && onGround()) {
				hopscotch(target);
			} else {
				rock(target);
			}
		} else if (d > 4 && tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
		}
	}

	private void rock(LivingEntity target) {
		ServerLevel level = (ServerLevel) level();
		face(target.position());
		playSound(block(SoundEvents.STONE.breakSound()), 2.4F, 0.4F);
		Vec3[] at = new Vec3[1];
		start(new Move(RaidPose.AIM, ROCK_WARN - 10, RaidPose.SHOOT, 26, t -> {
			if (at[0] == null) { // il vise à la fin de son élan : dix ticks de bras levé, puis le vol
				at[0] = target.position();
				face(at[0]);
				Danger.disc(level, at[0], ROCK_RADIUS, 10 + ROCK_FLIGHT, this);
			}
			if (t == 10) {
				playSound(SoundEvents.SNOWBALL_THROW, 3, 0.3F);
				Vec3 way = Vec3.directionFromRotation(0, getYRot());
				Rocher r = new Rocher(CreatureSpawns.ROCHER, level);
				r.launch(this, position().add(way.x * 2 - way.z * 2, 9, way.z * 2 + way.x * 2), at[0], ROCK_FLIGHT);
				level.addFreshEntity(r);
			}
		}));
	}

	/** Le rocher est tombé. */
	void landed(Vec3 at) {
		quake(at, ROCK_RADIUS, ROCK, 0.35);
	}

	private void stomp() {
		Danger.disc((ServerLevel) level(), position(), STOMP_RADIUS, 30, this);
		playSound(SoundEvents.VILLAGER_NO, 3, 0.4F);
		start(new Move(RaidPose.SLAM_READY, 30, RaidPose.SLAM, 18, t -> {
			if (t == 2) {
				quake(position(), STOMP_RADIUS, STOMP, 0.6);
			}
		}));
	}

	/** Il joue à la marelle : trois cases, trois sauts, toujours dans l'ordre. */
	private void hopscotch(LivingEntity target) {
		ServerLevel level = (ServerLevel) level();
		face(target.position());
		float yaw = getYRot();
		Vec3 from = position();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		for (int i = 1; i <= HOPS; i++) {
			Danger.disc(level, from.add(way.scale(HOP_STEP * i)), HOP_RADIUS, 26 + HOP_TIME * i, this);
		}
		playSound(SoundEvents.VILLAGER_CELEBRATE, 3, 0.45F);
		start(new Move(RaidPose.THRUST_READY, 26, RaidPose.THRUST, HOP_TIME * HOPS + 6, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			int hop = t / HOP_TIME;
			int k = t % HOP_TIME;
			if (hop < HOPS) {
				Vec3 gap = from.add(way.scale(HOP_STEP * (hop + 1))).subtract(position()).scale(1.0 / (HOP_TIME - k));
				setDeltaMovement(gap.x, k == 0 ? 0.62 : getDeltaMovement().y, gap.z);
			} else {
				setDeltaMovement(0, getDeltaMovement().y, 0);
			}
			if (t > 0 && k == 0 && hop <= HOPS) {
				quake(position(), HOP_RADIUS, HOP, 0.35);
			}
		}));
	}

	private void quake(Vec3 at, double radius, float damage, double lift) {
		ServerLevel level = (ServerLevel) level();
		level.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, getSoundSource(), 3, 0.6F);
		for (int i = 0; i < 28; i++) {
			double a = i * Math.PI / 14;
			level.sendParticles(DUST, at.x + Math.cos(a) * radius * 0.8, at.y + 0.3, at.z + Math.sin(a) * radius * 0.8, 5, 0.4, 0.2, 0.4, 0.15);
		}
		level.sendParticles(SoftParticles.CLOUD, at.x, at.y + 0.4, at.z, 24, radius * 0.5, 0.2, radius * 0.5, 0.05);
		for (LivingEntity e : caught(at, radius, 3)) {
			if (strike(e, damage, 0)) {
				e.setDeltaMovement(e.getDeltaMovement().x, lift, e.getDeltaMovement().z);
				e.needsSync = true;
				if (e instanceof ServerPlayer p) {
					p.connection.send(new ClientboundSetEntityMotionPacket(p));
				}
			}
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.VILLAGER_AMBIENT;
	}

	@Override
	public float getVoicePitch() {
		return 0.4F;
	}

	@Override
	protected float getSoundVolume() {
		return 2.4F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return block(SoundEvents.STONE.hitSound());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.VILLAGER_DEATH;
	}
}
