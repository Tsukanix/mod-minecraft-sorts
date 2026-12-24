package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.mana.Mana;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.summon.Summon;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Bosquet-cœur (docs/FICHES-SORTS.md, n° 23) — PRIMED, tier 2, soutien.
 *
 * <p>Un arbre de sept blocs pousse au point visé. Il rend surtout de la mana : un fruit mûrit toutes les deux secondes, et le premier qui passe le prend, ennemi compris.
 * Il soigne aussi un peu le camp du lanceur dans {@link #RADIUS} blocs. L'arbre a de la vie ; abattu, il ne soigne plus. Aucun bloc.
 */
public class HeartwoodGroveSpell extends Spell {
	private static final SpellStats STATS = SpellStats.primed(40, 30, 500, 16);
	static final double RADIUS = 8;
	static final int GROW = 20;
	static final int LAST = 240;
	static final int FALL = 40;
	static final float HEAL = 1.5F;
	static final float HEAL_ARENA = 0.75F;
	static final int RIPE = 40;
	static final int RIPE_ARENA = 60;
	static final float FRUIT = 15;
	static final float HEALTH = 40;
	static final float HEALTH_ARENA = 20;
	private static final int SAP = 0x7CFFB0;
	private static final int PINK = 0xF7B8D0;
	private static final int LAMP = 0xFFE18A;
	private static final String[] PARTS = { "grove_trunk", "grove_boughs", "grove_crown", "grove_crown", "grove_crown", "grove_roots" };
	/** Où vont les morceaux : côté, hauteur, avant, taille. */
	private static final double[][] PLACES = { { 0, 1.5, 0, 1 }, { 0, 3.8, 0, 1 }, { 0, 5.6, 0, 1.15 }, { 1.5, 4.7, 0.6, 0.8 }, { -1.3, 4.9, -0.9, 0.85 }, { 0, 0.25, 0, 1.1 } };

	private static final List<SpellContext> TREES = new ArrayList<>();

	public HeartwoodGroveSpell() {
		super(Arcanum.id("heartwood_grove"));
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

	private static final class Fruit {
		Vec3 at;
		double high;
		FxModel model;
		boolean taken;
	}

	private static final class State {
		Vec3 at;
		int start = -1;
		int fallen = -1;
		boolean arena;
		FxModel zone;
		FxModel seed;
		Summon body;
		final FxModel[] parts = new FxModel[PARTS.length];
		final List<Fruit> fruits = new ArrayList<>();
	}

	/** Fruits mûris par ce lancement, pris ou non (tests). */
	public static int fruits(SpellContext ctx) {
		return ctx.state() instanceof State s ? s.fruits.size() : 0;
	}

	/** Où est ce fruit, ou null s'il est pris (tests). */
	public static Vec3 fruit(SpellContext ctx, int i) {
		State s = ctx.state();
		return s.fruits.get(i).taken ? null : s.fruits.get(i).at;
	}

	/** Le tronc (tests). */
	public static Summon tree(SpellContext ctx) {
		return ctx.state() instanceof State s ? s.body : null;
	}

	// ---------- Graine ----------

	private static Vec3 aim(SpellContext ctx) {
		return SpellFx.ground(ctx.level(), SpellFx.aimPoint(ctx, STATS.range()).add(0, 0.2, 0), 2, 20);
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		s.at = aim(ctx);
		s.zone = ctx.fx().model("grove_zone", s.at.add(0, 0.06, 0), new Matrix4f().scale(0.3F, 1, 0.3F), 0xFFFFFF, 5F);
		s.seed = ctx.fx().model("grove_fruit", s.at.add(0, 8, 0), new Matrix4f().scale(0.7F), 0xFFFFFF, 5F);
		if (s.seed != null) {
			s.seed.everyTick().interpolation(1);
		}
		SpellFx.ownSound(ctx.level(), s.at, "heartwood_grove.seed", 1F, 1F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		if (s.start < 0) {
			float k = ctx.charge();
			s.at = aim(ctx);
			if (s.zone != null) {
				float r = (float) (RADIUS * 2 / 3 * (0.1 + 0.9 * k));
				s.zone.moveTo(s.at.add(0, 0.06, 0)).pose(new Matrix4f().scale(r, 1, r));
			}
			if (s.seed != null) {
				s.seed.moveTo(s.at.add(0, 8 * (1 - k * k) + 0.2, 0));
			}
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.MOTE_IN, SAP, 0.9F), s.at.x, s.at.y + 0.2, s.at.z, 4, RADIUS * k * 0.5, 0.1, RADIUS * k * 0.5, 0.03);
			return;
		}
		int u = t - s.start;
		if (s.fallen < 0) {
			live(ctx, s, u);
		}
		for (Fruit f : s.fruits) {
			fruit(ctx, f, t);
		}
		if (s.fallen < 0 && u >= GROW + LAST) {
			fell(ctx, s, t, false);
		}
		if (s.fallen >= 0 && t - s.fallen >= FALL) {
			ctx.end();
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		s.start = ctx.activeTicks();
		s.arena = Colosseum.fights(ctx.caster());
		ctx.keepAlive();
		TREES.add(ctx);
		if (s.seed != null) {
			s.seed.close(3);
		}
		for (int i = 0; i < PARTS.length; i++) {
			s.parts[i] = ctx.fx().model(PARTS[i], s.at, new Matrix4f().scale(0.02F), 0xFFFFFF, 6F);
			if (s.parts[i] != null) {
				s.parts[i].interpolation(3);
			}
		}
		s.body = new Summon(Summon.TREE, ctx.level()).setup(ctx, s.arena ? HEALTH_ARENA : HEALTH, 1, 0, ctx.color(), 0).onBroken(m -> fell(ctx, s, ctx.activeTicks(), true)).onWounded(d -> {
			SpellFx.sound(ctx.level(), s.at.add(0, 1.5, 0), "block.cherry_wood.hit", 1.2F, 0.8F);
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.PETAL, PINK, 1F), true, true, s.at.x, s.at.y + 4.5, s.at.z, 8, 1.3, 0.8, 1.3, 0.02);
		});
		s.body.carry(s.at);
		ctx.level().addFreshEntity(s.body);
		SpellFx.ownSound(ctx.level(), s.at, "heartwood_grove.grow", 1.5F, 1F);
	}

	// ---------- L'arbre ----------

	private static void live(SpellContext ctx, State s, int u) {
		ServerLevel level = ctx.level();
		s.body.carry(s.at);
		if (u % 2 == 0) {
			for (int i = 0; i < PARTS.length; i++) {
				if (s.parts[i] == null) {
					continue;
				}
				double from = i == 5 ? 0 : i == 0 ? 2 : 6 + i;
				float k = (float) Math.clamp((u - from) / 9, 0.02, 1);
				k = 1 - (1 - k) * (1 - k);
				float beat = u > GROW && i >= 2 && i <= 4 ? 1 + 0.025F * (float) Math.sin(u * 0.16 + i) : 1; // il respire
				double[] q = PLACES[i];
				s.parts[i].moveTo(s.at.add(q[0] * k, q[1] * k, q[2] * k)).pose(new Matrix4f().rotateY(i * 1.1F).scale((float) q[3] * k * beat, (float) q[3] * k, (float) q[3] * k * beat));
			}
		}
		if (u < GROW) {
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, SAP, 1F), true, true, s.at.x, s.at.y + 0.3 * u, s.at.z, 6, 0.6, 0.4, 0.6, 0.04);
			return;
		}
		int v = u - GROW;
		if (v > 0 && v % 20 == 0) {
			heal(ctx, s);
		}
		if (v % 30 == 15) {
			SpellFx.ownSound(level, s.at.add(0, 1.5, 0), "heartwood_grove.heart", 0.7F, 1F);
		}
		int each = s.arena ? RIPE_ARENA : RIPE;
		if (v > 0 && v % each == 0) {
			ripen(ctx, s);
		}
		if (v % 3 == 0) {
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PETAL, v % 2 == 0 ? PINK : 0xA8F0C8, 0.9F), s.at.x, s.at.y + 5, s.at.z, 2, 1.7, 0.6, 1.7, 0.01);
		}
	}

	private static void heal(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.at, s.at).inflate(RADIUS, 6, RADIUS), e -> e.isAlive() && !e.isSpectator()
				&& !(e instanceof Summon) && e.position().subtract(s.at).horizontalDistance() <= RADIUS && (e == ctx.caster() || LifeThreadSpell.friendly(ctx.caster(), e)))) {
			if (e.getHealth() < e.getMaxHealth()) {
				e.heal(Colosseum.decides(e) ? HEAL_ARENA : HEAL);
				Vec3 c = e.getBoundingBox().getCenter();
				Vec3 from = s.at.add(0, 2, 0);
				for (int i = 1; i <= 6; i++) { // un fil de sève, du tronc à lui
					Vec3 at = from.lerp(c, i / 6.0);
					level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, SAP, 0.8F), at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
				}
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.MOTE_OUT, SAP, 1F), c.x, c.y, c.z, 5, 0.3, 0.5, 0.3, 0.03);
			}
		}
	}

	private static void ripen(SpellContext ctx, State s) {
		Fruit f = new Fruit();
		double a = 1.1 + s.fruits.size() * 2.4;
		f.at = SpellFx.ground(ctx.level(), s.at.add(Math.cos(a) * 2.6, 0.5, Math.sin(a) * 2.6), 1, 4);
		f.high = 3.4;
		f.model = ctx.fx().model("grove_fruit", f.at.add(0, f.high, 0), new Matrix4f().scale(0.1F), 0xFFFFFF, 5F);
		if (f.model != null) {
			f.model.everyTick().interpolation(1);
		}
		s.fruits.add(f);
		SpellFx.ownSound(ctx.level(), f.at, "heartwood_grove.fruit", 1F, 0.9F + 0.1F * s.fruits.size());
	}

	private static void fruit(SpellContext ctx, Fruit f, int t) {
		if (f.taken) {
			return;
		}
		f.high = Math.max(0.55, f.high - 0.22);
		if (f.model != null) {
			f.model.moveTo(f.at.add(0, f.high + 0.08 * Math.sin(t * 0.15), 0)).pose(new Matrix4f().rotateY(t * 0.05F).scale(0.6F));
		}
		if (t % 6 == 0) {
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, LAMP, 0.9F), f.at.x, f.at.y + f.high, f.at.z, 1, 0.2, 0.2, 0.2, 0.01);
		}
		if (f.high > 0.6) {
			return;
		}
		for (ServerPlayer p : ctx.level().getEntitiesOfClass(ServerPlayer.class, new AABB(f.at, f.at).inflate(1, 0.5, 1).expandTowards(0, 1.5, 0), p -> p.isAlive() && !p.isSpectator())) {
			f.taken = true;
			Mana.refund(p, FRUIT);
			if (f.model != null) {
				f.model.close(3);
			}
			SpellFx.ownSound(ctx.level(), f.at, "heartwood_grove.pick", 1F, 1F);
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, LAMP, 1F), true, true, f.at.x, f.at.y + 0.6, f.at.z, 10, 0.2, 0.2, 0.2, 0.12);
			return;
		}
	}

	private static void fell(SpellContext ctx, State s, int t, boolean broken) {
		if (s.fallen >= 0) {
			return;
		}
		s.fallen = t;
		s.body.vanish();
		for (FxModel m : s.parts) {
			if (m != null) {
				m.close(broken ? 8 : 20);
			}
		}
		if (s.zone != null) {
			s.zone.close(12);
		}
		ServerLevel level = ctx.level();
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PETAL, PINK, 1.2F), true, true, s.at.x, s.at.y + 4.8, s.at.z, 45, 1.6, 1.0, 1.6, 0.04);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PETAL, 0xA8F0C8, 1.2F), true, true, s.at.x, s.at.y + 4.8, s.at.z, 30, 1.6, 1.0, 1.6, 0.04);
		SpellFx.ownSound(level, s.at.add(0, 2, 0), broken ? "heartwood_grove.break" : "heartwood_grove.petals", 1.4F, 1F);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		TREES.remove(ctx);
		if (ctx.state() instanceof State s && s.body != null) {
			s.body.vanish();
		}
	}
}
