package com.tsukanix.arcanum.creature;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Le petit boss d'Ondelune : la mer qui n'est pas revenue, debout. Les coups passent au travers. Elle se dresse, puis retombe et avale ;
 * gelée pendant qu'elle est dressée, elle reste prise, et chaque coup la casse. Retombée, elle s'étale un moment.
 */
public final class MareeDebout extends MiniBoss {
	static final int SEA = 0;
	static final int LOW = 1;
	static final int ICE = 2;

	private static final float THROUGH = 0.45F;
	private static final float BRITTLE = 1.7F;
	private static final int RISE = 46;
	private static final int FROZEN = 150;
	private static final int SPREAD = 50;
	private static final int BALLS = 4;
	private static final double LENGTH = 9;
	private static final double WIDTH = 6;
	private static final float CRASH = 20;
	private static final float DROWN = 3;
	private static final double RUN = 16;
	private static final double WAVE = 3.4;
	private static final float SURF = 16;

	private static final ParticleOptions WATER = ArcanumParticles.of(ArcanumParticles.PUFF, 0x3AA0AD, 1.5F);

	private int snow;
	private int turn;

	MareeDebout(EntityType<? extends MareeDebout> type, Level level) {
		super(type, level, BossEvent.BossBarColor.BLUE);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 250).add(Attributes.MOVEMENT_SPEED, 0.19).add(Attributes.STEP_HEIGHT, 1.6)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	public String model() {
		return "maree_debout";
	}

	@Override
	protected String weakness() {
		return "";
	}

	/** Est-elle dressée, juste avant de retomber ? */
	boolean risen() {
		return preparing() && gesture() == RaidPose.SLAM_READY;
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		if (risen()) {
			if (cast != null && Element.of(cast.spell()) == Element.FROST || source.getDirectEntity() instanceof Snowball && ++snow >= BALLS) {
				freeze();
			}
		}
		return super.taken(source, damage, cast) * (form() == ICE ? BRITTLE : form() == LOW ? 1 : THROUGH);
	}

	private void freeze() {
		ServerLevel level = (ServerLevel) level();
		stun(FROZEN);
		form(ICE);
		playSound(SoundEvents.PLAYER_HURT_FREEZE, 2, 0.5F);
		playSound(block(SoundEvents.GLASS.placeSound()), 2, 0.5F);
		level.sendParticles(SoftParticles.SNOWFLAKE, getX(), getY() + 2.5, getZ(), 70, 1.4, 1.6, 1.4, 0.05);
	}

