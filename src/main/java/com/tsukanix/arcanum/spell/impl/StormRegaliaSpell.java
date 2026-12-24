package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.FallGuard;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Parure d'orage (docs/FICHES-SORTS.md, n° 19) — SEQUENCE, tier 3, mobilité.
 *
 * <p>Pendant {@link #LAST} ticks, clic gauche : bond vers le point visé en {@link #FLIGHT} ticks, même en l'air, {@link #LEAPS} fois au
 * plus ; à l'arrivée, un coup autour. La couronne compte les bonds qui restent. Dégâts reçus réduits, pas de dégâts de chute. À la fin,
 * le lanceur est ralenti {@link #TIRED} ticks.
 */
public class StormRegaliaSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(50, 50, 0, 480, 0, 0, 0, 0, 14);
	static final float DAMAGE = 6;
	static final int DRESS = 12;
	static final int LAST = 200;
	static final int FLIGHT = 6;
	static final int BETWEEN = 12;
	static final int LEAPS = 5;
	static final double BLAST = 3.5;
	static final int TIRED = 20;
	static final float KEPT = 0.8F;
	static final float REFUND = 10;
	private static final int PALE = 0xE8FBFF;
	private static final String NAME = "storm_regalia";

	private static final List<SpellContext> WORN = new ArrayList<>();

	public StormRegaliaSpell() {
		super(Arcanum.id(NAME));
	}

	@Override
	public CastMode mode() {
		return CastMode.SEQUENCE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	@Override
	public boolean combo() {
		return true;
	}

	private static final class State {
		int leaps;
		int leapt = -100;
		Vec3 goal;
		int row;
		int over = -1;
		FxModel mantle;
		FxModel boots;
		final FxModel[] crown = new FxModel[LEAPS];
		final Set<LivingEntity> struck = new HashSet<>();
	}

	/** Bonds déjà faits (tests). */
	public static int leaps(SpellContext ctx) {
		return ctx.state() instanceof State s ? s.leaps : -1;
	}

	/** Un coup reçu par qui porte la parure (appelé avant Minecraft). */
	public static float absorb(LivingEntity target, DamageSource source, float damage) {
		if (WORN.isEmpty() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return damage;
		}
		for (SpellContext ctx : WORN) {
			if (ctx.caster() == target) {
				State s = ctx.state();
				return s.over < 0 ? damage * KEPT : damage;
			}
		}
		return damage;
	}

	@Override
	public void onPress(SpellContext ctx) {
		if (!ctx.spendMana(STATS.manaMin())) {
			ctx.cancel();
			return;
		}
		Combat.launched(ctx);
		State s = new State();
		ctx.setState(s);
		ctx.letGo();
		ctx.useControls();
		WORN.add(ctx);
		ServerPlayer p = ctx.caster();
		s.mantle = piece(ctx, "storm_mantle");
		s.boots = piece(ctx, "storm_ring");
		for (int i = 0; i < LEAPS; i++) {
			s.crown[i] = piece(ctx, "storm_spike");
		}
		SpellFx.ownSound(ctx.level(), p.position(), "storm_regalia.dress", 1.2F, 1F);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), true, true, p.getX(), p.getY() + 0.1, p.getZ(), 0, 3, 0, 0, 1);
	}

	private static FxModel piece(SpellContext ctx, String name) {
		FxModel m = ctx.fx().model(name, ctx.caster().position(), new Matrix4f().scale(0.05F), 0xFFFFFF, 5F);
		if (m != null) {
			m.everyTick().interpolation(1);
		}
		return m;
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerPlayer p = ctx.caster();
		int t = ctx.activeTicks();
		wear(ctx, s, t);
		if (s.over >= 0) {
			if (t - s.over >= TIRED) {
				ctx.end();
			}
			return;
		}
		FallGuard.protect(p, 10);
		int flown = t - s.leapt;
		if (s.goal != null) {
			if (flown <= FLIGHT) {
				soar(ctx, s, FLIGHT - flown + 1);
			} else {
				land(ctx, s);
			}
		}
		if (t % 5 == 0) {
			spark(ctx, 3);
		}
		if (t % 24 == 0) {
			SpellFx.ownSound(ctx.level(), p.position(), "storm_regalia.hum", 0.35F, 1F);
		}
		if (s.goal == null && (t >= DRESS + LAST || s.leaps >= LEAPS)) {
			s.over = t;
			SpellFx.speed(p, NAME, -0.3);
			SpellFx.ownSound(ctx.level(), p.position(), "storm_regalia.end", 0.9F, 1F);
			for (FxModel m : new FxModel[] { s.mantle, s.boots }) {
				if (m != null) {
					m.close(8);
				}
			}
			for (int i = s.leaps; i < LEAPS; i++) {
				if (s.crown[i] != null) {
					s.crown[i].close(8);
				}
			}
		}
	}

	private static void wear(SpellContext ctx, State s, int t) {
		ServerPlayer p = ctx.caster();
		float k = Math.min(1F, t / (float) DRESS);
		k = 1 - (1 - k) * (1 - k);
		float yaw = (float) Math.toRadians(-p.yBodyRot);
		Vec3 feet = p.position();
		if (s.mantle != null) {
			s.mantle.moveTo(feet.add(0, 1.05, 0)).pose(new Matrix4f().rotateY(yaw).scale(k));
		}
		if (s.boots != null) {
			s.boots.moveTo(feet.add(0, 0.12, 0)).pose(new Matrix4f().rotateY(t * 0.3F).scale(1.1F * k));
		}
		double turn = Math.toRadians(p.getYRot());
		for (int i = s.leaps; i < LEAPS; i++) {
			if (s.crown[i] != null) {
				// En éventail derrière la tête : hors de la vue du lanceur.
				Vec3 back = Vec3.directionFromRotation(0, p.getYRot()).scale(-0.5);
				Vec3 at = new Vec3(feet.x + SpellFx.right(p).x * (i - 2) * 0.24 + back.x, feet.y + p.getBbHeight() + 0.34 - 0.07 * (i - 2) * (i - 2) + 0.1, feet.z + SpellFx.right(p).z * (i - 2) * 0.24 + back.z);
				s.crown[i].moveTo(at).pose(new Matrix4f().rotateY((float) -turn).rotateZ((i - 2) * 0.32F).scale(0.75F * k));
			}
		}
	}

	private static void spark(SpellContext ctx, int n) {
		Vec3 at = ctx.caster().position();
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.ZAP, ctx.color(), 0.7F), at.x, at.y + 0.25, at.z, n, 0.35, 0.15, 0.35, 0.05);
	}

	// ---------- Les bonds ----------

	/** Le point le plus loin où le corps tient, en reculant depuis ce qu'on vise. */
	private static Vec3 goal(SpellContext ctx) {
		ServerPlayer p = ctx.caster();
		Vec3 aim = SpellFx.aimPoint(ctx, STATS.range());
		LivingEntity e = SpellFx.firstEntityOnLine(ctx, p.getEyePosition(), aim, 0.6);
		Vec3 feet = e != null ? e.position() : aim.subtract(0, aim.y > p.getEyeY() ? 1 : 0, 0);
		Vec3 way = feet.subtract(p.position());
		double length = Math.min(STATS.range(), way.length());
		if (e != null) {
			length = Math.max(0, length - 1.4); // devant lui, pas dedans
		}
		Vec3 dir = way.normalize();
		AABB body = p.getBoundingBox().deflate(0.02);
		for (double d = length; d >= 1; d -= 0.5) {
			for (double up : new double[] { 0.02, 0.6, 1.1 }) {
				Vec3 step = dir.scale(d).add(0, up, 0);
				if (ctx.level().isLoaded(BlockPos.containing(p.position().add(step))) && ctx.level().noCollision(p, body.move(step)) && clear(ctx, body, step)) {
					return p.position().add(step);
				}
			}
		}
		if (e == null) {
			return null;
		}
		// Collé à la cible : il lui passe derrière, ou frappe sur place s'il n'y a pas la place.
		Vec3 past = way.multiply(1, 0, 1).normalize().scale(way.horizontalDistance() + 1.4).add(0, 0.02, 0);
		return ctx.level().noCollision(p, body.move(past)) && clear(ctx, body, past) ? p.position().add(past) : p.position();
	}

	private static boolean clear(SpellContext ctx, AABB body, Vec3 step) {
		int n = (int) Math.ceil(step.length() / 0.6);
		AABB thin = body.deflate(0.1, 0, 0.1).setMinY(body.minY + 0.5); // une marche ne l'arrête pas
		for (int i = 1; i < n; i++) {
			if (!ctx.level().noCollision(ctx.caster(), thin.move(step.scale(i / (double) n)))) {
				return false;
			}
		}
		return true;
	}

	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		ServerPlayer p = ctx.caster();
		if (s.over >= 0 || t < DRESS || s.leaps >= LEAPS || t - s.leapt < BETWEEN || p.getAttributeValue(Attributes.MOVEMENT_SPEED) <= 0) {
			return;
		}
		Vec3 goal = goal(ctx);
		if (goal == null) {
			SpellFx.sound(ctx.level(), p.position(), "block.fire.extinguish", 0.3F, 1.8F);
			return;
		}
		s.goal = goal;
		s.leapt = t;
		if (s.crown[s.leaps] != null) {
			s.crown[s.leaps].close(5);
		}
		s.leaps++;
		SpellFx.ownSound(ctx.level(), p.position(), "storm_regalia.leap", 1.1F, 0.85F + 0.1F * s.leaps);
		Vec3 at = p.position();
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.ZAP, PALE, 1F), true, true, at.x, at.y + 0.6, at.z, 12, 0.3, 0.5, 0.3, 0.15);
		soar(ctx, s, FLIGHT);
	}

	private static void soar(SpellContext ctx, State s, int left) {
		ServerPlayer p = ctx.caster();
		Vec3 way = s.goal.subtract(p.position());
		double most = STATS.range() / FLIGHT * 1.15; // un client en retard ne le dépasse pas
		Vec3 v = way.scale(1.0 / left);
		SpellFx.motion(p, v.length() > most ? v.normalize().scale(most) : v);
		p.resetFallDistance();
		ServerLevel level = ctx.level();
		Vec3 at = p.position().add(0, 0.9, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.LIGHTNING_SPARK, ctx.color(), 1.1F), true, true, at.x, at.y, at.z, 10, 0.25, 0.5, 0.25, 0.08);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.WIND_STREAK, PALE, 0.9F), true, true, at.x, at.y, at.z, 0, -v.x, -v.y, -v.z, 0.2);
	}

	private static void land(SpellContext ctx, State s) {
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		s.goal = null;
		SpellFx.motion(p, new Vec3(0, 0.05, 0));
		Vec3 at = p.position();
		boolean any = false;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(BLAST), e -> ctx.canAffect(e)
				&& e.getBoundingBox().distanceToSqr(at.add(0, 0.9, 0)) <= BLAST * BLAST && p.hasLineOfSight(e))) {
			SpellFx.again(e, s.struck);
			if (ctx.damage(e, DAMAGE)) {
				any = true;
				Vec3 c = e.getBoundingBox().getCenter();
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.ZAP, PALE, 1F), true, true, c.x, c.y, c.z, 5, 0.2, 0.4, 0.2, 0.1);
			}
		}
		s.row = any ? s.row + 1 : 0;
		if (s.row == 3) {
			s.row = 0;
			Mana.refund(p, REFUND);
			SpellFx.sound(level, at, "block.amethyst_block.chime", 1F, 1.5F);
		}
		for (int i = 0; i < 8; i++) { // l'éclair en étoile
			double a = Math.PI * 2 * i / 8;
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.LIGHTNING_SPARK, i % 2 == 0 ? PALE : ctx.color(), 1.2F), true, true, at.x + Math.cos(a) * 1.7, at.y + 0.15, at.z + Math.sin(a) * 1.7, 6, 0.6 * Math.abs(Math.cos(a)),
				0.05, 0.6 * Math.abs(Math.sin(a)), 0.02);
		}
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), true, true, at.x, at.y + 0.1, at.z, 0, BLAST, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.FLARE, PALE, 1.6F), true, true, at.x, at.y + 0.6, at.z, 1, 0, 0, 0, 0);
		SpellFx.ownSound(level, at, "storm_regalia.land", 1.3F, 0.85F + 0.1F * s.leaps);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		WORN.remove(ctx);
		SpellFx.speed(ctx.caster(), NAME, 0);
	}
}
