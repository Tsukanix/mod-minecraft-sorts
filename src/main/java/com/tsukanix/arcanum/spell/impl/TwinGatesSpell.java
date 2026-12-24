package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.summon.Summon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Deux-Portes (docs/FICHES-SORTS.md, n° 13) — SEQUENCE, tier 2, mobilité.
 *
 * <p>Une première porte s'ouvre devant le lanceur ; il a {@link #CHOICE} ticks pour poser l'autre d'un clic gauche, sur le sol, un
 * mur ou un plafond. Pendant {@link #OPEN_TICKS} ticks, entrer dans l'une fait sortir par l'autre : l'élan est gardé et tourné. Tout
 * le monde passe, ennemis et projectiles compris. {@link #BREAK} dégâts sur une porte ferment les deux. Aucun tronçon chargé.
 */
public class TwinGatesSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(30, 30, 0, 300, 0, 0, 0, 0, 48);
	static final int CHOICE = 100;
	static final int OPEN_TICKS = 200;
	static final int AGAIN = 10;
	static final float BREAK = 10;
	static final float REFUND = 15;
	static final double RADIUS = 1.5;
	private static final int GOLD = 0xFFD98A;
	private static final int BLUE = 0x6FA8FF;

	private static final List<SpellContext> PAIRS = new ArrayList<>();

	public TwinGatesSpell() {
		super(Arcanum.id("twin_gates"));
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

	/** Une porte. {@code n} : le côté d'où l'on sort. Debout ({@code two}), on y entre des deux côtés. */
	private static final class Gate {
		Vec3 at;
		Vec3 n;
		boolean two;
		int color;
		FxModel ring;
		FxModel night;
		Summon body;
		int born;

		boolean upright() {
			return Math.abs(n.y) < 0.5;
		}
	}

	private static final class State {
		Gate first;
		Gate second;
		int opened;
		float wounds;
		/** Qui vient de passer : le tick où il pourra repasser, et la porte dont il doit d'abord s'éloigner. */
		final Map<Entity, Integer> wait = new HashMap<>();
		final Map<Entity, Gate> left = new HashMap<>();
	}

	/** Paires posées, ouvertes ou non (tests). */
	public static int count() {
		return PAIRS.size();
	}

	// ---------- Pose ----------

	private static boolean free(SpellContext ctx, Vec3 feet) {
		return ctx.level().noCollision(ctx.caster(), new AABB(feet.x - 0.3, feet.y + 0.05, feet.z - 0.3, feet.x + 0.3, feet.y + 1.85, feet.z + 0.3));
	}

	@Override
	public void onPress(SpellContext ctx) {
		ServerPlayer p = ctx.caster();
		Vec3 ahead = Vec3.directionFromRotation(0, p.getYRot());
		Vec3 feet = null;
		for (double d = 2; d >= 1.2 && feet == null; d -= 0.4) {
			Vec3 at = SpellFx.ground(ctx.level(), p.position().add(ahead.scale(d)).add(0, 0.1, 0), 1, 3);
			feet = free(ctx, at) ? at : null;
		}
		if (feet == null) {
			p.sendSystemMessage(Component.translatable("message.arcanum.twin_gates.no_room"), true);
			ctx.cancel();
			return;
		}
		if (!ctx.spendMana(STATS.manaMin())) {
			ctx.cancel();
			return;
		}
		Combat.launched(ctx);
		State s = new State();
		ctx.setState(s);
		ctx.letGo();
		ctx.useControls();
		PAIRS.add(ctx);
		s.first = gate(ctx, s, feet.add(0, RADIUS, 0), ahead.scale(-1), true, GOLD);
		SpellFx.ownSound(ctx.level(), feet, "twin_gates.first", 1F, 1F);
		p.sendSystemMessage(Component.translatable("message.arcanum.twin_gates.second"), true);
	}

	private static Gate gate(SpellContext ctx, State s, Vec3 at, Vec3 n, boolean two, int color) {
		Gate g = new Gate();
		g.at = at;
		g.n = n;
		g.two = two;
		g.color = color;
		g.born = ctx.activeTicks();
		g.ring = ctx.fx().model(color == GOLD ? "gate_gold" : "gate_blue", at, pose(g, 0, 0.05F), 0xFFFFFF, 5F);
		g.night = ctx.fx().model("gate_night", at, pose(g, 0, 0.05F), 0xFFFFFF, 5F);
		g.body = new Summon(Summon.GATE, ctx.level()).setup(ctx, BREAK, 1, 0, color, 0).onWounded(d -> wound(ctx, s, d)).onBroken(m -> wound(ctx, s, BREAK));
		g.body.carry(at.add(0, -Summon.GATE.getHeight() / 2, 0));
		ctx.level().addFreshEntity(g.body);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, color, 1.2F), true, true, at.x, at.y, at.z, 24, 0.6, 0.6, 0.6, 0.18);
		return g;
	}

	private static Matrix4f pose(Gate g, float turn, float scale) {
		return new Matrix4f().rotate(ThunderDragonSpell.facing(g.n)).rotateZ(turn).scale(scale);
	}

	private static void wound(SpellContext ctx, State s, float damage) {
		s.wounds += damage;
		if (s.wounds >= BREAK) {
			SpellFx.sound(ctx.level(), s.first.at, "block.glass.break", 1.2F, 0.7F);
			ctx.end();
		}
	}

	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		if (s.second != null) {
			return;
		}
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		if (ctx.aimHit(STATS.range()) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && level.isLoaded(hit.getBlockPos())) {
			Direction face = hit.getDirection();
			Vec3 at = hit.getLocation();
			Vec3 n = new Vec3(face.step());
			Vec3 center = null;
			if (face == Direction.UP) {
				Vec3 back = p.position().subtract(at).multiply(1, 0, 1);
				n = back.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, p.getYRot()).scale(-1) : back.normalize();
				center = free(ctx, at) ? at.add(0, RADIUS, 0) : null;
			} else if (face == Direction.DOWN) {
				center = free(ctx, at.add(0, -1.95, 0)) ? at.add(0, -0.08, 0) : null;
			} else {
				Vec3 out = at.add(n.scale(0.4));
				HitResult floor = level.clip(new ClipContext(out, out.add(0, -RADIUS, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
				double y = floor.getType() == HitResult.Type.MISS ? at.y : floor.getLocation().y + RADIUS;
				center = free(ctx, new Vec3(out.x, y - 1, out.z)) || free(ctx, new Vec3(out.x, y - RADIUS, out.z)) ? new Vec3(at.x, y, at.z).add(n.scale(0.08)) : null;
			}
			if (center != null && center.distanceTo(s.first.at) > 2 * RADIUS) {
				s.second = gate(ctx, s, center, n, face == Direction.UP, BLUE);
				s.opened = ctx.activeTicks();
				SpellFx.ownSound(level, center, "twin_gates.second", 1.2F, 1F);
				SpellFx.ownSound(level, s.first.at, "twin_gates.second", 0.9F, 1F);
				return;
			}
		}
		p.sendSystemMessage(Component.translatable("message.arcanum.twin_gates.no_place"), true);
	}

	// ---------- Vie ----------

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		show(ctx, s, s.first, t);
		if (s.second == null) {
			if (t > CHOICE) {
				Mana.refund(ctx.caster(), REFUND);
				ctx.end();
			}
			return;
		}
		show(ctx, s, s.second, t);
		if (t - s.opened >= OPEN_TICKS) {
			ctx.end();
			return;
		}
		s.left.entrySet().removeIf(e -> !e.getKey().isAlive() || !touches(e.getValue(), e.getKey(), 0.25));
		s.wait.values().removeIf(until -> until <= t);
		watch(ctx, s, s.first, s.second, t);
		watch(ctx, s, s.second, s.first, t);
	}

	private static void show(SpellContext ctx, State s, Gate g, int t) {
		g.body.carry(g.at.add(0, -Summon.GATE.getHeight() / 2, 0));
		float grown = Math.min(1F, (t - g.born) / 8F);
		grown = 1 - (1 - grown) * (1 - grown);
		if (t % 2 == 0) {
			if (g.ring != null) {
				g.ring.pose(pose(g, t * 0.025F, Math.max(0.05F, grown)));
			}
			if (g.night != null) { // la nuit ne s'ouvre qu'avec les deux portes
				float k = s.second == null ? 0.05F : Math.clamp((t - s.opened) / 8F, 0.05F, 1F);
				g.night.pose(pose(g, -t * 0.008F, k * grown));
			}
		}
		if (t % 3 == 0) {
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, g.color, 0.9F), g.at.x, g.at.y, g.at.z, 2, 0.8, 0.8, 0.8, 0.01);
		}
	}

	// ---------- Passage ----------

	/** Écart de {@code at} au plan de la porte ; NaN s'il est à côté de l'anneau. */
	private static double depth(Gate g, Vec3 at) {
		Vec3 to = at.subtract(g.at);
		double d = to.dot(g.n);
		return to.subtract(g.n.scale(d)).length() <= RADIUS - 0.1 ? d : java.lang.Double.NaN;
	}

	/** Moitié de l'épaisseur du corps, dans le sens de la porte. */
	private static double half(Gate g, Entity e) {
		return g.upright() ? e.getBbWidth() / 2 : e.getBbHeight() / 2;
	}

	private static boolean touches(Gate g, Entity e, double margin) {
		double d = depth(g, e.getBoundingBox().getCenter());
		return Math.abs(d) <= (e instanceof Projectile ? 0 : half(g, e)) + margin;
	}

	private static void watch(SpellContext ctx, State s, Gate in, Gate out, int t) {
		for (Entity e : ctx.level().getEntities((Entity) null, new AABB(in.at, in.at).inflate(5),
				e -> e.isAlive() && !e.isSpectator() && !e.isPassenger() && !(e instanceof Summon) && (e instanceof Projectile || e instanceof LivingEntity l && !CombatRules.boss(l)))) {
			if (s.wait.containsKey(e) || s.left.containsKey(e)) {
				continue;
			}
			Vec3 v = e.getKnownMovement();
			boolean shot = e instanceof Projectile;
			boolean enters = !shot && touches(in, e, 0.12);
			if (!enters) { // trop rapide pour s'y arrêter : le prochain pas traverse-t-il l'anneau ?
				Vec3 c = e.getBoundingBox().getCenter();
				double before = c.subtract(in.at).dot(in.n);
				double after = before + v.dot(in.n);
				double way = before - after;
				double reach = shot ? 0 : half(in, e);
				if (Math.abs(way) > 1.0E-4) {
					double k = (before - Math.copySign(reach, before)) / way;
					enters = k >= 0 && k <= 1 && !java.lang.Double.isNaN(depth(in, c.add(v.scale(k))));
				}
			}
			if (enters && (in.two || e.getBoundingBox().getCenter().subtract(in.at).dot(in.n) > -0.2)) {
				pass(ctx, s, in, out, e, v, t);
			}
		}
	}

	/** Tourne un vecteur qui entre selon {@code from} pour qu'il sorte selon {@code to}. */
	private static Vec3 turn(Vec3 v, Vec3 from, Vec3 to) {
		if (Math.abs(from.y) < 0.5 && Math.abs(to.y) < 0.5) {
			return v.yRot((float) (Math.atan2(to.x, to.z) - Math.atan2(from.x, from.z)));
		}
		Vector3f r = new Quaternionf().rotationTo(from.toVector3f(), to.toVector3f()).transform(v.toVector3f());
		return new Vec3(r.x, r.y, r.z);
	}

	private static void pass(SpellContext ctx, State s, Gate in, Gate out, Entity e, Vec3 v, int t) {
		ServerLevel level = ctx.level();
		Vec3 into = in.two && e.getBoundingBox().getCenter().subtract(in.at).dot(in.n) < 0 ? in.n : in.n.scale(-1);
		if (e instanceof Projectile && v.dot(into) < 0) {
			into = into.scale(-1);
		}
		Vec3 speed = turn(v, into, out.n);
		double along = speed.dot(out.n);
		if (along < 0.25) {
			speed = speed.add(out.n.scale(0.25 - along)); // on en sort toujours
		}
		Vec3 feet = arrival(level, in, out, e);
		if (feet == null) {
			s.wait.put(e, t + AGAIN);
			return;
		}
		s.wait.put(e, t + AGAIN);
		s.left.put(e, out);
		whoosh(level, in);
		e.resetFallDistance();
		if (e instanceof ServerPlayer p) {
			float yaw = p.getYRot();
			if (in.upright() && out.upright()) {
				yaw += (float) Math.toDegrees(Math.atan2(into.x, into.z) - Math.atan2(out.n.x, out.n.z));
			}
			p.teleportTo(level, feet.x, feet.y, feet.z, Set.of(), yaw, p.getXRot(), true);
		} else {
			e.teleportTo(feet.x, feet.y, feet.z);
			if (e instanceof Projectile) {
				e.setYRot((float) Math.toDegrees(Math.atan2(speed.x, speed.z)));
				e.setXRot((float) Math.toDegrees(Math.atan2(speed.y, speed.horizontalDistance())));
			}
			e.needsSync = true;
		}
		SpellFx.motion(e, speed);
		whoosh(level, out);
	}

	/** Où il arrive ; null s'il n'y a pas la place. */
	private static Vec3 arrival(ServerLevel level, Gate in, Gate out, Entity e) {
		if (e instanceof Projectile) {
			return out.at.add(out.n.scale(0.4));
		}
		double ahead = half(out, e) + 0.3;
		double[] ups;
		if (!out.upright()) {
			ups = new double[] { -ahead - e.getBbHeight() / 2 };
		} else {
			double kept = in.upright() ? Math.clamp(e.getY() - (in.at.y - RADIUS), 0, 1) : 0;
			ups = new double[] { kept - RADIUS + 0.02, 0.02 - RADIUS, 0.6 - RADIUS, 0.1 - e.getBbHeight() / 2 };
		}
		for (double more = 0; more <= 0.6; more += 0.3) {
			for (double up : ups) {
				Vec3 feet = out.at.add(out.upright() ? out.n.scale(ahead + more) : Vec3.ZERO).add(0, up, 0);
				if (level.isLoaded(BlockPos.containing(feet)) && level.noCollision(e, e.getBoundingBox().move(feet.subtract(e.position())))) {
					return feet;
				}
			}
		}
		return null;
	}

	private static void whoosh(ServerLevel level, Gate g) {
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.MOTE_OUT, g.color, 1.2F), true, true, g.at.x, g.at.y, g.at.z, 14, 0.6, 0.6, 0.6, 0.15);
		SpellFx.ownSound(level, g.at, "twin_gates.pass", 0.9F, g.color == GOLD ? 1F : 1.2F);
	}

	/**
	 * Pour un projectile sans créature (Obus-faucon) : s'il traverse une porte ouverte entre ces deux points, sa nouvelle place et
	 * sa nouvelle direction ; sinon null.
	 */
	static Vec3[] through(ServerLevel level, Vec3 from, Vec3 to) {
		for (SpellContext ctx : PAIRS) {
			State s = ctx.state();
			if (ctx.level() != level || s.second == null) {
				continue;
			}
			for (Gate in : new Gate[] { s.first, s.second }) {
				Gate out = in == s.first ? s.second : s.first;
				double a = from.subtract(in.at).dot(in.n);
				double b = to.subtract(in.at).dot(in.n);
				if (a * b < 0 && (in.two || a > 0) && !java.lang.Double.isNaN(depth(in, from.lerp(to, a / (a - b))))) {
					whoosh(level, in);
					whoosh(level, out);
					return new Vec3[] { out.at.add(out.n.scale(0.4)), turn(to.subtract(from).normalize(), a > 0 ? in.n.scale(-1) : in.n, out.n) };
				}
			}
		}
		return null;
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		PAIRS.remove(ctx);
		State s = ctx.state();
		if (s == null) {
			return;
		}
		for (Gate g : new Gate[] { s.first, s.second }) {
			if (g != null) {
				g.body.vanish();
				ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, g.color, 1F), true, true, g.at.x, g.at.y, g.at.z, 16, 0.7, 0.7, 0.7, 0.1);
			}
		}
		SpellFx.ownSound(ctx.level(), s.first.at, "twin_gates.close", 0.8F, 1F);
	}
}
