package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.spell.SpellTiers;
import com.tsukanix.arcanum.summon.Summon;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Cloche du serment (docs/FICHES-SORTS.md, n° 21) — PRIMED, tier 3, défense.
 *
 * <p>Une cloche tombe : le lanceur et ses alliés à {@link #RADIUS} blocs sont à l'abri de tout ce qui vient du dehors, et rien n'en
 * sort. Elle retient {@link #ROOM} points ({@link #ROOM_ARENA} au Colisée). Pleine, ou après {@link #LAST} ticks, elle se lève et rend une onde selon
 * ce qu'elle a reçu ; on peut la sauter.
 */
public class OathBellSpell extends Spell {
	private static final SpellStats STATS = SpellStats.primed(46, 14, 420, 0);
	static final float DAMAGE = 30;
	static final double RADIUS = 5;
	static final double WAVE = 12;
	static final double WAVE_SPEED = 0.8;
	static final int LAST = 80;
	static final float ROOM = 150;
	static final float ROOM_ARENA = 40;
	/** Part de l'onde quand la cloche n'a rien reçu : 5 % au lieu de 45. */
	static final float LEAST = 1 / 9F;
	private static final int OATH = 0xFFE9B0;
	private static final int RED = 0xFF5A3C;

	private static final List<SpellContext> BELLS = new ArrayList<>();
	/** Le coup en cours est retenu en entier. */
	private static boolean stopped;

	public OathBellSpell() {
		super(Arcanum.id("oath_bell"));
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
		int risen = -1;
		float room;
		float full;
		int rung = -10;
		int notes;
		FxModel shade;
		FxModel bell;
		FxModel ring;
		double wave;
		final Set<LivingEntity> hit = new HashSet<>();
		final Map<Projectile, Boolean> inside = new HashMap<>();
	}

	/** Ce que la cloche de ce lancement a retenu (tests). */
	public static float held(SpellContext ctx) {
		return ctx.state() instanceof State s ? s.full : 0;
	}

	/** Cloches posées (tests). */
	public static int down() {
		return BELLS.size();
	}

	private static boolean in(State s, Vec3 at) {
		return at.subtract(s.at).horizontalDistance() <= RADIUS && at.y > s.at.y - 1.5 && at.y < s.at.y + 7;
	}

	private static boolean sheltered(SpellContext ctx, Entity e) {
		return e == ctx.caster() || LifeThreadSpell.friendly(ctx.caster(), e);
	}

	// ---------- Ce qu'elle retient ----------

	/** Un coup avant Minecraft : ce qui en reste ; {@link #takeStopped} dit s'il est retenu en entier. */
	public static float take(LivingEntity target, DamageSource source, float damage) {
		stopped = false;
		if (BELLS.isEmpty() || damage <= 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return damage;
		}
		for (SpellContext ctx : BELLS) {
			State s = ctx.state();
			if (s.risen >= 0 || target.level() != ctx.level() || !in(s, target.position()) || !sheltered(ctx, target)) {
				continue;
			}
			Entity by = source.getEntity();
			Vec3 from = by != null ? by.position() : source.getSourcePosition();
			if (from == null || in(s, from)) {
				continue; // la faim, le feu qu'on porte déjà, ou quelqu'un entré dessous
			}
			float left = s.room - s.full;
			SpellContext shot = Combat.casting();
			s.full = Math.min(s.room, s.full + damage);
			ring(ctx, s, target.position().lerp(from, Math.min(1, RADIUS / Math.max(0.1, from.distanceTo(s.at)))));
			if (damage > left && shot != null && SpellTiers.of(shot.spell()) >= 4) {
				return damage - left; // un sort ultime la perce
			}
			stopped = true;
			return 0;
		}
		return damage;
	}

	/** La cloche vient-elle d'arrêter ce coup ? Lire remet la réponse à faux. */
	public static boolean takeStopped() {
		boolean b = stopped;
		stopped = false;
		return b;
	}

	/** Un sort lancé de dessous la cloche ne touche rien dehors (appelé par {@link SpellContext#damage}). */
	public static boolean seals(SpellContext shot, LivingEntity target) {
		for (SpellContext ctx : BELLS) {
			State s = ctx.state();
			if (s.risen < 0 && shot != ctx && shot.level() == ctx.level() && sheltered(ctx, shot.caster()) && in(s, shot.caster().position()) && !in(s, target.position())) {
				return true;
			}
		}
		return false;
	}

	private static void ring(SpellContext ctx, State s, Vec3 at) {
		int t = ctx.activeTicks();
		if (t - s.rung < 3) {
			return;
		}
		s.rung = t;
		s.notes++;
		SpellFx.ownSound(ctx.level(), s.at.add(0, 3, 0), "oath_bell.note", 1.3F, 0.7F + 0.9F * s.full / s.room);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, s.full > s.room / 2 ? RED : OATH, 1.1F), true, true, at.x, at.y + 1.2, at.z, 12, 0.2, 0.4, 0.2, 0.15);
	}

	// ---------- Déroulé ----------

	private static Vec3 center(SpellContext ctx) {
		return SpellFx.ground(ctx.level(), ctx.caster().position().add(0, 0.1, 0), 0, 6);
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		s.at = center(ctx);
		s.shade = ctx.fx().model("bell_shade", s.at.add(0, 0.06, 0), new Matrix4f().scale(0.2F, 1, 0.2F), 0xFFFFFF, 5F);
		s.bell = ctx.fx().model("oath_bell", s.at.add(0, 14, 0), new Matrix4f().scale(3.3F), 0xFFFFFF, 6F);
		if (s.bell != null) {
			s.bell.everyTick().interpolation(1);
		}
		SpellFx.ownSound(ctx.level(), s.at, "oath_bell.shadow", 1F, 1F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		if (s.start < 0) {
			float k = ctx.charge();
			s.at = center(ctx);
			if (s.shade != null) {
				float r = (float) (RADIUS * 2 / 3 * k);
				s.shade.moveTo(s.at.add(0, 0.06, 0)).pose(new Matrix4f().scale(r, 1, r));
			}
			if (s.bell != null) {
				s.bell.moveTo(s.at.add(0, 14 * (1 - k * k * k), 0));
			}
			return;
		}
		if (s.risen < 0) {
			guard(ctx, s, t);
			if (s.full >= s.room || t - s.start >= LAST) {
				rise(ctx, s, t);
			}
			return;
		}
		int u = t - s.risen;
		if (s.bell != null && u <= 8) {
			s.bell.moveTo(s.at.add(0, u * 0.9, 0));
			if (u == 8) {
				s.bell.close(6);
			}
		}
		wave(ctx, s);
		if (s.wave >= WAVE && u > 14) {
			ctx.end();
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		s.start = ctx.activeTicks();
		s.room = Colosseum.fights(ctx.caster()) ? ROOM_ARENA : ROOM;
		ctx.keepAlive();
		BELLS.add(ctx);
		ServerLevel level = ctx.level();
		if (s.bell != null) {
			s.bell.moveTo(s.at);
		}
		SpellFx.ownSound(level, s.at, "oath_bell.fall", 2F, 1F);
		ScreenFx.shake(level, s.at, 18, 0.5F, 10);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, 0xC9B48A, 1.8F), true, true, s.at.x, s.at.y + 0.2, s.at.z, 34, RADIUS * 0.6, 0.1, RADIUS * 0.6, 0.06);
		for (LivingEntity e : around(ctx, s, RADIUS + 0.5)) {
			out(s, e, 1);
		}
	}

	private static List<LivingEntity> around(SpellContext ctx, State s, double r) {
		return ctx.level().getEntitiesOfClass(LivingEntity.class, new AABB(s.at, s.at).inflate(r, 0, r).expandTowards(0, 6, 0).expandTowards(0, -1, 0),
			e -> !(e instanceof Summon) && ctx.canAffect(e) && !sheltered(ctx, e) && e.position().subtract(s.at).horizontalDistance() <= r);
	}

	private static void out(State s, LivingEntity e, double force) {
		if (CombatRules.boss(e)) {
			return;
		}
		Vec3 way = e.position().subtract(s.at).multiply(1, 0, 1);
		way = way.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : way.normalize();
		SpellFx.motion(e, way.scale(force).add(0, 0.3 * force, 0));
	}

	private static void guard(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		float k = s.full / s.room;
		if (t % 2 == 0) {
			for (LivingEntity e : around(ctx, s, RADIUS)) {
				out(s, e, 0.55);
			}
		}
		// Aucun tir ne sort.
		for (Projectile shot : level.getEntitiesOfClass(Projectile.class, new AABB(s.at, s.at).inflate(RADIUS + 3, 7, RADIUS + 3), p -> p.isAlive() && p.getOwner() != null && sheltered(ctx, p.getOwner()))) {
			boolean now = in(s, shot.position().add(shot.getDeltaMovement()));
			if (in(s, shot.position())) {
				s.inside.put(shot, true);
			}
			if (!now && s.inside.containsKey(shot)) {
				Vec3 at = shot.position();
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, OATH, 1F), true, true, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.1);
				SpellFx.ownSound(level, at, "oath_bell.note", 0.6F, 1.7F);
				s.inside.remove(shot);
				shot.discard();
			}
		}
		if (s.bell != null) {
			float sway = t - s.rung < 10 ? 0.02F * (float) Math.sin((t - s.rung) * 1.6) * (10 - t + s.rung) / 10F : 0;
			s.bell.swap(k < 0.25F ? "oath_bell" : k < 0.6F ? "oath_bell_warm" : "oath_bell_red").pose(new Matrix4f().rotateY(t * 0.006F).rotateZ(sway).scale(3.3F));
		}
		if (t % 4 == 0) {
			double a = level.getRandom().nextDouble() * Math.PI * 2;
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, k > 0.5F ? RED : ctx.color(), 1F), s.at.x + RADIUS * Math.cos(a), s.at.y + 0.3, s.at.z + RADIUS * Math.sin(a), 3, 0.3, 0.5, 0.3, 0.02);
		}
	}

	// ---------- L'onde ----------

	private static void rise(SpellContext ctx, State s, int t) {
		s.risen = t;
		float k = s.full / s.room;
		s.ring = ctx.fx().model("bell_wave", s.at.add(0, 0.5, 0), new Matrix4f().scale(0.3F, 1, 0.3F), 0xFFFFFF, 6F);
		if (s.ring != null) {
			s.ring.everyTick().interpolation(1);
		}
		if (s.shade != null) {
			s.shade.close(6);
		}
		SpellFx.ownSound(ctx.level(), s.at.add(0, 2, 0), "oath_bell.chord", 1.4F + k, 1F);
		ScreenFx.shake(ctx.level(), s.at, 20, 0.3F + 0.5F * k, 12);
	}

	private static void wave(SpellContext ctx, State s) {
		if (s.wave >= WAVE) {
			return;
		}
		ServerLevel level = ctx.level();
		double before = s.wave;
		s.wave = Math.min(WAVE, s.wave + WAVE_SPEED);
		float base = DAMAGE * Math.max(LEAST, s.full / s.room);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.at, s.at).inflate(WAVE + 1, 0, WAVE + 1).expandTowards(0, 3, 0).expandTowards(0, -2, 0),
				e -> ctx.canAffect(e) && !s.hit.contains(e))) {
			double d = e.position().subtract(s.at).horizontalDistance();
			double half = e.getBbWidth() / 2;
			if (d - half > s.wave || d + half < before - 0.4) {
				continue;
			}
			double low = SpellFx.ground(level, e.position().add(0, 0.1, 0), 0, 3).y;
			if (e.getY() - low > 0.9) {
				continue; // il a sauté l'anneau
			}
			s.hit.add(e);
			if (ctx.damage(e, base)) {
				Vec3 way = e.position().subtract(s.at).multiply(1, 0, 1);
				SpellFx.push(e, (way.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : way.normalize()).scale(0.3 + 0.6 * s.full / s.room).add(0, 0.25, 0));
			}
		}
		if (s.ring != null) {
			float r = (float) (s.wave * 2 / 3);
			s.ring.pose(new Matrix4f().rotateY((float) s.wave * 0.1F).scale(r, 1, r));
			if (s.wave >= WAVE) {
				s.ring.close(5);
			}
		}
		for (int i = 0; i < 18; i++) {
			double a = Math.PI * 2 * i / 18 + s.wave;
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, s.full > s.room / 2 ? RED : OATH, 1.2F), true, true, s.at.x + s.wave * Math.cos(a), s.at.y + 0.35, s.at.z + s.wave * Math.sin(a), 1, 0, 0.15, 0, 0);
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		BELLS.remove(ctx);
	}
}
