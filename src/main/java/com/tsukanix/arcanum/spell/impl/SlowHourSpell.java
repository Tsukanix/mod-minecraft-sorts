package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.FallGuard;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.summon.Summon;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Heure lente (docs/FICHES-SORTS.md, n° 18) — PRIMED, tier 3, contrôle.
 *
 * <p>Une sphère fixe de {@link #RADIUS} blocs pendant {@link #LAST} ticks. Les ennemis y sont ralentis de {@link #ENTER} dès l'entrée, puis
 * de plus en plus, jusqu'à l'arrêt complet après {@link #STILL} ticks ; ni saut ni ruée ({@link #forbids}). Sortir de la zone libère. Leurs
 * projectiles vont au quart de leur vitesse, leurs charges montent deux fois moins vite. Un boss est seulement ralenti. Le camp du
 * lanceur n'est pas touché. Une chute y est sans danger. Aucun dégât.
 */
public class SlowHourSpell extends Spell {
	private static final SpellStats STATS = SpellStats.primed(48, 20, 440, 0);
	static final double RADIUS = 48;
	static final int LAST = 120;
	static final int FADE = 10;
	/** Ralentissement à l'entrée. */
	static final double ENTER = 0.4;
	/** Ticks passés dans la zone avant l'arrêt complet. */
	static final int STILL = 80;
	/** Au plus, pour qui ne peut pas être arrêté (protégé après un autre contrôle). */
	private static final double GUARDED = 0.7;
	/** Les créatures sont recherchées tous les tant de ticks : la zone est grande. */
	private static final int LOOK = 5;
	/** Sorts de ruée, impossibles dans la zone. */
	private static final Set<String> DASHES = Set.of("afterimage", "thunder_dragon", "runic_grapple");
	private static final Identifier NO_JUMP = Arcanum.id("slow_hour_jump");
	static final double SHOT = 0.25;
	private static final int ECHO = 0x9FC3FF;
	private static final String NAME = "slow_hour";

	private static final List<SpellContext> OPEN = new ArrayList<>();

	public SlowHourSpell() {
		super(Arcanum.id(NAME));
	}

	@Override
	public CastMode mode() {
		return CastMode.PRIMED;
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
		Vec3 at;
		int start = -1;
		FxModel dial;
		FxModel minute;
		FxModel hour;
		double turn;
		/** Ennemis pris, et le tick de leur entrée. */
		final Map<LivingEntity, Integer> slow = new HashMap<>();
		/** Ceux qui sont tout à fait arrêtés. */
		final Set<LivingEntity> still = new HashSet<>();
		/** Projectiles ralentis, et leur vitesse d'avant. */
		final Map<Projectile, Double> shots = new HashMap<>();
	}

	/** Zones ouvertes (tests). */
	public static int open() {
		return OPEN.size();
	}

	private static boolean over(SpellContext ctx) {
		State s = ctx.state();
		return s.start < 0 || ctx.activeTicks() - s.start > LAST;
	}

	/** Vitesse d'un trait de sort à cet endroit : 1, ou {@link #SHOT} dans l'Heure lente d'un adversaire. */
	static double rate(SpellContext shot, Vec3 at) {
		for (SpellContext ctx : OPEN) {
			State s = ctx.state();
			if (ctx.level() == shot.level() && !over(ctx) && s.at.distanceToSqr(at) <= RADIUS * RADIUS && ctx.canAffect(shot.caster())) {
				return SHOT;
			}
		}
		return 1;
	}

	/** Ce joueur charge-t-il son sort au ralenti ? (appelé par SpellCaster) */
	public static boolean drags(ServerPlayer p) {
		for (SpellContext ctx : OPEN) {
			State s = ctx.state();
			if (!over(ctx) && s.slow.containsKey(p)) {
				return true;
			}
		}
		return false;
	}

	/** Pas de sort de ruée dans l'Heure lente d'un adversaire. */
	public static boolean forbids(ServerPlayer p, Spell spell) {
		if (!DASHES.contains(spell.id().getPath()) || !drags(p)) {
			return false;
		}
		p.sendSystemMessage(Component.translatable("message.arcanum.slow_hour"), true);
		return true;
	}

	// ---------- Incantation ----------

	private static Vec3 center(SpellContext ctx) {
		return SpellFx.ground(ctx.level(), ctx.caster().position().add(0, 0.1, 0), 0, 6);
	}

	private static Matrix4f hand(double turn, float length) {
		return new Matrix4f().rotateY((float) -turn).scale(length, 1, length);
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		s.at = center(ctx);
		s.dial = ctx.fx().model("hour_dial", s.at.add(0, 0.07, 0), new Matrix4f().scale(1, 1, 1), 0xFFFFFF, 6F);
		s.minute = ctx.fx().model("hour_hand", s.at.add(0, 0.12, 0), hand(0, 0.3F), 0xFFFFFF, 6F);
		if (s.minute != null) {
			s.minute.everyTick().interpolation(1);
		}
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		int t = ctx.activeTicks();
		if (s.start < 0) {
			float k = ctx.charge();
			s.at = center(ctx);
			s.turn = k * Math.PI * 2; // l'aiguille fait un tour
			if (s.dial != null) {
				float r = (float) (RADIUS * (0.15 + 0.85 * k) * 2 / 3); // le modèle fait trois blocs
				s.dial.moveTo(s.at.add(0, 0.07, 0)).pose(new Matrix4f().scale(r, 1, r));
			}
			if (s.minute != null) {
				float r = (float) (RADIUS * (0.15 + 0.85 * k) * 2 / 3);
				s.minute.moveTo(s.at.add(0, 0.12, 0)).pose(hand(s.turn, r));
			}
			if (t % 5 == 1) {
				SpellFx.ownSound(level, s.at, "slow_hour.tick", 1F, 1.3F - 0.3F * k);
			}
			edge(ctx, s, 24);
			return;
		}
		int u = t - s.start;
		if (u <= LAST) {
			hold(ctx, s, u);
			return;
		}
		if (u == LAST + 1) {
			release(ctx, s);
			SpellFx.ownSound(level, s.at, "slow_hour.spring", 1.4F, 1F);
			for (FxModel m : new FxModel[] { s.dial, s.minute, s.hour }) {
				if (m != null) {
					m.close(FADE);
				}
			}
		}
		if (u >= LAST + FADE) {
			ctx.end();
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		s.start = ctx.activeTicks();
		OPEN.add(ctx);
		ctx.keepAlive();
		s.hour = ctx.fx().model("hour_short", s.at.add(0, 0.17, 0), hand(1, (float) (RADIUS * 2 / 3)), 0xFFFFFF, 6F);
		SpellFx.ownSound(ctx.level(), s.at, "slow_hour.stop", 1.6F, 1F);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), true, true, s.at.x, s.at.y + 0.15, s.at.z, 0, RADIUS, 0, 0, 1);
	}

	/** Le bord de la sphère, au sol (il suit le relief). */
	private static void edge(SpellContext ctx, State s, int n) {
		for (int i = 0; i < n; i++) {
			double a = ctx.level().getRandom().nextDouble() * Math.PI * 2;
			Vec3 on = SpellFx.ground(ctx.level(), s.at.add(RADIUS * Math.cos(a), 0, RADIUS * Math.sin(a)), 8, 8);
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, ctx.color(), 1.6F), true, true, on.x, on.y + 0.4, on.z, 1, 0, 0.3, 0, 0);
		}
	}

	// ---------- La zone ----------

	private static boolean in(State s, Entity e) {
		return e.getBoundingBox().getCenter().distanceToSqr(s.at) <= RADIUS * RADIUS;
	}

	private static void hold(SpellContext ctx, State s, int u) {
		ServerLevel level = ctx.level();
		if (u % LOOK == 1) {
			look(ctx, s, u);
		}
		for (LivingEntity e : s.still) { // tenus à chaque tick, comme l'exige Control
			if (Control.hold(e, ctx)) {
				e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
			}
		}
		Set<Entity> seen = new HashSet<>();
		for (Projectile shot : level.getEntitiesOfClass(Projectile.class, new AABB(s.at, s.at).inflate(RADIUS), e -> e.isAlive() && in(s, e) && hostile(ctx, e))) {
			seen.add(shot);
			Vec3 v = shot.getDeltaMovement();
			if (v.lengthSqr() < 1.0E-4) {
				continue;
			}
			double full = s.shots.computeIfAbsent(shot, k -> v.length());
			shot.setDeltaMovement(v.normalize().scale(full * SHOT));
			shot.needsSync = true;
			if (s.shots.size() < 24 || u % 4 == 0) {
				Vec3 at = shot.position();
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, ECHO, 1F), at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0);
			}
		}
		for (Projectile shot : List.copyOf(s.shots.keySet())) {
			if (!seen.contains(shot)) {
				restore(shot, s.shots.remove(shot));
			}
		}
		// Les aiguilles ralentissent avec le temps qui reste, la poussière flotte.
		s.turn += 0.05 * (1 - 0.8 * u / LAST);
		if (s.minute != null) {
			s.minute.pose(hand(s.turn, (float) (RADIUS * 2 / 3)));
		}
		if (s.hour != null && u % 2 == 0) {
			s.hour.pose(hand(1 + s.turn / 12, (float) (RADIUS * 2 / 3)));
		}
		if (u % (8 + u / 10) == 0) {
			SpellFx.ownSound(level, s.at, "slow_hour.tick", 0.9F, 1F - 0.35F * u / LAST);
		}
		edge(ctx, s, 24);
		for (int i = 0; i < 12; i++) {
			var r = level.getRandom();
			double a = r.nextDouble() * Math.PI * 2;
			double q = RADIUS * Math.sqrt(r.nextDouble());
			double y = r.nextDouble() * Math.min(8, Math.sqrt(RADIUS * RADIUS - q * q) * 0.6);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, i == 0 ? ECHO : ctx.color(), 0.8F), s.at.x + q * Math.cos(a), s.at.y + 0.3 + y, s.at.z + q * Math.sin(a), 1, 0, 0, 0, 0);
		}
	}

	/** Qui est dans la zone, et à quel point le temps l'a pris. */
	private static void look(SpellContext ctx, State s, int u) {
		Set<LivingEntity> seen = new HashSet<>();
		for (LivingEntity l : ctx.level().getEntitiesOfClass(LivingEntity.class, new AABB(s.at, s.at).inflate(RADIUS), e -> e.isAlive() && !e.isSpectator() && in(s, e))) {
			if (l instanceof Summon) {
				continue;
			}
			FallGuard.protect(l, LOOK + 2);
			if (!ctx.canAffect(l)) {
				continue;
			}
			seen.add(l);
			int since = u - s.slow.computeIfAbsent(l, e -> u);
			double part = Math.min(1, ENTER + (1 - ENTER) * since / STILL);
			if (CombatRules.boss(l)) {
				part = ENTER;
			} else if (part >= 1) {
				if (Control.hold(l, ctx)) {
					s.still.add(l);
				} else {
					s.still.remove(l);
					part = GUARDED;
				}
			}
			SpellFx.speed(l, NAME, -part);
			jump(l, false);
			l.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 12, 0, false, false, false));
		}
		for (LivingEntity e : List.copyOf(s.slow.keySet())) {
			if (!seen.contains(e)) {
				free(ctx, s, e);
			}
		}
	}

	private static void jump(LivingEntity e, boolean free) {
		var jump = e.getAttribute(Attributes.JUMP_STRENGTH);
		if (jump == null) {
			return;
		}
		if (free) {
			jump.removeModifier(NO_JUMP);
		} else {
			jump.addOrUpdateTransientModifier(new AttributeModifier(NO_JUMP, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static void free(SpellContext ctx, State s, LivingEntity e) {
		s.slow.remove(e);
		SpellFx.speed(e, NAME, 0);
		jump(e, true);
		if (s.still.remove(e)) {
			Control.free(e, ctx);
		}
	}

	private static boolean hostile(SpellContext ctx, Projectile shot) {
		Entity owner = shot.getOwner();
		return owner != ctx.caster() && (owner == null || !LifeThreadSpell.friendly(ctx.caster(), owner));
	}

	private static void restore(Projectile shot, double full) {
		Vec3 v = shot.getDeltaMovement();
		if (shot.isAlive() && v.lengthSqr() > 1.0E-6) {
			shot.setDeltaMovement(v.normalize().scale(full));
			shot.needsSync = true;
		}
	}

	private static void release(SpellContext ctx, State s) {
		List.copyOf(s.slow.keySet()).forEach(e -> free(ctx, s, e));
		s.shots.forEach(SlowHourSpell::restore);
		s.shots.clear();
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		OPEN.remove(ctx);
		if (ctx.state() instanceof State s) {
			release(ctx, s);
		}
	}
}
