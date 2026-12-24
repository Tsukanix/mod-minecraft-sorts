package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Moulin à runes (docs/FICHES-SORTS.md, n° 9) — CHANNEL, tier 2, attaque.
 *
 * <p>Six tubes tournent devant l'épaule droite. Après {@link #SPIN} ticks, un trait tous les {@link #EACH} ticks jusqu'à
 * {@link #SHOTS}, de moins en moins précis. La brûlure ne vient qu'au {@link #BURN_AT}e trait reçu. Aucun bloc cassé.
 */
public class RuneMillSpell extends Spell {
	private static final SpellStats STATS = SpellStats.channel(10, 0.4F, 80, 160, 40);
	static final int SPIN = 20;
	static final int EACH = 2;
	static final int SHOTS = 30;
	static final float DAMAGE = 0.8F;
	static final double SPEED = 5;
	static final int BURN_AT = 8;
	static final double SLOW = -0.4;
	/** Les tubes ralentissent encore après la fin. */
	private static final int COAST = 14;
	private static final int PALE = 0xFFD9A0;

	public RuneMillSpell() {
		super(Arcanum.id("rune_mill"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHANNEL;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Shot {
		Vec3 at;
		Vec3 dir;
		double left = STATS.range();
		FxModel bolt;
		/** Où son dessin en est : il part du bâton, pas des yeux. */
		Vec3 seen;
	}

	private static final class State {
		final List<Shot> shots = new ArrayList<>();
		final Map<LivingEntity, Integer> hits = new HashMap<>();
		final Set<LivingEntity> struck = new HashSet<>();
		FxModel mill;
		float turn;
		float speed;
		int fired;
		int over = -1;
	}

	/** Traits tirés par le sort en cours de ce contexte (tests). */
	public static int fired(SpellContext ctx) {
		return ctx.<State>state().fired;
	}

	@Override
	public boolean marks(SpellContext ctx, LivingEntity target) {
		State s = ctx.state();
		return s == null || s.hits.getOrDefault(target, 0) + 1 >= BURN_AT;
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		s.mill = ctx.fx().model("rune_mill", muzzle(ctx.caster(), 0), new Matrix4f().scale(0.05F), 0xFFFFFF, 3F);
		if (s.mill != null) {
			s.mill.everyTick().interpolation(1);
		}
		SpellFx.speed(ctx.caster(), "rune_mill", SLOW);
		SpellFx.ownSound(ctx.level(), ctx.caster().position(), "rune_mill.spin", 0.9F, 1F);
	}

	private static Vec3 muzzle(ServerPlayer p, double ahead) {
		return SpellFx.hand(p, 0.75 + ahead, 0.62, 0.30);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerPlayer p = ctx.caster();
		int held = ctx.heldTicks();
		int t = ctx.activeTicks();
		if (ctx.isHeld() && held > SPIN && (held - SPIN) % EACH == 0 && s.fired < SHOTS) {
			fire(ctx, s);
		}
		fly(ctx, s);
		s.speed = ctx.isHeld() ? Math.min(0.62F, 0.05F + held * 0.0285F) : s.speed * 0.86F;
		s.turn += s.speed;
		float grown = Math.min(1F, t / 6F) * (s.over < 0 ? 1 : 1 - 0.5F * Math.min(1F, (t - s.over) / (float) COAST));
		if (s.mill != null) {
			float kick = ctx.isHeld() && held > SPIN && held % 4 < 2 ? -0.05F : 0;
			s.mill.moveTo(muzzle(p, kick)).pose(new Matrix4f().rotate(ThunderDragonSpell.facing(p.getLookAngle())).rotateZ(s.turn).scale(0.32F * grown));
		}
		if (s.over >= 0) {
			Vec3 at = muzzle(p, 0.2);
			if (s.fired >= SHOTS) {
				ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, 0xE8E2DA, 0.9F), at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.04);
			}
			if (t - s.over >= COAST && s.shots.isEmpty()) {
				ctx.end();
			}
		}
	}

	private static void fire(SpellContext ctx, State s) {
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		var random = level.getRandom();
		double wide = Math.toRadians(SpellFx.lerp(s.fired / (float) SHOTS, 1.0, 3.0));
		double r = Math.tan(wide) * random.nextDouble();
		double a = random.nextDouble() * Math.PI * 2;
		Vec3 look = p.getLookAngle();
		Vec3 dir = look.add(SpellFx.right(p).scale(r * Math.cos(a))).add(SpellFx.up(p).scale(r * Math.sin(a))).normalize();
		Shot shot = new Shot();
		shot.at = p.getEyePosition(); // il part des yeux : ce qu'on vise est ce qu'on touche
		shot.dir = dir;
		shot.seen = muzzle(p, 0.6);
		shot.bolt = ctx.fx().model("mill_bolt", shot.seen, bolt(dir, 1), 0xFFFFFF, 5F);
		if (shot.bolt != null) {
			shot.bolt.everyTick().interpolation(0);
		}
		s.shots.add(shot);
		s.fired++;
		Vec3 m = muzzle(p, 0.55);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.FLARE, ctx.color(), 0.6F), m.x, m.y, m.z, 1, 0, 0, 0, 0);
		if (s.fired % 2 == 0) { // une douille de lumière tombe
			Vec3 out = SpellFx.right(p).scale(0.12);
			Vec3 side = muzzle(p, -0.25);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, PALE, 0.7F), side.x, side.y, side.z, 0, out.x, 0.06, out.z, 1);
		}
		SpellFx.ownSound(level, m, "rune_mill.shot", 0.7F, 0.94F + 0.12F * random.nextFloat());
		if (s.fired % 5 == 0 && p.onGround()) {
			SpellFx.push(p, look.multiply(-0.07, 0, -0.07));
		}
	}

	private static void fly(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		for (Shot shot : List.copyOf(s.shots)) {
			Vec3 from = shot.at;
			double speed = SPEED * SlowHourSpell.rate(ctx, from);
			Vec3 to = from.add(shot.dir.scale(Math.min(speed, shot.left)));
			HitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster()));
			boolean stop = wall.getType() != HitResult.Type.MISS;
			if (stop) {
				to = wall.getLocation();
			}
			LivingEntity e = SpellFx.firstTouched(ctx, from, to, 0.25);
			if (e != null) {
				stop = true;
				to = from.add(shot.dir.scale(Math.max(0.1, e.getBoundingBox().getCenter().subtract(from).dot(shot.dir))));
				SpellFx.again(e, s.struck);
				if (ctx.damage(e, DAMAGE)) {
					s.hits.merge(e, 1, Integer::sum);
				}
			}
			if (shot.bolt != null) {
				Vec3 way = to.subtract(shot.seen); // étiré sur tout le chemin de ce tick : à cette vitesse, un point ne se verrait pas
				if (way.length() > 0.1) {
					shot.bolt.moveTo(shot.seen.lerp(to, 0.5)).pose(bolt(way.normalize(), way.length())).snap();
				}
				shot.seen = to;
			}
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, PALE, 0.7F), true, true, to.x, to.y, to.z, 1, 0, 0, 0, 0);
			if (stop) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, ctx.color(), 0.8F), true, true, to.x, to.y, to.z, 4, 0.05, 0.05, 0.05, 0.12);
			}
			shot.at = to;
			shot.left -= speed;
			if (stop || shot.left <= 0) {
				s.shots.remove(shot);
				if (shot.bolt != null) {
					shot.bolt.close(2);
				}
			}
		}
	}

	/** Un trait de lumière de cette longueur, la pointe vers l'avant (le modèle fait trois blocs). */
	private static Matrix4f bolt(Vec3 dir, double length) {
		return new Matrix4f().rotate(ThunderDragonSpell.facing(dir)).scale(0.8F, 0.8F, (float) length / 3);
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		s.over = ctx.activeTicks();
		ctx.keepAlive();
		SpellFx.speed(ctx.caster(), "rune_mill", 0);
		SpellFx.ownSound(ctx.level(), ctx.caster().position(), s.fired >= SHOTS ? "rune_mill.steam" : "rune_mill.stop", 0.9F, 1F);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		SpellFx.speed(ctx.caster(), "rune_mill", 0);
	}
}
