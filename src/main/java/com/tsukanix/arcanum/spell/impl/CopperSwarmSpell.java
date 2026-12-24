package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.summon.Summon;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Essaim de cuivre (docs/FICHES-SORTS.md, n° 17) — SEQUENCE, tier 3, invocation.
 *
 * <p>Huit insectes tournent autour du lanceur. Chacun sert une fois : il se jette seul sur un projectile qui arrive, ou il part piquer
 * la cible visée (clic gauche : deux ; Q : tous, un toutes les {@link #GAP} ticks). Chacun a {@link #HEALTH} PV.
 */
public class CopperSwarmSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(42, 42, 0, 360, 0, 0, 0, 0, 36);
	static final float DAMAGE = 4;
	static final int COUNT = 8;
	static final int OUT = 16;
	static final int LIFE = 256;
	static final int GAP = 3;
	static final float HEALTH = 2;
	static final double ORBIT = 2.2;
	static final double GUARD = 4;
	static final double SPEED = 1.3;
	static final double TURN = 12;
	/** Tirs de nos sorts qu'un insecte arrête : un trait par insecte, jamais une zone ni un tier 4. */
	private static final Set<String> SHOTS = Set.of("ember", "scarlet_shot", "steel_fan", "rune_mill");
	private static final int PATINA = 0x5FB8A0;

	private static final List<SpellContext> SWARMS = new ArrayList<>();

	public CopperSwarmSpell() {
		super(Arcanum.id("copper_swarm"));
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

	private static final class Bee {
		int i;
		Vec3 at;
		Vec3 dir;
		FxModel model;
		Summon body;
		LivingEntity prey;
		int flying;
		boolean gone;
	}

	private static final class State {
		final List<Bee> bees = new ArrayList<>();
		final Set<LivingEntity> struck = new HashSet<>();
		/** Départs prévus par Q : la cible, et le prochain tick. */
		LivingEntity all;
		int next;
		int sent;
	}

	/** Insectes encore là (tests). */
	public static int left(SpellContext ctx) {
		return ctx.state() instanceof State s ? (int) s.bees.stream().filter(b -> !b.gone).count() : 0;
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
		SWARMS.add(ctx);
		SpellFx.ownSound(ctx.level(), ctx.caster().position(), "copper_swarm.hive", 1.1F, 1F);
	}

	private static Vec3 place(SpellContext ctx, Bee b, int t) {
		double a = t * 0.13 + Math.PI * 2 * b.i / COUNT;
		double grown = Math.min(1, (t - 1 - b.i * (OUT - 6) / (double) COUNT) / 6);
		Vec3 mid = ctx.caster().position().add(0, 1.15 + 0.35 * Math.sin(t * 0.21 + b.i * 2.4), 0);
		return mid.add(Math.cos(a) * ORBIT * Math.max(0.1, grown), 0, Math.sin(a) * ORBIT * Math.max(0.1, grown));
	}

	private static void hatch(SpellContext ctx, State s, int t) {
		Bee b = new Bee();
		b.i = s.bees.size();
		b.at = place(ctx, b, t);
		b.dir = ctx.caster().getLookAngle();
		b.model = ctx.fx().model("copper_bee", b.at, pose(b, 0.2F), 0xFFFFFF, 5F);
		if (b.model != null) {
			b.model.everyTick().interpolation(1);
		}
		b.body = new Summon(Summon.BEE, ctx.level()).setup(ctx, HEALTH, 1, 0, ctx.color(), 0).onBroken(m -> fall(ctx, b));
		b.body.carry(b.at.add(0, -0.25, 0));
		ctx.level().addFreshEntity(b.body);
		s.bees.add(b);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, ctx.color(), 1F), b.at.x, b.at.y, b.at.z, 3, 0.1, 0.1, 0.1, 0.05);
	}

	private static Matrix4f pose(Bee b, float size) {
		return new Matrix4f().rotate(ThunderDragonSpell.facing(b.dir)).scale(size);
	}

	/** Il s'éteint : une étincelle, le bourdonnement baisse. */
	private static void fall(SpellContext ctx, Bee b) {
		if (b.gone) {
			return;
		}
		b.gone = true;
		b.body.vanish();
		if (b.model != null) {
			b.model.close(3);
		}
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.DRILL_SPARK, ctx.color(), 0.8F), true, true, b.at.x, b.at.y, b.at.z, 7, 0.1, 0.1, 0.1, 0.25);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		int t = ctx.activeTicks();
		while (s.bees.size() < COUNT && t >= 1 + s.bees.size() * (OUT - 6) / COUNT) {
			hatch(ctx, s, t);
		}
		if (s.all != null && t >= s.next) {
			s.next = t + GAP;
			if (!send(ctx, s, s.all)) {
				s.all = null;
			}
		}
		int home = 0;
		boolean any = false;
		for (Bee b : s.bees) {
			if (b.gone) {
				continue;
			}
			any = true;
			if (b.prey == null) {
				home++;
				Vec3 to = place(ctx, b, t);
				Vec3 way = to.subtract(b.at);
				if (way.lengthSqr() > 1.0E-4) {
					b.dir = way.normalize();
				}
				b.at = way.length() > 3 ? to : b.at.add(way.scale(0.7));
			} else {
				hunt(ctx, s, b);
			}
			if (!b.gone) {
				b.body.carry(b.at.add(0, -0.25, 0));
				if (b.model != null) {
					b.model.moveTo(b.at).pose(pose(b, 0.5F)).swap(t % 2 == 0 ? "copper_bee" : "copper_bee_up");
				}
			}
		}
		if (t >= OUT && home > 0) {
			guard(ctx, s);
		}
		if (home > 0 && t % 12 == 0) {
			SpellFx.ownSound(level, ctx.caster().position(), "copper_swarm.hum", 0.18F + 0.05F * home, 0.75F + 0.05F * home);
		}
		if (t >= LIFE) {
			for (Bee b : s.bees) {
				fall(ctx, b);
			}
			any = false;
		}
		if (!any && s.bees.size() == COUNT) {
			ctx.end();
		}
	}

	// ---------- Piquer ----------

	private static LivingEntity aimed(SpellContext ctx) {
		LivingEntity e = SpellFx.firstEntityOnLine(ctx, ctx.caster().getEyePosition(), SpellFx.aimPoint(ctx, STATS.range()), 1.2);
		if (e == null) {
			ctx.caster().sendSystemMessage(Component.translatable("message.arcanum.copper_swarm.no_target"), true);
		}
		return e;
	}

	private static boolean send(SpellContext ctx, State s, LivingEntity prey) {
		for (Bee b : s.bees) {
			if (!b.gone && b.prey == null) {
				b.prey = prey;
				b.dir = toward(b, prey).normalize();
				b.dir = b.dir.add(0, 0.35, 0).normalize();
				s.sent++;
				SpellFx.ownSound(ctx.level(), b.at, "copper_swarm.go", 0.8F, 0.9F + 0.05F * b.i);
				return true;
			}
		}
		return false;
	}

	private static Vec3 toward(Bee b, LivingEntity prey) {
		return prey.getBoundingBox().getCenter().subtract(b.at);
	}

	private static void hunt(SpellContext ctx, State s, Bee b) {
		if (!ctx.canAffect(b.prey) || ++b.flying > 60) {
			fall(ctx, b);
			return;
		}
		ServerLevel level = ctx.level();
		// Il vire de plus en plus serré : il ne tourne jamais en rond autour de sa cible.
		b.dir = FalconShellSpell.toward(b.dir, toward(b, b.prey).normalize(), TURN + Math.max(0, b.flying - 6) * 4);
		Vec3 to = b.at.add(b.dir.scale(Math.min(SPEED, Math.max(0.4, toward(b, b.prey).length()))));
		HitResult wall = level.clip(new ClipContext(b.at, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster()));
		if (wall.getType() != HitResult.Type.MISS) {
			b.at = wall.getLocation();
			fall(ctx, b);
			return;
		}
		LivingEntity e = SpellFx.firstTouched(ctx, b.at, to, 0.3);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, b.flying % 2 == 0 ? ctx.color() : PATINA, 0.8F), true, true, b.at.x, b.at.y, b.at.z, 1, 0, 0, 0, 0);
		b.at = to;
		if (e != null) {
			SpellFx.again(e, s.struck);
			ctx.damage(e, DAMAGE);
			SpellFx.ownSound(level, to, "copper_swarm.sting", 0.9F, 0.9F + 0.2F * level.getRandom().nextFloat());
			fall(ctx, b);
		}
	}

	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		LivingEntity e = aimed(ctx);
		if (e != null) {
			send(ctx, s, e);
			send(ctx, s, e);
		}
	}

	@Override
	public void onAbility(SpellContext ctx) {
		State s = ctx.state();
		LivingEntity e = aimed(ctx);
		if (e != null && s.all == null) {
			s.all = e;
			s.next = ctx.activeTicks() + 1;
		}
	}

	// ---------- Intercepter ----------

	private static Bee nearest(State s, Vec3 to) {
		Bee best = null;
		for (Bee b : s.bees) {
			if (!b.gone && b.prey == null && (best == null || b.at.distanceToSqr(to) < best.at.distanceToSqr(to))) {
				best = b;
			}
		}
		return best;
	}

	private static void guard(SpellContext ctx, State s) {
		ServerPlayer p = ctx.caster();
		Vec3 c = p.getBoundingBox().getCenter();
		for (Projectile shot : ctx.level().getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(GUARD + 4))) {
			Vec3 v = shot.getDeltaMovement();
			Vec3 to = c.subtract(shot.position());
			if (!shot.isAlive() || shot.getOwner() == p || shot.getOwner() != null && LifeThreadSpell.friendly(p, shot.getOwner()) || v.lengthSqr() < 0.02 || v.dot(to) <= 0) {
				continue;
			}
			// Assez près maintenant, ou au prochain pas ; et vraiment vers nous.
			double off = to.subtract(v.normalize().scale(to.dot(v.normalize()))).length();
			if (off > 2 || to.length() - v.length() > GUARD) {
				continue;
			}
			Bee b = nearest(s, shot.position());
			if (b == null) {
				return;
			}
			block(ctx, b, shot.position());
			shot.discard();
		}
	}

	private static void block(SpellContext ctx, Bee b, Vec3 at) {
		b.at = at;
		if (b.model != null) {
			b.model.moveTo(at);
		}
		SpellFx.ownSound(ctx.level(), at, "copper_swarm.block", 1F, 1F);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.DRILL_SPARK, 0xFFF1D6, 1F), true, true, at.x, at.y, at.z, 12, 0.1, 0.1, 0.1, 0.3);
		fall(ctx, b);
	}

	/** Un trait de sort va toucher ce joueur : un insecte s'y jette (appelé par {@link SpellContext#damage}). */
	public static boolean covers(SpellContext shot, LivingEntity target) {
		if (SWARMS.isEmpty() || !SHOTS.contains(shot.spell().id().getPath())) {
			return false;
		}
		for (SpellContext ctx : SWARMS) {
			if (ctx.caster() == target && ctx.activeTicks() >= OUT) {
				State s = ctx.state();
				Vec3 way = shot.caster().getEyePosition().subtract(target.getEyePosition()).normalize();
				Bee b = nearest(s, target.getEyePosition().add(way));
				if (b != null) {
					block(ctx, b, target.getEyePosition().add(way.scale(1.2)));
					return true;
				}
			}
		}
		return false;
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		SWARMS.remove(ctx);
		if (ctx.state() instanceof State s) {
			for (Bee b : s.bees) {
				b.gone = true;
				b.body.vanish();
			}
			SpellFx.ownSound(ctx.level(), ctx.caster().position(), "copper_swarm.end", 0.7F, 1F);
		}
	}
}