	@Override
	protected void always(ServerLevel level) {
		super.always(level);
		if (form() == ICE && !stunned()) {
			form(SEA);
			playSound(block(SoundEvents.GLASS.breakSound()), 2, 0.6F);
			level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 2, getZ(), 90, 1.4, 1.4, 1.4, 0.2);
		} else if (form() == LOW && !attacking()) {
			form(SEA);
		}
		if (form() != ICE && tickCount % 4 == 0) {
			level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.2, getZ(), 8, 1.4, 0.1, 1.4, 0.1);
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		if (rest >= 26 && d < LENGTH - 2.5) {
			crash(target);
		} else if (rest >= 26 && d < RUN && turn != 2) {
			surf(target);
		} else if (d > 3 && tickCount % 6 == 0) {
			getNavigation().moveTo(target, 1);
			if (rest > 80) {
				turn = 0; // elle ne l'a pas rejoint : elle renvoie des vagues
			}
		}
	}

	/** Elle se dresse, elle retombe, et garde sous elle qui n'est pas parti. */
	private void crash(LivingEntity target) {
		turn = 0;
		snow = 0;
		face(target.position());
		float yaw = getYRot();
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		Danger.lane((ServerLevel) level(), position(), LENGTH, WIDTH, yaw, RISE, this);
		playSound(SoundEvents.ELDER_GUARDIAN_AMBIENT, 2, 0.5F);
		playSound(SoundEvents.AMBIENT_UNDERWATER_ENTER, 2, 0.6F);
		java.util.Set<LivingEntity> under = new java.util.HashSet<>();
		start(new Move(RaidPose.SLAM_READY, RISE, RaidPose.SLAM, 40 + SPREAD, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			ServerLevel level = (ServerLevel) level();
			Vec3 heart = position().add(way.scale(LENGTH * 0.55));
			if (t == 4) {
				form(LOW);
				playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 2.4F, 0.5F);
				playSound(SoundEvents.GENERIC_EXPLODE.value(), 1, 0.5F);
				for (int i = 1; i <= LENGTH; i++) {
					Vec3 p = position().add(way.scale(i));
					level.sendParticles(ParticleTypes.SPLASH, p.x, p.y + 0.4, p.z, 40, WIDTH / 4, 0.4, WIDTH / 4, 0.4);
					level.sendParticles(WATER, p.x, p.y + 0.5, p.z, 12, WIDTH / 4, 0.4, WIDTH / 4, 0.05);
					level.sendParticles(SoftParticles.CLOUD, p.x, p.y + 0.6, p.z, 6, WIDTH / 4, 0.4, WIDTH / 4, 0.05);
				}
				for (LivingEntity e : ahead(way, LENGTH, WIDTH, 3)) {
					if (strike(e, CRASH, 0)) {
						under.add(e);
					}
				}
			} else if (t > 4 && t < 40) { // avalé : l'eau tient, puis elle rend
				for (LivingEntity e : under) {
					if (e.isAlive() && e.position().subtract(heart).horizontalDistance() < LENGTH) {
						push(e, heart.subtract(e.position()).multiply(0.12, 0, 0.12).add(0, 0.02, 0));
						level.sendParticles(ParticleTypes.BUBBLE_POP, e.getX(), e.getY() + 1, e.getZ(), 3, 0.3, 0.6, 0.3, 0.02);
						if (t % 12 == 0) {
							strike(e, DROWN, 0);
						}
					}
				}
			}
		}));
	}

	/** Trois lames d'eau, l'une après l'autre : on passe entre deux. */
	private void surf(LivingEntity target) {
		turn++;
		face(target.position());
		playSound(SoundEvents.AMBIENT_UNDERWATER_ENTER, 2, 0.8F);
		Vec3 from = position();
		float[] yaw = new float[3];
		java.util.Set<LivingEntity> met = new java.util.HashSet<>();
		start(new Move(RaidPose.AIM, 12, RaidPose.SHOOT, 62, t -> {
			ServerLevel level = (ServerLevel) level();
			for (int i = 0; i < yaw.length; i++) {
				int own = t - i * 14;
				if (own == 0) {
					Vec3 gap = target.position().subtract(from);
					yaw[i] = (float) Math.toDegrees(Math.atan2(-gap.x, gap.z));
					Danger.lane(level, from, RUN, WAVE, yaw[i], 20, this);
				} else if (own >= 20 && own < 32) {
					Vec3 way = Vec3.directionFromRotation(0, yaw[i]);
					Vec3 side = new Vec3(-way.z, 0, way.x);
					Vec3 p = from.add(way.scale(RUN * (own - 19) / 12));
					if (own == 20) {
						met.clear();
						playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.8F, 0.8F);
					}
					for (int k = -3; k <= 3; k++) {
						Vec3 q = p.add(side.scale(k * WAVE / 7));
						level.sendParticles(ParticleTypes.SPLASH, q.x, q.y + 0.8, q.z, 8, 0.2, 0.5, 0.2, 0.2);
						level.sendParticles(WATER, q.x, q.y + 0.6, q.z, 2, 0.2, 0.4, 0.2, 0.02);
						level.sendParticles(SoftParticles.CLOUD, q.x, q.y + 1.4, q.z, 1, 0.1, 0.1, 0.1, 0.02);
					}
					for (LivingEntity e : caught(p, WAVE / 2 + 0.4, 1.4)) {
						if (met.add(e) && strike(e, SURF, 0)) {
							push(e, way.scale(0.7).add(0, 0.3, 0));
						}
					}
				}
			}
		}));
	}

	private java.util.List<LivingEntity> ahead(Vec3 way, double length, double width, double high) {
		return level().getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(length + 1), e -> {
			Vec3 gap = e.position().subtract(position());
			double far = gap.x * way.x + gap.z * way.z;
			return prey(e) && far > -1 && far < length + 0.3 && Math.abs(gap.z * way.x - gap.x * way.z) < width / 2 + 0.3 && gap.y > -2 && gap.y < high;
		});
	}

	private static void push(LivingEntity e, Vec3 v) {
		e.setDeltaMovement(v);
		e.needsSync = true;
		if (e instanceof ServerPlayer p) {
			p.connection.send(new ClientboundSetEntityMotionPacket(p));
		}
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ELDER_GUARDIAN_AMBIENT_LAND;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return form() == ICE ? block(SoundEvents.GLASS.hitSound()) : SoundEvents.PLAYER_SPLASH;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ELDER_GUARDIAN_DEATH;
	}
}
