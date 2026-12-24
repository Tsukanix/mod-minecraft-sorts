package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.FallGuard;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.summon.Summon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Route des vents (docs/FICHES-SORTS.md, n° 20) — STEER, tier 2, mobilité.
 *
 * <p>La tête de la route avance vers le regard et laisse un ruban : qui marche dessus glisse à {@link #GLIDE} bloc par tick dans le sens
 * du tracé. Sauter garde l'élan. Un ennemi qui la remonte est freiné. {@link #BREAK} dégâts rompent un tronçon. Finie, elle dure
 * {@link #LAST} ticks, puis s'efface du début vers la fin. Aucun bloc.
 */
public class WindRoadSpell extends Spell {
	private static final SpellStats STATS = SpellStats.channel(25, 0.25F, 80, 360, 64);
	static final double DRAW = 0.8;
	static final double TURN = 6;
	static final double STEP = 2;
	static final int MOST = 32;
	static final double HALF = 1.5;
	static final double GLIDE = 1.1;
	static final int LAST = 240;
	static final int FADE = 40;
	static final int SOFT = 40;
	static final float BREAK = 12;
	private static final int SILVER = 0x9FD6E6;
	private static final String NAME = "wind_road";

	private static final List<SpellContext> ROADS = new ArrayList<>();

	public WindRoadSpell() {
		super(Arcanum.id(NAME));
	}

	@Override
	public CastMode mode() {
		return CastMode.STEER;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	@Override
	public boolean combo() {
		return true;
	}

	private static final class Piece {
		Vec3 from;
		Vec3 dir;
		double length;
		FxModel model;
		Summon body;
		boolean gone;
	}

	private static final class State {
		Vec3 head;
		Vec3 dir;
		double drawn;
		int done = -1;
		final List<Piece> pieces = new ArrayList<>();
		/** Dernier tick où cette créature glissait, et jusqu'à quand elle est libre après un saut. */
		final Map<LivingEntity, Integer> riders = new HashMap<>();
		final Map<LivingEntity, Integer> free = new HashMap<>();
		final Map<LivingEntity, Boolean> against = new HashMap<>();
	}

	/** Tronçons encore là (tests). */
	public static int pieces(SpellContext ctx) {
		return ctx.state() instanceof State s ? (int) s.pieces.stream().filter(q -> !q.gone).count() : 0;
	}

	/** Le corps du tronçon {@code i} (tests) ; null s'il n'est plus là. */
	public static Summon piece(SpellContext ctx, int i) {
		State s = ctx.state();
		return s.pieces.get(i).gone ? null : s.pieces.get(i).body;
	}

	// ---------- Tracé ----------

	/** Hauteur du ruban au-dessus du sol. */
	private static final double ABOVE = 0.14;

	private static Vec3 heading(ServerPlayer p) {
		return Vec3.directionFromRotation(Math.clamp(p.getXRot(), -50F, 50F), p.getYRot()); // trop raide, on n'y tiendrait pas
	}

	/** Le tronçon qui part de là ne s'enfonce pas : s'il rencontre le sol, il s'y pose et court dessus. */
	private static Vec3 over(ServerLevel level, ServerPlayer p, Vec3 head, Vec3 dir) {
		Vec3 flat = dir.multiply(1, 0, 1).normalize();
		Vec3 end = head.add(dir.scale(STEP));
		HitResult ground = level.clip(new ClipContext(new Vec3(end.x, head.y + 0.6, end.z), new Vec3(end.x, end.y - ABOVE, end.z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (dir.y >= 0 || ground.getType() == HitResult.Type.MISS) {
			return dir;
		}
		double drop = Math.clamp(ground.getLocation().y + ABOVE - head.y, dir.y * STEP, 0);
		return flat.scale(Math.sqrt(STEP * STEP - drop * drop)).add(0, drop, 0).scale(1 / STEP);
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		ServerPlayer p = ctx.caster();
		s.head = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(0.6)).add(0, ABOVE, 0);
		s.dir = heading(p);
		ROADS.add(ctx);
		SpellFx.ownSound(ctx.level(), s.head, "wind_road.blow", 1.3F, 1F);
		begin(ctx, s);
	}

	private static void begin(SpellContext ctx, State s) {
		Piece q = new Piece();
		q.from = s.head;
		s.dir = over(ctx.level(), ctx.caster(), s.head, s.dir);
		q.dir = s.dir;
		q.model = ctx.fx().model("wind_road", s.head, pose(q, 0.05), 0xFFFFFF, 5F);
		if (q.model != null) {
			q.model.everyTick().interpolation(1);
		}
		q.body = new Summon(Summon.ROAD, ctx.level()).setup(ctx, BREAK, 1, 0, ctx.color(), 0).onBroken(m -> snap(ctx, q));
		q.body.carry(q.from.add(q.dir.scale(STEP / 2)).add(0, -0.2, 0));
		ctx.level().addFreshEntity(q.body);
		s.pieces.add(q);
	}

	private static Matrix4f pose(Piece q, double length) {
		float l = (float) Math.max(0.05, length);
		return new Matrix4f().rotate(ThunderDragonSpell.facing(q.dir)).translate(0, 0, l / 2).scale(1, 1, l / 2); // le modèle fait deux blocs
	}

	private static void snap(SpellContext ctx, Piece q) {
		drop(q, 3);
		Vec3 c = q.from.add(q.dir.scale(1));
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GUST, ctx.color(), 1.2F), true, true, c.x, c.y, c.z, 14, 0.7, 0.2, 0.7, 0.1);
		SpellFx.ownSound(ctx.level(), c, "wind_road.snap", 1.1F, 1F);
	}

	private static void drop(Piece q, int ticks) {
		if (!q.gone) {
			q.gone = true;
			q.body.vanish();
			if (q.model != null) {
				q.model.close(ticks);
			}
		}
	}

	private static void draw(SpellContext ctx, State s) {
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		Piece q = s.pieces.getLast();
		if (q.length >= STEP - 1.0E-6) {
			if (s.pieces.size() >= MOST) {
				finish(ctx, s);
				return;
			}
			begin(ctx, s);
			q = s.pieces.getLast();
		}
		s.dir = FalconShellSpell.toward(s.dir, heading(p), TURN);
		if (q.length == 0) {
			s.dir = over(level, p, s.head, s.dir);
			q.dir = s.dir;
		}
		double step = Math.min(DRAW, STEP - q.length);
		Vec3 to = s.head.add(q.dir.scale(step));
		// Un mur arrête le tracé ; le sol, non : elle court dessus.
		HitResult wall = level.clip(new ClipContext(s.head.add(0, 0.6, 0), to.add(0, 0.6, 0).add(q.dir.scale(0.4)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (wall.getType() != HitResult.Type.MISS || !level.isLoaded(BlockPos.containing(to))) {
			finish(ctx, s);
			return;
		}
		s.head = to;
		q.length += step;
		s.drawn += step;
		if (step < DRAW - 1.0E-6 && s.pieces.size() < MOST) { // la suite du pas part dans le tronçon suivant
			begin(ctx, s);
			Piece next = s.pieces.getLast();
			s.head = s.head.add(next.dir.scale(DRAW - step));
			next.length = DRAW - step;
			s.drawn += DRAW - step;
			if (next.model != null) {
				next.model.pose(pose(next, next.length));
			}
		}
		if (q.model != null) {
			q.model.pose(pose(q, q.length));
		}
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.GUST, 0xFFFFFF, 1.2F), true, true, s.head.x, s.head.y + 0.2, s.head.z, 3, 0.5, 0.2, 0.5, 0.02);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.WIND_STREAK, ctx.color(), 1.1F), true, true, s.head.x, s.head.y + 0.2, s.head.z, 0, s.dir.x, s.dir.y, s.dir.z, 0.6);
		if (s.pieces.size() % 3 == 1 && q.length < DRAW * 1.5) {
			SpellFx.ownSound(level, s.head, "wind_road.flute", 0.9F, (float) Math.clamp(1 + q.dir.y * 0.8, 0.6, 1.6));
		}
	}

	private static void finish(SpellContext ctx, State s) {
		if (s.done < 0) {
			s.done = ctx.activeTicks();
			SpellFx.ownSound(ctx.level(), s.head, "wind_road.cloth", 1F, 1F);
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		finish(ctx, ctx.state());
		ctx.keepAlive();
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		if (s.done < 0) {
			draw(ctx, s);
		}
		int old = s.done < 0 ? -1 : t - s.done;
		for (int i = 0; i < s.pieces.size(); i++) {
			Piece q = s.pieces.get(i);
			if (old >= LAST + FADE * i / s.pieces.size()) {
				drop(q, 6);
			}
			if (!q.gone) {
				q.body.carry(q.from.add(q.dir.scale(STEP / 2)).add(0, -0.2, 0));
			}
		}
		ride(ctx, s, t);
		leaves(ctx, s, t);
		if (old >= LAST + FADE || old >= 0 && s.pieces.stream().allMatch(q -> q.gone)) {
			ctx.end();
		}
	}

	private static void leaves(SpellContext ctx, State s, int t) {
		for (int i = t % 3; i < s.pieces.size(); i += 3) {
			Piece q = s.pieces.get(i);
			if (!q.gone) {
				Vec3 at = q.from.add(q.dir.scale(ctx.level().getRandom().nextDouble() * STEP));
				ctx.level().sendParticles(ArcanumParticles.of(i % 2 == 0 ? ArcanumParticles.WIND_STREAK : ArcanumParticles.PETAL, i % 2 == 0 ? SILVER : 0xBFE8B0, 0.8F), at.x, at.y + 0.25, at.z, 0, q.dir.x, q.dir.y + 0.04, q.dir.z, 0.5);
			}
		}
	}

	// ---------- Glisse ----------

	/** Le tronçon sous ses pieds, et l'écart entre ses pieds et le ruban. */
	private static Piece under(State s, LivingEntity e) {
		Vec3 feet = e.position();
		for (int i = s.pieces.size() - 1; i >= 0; i--) {
			Piece q = s.pieces.get(i);
			if (q.gone || q.length <= 0) {
				continue;
			}
			Vec3 to = feet.subtract(q.from);
			Vec3 flat = q.dir.multiply(1, 0, 1);
			double run = flat.length();
			double along = to.multiply(1, 0, 1).dot(flat.scale(1 / run));
			double side = Math.abs(to.x * flat.z - to.z * flat.x) / run;
			if (along < -0.3 || along > q.length * run + 0.3 || side > HALF + 0.2) {
				continue;
			}
			double off = to.y - along / run * q.dir.y;
			if (off > -0.9 && off < 1.1) {
				return q;
			}
		}
		return null;
	}

	private static double height(Piece q, Vec3 feet) {
		Vec3 flat = q.dir.multiply(1, 0, 1);
		return q.from.y + feet.subtract(q.from).multiply(1, 0, 1).dot(flat) / flat.lengthSqr() * q.dir.y;
	}

	private static void ride(SpellContext ctx, State s, int t) {
		AABB zone = null;
		for (Piece q : s.pieces) {
			if (!q.gone) {
				AABB b = new AABB(q.from, q.from.add(q.dir.scale(STEP))).inflate(2);
				zone = zone == null ? b : zone.minmax(b);
			}
		}
		if (zone != null) {
			for (LivingEntity e : ctx.level().getEntitiesOfClass(LivingEntity.class, zone, e -> e.isAlive() && !e.isSpectator() && !e.isPassenger() && !(e instanceof Summon)
					&& !CombatRules.boss(e))) {
				Piece q = under(s, e);
				if (q == null || s.free.getOrDefault(e, -1) > t) {
					continue;
				}
				glide(ctx, s, q, e, t);
			}
		}
		s.riders.entrySet().removeIf(r -> {
			if (r.getValue() >= t) {
				return false;
			}
			LivingEntity e = r.getKey();
			if (Boolean.TRUE.equals(s.against.remove(e))) {
				SpellFx.speed(e, NAME, 0);
			}
			if (e.isAlive()) {
				FallGuard.protect(e, SOFT);
				e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SOFT, 0, false, false, false));
			}
			return true;
		});
	}

	private static void glide(SpellContext ctx, State s, Piece q, LivingEntity e, int t) {
		s.riders.put(e, t);
		FallGuard.protect(e, 3);
		double lift = height(q, e.position()) + 0.05 - e.getY();
		boolean back = ctx.canAffect(e) && e.getLookAngle().multiply(1, 0, 1).dot(q.dir) < -0.3;
		if (back != Boolean.TRUE.equals(s.against.put(e, back))) {
			SpellFx.speed(e, NAME, back ? -0.5 : 0);
		}
		Vec3 v = e.getDeltaMovement();
		if (back) { // à contre-sens : elle le porte, mais le freine
			if (lift > -0.3 && v.y < 0) {
				SpellFx.motion(e, new Vec3(v.x, Math.clamp(lift, 0, 0.4), v.z));
			}
			return;
		}
		if (e instanceof ServerPlayer p && p.getLastClientInput().jump()) {
			s.free.put(e, t + 12);
			SpellFx.motion(e, q.dir.scale(GLIDE).add(0, 0.5, 0));
			SpellFx.sound(ctx.level(), e.position(), "entity.breeze.jump", 0.7F, 1.3F);
			return;
		}
		Vec3 go = q.dir.scale(GLIDE);
		// Ramené doucement vers le milieu, et à la hauteur du ruban.
		Vec3 flat = q.dir.multiply(1, 0, 1).normalize();
		Vec3 to = e.position().subtract(q.from).multiply(1, 0, 1);
		Vec3 off = to.subtract(flat.scale(to.dot(flat)));
		SpellFx.motion(e, go.add(off.scale(-0.12)).add(0, Math.clamp(lift * 0.6, -0.5, 0.5), 0));
		e.needsSync = true;
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		ROADS.remove(ctx);
		if (ctx.state() instanceof State s) {
			s.pieces.forEach(q -> drop(q, 6));
			s.against.forEach((e, on) -> {
				if (on) {
					SpellFx.speed(e, NAME, 0);
				}
			});
			for (LivingEntity e : s.riders.keySet()) {
				FallGuard.protect(e, SOFT);
				e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SOFT, 0, false, false, false));
			}
		}
	}
}
