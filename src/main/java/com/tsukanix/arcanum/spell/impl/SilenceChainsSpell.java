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
import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.combat.Element;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.MagicCircle;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Chaînes du silence (docs/FICHES-SORTS.md, n° 15) — PRIMED, tier 2, contrôle.
 *
 * <p>Six sceaux suivent la cible jusqu'à {@link #FREEZE}, puis se figent ; au lancement, une chaîne en jaillit toutes les
 * {@link #EACH} ticks et frappe ce qui est dans le cercle. Touchée par trois chaînes, la cible est clouée un instant et ne peut plus
 * lancer de sort jusqu'à {@link #BREAK}. Le cadenas au-dessus d'elle se brise : {@link #LOCK} dégâts de son camp, ou un coup d'ACIER.
 */
public class SilenceChainsSpell extends Spell {
	private static final SpellStats STATS = SpellStats.primed(45, 24, 400, 30);
	static final float DAMAGE = 4;
	static final int CHAINS = 6;
	static final int FREEZE = 14;
	static final int EACH = 2;
	static final double RADIUS = 2.5;
	static final int NEEDED = 3;
	/** Après le lancement (t24) : prise à t36, rupture à t86. */
	static final int HOLD = 12;
	static final int BREAK = 62;
	static final int ROOT = 50;
	static final int ROOT_ARENA = 24;
	static final float LOCK = 15;
	static final int MARKED = 120;
	private static final int BLACK = 0x23252E;

	/** Qui est réduit au silence, et par quel lancement. */
	private static final Map<LivingEntity, SpellContext> SILENT = new HashMap<>();

	public SilenceChainsSpell() {
		super(Arcanum.id("silence_chains"));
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

	private static final class Held {
		LivingEntity e;
		Summon lock;
		FxModel seal;
		boolean broken;
	}

	private static final class State {
		Vec3 at;
		LivingEntity target;
		int start = -1;
		MagicCircle ring;
		final FxModel[] seals = new FxModel[CHAINS];
		final FxModel[] chains = new FxModel[CHAINS];
		final Map<LivingEntity, Integer> hits = new HashMap<>();
		final Set<LivingEntity> struck = new HashSet<>();
		final List<Held> held = new ArrayList<>();
	}

	/** Ce joueur est-il réduit au silence ? Il est prévenu, et garde sa mana. */
	public static boolean forbids(ServerPlayer p) {
		if (!SILENT.containsKey(p)) {
			return false;
		}
		p.sendSystemMessage(Component.translatable("message.arcanum.silence_chains.silent"), true);
		SpellFx.ownSound(p.level(), p.position(), "silence_chains.hit", 0.4F, 1.5F);
		return true;
	}

	/** Cibles tenues en ce moment (tests). */
	public static int silent() {
		return SILENT.size();
	}

	// ---------- Incantation ----------

	private static Vec3 seal(State s, int i, double r) {
		double a = Math.PI * 2 * i / CHAINS + 0.3;
		return s.at.add(Math.cos(a) * r, 0.06, Math.sin(a) * r);
	}

	private static void aim(SpellContext ctx, State s) {
		ServerPlayer p = ctx.caster();
		Vec3 aim = SpellFx.aimPoint(ctx, STATS.range());
		LivingEntity e = SpellFx.firstEntityOnLine(ctx, p.getEyePosition(), aim, 0.8);
		if (e != null) {
			s.target = e;
		}
		if (s.target != null && (!ctx.canAffect(s.target) || s.target.distanceTo(p) > STATS.range() + 4)) {
			s.target = null;
		}
		s.at = SpellFx.ground(ctx.level(), (s.target == null ? aim : s.target.position()).add(0, 0.2, 0), 2, 12);
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		aim(ctx, s);
		s.ring = ctx.fx().groundCircle(s.at.add(0, 0.07, 0), (float) RADIUS, ctx.color());
		SpellFx.ownSound(ctx.level(), s.at, "silence_chains.whisper", 1.1F, 1F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		if (s.start < 0) {
			int t = ctx.heldTicks();
			if (t <= FREEZE) {
				aim(ctx, s);
				if (s.ring != null) {
					s.ring.moveTo(s.at.add(0, 0.07, 0)).setCharge(ctx.charge());
				}
				if (t == FREEZE) {
					SpellFx.sound(level, s.at, "block.iron_trapdoor.close", 0.9F, 0.6F);
				}
			}
			for (int i = 0; i < CHAINS; i++) { // un sceau s'allume toutes les deux ticks
				if (t == 1 + 2 * i) {
					s.seals[i] = ctx.fx().model("silence_seal", seal(s, i, RADIUS), new Matrix4f().scale(0.3F), 0xFFFFFF, 4F);
					if (s.seals[i] != null) {
						s.seals[i].interpolation(4).pose(new Matrix4f().scale(1.1F));
					}
				} else if (s.seals[i] != null && t <= FREEZE) {
					s.seals[i].moveTo(seal(s, i, RADIUS));
				}
			}
			if (t % 2 == 0) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.MOTE_IN, ctx.color(), 0.9F), s.at.x, s.at.y + 0.3, s.at.z, 5, RADIUS * 0.6, 0.2, RADIUS * 0.6, 0.05);
			}
			return;
		}
		int u = ctx.activeTicks() - s.start;
		if (u > 0 && u <= CHAINS * EACH && u % EACH == 0) {
			chain(ctx, s, u / EACH - 1);
		}
		if (u == HOLD) {
			grip(ctx, s);
		}
		if (u > HOLD) {
			for (Held h : List.copyOf(s.held)) {
				keep(ctx, s, h, u);
			}
			if (u >= BREAK || s.held.isEmpty()) {
				shatter(ctx, s, u >= BREAK);
				ctx.end();
			}
		} else {
			follow(s);
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		s.start = ctx.activeTicks();
		ctx.keepAlive();
		if (s.ring != null) {
			s.ring.flash();
		}
	}

	// ---------- Les chaînes ----------

	private static void chain(SpellContext ctx, State s, int i) {
		ServerLevel level = ctx.level();
		Vec3 from = seal(s, i, RADIUS);
		s.chains[i] = ctx.fx().model("silence_chain", from, link(from, s.at.add(0, 1.2, 0)), 0xFFFFFF, 4F);
		if (s.chains[i] != null) {
			s.chains[i].everyTick().interpolation(1);
		}
		SpellFx.ownSound(level, from, "silence_chains.hit", 1F, i % 3 == 0 ? 0.85F : 1.05F);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.DRILL_SPARK, ctx.color(), 0.9F), from.x, from.y + 0.2, from.z, 8, 0.1, 0.1, 0.1, 0.2);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.at, s.at).inflate(RADIUS + 1, 0, RADIUS + 1).expandTowards(0, 3, 0).expandTowards(0, -1, 0),
				e -> !(e instanceof Summon) && ctx.canAffect(e) && e.position().subtract(s.at).horizontalDistance() <= RADIUS + e.getBbWidth() / 2)) {
			SpellFx.again(e, s.struck);
			if (ctx.damage(e, DAMAGE)) {
				s.hits.merge(e, 1, Integer::sum);
				Vec3 c = e.getBoundingBox().getCenter();
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.DRILL_SPARK, 0xFF8A6A, 0.8F), c.x, c.y, c.z, 6, 0.2, 0.3, 0.2, 0.2);
			}
		}
	}

	/** De {@code from} à {@code to} : le modèle fait trois blocs de long. */
	private static Matrix4f link(Vec3 from, Vec3 to) {
		Vec3 way = to.subtract(from);
		float length = (float) Math.max(0.3, way.length());
		return new Matrix4f().rotate(ThunderDragonSpell.facing(way.normalize())).translate(0, 0, length / 2).scale(1, 1, length / 3);
	}

	private static Vec3 chest(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.6, 0);
	}

	private static LivingEntity caught(State s) {
		for (Held h : s.held) {
			return h.e;
		}
		return s.hits.keySet().stream().filter(LivingEntity::isAlive).findFirst().orElse(null);
	}

	/** Les chaînes déjà sorties suivent la première prise. */
	private static void follow(State s) {
		LivingEntity e = caught(s);
		for (int i = 0; i < CHAINS; i++) {
			if (s.chains[i] != null) {
				s.chains[i].pose(link(seal(s, i, RADIUS), e == null ? s.at.add(0, 1.2, 0) : chest(e)));
			}
		}
	}

	private static void grip(SpellContext ctx, State s) {
		s.hits.forEach((e, n) -> {
			if (n < NEEDED || !ctx.canAffect(e) || CombatRules.boss(e) || !Control.root(e, Colosseum.decides(e) ? ROOT_ARENA : ROOT)) {
				return;
			}
			Held h = new Held();
			h.e = e;
			h.lock = new Summon(Summon.LOCK, ctx.level()).setup(ctx, LOCK, 1, 0, ctx.color(), 0).onBroken(m -> h.broken = true).onWounded(d -> {
				SpellContext by = Combat.casting();
				h.broken |= by != null && Element.of(by.spell()) == Element.STEEL;
			});
			h.lock.carry(above(e));
			ctx.level().addFreshEntity(h.lock);
			h.seal = ctx.fx().model("silence_lock", above(e), new Matrix4f().scale(0.2F), 0xFFFFFF, 4F);
			if (h.seal != null) {
				h.seal.everyTick().interpolation(2).pose(new Matrix4f());
			}
			s.held.add(h);
			SILENT.put(e, ctx);
			SpellFx.ownSound(ctx.level(), e.position(), "silence_chains.lock", 1.1F, 1F);
		});
	}

	private static Vec3 above(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() + 0.35, 0);
	}

	private static void keep(SpellContext ctx, State s, Held h, int u) {
		if (h.broken || !ctx.canAffect(h.e)) {
			free(ctx, s, h, h.broken);
			return;
		}
		h.lock.carry(above(h.e));
		if (h.seal != null) {
			h.seal.moveTo(above(h.e).add(0, 0.35, 0)).pose(new Matrix4f().rotateY(u * 0.12F));
		}
		if (u % 4 == 0) {
			Vec3 c = chest(h.e);
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, ctx.color(), 0.8F), c.x, c.y, c.z, 3, 0.4, 0.5, 0.4, 0);
		}
		// Il marche encore après la prise : les chaînes s'allongent, puis lâchent leurs sceaux.
		if (h == s.held.getFirst()) {
			for (int i = 0; i < CHAINS; i++) {
				if (s.chains[i] != null) {
					Vec3 from = seal(s, i, RADIUS);
					if (from.distanceTo(h.e.position()) > 7) {
						s.chains[i].close(4);
						s.chains[i] = null;
					} else {
						s.chains[i].pose(link(from, chest(h.e)));
					}
				}
			}
		}
	}

	private static void free(SpellContext ctx, State s, Held h, boolean early) {
		s.held.remove(h);
		SILENT.remove(h.e, ctx);
		h.lock.vanish();
		if (h.seal != null) {
			h.seal.close(4);
		}
		if (early) {
			Control.unroot(h.e);
			Vec3 c = above(h.e);
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.DRILL_SPARK, 0xFFE0C0, 1.2F), true, true, c.x, c.y, c.z, 20, 0.2, 0.2, 0.2, 0.35);
			SpellFx.ownSound(ctx.level(), c, "silence_chains.break", 1F, 1.3F);
		}
	}

	private static void shatter(SpellContext ctx, State s, boolean marks) {
		ServerLevel level = ctx.level();
		for (Held h : List.copyOf(s.held)) {
			free(ctx, s, h, false);
			if (marks) {
				Combat.mark(h.e, Mark.MARKED, MARKED);
			}
			Vec3 c = chest(h.e);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.DRILL_SPARK, ctx.color(), 1.2F), true, true, c.x, c.y, c.z, 26, 0.3, 0.5, 0.3, 0.4);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, BLACK, 0.9F), true, true, c.x, c.y, c.z, 10, 0.3, 0.5, 0.3, 0.08);
			SpellFx.ownSound(level, c, "silence_chains.break", 1.2F, 1F);
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s != null) {
			for (Held h : List.copyOf(s.held)) {
				free(ctx, s, h, false);
			}
		}
		SILENT.values().removeIf(c -> c == ctx);
	}
}
