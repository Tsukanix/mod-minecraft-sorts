package com.tsukanix.arcanum.creature;

import java.util.List;

import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.raid.RaidPose;
import com.tsukanix.arcanum.spell.SpellContext;

import org.jspecify.annotations.Nullable;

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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Le petit boss de Murval. Une porte de forteresse qui n'a jamais laissé entrer personne, et qui cherche encore ce qu'elle gardait. Fermée, rien
 * ne la blesse vraiment ; elle ne s'ouvre que pour aspirer sa proie, et c'est là qu'il faut frapper.
 */
public final class PorteQuiMarche extends MiniBoss {
	/** Formes du modèle. */
	public static final int SHUT = 0;
	public static final int OPEN = 1;

	private static final float WOOD = 0.12F;
	private static final float INSIDE = 1.8F;
	private static final double PULL = 13;
	private static final int BREATH = 60;
	private static final float SWALLOW = 24;
	private static final float SLAM = 28;
	private static final double SLAM_LONG = 6.5;
	private static final double SLAM_WIDE = 4.4;
	private static final double DRAW = 0.3;
	/** Le seuil : là où sa proie s'arrête, juste devant les battants. */
	private static final double SILL = 1.9;
	/** Coups à plat avant de s'ouvrir. */
	private int slams;

	PorteQuiMarche(EntityType<? extends PorteQuiMarche> type, Level level) {
		super(type, level, BossEvent.BossBarColor.WHITE);
	}

	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 250).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override
	public String model() {
		return "porte_qui_marche";
	}

	@Override
	protected String weakness() {
		return "";
	}

	@Override
	protected float taken(DamageSource source, float damage, @Nullable SpellContext cast) {
		return super.taken(source, damage, cast) * (form() == OPEN ? INSIDE : WOOD);
	}

	@Override
	protected void always(ServerLevel level) {
		super.always(level);
		if (form() == OPEN && !attacking()) {
			form(SHUT);
			playSound(SoundEvents.IRON_DOOR_CLOSE, 2, 0.5F);
		}
	}

	@Override
	protected void hunt(LivingEntity target) {
		double d = target.position().subtract(position()).horizontalDistance();
		if (rest >= 30) {
			if (d < SLAM_LONG - 1 && slams < 2) {
				slam(target);
				return;
			} else if (d < PULL && (slams >= 2 || d > SLAM_LONG)) {
				open(target);
				return;
			}
		}
		if (tickCount % 8 == 0 && d > 3) {
			getNavigation().moveTo(target, 1);
		}
	}

	private List<LivingEntity> around(double reach) {
		return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 1, reach),
			e -> e != this && (e instanceof Player p ? !p.isSpectator() && !p.isCreative() : e == getTarget()));
	}

	/** Position d'une cible dans son repère : x vers l'avant, z sur le côté. */
	private Vec3 local(LivingEntity e, float yaw) {
		Vec3 ahead = Vec3.directionFromRotation(0, yaw);
		Vec3 to = e.position().subtract(position());
		return new Vec3(to.x * ahead.x + to.z * ahead.z, to.y, to.x * -ahead.z + to.z * ahead.x);
	}

	/** Elle tombe en avant, de toute sa hauteur. */
	private void slam(LivingEntity target) {
		slams++;
		face(target.position());
		float yaw = getYRot();
		Danger.lane((ServerLevel) level(), position(), SLAM_LONG, SLAM_WIDE, yaw, 30, this);
		playSound(SoundEvents.IRON_DOOR_OPEN, 1.6F, 0.4F);
		start(new Move(RaidPose.SLAM_READY, 30, RaidPose.SLAM, 34, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			if (t != 3) {
				return;
			}
			ServerLevel level = (ServerLevel) level();
			Vec3 mid = position().add(Vec3.directionFromRotation(0, yaw).scale(SLAM_LONG / 2));
			playSound(SoundEvents.ANVIL_LAND, 2, 0.4F);
			level.sendParticles(SoftParticles.CLOUD, mid.x, mid.y + 0.2, mid.z, 50, 2, 0.1, 2, 0.08);
			for (LivingEntity e : around(SLAM_LONG)) {
				Vec3 at = local(e, yaw);
				if (at.x > -0.5 && at.x < SLAM_LONG + 0.3 && Math.abs(at.z) < SLAM_WIDE / 2 + 0.3 && Math.abs(at.y) < 2) {
					strike(e, SLAM, 0);
				}
			}
		}));
	}

	/** Un souffle qui tire vers la porte : en marchant on tient sur place, en courant on s'en va, et le côté reste libre. */
	private static void pull(LivingEntity e, Vec3 ahead, boolean far) {
		// un joueur se déplace chez lui : on repart de son vrai pas, freiné comme le ferait le sol, sinon il glisserait sans fin
		Vec3 known = e instanceof ServerPlayer p ? p.getKnownMovement().scale(p.onGround() ? 0.546 : 0.91) : e.getDeltaMovement();
		// au seuil, elle retient sans tirer plus loin : personne ne la traverse
		Vec3 v = known.subtract(ahead.scale(far ? Math.clamp(DRAW + known.dot(ahead), 0, 0.09) : Math.min(0, known.dot(ahead))));
		if (e instanceof ServerPlayer p) {
			p.setDeltaMovement(v.x, p.onGround() ? 0 : known.y, v.z);
			p.connection.send(new ClientboundSetEntityMotionPacket(p));
		} else {
			e.setDeltaMovement(v.x, known.y, v.z);
			e.needsSync = true;
		}
	}

	/** Elle s'ouvre, aspire tout ce qui est devant elle, puis se referme. On s'en sort par le côté, ou derrière un mur. */
	private void open(LivingEntity target) {
		slams = 0;
		face(target.position());
		float yaw = getYRot();
		Danger.lane((ServerLevel) level(), position(), PULL, 4, yaw, 28, this);
		playSound(SoundEvents.PISTON_EXTEND, 2, 0.4F);
		start(new Move(RaidPose.AIM, 28, RaidPose.SHOOT, BREATH + 12, t -> {
			setYRot(yaw);
			setYBodyRot(yaw);
			ServerLevel level = (ServerLevel) level();
			Vec3 ahead = Vec3.directionFromRotation(0, yaw);
			if (t == 0) {
				form(OPEN);
				playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2, 0.6F);
			}
			if (t < BREATH) {
				Vec3 far = position().add(ahead.scale(PULL * random.nextDouble())).add(ahead.yRot((float) (Math.PI / 2)).scale(random.nextGaussian()));
				level.sendParticles(ParticleTypes.POOF, far.x, far.y + 1.2, far.z, 0, -ahead.x, 0, -ahead.z, 0.5);
				for (LivingEntity e : around(PULL)) {
					Vec3 at = local(e, yaw);
					if (at.x > 0 && at.x < PULL && Math.abs(at.z) < 2.3 && Math.abs(at.y) < 4 && hasLineOfSight(e)) {
						pull(e, ahead, at.x > SILL);
					}
				}
			} else if (t == BREATH) {
				form(SHUT);
				playSound(SoundEvents.IRON_DOOR_CLOSE, 2, 0.4F);
				playSound(SoundEvents.ANVIL_LAND, 1.6F, 0.7F);
				for (LivingEntity e : around(3)) {
					Vec3 at = local(e, yaw);
					if (at.x > -0.5 && at.x < 3.2 && Math.abs(at.z) < 2.3 && strike(e, SWALLOW, 0)) {
						e.push(ahead.x * 1.3, 0.5, ahead.z * 1.3);
						e.needsSync = true;
					}
				}
			}
		}));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return block(SoundEvents.CHAIN.stepSound());
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR;
	}
}
