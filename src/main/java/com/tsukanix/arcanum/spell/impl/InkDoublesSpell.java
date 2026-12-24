package com.tsukanix.arcanum.spell.impl;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.summon.InkDouble;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Doubles d'encre (docs/FICHES-SORTS.md, n° 11) — SEQUENCE, tier 2, invocation.
 *
 * <p>Le lanceur disparaît {@link #HIDE} ticks, puis deux copies de lui sortent des flaques, courent vers la cible et la frappent
 * {@link #HITS} fois chacune, puis cherchent l'ennemi suivant ; sans ennemi, elles se conduisent comme des joueurs ({@link #idle}). Clic gauche : échange de place avec le double visé, {@link #SWAPS} fois. Un double détruit éclate et
 * aveugle autour de lui.
 */
public class InkDoublesSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(28, 28, 0, 240, 0, 0, 0, 0, 24);
	static final float DAMAGE = 5;
	static final int HIDE = 10;
	static final int LIFE = 170;
	static final int HITS = 2;
	static final int BETWEEN = 20;
	static final int SWAPS = 2;
	static final float HEALTH = 8;
	static final double RUN = 0.36;
	static final double REACH = 1.9;
	static final double WALK = 0.2;
	/** Au repos, ils restent à cette distance du lanceur ; au-delà, ils le rejoignent. */
	private static final double NEAR = 5;
	/** Ils cherchent un nouvel ennemi à cette distance du lanceur. */
	private static final double HUNT = 12;
	/** Ils tournent la tête et le corps de tant de degrés par tick, au plus. */
	private static final float TURN = 18;
	private static final int INK = 0x15121F;

	public InkDoublesSpell() {
		super(Arcanum.id("ink_doubles"));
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

	private static final class Double {
		InkDouble body;
		int hits;
		int ready;
		/** Son côté du lanceur : 1 ou -1. */
		int side;
		/** Au repos : où il va, ou reste, et jusqu'à quand ; vers où il regarde. */
		Vec3 stroll;
		int until;
		float glance;
		boolean following;
	}

	private static final class State {
		final Double[] doubles = new Double[2];
		final FxModel[] pools = new FxModel[2];
		final Vec3[] exits = new Vec3[2];
		final Set<LivingEntity> struck = new HashSet<>();
		LivingEntity target;
		Vec3 toward;
		int hits;
		int swaps;
		/** Déjà frappés : ils passent au suivant. */
		final Set<LivingEntity> done = new HashSet<>();
	}

	/** Doubles encore vivants de ce lancement. */
	public static List<InkDouble> alive(SpellContext ctx) {
		State s = ctx.state();
		return s == null ? List.of() : Arrays.stream(s.doubles).filter(d -> d != null && d.body.isAlive()).map(d -> d.body).toList();
	}

	private static LivingEntity target(SpellContext ctx, Vec3 aim) {
		ServerPlayer p = ctx.caster();
		LivingEntity e = SpellFx.firstEntityOnLine(ctx, p.getEyePosition(), aim, 0.8);
		if (e != null) {
			return e;
		}
		double best = 8 * 8; // sinon, l'ennemi le plus proche du point visé
		for (LivingEntity near : ctx.level().getEntitiesOfClass(LivingEntity.class, new AABB(aim, aim).inflate(8), n -> SpellFx.hostile(ctx, n))) {
			double d = near.distanceToSqr(aim);
			if (d < best && p.hasLineOfSight(near)) {
				best = d;
				e = near;
			}
		}
		return e;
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
		ServerPlayer p = ctx.caster();
		s.toward = SpellFx.aimPoint(ctx, STATS.range());
		s.target = target(ctx, s.toward);
		p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, HIDE, 0, false, false, false));
		splash(ctx, p.position(), 1.4F);
		for (int i = 0; i < 2; i++) {
			s.exits[i] = beside(ctx, i == 0 ? -1 : 1);
			s.pools[i] = ctx.fx().model("ink_pool", s.exits[i].add(0, 0.05, 0), new Matrix4f().scale(0.05F, 1, 0.05F), 0xFFFFFF, 3F);
			if (s.pools[i] != null) {
				s.pools[i].interpolation(8).pose(new Matrix4f().rotateY(i * 2F).scale(0.7F, 1, 0.7F));
			}
		}
		SpellFx.ownSound(ctx.level(), p.position(), "ink_doubles.drop", 1F, 1F);
	}

	/** À trois blocs de côté, moins loin s'il y a un mur ; au sol. */
	private static Vec3 beside(SpellContext ctx, int side) {
		ServerPlayer p = ctx.caster();
		for (double d = 3; d > 0; d -= 0.5) {
			Vec3 at = p.position().add(SpellFx.right(p).multiply(1, 0, 1).normalize().scale(side * d));
			AABB body = p.getBoundingBox().move(at.subtract(p.position())).move(0, 0.1, 0);
			if (ctx.level().noCollision(p, body) && ctx.level().noCollision(p, p.getBoundingBox().move(0, 0.1, 0).expandTowards(at.subtract(p.position())))) {
				return SpellFx.ground(ctx.level(), at.add(0, 0.1, 0), 0, 3);
			}
		}
		return p.position();
	}

	private static void splash(SpellContext ctx, Vec3 at, float size) {
		ServerLevel level = ctx.level();
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, INK, 1.3F * size), true, true, at.x, at.y + 0.9, at.z, 14, 0.35 * size, 0.6, 0.35 * size, 0.05);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), size), true, true, at.x, at.y + 0.9, at.z, 10, 0.4 * size, 0.6, 0.4 * size, 0.08);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		if (t == HIDE) {
			for (int i = 0; i < 2; i++) {
				rise(ctx, s, i);
			}
		}
		if (t < HIDE) {
			return;
		}
		if (s.target != null && !ctx.canAffect(s.target)) {
			s.target = null;
		}
		if (t % 5 == 0 && (s.target == null || Arrays.stream(s.doubles).allMatch(d -> !d.body.isAlive() || d.hits >= HITS))) {
			next(ctx, s);
		}
		boolean any = false;
		for (Double d : s.doubles) {
			if (d.body.isAlive()) {
				any = true;
				think(ctx, s, d, t);
				if (t % 3 == 0) { // des gouttes tombent : c'est ce qui les trahit
					Vec3 at = d.body.position();
					ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, INK, 0.5F), at.x, at.y + 0.9, at.z, 2, 0.25, 0.5, 0.25, 0);
					ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 0.5F), at.x, at.y + 0.3, at.z, 1, 0.2, 0.3, 0.2, 0.01);
				}
			}
		}
		if (t == HIDE + 12) {
			for (FxModel m : s.pools) {
				if (m != null) {
					m.close(10);
				}
			}
		}
		if (t >= LIFE || !any) {
			ctx.end();
		}
	}

	private static void rise(SpellContext ctx, State s, int i) {
		ServerPlayer p = ctx.caster();
		Double d = new Double();
		d.side = i == 0 ? 1 : -1;
		d.ready = HIDE + 6 + i * BETWEEN / 2;
		d.body = new InkDouble(ctx, HEALTH);
		d.body.onBroken(() -> burst(ctx, d.body));
		d.body.snapTo(s.exits[i].x, s.exits[i].y, s.exits[i].z, p.getYRot(), p.getXRot());
		d.body.setYHeadRot(p.getYRot());
		d.body.setYBodyRot(p.getYRot());
		ctx.level().addFreshEntity(d.body);
		s.doubles[i] = d;
		splash(ctx, s.exits[i], 1);
	}

	private static void think(SpellContext ctx, State s, Double d, int t) {
		LivingEntity e = s.target;
		Vec3 me = d.body.position();
		Vec3 goal;
		Vec3 eyes;
		if (e != null && d.hits < HITS) {
			goal = e.position();
			eyes = e.getEyePosition();
			double gap = goal.subtract(me).horizontalDistance() - e.getBbWidth() / 2;
			if (gap <= REACH && Math.abs(goal.y - me.y) < 2.5) {
				if (t >= d.ready) {
					blow(ctx, s, d, e, t);
				}
				if (gap < 1) {
					goal = me;
				}
			}
		} else {
			idle(ctx, d, t);
			return;
		}
		Vec3 way = goal.subtract(me).multiply(1, 0, 1);
		d.body.step(way.length() > 0.2 ? way.normalize().scale(Math.min(RUN, way.length())) : Vec3.ZERO);
		Vec3 look = eyes.subtract(d.body.getEyePosition());
		face(d, (float) Math.toDegrees(Math.atan2(-look.x, look.z)), (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())), 60);
	}

	/** Le prochain ennemi, près du lanceur, que les doubles n'ont pas encore frappé. */
	private static void next(SpellContext ctx, State s) {
		if (s.target != null) {
			s.done.add(s.target);
		}
		ServerPlayer p = ctx.caster();
		LivingEntity best = null;
		for (LivingEntity e : ctx.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(HUNT), e -> SpellFx.hostile(ctx, e) && !s.done.contains(e) && p.hasLineOfSight(e))) {
			if (best == null || e.distanceToSqr(p) < best.distanceToSqr(p)) {
				best = e;
			}
		}
		s.target = best;
		if (best != null) {
			s.hits = 0;
			for (Double d : s.doubles) {
				d.hits = 0;
			}
		}
	}

	/** Sans ennemi, il se comporte comme un joueur : il marche à côté du lanceur, court et saute avec lui, s'arrête, regarde autour. */
	private static void idle(SpellContext ctx, Double d, int t) {
		ServerPlayer p = ctx.caster();
		var random = ctx.level().getRandom();
		Vec3 me = d.body.position();
		Vec3 gap = p.position().subtract(me).multiply(1, 0, 1);
		Vec3 moved = p.getKnownMovement().multiply(1, 0, 1);
		boolean walking = moved.lengthSqr() > 0.003;
		if (gap.length() > NEAR || walking) {
			d.following = true;
		} else if (d.following && gap.length() < NEAR - 1.5) {
			d.following = false;
			d.stroll = null;
			d.until = t + 10 + random.nextInt(25); // il s'arrête un instant, comme on le ferait
			d.glance = d.body.getYRot() + (random.nextFloat() - 0.5F) * 80;
		}
		Vec3 way = Vec3.ZERO;
		double speed = WALK;
		if (d.following) {
			Vec3 front = walking ? moved.normalize() : Vec3.directionFromRotation(0, p.getYRot());
			Vec3 right = new Vec3(-front.z, 0, front.x);
			way = p.position().add(right.scale(2.3 * d.side)).subtract(front.scale(d.side > 0 ? 0.4 : 1.4)).subtract(me).multiply(1, 0, 1);
			speed = p.isSprinting() || way.length() > NEAR ? RUN : Math.max(WALK, Math.min(RUN, moved.length() * 1.1));
		} else {
			if (t >= d.until) {
				d.until = t + 25 + random.nextInt(35);
				if (d.stroll == null && random.nextInt(3) > 0) { // quelques pas, de son côté
					double a = Math.toRadians(p.getYRot()) + (d.side > 0 ? Math.PI : 0) + (random.nextDouble() - 0.5) * 2;
					d.stroll = p.position().add(Math.cos(a) * (2 + random.nextDouble() * 2), 0, Math.sin(a) * (2 + random.nextDouble() * 2));
				} else {
					d.stroll = null;
					d.glance = p.getYRot() + (random.nextFloat() - 0.5F) * 200;
				}
			}
			if (d.stroll != null) {
				way = d.stroll.subtract(me).multiply(1, 0, 1);
				speed = WALK * 0.7;
			}
		}
		boolean goes = way.length() > 0.3;
		if (p.getKnownMovement().y > 0.2 && !p.onGround() && d.body.onGround() && gap.length() < NEAR && random.nextInt(4) == 0) {
			d.body.jump(); // un peu après le lanceur, jamais pile en même temps
		}
		d.body.step(goes ? way.normalize().scale(Math.min(speed, way.length())) : Vec3.ZERO);
		float yaw = goes ? (float) Math.toDegrees(Math.atan2(-way.x, way.z)) : d.glance;
		face(d, yaw, goes ? 4 : 10 * (float) Math.sin(t * 0.07 + d.side), TURN);
	}

	/** Tourne vers cet angle, de {@code most} degrés au plus. */
	private static void face(Double d, float yaw, float pitch, float most) {
		float turned = approach(d.body.getYRot(), yaw, most);
		d.body.setYRot(turned);
		d.body.setYHeadRot(turned);
		d.body.setXRot(approach(d.body.getXRot(), pitch, most));
	}

	/** Pas Mth.approachDegrees : il lève une erreur quand il ne reste que 0 et -0 entre les deux angles. */
	private static float approach(float from, float to, float most) {
		return from + Math.clamp(Mth.wrapDegrees(to - from), -most, most);
	}

	private static void blow(SpellContext ctx, State s, Double d, LivingEntity e, int t) {
		d.ready = t + BETWEEN;
		d.hits++;
		d.body.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		SpellFx.again(e, s.struck);
		boolean hurt = ctx.damage(e, DAMAGE);
		Vec3 at = e.getBoundingBox().getCenter();
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, ctx.color(), 1.2F), true, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, INK, 0.8F), true, true, at.x, at.y, at.z, 6, 0.2, 0.3, 0.2, 0.08);
		SpellFx.ownSound(ctx.level(), at, "ink_doubles.hit", 0.9F, 0.9F + 0.2F * ctx.level().getRandom().nextFloat());
		if (hurt && ++s.hits == 2 * HITS) {
			Combat.mark(e, Mark.MARKED);
		}
	}

	private static void burst(SpellContext ctx, InkDouble body) {
		Vec3 at = body.position();
		splash(ctx, at, 1.8F);
		SpellFx.ownSound(ctx.level(), at, "ink_doubles.burst", 1.1F, 1F);
		for (LivingEntity e : ctx.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(2.5), e -> SpellFx.hostile(ctx, e) && e.distanceToSqr(at) <= 4 + e.getBbWidth())) {
			e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20, 0, false, false), ctx.caster());
		}
	}

	/** Échange de place avec le double le plus près du regard. */
	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		ServerPlayer p = ctx.caster();
		InkDouble best = null;
		double least = Math.toRadians(70);
		for (InkDouble b : alive(ctx)) {
			double off = Math.acos(Math.clamp(b.getEyePosition().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()), -1, 1));
			if (off < least) {
				least = off;
				best = b;
			}
		}
		if (best == null) {
			return;
		}
		if (s.swaps >= SWAPS) {
			p.sendSystemMessage(Component.translatable("message.arcanum.ink_doubles.spent"), true);
			return;
		}
		s.swaps++;
		Vec3 mine = p.position();
		Vec3 its = best.position();
		float yaw = p.getYRot();
		float pitch = p.getXRot();
		if (s.target != null) { // il arrive tourné vers sa cible
			Vec3 to = s.target.getEyePosition().subtract(its.add(0, p.getEyeHeight(), 0));
			yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
			pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
		}
		splash(ctx, mine, 1);
		splash(ctx, its, 1);
		best.teleportTo(mine.x, mine.y, mine.z);
		p.resetFallDistance();
		p.teleportTo(ctx.level(), its.x, its.y, its.z, Set.of(), yaw, pitch, true);
		SpellFx.ownSound(ctx.level(), its, "ink_doubles.swap", 1F, 1F);
		SpellFx.ownSound(ctx.level(), mine, "ink_doubles.swap", 0.8F, 0.85F);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s == null) {
			return;
		}
		for (InkDouble b : alive(ctx)) {
			splash(ctx, b.position(), 1);
			b.vanish();
		}
	}
}
