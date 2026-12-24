package com.tsukanix.arcanum.spell.impl;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.FallGuard;
import com.tsukanix.arcanum.spell.Ramparts;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.spell.Wards;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Mascaret (docs/FICHES-SORTS.md, n° 22) — CHARGE, tier 3, contrôle.
 *
 * <p>Une vague se dresse devant le lanceur en {@link #RISE_TICKS} ticks puis avance de {@link #SPEED} bloc par tick sur
 * {@link #LENGTH} blocs. Elle est faite de {@link #PANELS} pans indépendants : chacun suit son sol, et se brise seul sur un
 * obstacle plus haut que la vague, sur une Égide ou au bord d'un vide. Qui est touché est mouillé, porté {@link #CARRY_TICKS}
 * ticks au plus et frappé toutes les {@link #HIT_EVERY} ticks, puis lâché derrière la crête. Aucun bloc d'eau n'est posé.
 */
public class TidalBoreSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(30, 52, 40, 12, 320, 45);
	static final int PANELS = 9;
	static final int RISE_TICKS = 6;
	static final double SPEED = 0.8;
	static final double LENGTH = 45;
	static final int CARRY_TICKS = 30;
	static final int HIT_EVERY = 12;
	static final int MAX_HITS = 3;
	static final float DAMAGE = 14;
	private static final double START = 3;
	private static final int FALL_TICKS = 12;
	private static final int WET_TICKS = 60;
	/** Sol du modèle : 19 px sous son centre ; hauteur du modèle : 40 px. */
	private static final float MODEL_FOOT = 19 / 16F;
	private static final float MODEL_HEIGHT = 2.5F;
	private static final int FOAM = 0xF4FEFF;
	private static final int LIGHT = 0x66D3E8;
	private static final int DEEP = 0x1F7FA6;

	public TidalBoreSpell() {
		super(Arcanum.id("tidal_bore"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHARGE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Panel {
		/** Écart à l'axe de la vague. */
		double side;
		double ground;
		boolean broken;
		FxModel model;
	}

	private static final class Carried {
		final int since;
		int hits;
		final boolean moved;

		Carried(int since, boolean moved) {
			this.since = since;
			this.moved = moved;
		}
	}

	private static final class State {
		Vec3 origin;
		Vec3 dir;
		Vec3 right;
		double width;
		double height;
		float power;
		int t;
		double front;
		int ending = -1;
		final Panel[] panels = new Panel[PANELS];
		final Map<LivingEntity, Carried> carried = new HashMap<>();
		final Set<LivingEntity> done = new HashSet<>();
		double lastDecal = -10;
		FxScope decals;
		FxModel[] sand;
	}

	private static Vec3 flat(ServerPlayer p) {
		double yaw = Math.toRadians(p.getYRot());
		return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
	}

	private static double width(float charge) {
		return SpellFx.lerp(charge, 11.0, 17.0);
	}

	// ---------- Charge : l'eau se retire vers le lanceur ----------

	@Override
	public void onTick(SpellContext ctx) {
		if (ctx.isHeld()) {
			charging(ctx);
			return;
		}
		State s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		s.t++;
		if (s.ending >= 0) {
			spread(ctx, s);
		} else if (s.t <= RISE_TICKS) {
			raise(ctx, s);
		} else {
			roll(ctx, s);
		}
	}

	private static void charging(SpellContext ctx) {
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		float k = ctx.charge();
		int t = ctx.heldTicks();
		Vec3 dir = flat(p);
		Vec3 right = SpellFx.right(p);
		double w = width(k);
		// Filets d'eau au ras du sol, aspirés vers le lanceur.
		for (int i = 0; i < 4 + (int) (6 * k); i++) {
			double far = 4 + r.nextDouble() * (6 + 8 * k);
			Vec3 at = p.position().add(dir.scale(far)).add(right.scale((r.nextDouble() - 0.5) * w)).add(0, 0.15 + r.nextDouble() * 0.2, 0);
			Vec3 to = p.position().add(0, 0.2, 0).subtract(at).normalize();
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.WIND_STREAK, r.nextBoolean() ? LIGHT : FOAM, 0.9F), at.x, at.y, at.z, 0, to.x, to.y, to.z, 0.45);
		}
		// Le trait d'où partira la vague, à sa largeur.
		if (t % 2 == 0) {
			Vec3 mid = p.position().add(dir.scale(START)).add(0, 0.15, 0);
			for (int i = -6; i <= 6; i++) {
				Vec3 at = mid.add(right.scale(i * w / 12));
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, Math.abs(i) == 6 ? FOAM : LIGHT, Math.abs(i) == 6 ? 1.6F : 0.9F), at.x, at.y, at.z, 1, 0.1, 0.02, 0.1, 0);
				if (Math.abs(i) == 6) {
					level.sendParticles(ArcanumParticles.of(ArcanumParticles.MOTE_OUT, FOAM, 0.9F), at.x, at.y + k, at.z, 2, 0.05, 0.4 + k, 0.05, 0);
				}
			}
		}
		if (t % 10 == 1) {
			SpellFx.sound(level, p.position(), "block.bubble_column.whirlpool_inside", 0.8F + k, 0.6F + 0.5F * k);
			SpellFx.sound(level, p.position(), "entity.player.swim", 0.5F, 0.5F + 0.4F * k);
		}
		if (t == STATS.chargeTicks()) {
			SpellFx.sound(level, p.position(), "block.conduit.activate", 1F, 1.5F);
		}
	}

	// ---------- Lâcher ----------

	@Override
	public void onRelease(SpellContext ctx) {
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		State s = new State();
		ctx.setState(s);
		ctx.keepAlive();
		s.power = Math.max(0.5F, 0.5F + 0.5F * (ctx.charge() - 0.3F) / 0.7F); // moitié à la charge minimale (12 ticks sur 40)
		s.dir = flat(p);
		s.right = SpellFx.right(p);
		s.origin = p.position().add(s.dir.scale(START));
		s.width = width(ctx.charge());
		s.height = SpellFx.lerp(ctx.charge(), 4.0, 6.0);
		s.decals = new FxScope(level, null);
		for (int i = 0; i < PANELS; i++) {
			Panel q = new Panel();
			q.side = ((i + 0.5) / PANELS - 0.5) * s.width;
			q.ground = p.getY();
			s.panels[i] = q;
			follow(ctx, s, q, 0);
			if (!q.broken) {
				q.model = ctx.fx().model("tidal_wave", at(s, q, 0), pose(s, 0.06F, 1), 0xFFFFFF, 4F);
				if (q.model != null) {
					q.model.everyTick().interpolation(RISE_TICKS).pose(pose(s, 1, 1));
				}
			}
		}
		float yaw = (float) Math.toDegrees(Math.atan2(-s.dir.x, s.dir.z));
		Danger.lane(level, s.origin, LENGTH, s.width, yaw, RISE_TICKS + (int) (LENGTH / SPEED), p);
		SpellFx.sound(level, s.origin, "entity.player.splash.high_speed", 2F, 0.5F);
		SpellFx.sound(level, s.origin, "item.trident.riptide_3", 1.6F, 0.6F);
		SpellFx.sound(level, s.origin, "block.conduit.deactivate", 1.5F, 0.6F);
		ScreenFx.shake(level, s.origin, 24, 0.6F, 14);
	}

	private static Vec3 at(State s, Panel q, double front) {
		Vec3 v = s.origin.add(s.dir.scale(front)).add(s.right.scale(q.side));
		return new Vec3(v.x, q.ground, v.z);
	}

	private static Matrix4f pose(State s, float tall, float deep) {
		float sy = (float) (s.height / MODEL_HEIGHT);
		float yaw = (float) Math.atan2(s.dir.x, s.dir.z);
		return new Matrix4f().rotateY(yaw).scale((float) (s.width / PANELS) * 1.005F, sy * tall, sy * 0.95F * deep).translate(0, MODEL_FOOT, 0);
	}

	private static void raise(SpellContext ctx, State s) {
		foam(ctx, s, 0.4 + 0.6 * s.t / RISE_TICKS);
	}

	// ---------- La vague avance ----------

	private static void roll(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		int alive = 0;
		for (int half = 1; half <= 2; half++) {
			double front = s.front + SPEED * half / 2;
			for (Panel q : s.panels) {
				if (!q.broken) {
					follow(ctx, s, q, front);
				}
			}
		}
		s.front += SPEED;
		for (Panel q : s.panels) {
			if (q.broken) {
				continue;
			}
			alive++;
			if (q.model != null) {
				q.model.moveTo(at(s, q, s.front));
			}
		}
		carry(ctx, s);
		foam(ctx, s, 1);
		wet(s);
		Vec3 mid = s.origin.add(s.dir.scale(s.front));
		if (s.t % 6 == 0) {
			SpellFx.sound(level, mid, "entity.generic.splash", 1.8F, 0.5F);
			SpellFx.sound(level, mid, "entity.ravager.step", 1.6F, 0.5F);
		}
		if (s.t % 14 == 0) {
			SpellFx.sound(level, mid, "weather.rain", 2.2F, 0.5F);
			ScreenFx.shake(level, mid, 14, 0.35F, 10);
		}
		if (alive == 0 || s.front >= LENGTH) {
			s.ending = 0;
			Set.copyOf(s.carried.keySet()).forEach(e -> drop(ctx, s, e));
			for (Panel q : s.panels) {
				if (q.model != null && !q.broken) {
					q.model.interpolation(FALL_TICKS).pose(pose(s, 0.05F, 1.8F));
				}
			}
			SpellFx.sound(level, mid, "entity.player.splash.high_speed", 2F, 0.7F);
			SpellFx.sound(level, mid, "entity.generic.splash", 2F, 0.6F);
		}
	}

	/** Le sol de ce pan, une lecture par demi-bloc ; le brise contre un obstacle trop haut, une Égide ou un vide. */
	private static void follow(SpellContext ctx, State s, Panel q, double front) {
		ServerLevel level = ctx.level();
		Vec3 v = at(s, q, front);
		BlockPos p = BlockPos.containing(v.x, q.ground + 0.1, v.z);
		if (!level.isLoaded(p) || Wards.protects(level, p.above())) {
			smash(ctx, s, q, front);
			return;
		}
		if (solid(level, p)) {
			int up = 1;
			while (up <= s.height && solid(level, p.above(up))) {
				up++;
			}
			if (up >= s.height) {
				Ramparts.blast(ctx, v.add(0, 1, 0), 1.5);
				smash(ctx, s, q, front);
				return;
			}
			q.ground = top(level, p.above(up - 1));
		} else {
			int down = 1;
			while (down <= 8 && !solid(level, p.below(down))) {
				down++;
			}
			if (down > 8) {
				q.ground -= 0.5; // au-dessus du vide : elle retombe, puis se défait
				if (s.origin.y - q.ground > 24) {
					smash(ctx, s, q, front);
				}
				return;
			}
			q.ground = Math.max(q.ground - 0.75, top(level, p.below(down - 1).below()));
		}
		for (int dy = 0; dy <= 2; dy++) {
			BlockPos f = BlockPos.containing(v.x, q.ground + 0.1 + dy, v.z);
			for (int side = -1; side <= 1; side += 2) {
				BlockPos g = BlockPos.containing(Vec3.atCenterOf(f).add(s.right.scale(side * s.width / PANELS / 3)));
				if (level.isLoaded(g) && level.getBlockState(g).is(BlockTags.FIRE)) {
					ctx.edits().destroy(g);
					SpellFx.sound(level, Vec3.atCenterOf(g), "block.fire.extinguish", 0.7F, 1.1F);
				}
			}
		}
	}

	/** Sol ou obstacle ? L'eau est un sol ; les arbres laissent passer la vague. */
	private static boolean solid(ServerLevel level, BlockPos p) {
		BlockState b = level.getBlockState(p);
		return !b.is(BlockTags.LOGS) && !b.is(BlockTags.LEAVES) && (!b.getFluidState().isEmpty() || !b.getCollisionShape(level, p).isEmpty());
	}

	private static double top(ServerLevel level, BlockPos p) {
		var shape = level.getBlockState(p).getCollisionShape(level, p);
		return p.getY() + (shape.isEmpty() ? 0.9 : Math.min(1, shape.max(Direction.Axis.Y)));
	}

	private static void smash(SpellContext ctx, State s, Panel q, double front) {
		q.broken = true;
		Vec3 v = at(s, q, front);
		ServerLevel level = ctx.level();
		if (q.model != null) {
			q.model.interpolation(5).pose(pose(s, 0.1F, 0.4F));
			q.model.lifetime(6);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, FOAM, 2F), true, true, v.x, v.y + s.height * 0.5, v.z, 8, 0.6, s.height * 0.3, 0.6, 0.12);
			SpellFx.sound(level, v, "entity.generic.splash", 1.2F, 0.8F);
		}
	}

	private static Panel panel(State s, double side) {
		int i = (int) Math.floor((side / s.width + 0.5) * PANELS);
		return i < 0 || i >= PANELS ? null : s.panels[i];
	}

	private void carryHit(SpellContext ctx, State s, LivingEntity e, Carried c) {
		c.hits++;
		ctx.damage(e, DAMAGE * s.power);
	}

	private static void carry(SpellContext ctx, State s) {
		TidalBoreSpell spell = (TidalBoreSpell) ctx.spell();
		ServerLevel level = ctx.level();
		Vec3 mid = s.origin.add(s.dir.scale(s.front));
		double low = Double.MAX_VALUE;
		double high = -Double.MAX_VALUE;
		for (Panel q : s.panels) {
			if (!q.broken) {
				low = Math.min(low, q.ground);
				high = Math.max(high, q.ground + s.height);
			}
		}
		if (low > high) {
			Set.copyOf(s.carried.keySet()).forEach(e -> drop(ctx, s, e));
			return;
		}
		AABB zone = new AABB(mid.x, low - 1, mid.z, mid.x, high, mid.z).inflate(s.width / 2 + 2, 0, s.width / 2 + 2);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone, e -> ctx.canAffect(e) && !s.done.contains(e) && !s.carried.containsKey(e))) {
			Vec3 rel = e.position().subtract(s.origin);
			double ahead = rel.dot(s.dir) - s.front;
			Panel q = panel(s, rel.dot(s.right));
			if (q == null || q.broken || ahead > 1.4 + e.getBbWidth() / 2 || ahead < -1.4 || e.getY() > q.ground + s.height * 0.85 || e.getY() + e.getBbHeight() < q.ground) {
				continue;
			}
			boolean landed = ctx.damage(e, DAMAGE * s.power);
			boolean light = e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 1;
			// Parée ou esquivée : la vague passe sans emporter. Protégée contre les contrôles : elle est frappée, pas portée.
			Carried c = new Carried(s.t, landed && light && Control.hold(e, s));
			c.hits = 1;
			if (!landed) {
				s.done.add(e);
				continue;
			}
			s.carried.put(e, c);
			Vec3 at = e.getBoundingBox().getCenter();
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, FOAM, 1.4F), true, true, at.x, at.y, at.z, 8, 0.4, 0.5, 0.4, 0.1);
			SpellFx.sound(level, at, "entity.player.splash", 1.2F, 0.8F);
		}
		for (LivingEntity e : Set.copyOf(s.carried.keySet())) {
			Carried c = s.carried.get(e);
			Vec3 rel = e.position().subtract(s.origin);
			Panel q = panel(s, Math.clamp(rel.dot(s.right), -s.width / 2 + 0.01, s.width / 2 - 0.01));
			int k = s.t - c.since;
			if (!ctx.canAffect(e) || k >= CARRY_TICKS || q == null || q.broken) {
				drop(ctx, s, e);
				continue;
			}
			double ahead = rel.dot(s.dir) - s.front;
			if (!c.moved) {
				if (ahead < -2) {
					drop(ctx, s, e);
					continue;
				}
			} else if (!Control.hold(e, s)) {
				drop(ctx, s, e);
				continue;
			} else {
				// Porté devant le creux, à mi-hauteur, comme un bouchon.
				double wantY = q.ground + s.height * 0.32 + 0.25 * Math.sin(s.t * 0.5);
				SpellFx.motion(e, s.dir.scale(SPEED + Math.clamp((0.7 - ahead) * 0.3, -0.4, 0.5)).add(0, Math.clamp((wantY - e.getY()) * 0.3, -0.4, 0.4), 0));
				e.resetFallDistance();
			}
			if (k > 0 && k % HIT_EVERY == 0 && c.hits < MAX_HITS) {
				spell.carryHit(ctx, s, e, c);
			}
		}
	}

	/** Lâché par-dessus la crête : la vague continue sans lui. */
	private static void drop(SpellContext ctx, State s, LivingEntity e) {
		Carried c = s.carried.remove(e);
		s.done.add(e);
		if (c == null || !e.isAlive()) {
			return;
		}
		if (c.moved) {
			Control.free(e, s);
			SpellFx.motion(e, s.dir.scale(0.15).add(0, 0.42, 0));
			FallGuard.protect(e, 30);
		}
		if (ctx.canAffect(e)) {
			Combat.mark(e, Mark.WET); // encore mouillé quelques secondes : à suivre de givre ou de foudre
		}
	}

	// ---------- Écume, embruns, sol mouillé ----------

	private static void put(ServerLevel level, ParticleOptions o, Vec3 at, int n, double w, double h, double speed) {
		level.sendParticles(o, true, true, at.x, at.y, at.z, n, w, h, w, speed);
	}

	private static void foam(SpellContext ctx, State s, double tall) {
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		for (Panel q : s.panels) {
			if (q.broken) {
				continue;
			}
			Vec3 v = at(s, q, s.front).add(s.right.scale((r.nextDouble() - 0.5) * s.width / PANELS));
			Vec3 crest = v.add(s.dir.scale(0.5)).add(0, s.height * tall * 0.98, 0);
			put(level, ArcanumParticles.of(ArcanumParticles.PUFF, FOAM, 1.1F), crest, 2, 0.5, 0.2, 0.03);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, FOAM, 0.9F), true, true, crest.x, crest.y + 0.2, crest.z, 0, s.dir.x * 0.5, 0.35 + r.nextDouble() * 0.3, s.dir.z * 0.5, 0.5);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, LIGHT, 0.8F), true, true, crest.x, crest.y, crest.z, 0, s.dir.x, 0.2, s.dir.z, 0.35);
			put(level, ArcanumParticles.of(ArcanumParticles.PUFF, r.nextBoolean() ? FOAM : 0xBFEFF5, 1.3F), v.add(s.dir.scale(1.1)).add(0, 0.3, 0), 2, 0.5, 0.15, 0.05);
		}
	}

	/** Trois traces mouillées tous les 5 blocs, qui sèchent en 3 secondes. */
	private static void wet(State s) {
		if (s.front - s.lastDecal < 5) {
			return;
		}
		s.lastDecal = s.front;
		for (int i = 1; i < PANELS; i += 3) {
			Panel q = s.panels[i];
			if (q.broken) {
				continue;
			}
			float w = (float) (s.width / 3 * 1.15);
			FxModel m = s.decals.model("tidal_wet", at(s, q, s.front - 1).add(0, 0.04 + 0.01 * (i / 3), 0),
				new Matrix4f().rotateY(i * 2.1F + (float) s.front).scale(w, 1, w), 0xFFFFFF, 2F);
			if (m != null) {
				m.brightness(11).lifetime(WET_TICKS);
			}
		}
	}

	/** La vague s'étale en écume. */
	private static void spread(SpellContext ctx, State s) {
		int k = ++s.ending;
		ServerLevel level = ctx.level();
		if (k < FALL_TICKS) {
			for (Panel q : s.panels) {
				if (!q.broken) {
					Vec3 v = at(s, q, s.front + 0.35 * k);
					put(level, ArcanumParticles.of(ArcanumParticles.PUFF, FOAM, 1.9F), v.add(0, 0.25 + s.height * 0.4 * (1 - k / (double) FALL_TICKS), 0), 4, 0.7, 0.2, 0.05);
					put(level, ArcanumParticles.of(ArcanumParticles.GLOW, DEEP, 1F), v.add(0, 0.2, 0), 1, 0.6, 0.1, 0.02);
				}
			}
		} else if (k >= FALL_TICKS + 4) {
			SpellFx.sound(level, s.origin.add(s.dir.scale(s.front)), "block.pointed_dripstone.drip_water", 1.2F, 0.9F);
			ctx.end();
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s != null) {
			Set.copyOf(s.carried.keySet()).forEach(e -> drop(ctx, s, e));
		}
	}
}
