package com.tsukanix.arcanum.arena;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.gear.ArchmageArmor;
import com.tsukanix.arcanum.particle.ArcanumParticles;

import org.jspecify.annotations.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/** Un mannequin de la salle d'entraînement. Il ne meurt pas : à zéro, il se relève aussitôt. */
final class TrainingDummy {
	/** Marque des mannequins, pour ne pas les confondre avec les créatures d'un sort. */
	static final String TAG = "arcanum.dummy";

	enum Kind {
		/** 60 points de vie, armure d'archimage, dégâts et règles du Colisée. */
		PVP(ArenaRules.HEALTH),
		/** Une créature ordinaire. */
		WORLD(40),
		/** Une créature de raid : règles du Raid. */
		RAID(200),
		/** Se déplace de gauche à droite. */
		MOVING(40),
		/** Attaque droit devant lui, pour travailler la parade et l'esquive. */
		ATTACKER(200);

		final float health;

		Kind(float health) {
			this.health = health;
		}
	}

	/** Sans coup pendant ce temps, il se soigne et retourne à sa place. */
	private static final int REST_TICKS = 60;
	private static final int ATTACK_EVERY = 80;
	private static final int WINDUP = 22;
	private static final double LANE = 26;
	private static final double LANE_WIDTH = 2.4;
	private static final float ATTACK_DAMAGE = 6;

	final Kind kind;
	final Mannequin body;
	private final Vec3 home;
	private long hitAt = -1;
	private long firstHit = -1;
	private boolean fallen;
	private int age;
	private float aim;

	TrainingDummy(ServerLevel level, Kind kind, Vec3 home) {
		this.kind = kind;
		this.home = home;
		body = new Mannequin(EntityTypes.MANNEQUIN, level);
		CompoundTag tag = new CompoundTag();
		tag.putBoolean("hide_description", true);
		try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(body.problemPath(), Arcanum.LOGGER)) {
			body.load(TagValueInput.create(problems, level.registryAccess(), tag));
		}
		body.addTag(TAG);
		if (kind == Kind.PVP) {
			body.addTag(CombatRules.PVP_TAG);
			EquipmentSlot[] slots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
			for (int i = 0; i < slots.length; i++) {
				body.setItemSlot(slots[i], new ItemStack(ArchmageArmor.items().get(i)));
			}
		} else if (kind == Kind.RAID) {
			body.addTag(CombatRules.RAID_TAG);
		}
		body.setCustomName(Component.translatable("training.arcanum." + kind.name().toLowerCase(java.util.Locale.ROOT)));
		body.setCustomNameVisible(true);
		var health = body.getAttribute(Attributes.MAX_HEALTH);
		if (health != null) {
			health.setBaseValue(kind.health);
		}
		body.setHealth(body.getMaxHealth());
		body.snapTo(home.x, home.y, home.z, 0, 0);
		body.setYHeadRot(0);
		body.setYBodyRot(0);
		level.addFreshEntity(body);
	}

	void hurt(long now) {
		hitAt = now;
		if (firstHit < 0) {
			firstHit = now;
		}
	}

	/** Plus de vie : ticks depuis le premier coup. Il se relève au tick suivant, pour que ce coup compte en entier. */
	long fall(long now) {
		body.setHealth(0.1F);
		fallen = true;
		long took = firstHit < 0 ? 0 : now - firstHit;
		firstHit = -1;
		return took;
	}

	void tick(ServerLevel level) {
		age++;
		long now = level.getGameTime();
		if (fallen) {
			fallen = false;
			body.setHealth(body.getMaxHealth());
			Combat.reset(body);
		}
		if (body.getY() < TrainingPlan.FLOOR - 8 || body.position().distanceTo(home) > 60) {
			rest();
		} else if (hitAt >= 0 && now - hitAt > REST_TICKS) {
			rest();
		}
		if (kind == Kind.MOVING && hitAt < 0) {
			double want = home.x + Math.sin(age * 0.05) * 8;
			Vec3 v = body.getDeltaMovement();
			body.setDeltaMovement(Math.clamp(want - body.getX(), -0.4, 0.4), v.y, Math.clamp(home.z - body.getZ(), -0.2, 0.2));
			body.needsSync = true;
		}
	}

	private void rest() {
		hitAt = -1;
		firstHit = -1;
		body.setHealth(body.getMaxHealth());
		body.removeAllEffects();
		body.clearFire();
		body.setDeltaMovement(Vec3.ZERO);
		if (body.position().distanceToSqr(home) > 0.25) {
			body.teleportTo(home.x, home.y, home.z);
		}
		Combat.reset(body);
	}

	/** Ticks avant le prochain coup de l'attaquant. */
	int strikesIn() {
		return Math.floorMod(WINDUP - age % ATTACK_EVERY, ATTACK_EVERY);
	}

	/** Annonce, puis frappe tout droit. */
	void attack(ServerLevel level, Iterable<ServerPlayer> targets) {
		int t = age % ATTACK_EVERY;
		if (t == 0) {
			ServerPlayer target = nearest(targets);
			if (target == null) {
				aim = Float.NaN;
				return;
			}
			Vec3 to = target.position().subtract(body.position());
			aim = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
			body.setYRot(aim);
			body.setYHeadRot(aim);
			body.setYBodyRot(aim);
			Danger.lane(level, body.position(), LANE, LANE_WIDTH, aim, WINDUP, body);
		} else if (t == WINDUP && !Float.isNaN(aim)) {
			strike(level, targets);
		}
	}

	private void strike(ServerLevel level, Iterable<ServerPlayer> targets) {
		Vec3 dir = Vec3.directionFromRotation(0, aim);
		body.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
		Vec3 from = body.position().add(0, 1, 0);
		for (double d = 1; d < LANE; d += 1) {
			Vec3 p = from.add(dir.scale(d));
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFF5A4A, 1.4F), true, true, p.x, p.y, p.z, 3, 0.3, 0.3, 0.3, 0.05);
		}
		level.playSound(null, from.x, from.y, from.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2F, 0.7F);
		for (ServerPlayer p : targets) {
			Vec3 rel = p.position().subtract(body.position());
			double along = rel.x * dir.x + rel.z * dir.z;
			double aside = Math.abs(rel.x * dir.z - rel.z * dir.x);
			if (along > 0 && along < LANE && aside < LANE_WIDTH / 2 + 0.3 && Math.abs(rel.y) < 2.5) {
				p.hurtServer(level, level.damageSources().mobAttack((LivingEntity) body), ATTACK_DAMAGE);
			}
		}
	}

	private @Nullable ServerPlayer nearest(Iterable<ServerPlayer> targets) {
		ServerPlayer best = null;
		for (ServerPlayer p : targets) {
			double d = p.distanceToSqr(body);
			if (d < LANE * LANE && (best == null || d < best.distanceToSqr(body))) {
				best = p;
			}
		}
		return best;
	}
}
