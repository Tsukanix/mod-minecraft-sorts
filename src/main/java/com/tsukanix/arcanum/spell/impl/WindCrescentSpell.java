package com.tsukanix.arcanum.spell.impl;

import java.util.HashSet;
import java.util.Set;

import org.joml.Matrix4f;
import org.joml.Quaternionf;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Ramparts;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Croissant de vent (docs/FICHES-SORTS.md, n° 7) — CHARGE, tier 1, attaque.
 *
 * <p>Une lame d'air traverse tout ce qu'elle touche, s'arrête au bout de sa portée ou au premier mur, puis revient au lanceur
 * et frappe une seconde fois. Rattrapée : {@link #REFUND} mana. Un mur sur le chemin du retour la disperse.
 */
public class WindCrescentSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(7, 16, 24, 4, 24, 22);
	static final float DAMAGE = 5;
	static final float REFUND = 4;
	private static final double OUT_SPEED = 1.2;
	private static final double BACK_SPEED = 1.5;
	private static final int HANG = 4;
	private static final int BACK_MAX = 60;
	/** Vitesse d'une poussée de 0,8 bloc au sol. */
	private static final double PUSH = 0.27;
	/** Il quitte la main, puis rejoint la ligne du regard sur cette distance. */
	private static final double BLEND = 5;
	private static final int GREEN = 0xB8FFE0;
	private static final int DUST = 0xD9D2B0;

	public WindCrescentSpell() {
		super(Arcanum.id("wind_crescent"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHARGE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private enum Phase { CHARGE, OUT, HANG, BACK }

	private static final class State {
		FxModel model;
		/** Le sillage d'air, à plat derrière la lame : de loin, c'est lui qu'on voit. */
		FxModel trail;
		/** Départ de ce passage : le sillage ne remonte jamais plus loin. */
		Vec3 start;
		Phase phase = Phase.CHARGE;
		int since;
		/** 0,5 à charge minimale, 1 à pleine charge : dégâts et largeur. */
		double power;
		double width;
		Vec3 pos;
		Vec3 dir;
		Vec3 drop;
		double travelled;
		boolean caught;
		final Set<LivingEntity> passed = new HashSet<>();
		final Set<LivingEntity> struck = new HashSet<>();

		void model(Vec3 at) {
			if (model != null) {
				model.moveTo(at);
			}
		}
	}

	/** Longueur du sillage, et distance gardée libre devant le lanceur, en blocs. */
	private static final double TRAIL = 7;
	private static final double CLEAR = 3;

	/** Le sillage suit la lame ; {@code room} : la place qu'il a derrière elle. */
	private static void trail(SpellContext ctx, State s, Vec3 at, Vec3 dir, double room) {
		float length = (float) (Math.min(TRAIL, room) / 3); // le modèle fait trois blocs
		if (length < 0.1F) {
			return;
		}
		Matrix4f pose = new Matrix4f().rotate(ThunderDragonSpell.facing(dir)).translate(0, 0, -1.5F * length).scale((float) s.width * 1.15F, 1.6F, length);
		if (s.trail == null) {
			s.trail = ctx.fx().model("wind_wake", at, pose, 0xFFFFFF, 10F);
			if (s.trail != null) {
				s.trail.everyTick().interpolation(1);
			}
		} else {
			s.trail.moveTo(at).pose(pose);
		}
	}

	private static void dropTrail(State s) {
		if (s.trail != null) {
			s.trail.fade(4, "wind_wake_fade");
			s.trail = null;
		}
	}

	/** La force pour cette durée de maintien. */
	static double power(int held) {
		int min = STATS.minChargeTicks();
		return 0.5 + 0.5 * Math.clamp((held - min) / (double) (STATS.chargeTicks() - min), 0, 1);
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		s.model = ctx.fx().model("wind_crescent", SpellFx.staffTip(ctx.caster()), new Matrix4f().scale(0.05F), 0xFFFFFF, 2.5F);
		if (s.model != null) {
			s.model.everyTick().interpolation(1);
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		ServerPlayer p = ctx.caster();
		ctx.keepAlive();
		s.phase = Phase.OUT;
		s.power = power(ctx.heldTicks());
		s.width = 1.2 + 0.8 * (s.power * 2 - 1);
		s.pos = p.getEyePosition();
		s.dir = p.getLookAngle().normalize();
		s.drop = SpellFx.hand(p, 0, 0.45, 0.55).subtract(s.pos);
		Vec3 at = SpellFx.staffTip(p);
		SpellFx.sound(ctx.level(), at, "entity.breeze.shoot", 0.5F, 1.5F);
		SpellFx.ownSound(ctx.level(), at, "wind_crescent.flight", 0.9F, 1.15F);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.WIND_STREAK, GREEN, 0.4F), at.x, at.y - 0.2, at.z, 3, 0.2, 0.05, 0.2, 0.05);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		s.since++;
		switch (s.phase) {
			case CHARGE -> charge(ctx, s);
			case OUT -> out(ctx, s);
			case HANG -> {
				// Quatre ticks sur place : il tourne sur lui-même, face au lanceur.
				pose(s, s.dir, s.since * 45);
				s.model(s.pos);
				if (s.since >= HANG) {
					s.phase = Phase.BACK;
					s.since = 0;
					s.passed.clear();
					SpellFx.ownSound(ctx.level(), s.pos, "wind_crescent.flight", 0.9F, 1.35F);
				}
			}
			case BACK -> back(ctx, s);
		}
	}

	private static void charge(SpellContext ctx, State s) {
		ServerPlayer p = ctx.caster();
		int held = ctx.heldTicks();
		float k = Math.min(1, held / (float) STATS.chargeTicks());
		Vec3 at = SpellFx.hand(p, 1.05, 0.5, 0.5);
		if (s.model != null) {
			s.model.moveTo(at).pose(new Matrix4f().rotate(ThunderDragonSpell.facing(p.getLookAngle())).rotateX(-0.5F).rotateZ(-0.35F).scale(0.08F + 0.26F * k));
		}
		if (held % 4 == 1 && held <= STATS.chargeTicks()) {
			SpellFx.sound(ctx.level(), at, "entity.breeze.idle_air", 0.25F + 0.2F * k, 0.7F + 0.9F * k);
		}
		if (held == STATS.chargeTicks()) {
			SpellFx.sound(ctx.level(), at, "entity.breeze.charge", 0.4F, 1.8F);
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, 0xFFFFFF, 0.9F), at.x, at.y, at.z, 5, 0.2, 0.05, 0.2, 0.03);
		} else if (held % 2 == 0) {
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.WIND_STREAK, GREEN, 0.5F), at.x, at.y, at.z, 1, 0.3, 0.1, 0.3, 0.03);
		}
	}

	// ---------- Aller et retour ----------

	private static void out(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		double step = Math.min(OUT_SPEED, STATS.range() - s.travelled);
		Vec3 to = s.pos.add(s.dir.scale(step));
		boolean stop = s.travelled + step >= STATS.range() - 1.0E-6;
		if (!level.isLoaded(BlockPos.containing(to))) {
			hang(s);
			return;
		}
		BlockHitResult wall = level.clip(new ClipContext(s.pos, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster()));
		if (wall.getType() != HitResult.Type.MISS) {
			Ramparts.blast(ctx, wall.getLocation(), 0.3);
			to = wall.getLocation().subtract(s.dir.scale(0.4));
			stop = true;
			SpellFx.sound(level, to, "entity.breeze.land", 0.7F, 1.3F);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.WIND_STREAK, GREEN, 1F), to.x, to.y, to.z, 10, 0.4, 0.3, 0.4, 0.2);
		}
		sweep(ctx, s, s.pos, to, s.dir);
		s.travelled += s.pos.distanceTo(to);
		s.pos = to;
		Vec3 shown = to.add(s.drop.scale(1 - Math.min(1, s.travelled / BLEND)));
		pose(s, s.dir, 0);
		s.model(shown);
		trail(ctx, s, shown, s.dir, s.travelled - CLEAR);
		if (s.travelled > 4) {
			wake(level, s, shown); // plus près, cela gênerait la vue du lanceur
		}
		if (stop) {
			hang(s);
		}
	}

	private static void hang(State s) {
		s.phase = Phase.HANG;
		s.since = 0;
		s.start = s.pos;
		dropTrail(s);
	}

	private static void back(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer p = ctx.caster();
		Vec3 home = SpellFx.hand(p, 0.4, 0.2, 0.55);
		Vec3 way = home.subtract(s.pos);
		double dist = way.length();
		if (dist <= BACK_SPEED) {
			s.caught = true;
			ctx.end();
			return;
		}
		Vec3 dir = way.scale(1 / dist);
		Vec3 to = s.pos.add(dir.scale(BACK_SPEED));
		if (s.since > BACK_MAX || !level.isLoaded(BlockPos.containing(to))
				|| level.clip(new ClipContext(s.pos, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) {
			ctx.end(); // un mur entre lui et son lanceur : il se disperse
			return;
		}
		sweep(ctx, s, s.pos, to, dir);
		s.pos = to;
		s.dir = dir;
		pose(s, dir, 0);
		s.model(to);
		if (dist > 5) {
			trail(ctx, s, to, dir, s.start.distanceTo(to));
		} else {
			dropTrail(s); // il s'efface avant d'arriver sous les yeux du lanceur
		}
		if (dist > 4) {
			wake(level, s, to);
		}
	}

	/** Traverse les créatures : un coup chacune par passage, poussées dans le sens du vent. */
	private static void sweep(SpellContext ctx, State s, Vec3 from, Vec3 to, Vec3 dir) {
		double half = s.width / 2;
		for (LivingEntity e : ctx.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(half + 1), ctx::canAffect)) {
			AABB box = e.getBoundingBox().inflate(half, 0.35, half);
			if (!box.contains(from) && box.clip(from, to).isEmpty() || !s.passed.add(e)) {
				continue;
			}
			SpellFx.again(e, s.struck);
			if (!ctx.damage(e, (float) (DAMAGE * s.power))) {
				continue;
			}
			double hold = Math.max(0, 1 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			SpellFx.motion(e, dir.multiply(1, 0, 1).normalize().scale(PUSH * hold).add(0, Math.min(0.05, e.getDeltaMovement().y), 0));
			Vec3 at = e.getBoundingBox().getCenter();
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.WIND_STREAK, GREEN, 1F), true, true, at.x, at.y, at.z, 8, 0.3, 0.4, 0.3, 0.2);
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFFFFF, 1.6F), true, true, at.x, at.y, at.z, 5, 0.1, 0.2, 0.1, 0.2);
		}
	}

	/** Penché, pour qu'on voie sa forme de derrière comme de côté. */
	private static void pose(State s, Vec3 dir, float spin) {
		if (s.model != null) {
			float lean = s.phase == Phase.BACK ? -0.35F : 0.35F;
			Quaternionf q = ThunderDragonSpell.facing(dir).rotateX(-0.42F).rotateZ(lean).rotateY((float) Math.toRadians(spin));
			s.model.pose(new Matrix4f().rotate(q).scale((float) (s.width / 2.05)));
		}
	}

	/** Herbe et poussière soulevées sous le passage, traînée d'air derrière. */
	private static void wake(ServerLevel level, State s, Vec3 at) {
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.WIND_STREAK, GREEN, 0.7F), true, true, at.x, at.y, at.z, 3, s.width * 0.3, 0.1, s.width * 0.3, 0.03);
		BlockHitResult floor = level.clip(new ClipContext(at, at.add(0, -3, 0), ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, CollisionContext.empty()));
		if (floor.getType() == HitResult.Type.MISS) {
			return;
		}
		Vec3 on = floor.getLocation();
		var state = level.getBlockState(floor.getBlockPos());
		if (!state.isAir() && state.getFluidState().isEmpty()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), on.x, on.y + 0.1, on.z, 5, s.width * 0.35, 0.05, s.width * 0.35, 0.08);
		}
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, DUST, 0.6F), on.x, on.y + 0.15, on.z, 2, s.width * 0.3, 0.05, s.width * 0.3, 0.02);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s != null) {
			dropTrail(s);
		}
		if (s == null || s.phase == Phase.CHARGE || reason == EndReason.DIED) {
			return;
		}
		if (s.caught) {
			Mana.refund(ctx.caster(), REFUND);
			SpellFx.ownSound(ctx.level(), ctx.caster().position(), "wind_crescent.catch", 0.8F, 1F);
		} else {
			SpellFx.sound(ctx.level(), s.pos, "entity.breeze.land", 0.6F, 0.8F);
		}
		Vec3 at = s.caught ? ctx.caster().position().add(0, 0.4, 0) : s.pos;
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.WIND_STREAK, GREEN, 0.45F), at.x, at.y, at.z, 6, 0.4, 0.2, 0.4, 0.12);
	}
}
