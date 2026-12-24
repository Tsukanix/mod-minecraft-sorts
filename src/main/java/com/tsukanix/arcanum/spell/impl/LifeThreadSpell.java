package com.tsukanix.arcanum.spell.impl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.CombatRules;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.phys.Vec3;

/**
 * Fil de vie (docs/FICHES-SORTS.md, n° 8) — CHANNEL, tier 1, soutien.
 *
 * <p>Le fil s'attache à l'allié le plus proche du viseur : un joueur du même camp, une bête apprivoisée, un villageois ou un
 * golem. Il rend de la vie toutes les {@link #PULSE} ticks, retire une marque, et un quart des dégâts de l'allié va au lanceur
 * ({@link #share}, appelé par LivingEntityMixin et PlayerHurtMixin). Il casse trop loin, ou sans vue trop longtemps. Sans allié
 * visé, il tourne autour du lanceur, qui se soigne à moitié.
 */
public class LifeThreadSpell extends Spell {
	private static final SpellStats STATS = SpellStats.channel(4, 0.25F, 160, 40, 14);
	static final int PULSE = 10;
	static final float HEAL = 1;
	static final float HEAL_ARENA = 0.75F;
	/** Écart au viseur, de chaque côté. */
	private static final double CONE = Math.toRadians(15);
	static final double BREAK = 16;
	static final int BLIND = 20;
	private static final int CLEANSE = 20;
	static final float SHARE = 0.25F;
	private static final List<Mark> ORDER = List.of(Mark.BURNING, Mark.CHILLED, Mark.WET, Mark.MARKED);
	private static final int SEGMENTS = 6;
	private static final int GREEN = 0x7BE08A;

	/** Alliés reliés, et le fil qui les tient (le premier attaché, s'il y a plusieurs soigneurs). */
	private static final Map<LivingEntity, SpellContext> TIED = new HashMap<>();
	/** Un dégât partagé ne se partage pas encore : deux soigneurs peuvent se relier l'un l'autre. */
	private static boolean sharing;

	static {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> TIED.clear());
	}

	public LifeThreadSpell() {
		super(Arcanum.id("life_thread"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHANNEL;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class State {
		/** Null : le lanceur se soigne lui-même. */
		LivingEntity ally;
		int blind;
		boolean broken;
		final FxModel[] thread = new FxModel[SEGMENTS];
		FxModel pearl;
		final FxModel[] leaves = new FxModel[2];
		MagicCircle ring;
	}

	// ---------- L'allié ----------

	/** Du même camp que {@code p} : joueur allié, bête apprivoisée, villageois ou golem. */
	static boolean friendly(ServerPlayer p, Entity e) {
		if (e instanceof ServerPlayer o) {
			if (Colosseum.fights(p) || Colosseum.fights(o)) {
				return Colosseum.allies(p, o);
			}
			return o.getTeam() == null || p.getTeam() == null || o.isAlliedTo(p);
		}
		if (e instanceof Enemy || e.entityTags().contains(CombatRules.PVP_TAG) || e.entityTags().contains(CombatRules.RAID_TAG)) {
			return false;
		}
		if (e instanceof OwnableEntity pet && pet.getOwnerReference() != null) {
			LivingEntity owner = pet.getOwner();
			return owner == p || owner instanceof ServerPlayer o && friendly(p, o);
		}
		return e instanceof Npc || e instanceof AbstractGolem;
	}

	private static LivingEntity ally(SpellContext ctx) {
		ServerPlayer p = ctx.caster();
		Vec3 eye = p.getEyePosition();
		LivingEntity best = null;
		double least = CONE;
		for (LivingEntity e : ctx.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(STATS.range()),
				e -> e != p && e.isAlive() && !e.isSpectator() && friendly(p, e))) {
			Vec3 to = chest(e).subtract(eye);
			double off = Math.acos(Math.clamp(to.normalize().dot(p.getLookAngle()), -1, 1));
			if (e.distanceTo(p) <= STATS.range() && off <= least && p.hasLineOfSight(e)) {
				best = e;
				least = off;
			}
		}
		return best;
	}

	private static Vec3 chest(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.6, 0);
	}

	/** Ce que l'allié relié garde d'un dégât : le lanceur prend le reste. */
	public static float share(LivingEntity e, ServerLevel level, DamageSource source, float damage) {
		SpellContext ctx = sharing || damage <= 0 || TIED.isEmpty() ? null : TIED.get(e);
		if (ctx == null || !ctx.caster().isAlive() || ctx.caster().level() != level || e.isInvulnerableTo(level, source)) {
			return damage;
		}
		ServerPlayer p = ctx.caster();
		int before = p.damageCooldownTime;
		sharing = true;
		try {
			p.damageCooldownTime = 0;
			p.hurtServer(level, source, damage * SHARE);
		} finally {
			sharing = false;
			p.damageCooldownTime = before; // ce n'est pas un vrai coup : il ne protège pas du suivant
		}
		return damage * (1 - SHARE);
	}

	// ---------- Déroulé ----------

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		s.ally = ally(ctx);
		if (s.ally != null) {
			TIED.putIfAbsent(s.ally, ctx);
		}
		Vec3 at = SpellFx.staffTip(ctx.caster());
		for (int i = 0; i < SEGMENTS; i++) {
			s.thread[i] = follow(ctx.fx().model("thread_seg", at, new Matrix4f().scale(0.01F), 0xFFFFFF, 3F));
		}
		s.pearl = follow(ctx.fx().model("thread_pearl", at, new Matrix4f().scale(0.01F), 0xFFFFFF, 3F));
		for (int i = 0; i < (s.ally == null ? 0 : 2); i++) {
			s.leaves[i] = follow(ctx.fx().model("thread_leaf", at, new Matrix4f().scale(0.01F), 0xFFFFFF, 3F));
		}
		LivingEntity to = s.ally == null ? ctx.caster() : s.ally;
		if (s.ally != null) {
			s.ring = ctx.fx().circle("life_thread", to.position().add(0, 0.07, 0), new Vec3(0, 1, 0), 1.5F, ctx.color());
		}
		SpellFx.ownSound(ctx.level(), at, "life_thread.bell", 0.6F, 0.8F);
	}

	private static FxModel follow(FxModel m) {
		return m == null ? null : m.everyTick().interpolation(1);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		int t = ctx.activeTicks();
		if (s.ally != null) {
			if (!s.ally.isAlive() || s.ally.isRemoved() || s.ally.level() != level || s.ally.isSpectator() || !friendly(p, s.ally)) {
				snap(ctx, s);
				return;
			}
			s.blind = p.hasLineOfSight(s.ally) ? 0 : s.blind + 1;
			if (s.blind >= BLIND || s.ally.distanceTo(p) > BREAK) {
				snap(ctx, s);
				return;
			}
		}
		LivingEntity to = s.ally == null ? p : s.ally;
		if (t % PULSE == 0) {
			to.heal((Colosseum.decides(to) ? HEAL_ARENA : HEAL) * (s.ally == null ? 0.5F : 1));
			Vec3 at = chest(to);
			SpellFx.ownSound(level, at, "life_thread.bell", 0.45F, t % (PULSE * 2) == 0 ? 1F : 1.12F);
			double low = s.ally == null ? -0.7 : 0; // jamais devant les yeux du lanceur
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, GREEN, 1.1F), at.x, at.y + low, at.z, 4, 0.35, 0.3, 0.35, 0.01);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PETAL, GREEN, 0.8F), at.x, at.y + low, at.z, 3, 0.4, 0.3, 0.4, 0.02);
		}
		if (t == CLEANSE) {
			for (Mark m : ORDER) {
				if (Combat.unmark(to, m)) {
					level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, m.color, 0.8F), to.getX(), to.getY() + 0.6, to.getZ(), 3, 0.3, 0.2, 0.3, 0.1);
					break;
				}
			}
		}
		if (t % 20 == 1) {
			SpellFx.ownSound(level, p.position(), "life_thread.hum", 0.35F, 1F);
		}
		if (s.ally == null) {
			loop(ctx, s, t);
		} else {
			stretch(ctx, s, t);
		}
	}

	// ---------- Dessin ----------

	/** Le fil tendu, en vague douce, du bâton à la poitrine de l'allié. */
	private static void stretch(SpellContext ctx, State s, int t) {
		Vec3 a = SpellFx.hand(ctx.caster(), 0.9, 0.55, 0.6);
		Vec3 b = chest(s.ally);
		Vec3 line = b.subtract(a);
		double len = line.length();
		if (len < 0.4) {
			return;
		}
		Vec3 dir = line.scale(1 / len);
		Vec3 side = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize();
		float grown = Math.min(1F, t / 4F);
		double wave = Math.min(0.5, len * 0.05) * (s.blind > 0 ? 0.3 : 1);
		Vec3 from = a;
		for (int i = 0; i < SEGMENTS; i++) {
			Vec3 to = point(a, line, side, wave, (i + 1.0) / SEGMENTS * grown, t);
			span(s.thread[i], from, to, t, s.blind > 0 ? 0.35F : i == 0 ? 0.7F : 1.1F); // plus fin près des yeux du lanceur
			from = to;
		}
		float k = t % PULSE / (float) PULSE;
		if (s.pearl != null) {
			s.pearl.moveTo(point(a, line, side, wave, k * grown, t)).pose(new Matrix4f().rotateY(t * 0.2F).scale(0.35F + 0.35F * k));
		}
		for (int i = 0; i < 2; i++) {
			if (s.leaves[i] != null) {
				s.leaves[i].moveTo(i == 0 ? a.add(0, -0.1, 0) : b.add(dir.scale(-0.45))).pose(new Matrix4f().rotateY(t * 0.07F).scale(i == 0 ? 0.25F : 0.75F * grown));
			}
		}
		if (s.ring != null && !s.ring.isRemoved()) {
			s.ring.moveTo(s.ally.position().add(0, 0.07, 0)).setSpin(4F);
		}
		if (t % 2 == 0) {
			Vec3 on = point(a, line, side, wave, 0.25 + 0.75 * ctx.level().getRandom().nextDouble(), t);
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, ctx.color(), 0.7F), on.x, on.y, on.z, 2, 0.08, 0.08, 0.08, 0.01);
		}
	}

	private static Vec3 point(Vec3 a, Vec3 line, Vec3 side, double wave, double k, int t) {
		double in = Math.sin(Math.PI * k);
		return a.add(line.scale(k)).add(side.scale(wave * in * Math.sin(k * 7 - t * 0.18))).add(0, -wave * 0.6 * in * Math.cos(k * 5 - t * 0.13), 0);
	}

	/** Un tronçon (3 blocs de long à l'échelle 1) entre deux points. */
	private static void span(FxModel m, Vec3 from, Vec3 to, int t, float width) {
		double len = from.distanceTo(to);
		if (m == null || len < 1.0E-3) {
			return;
		}
		m.moveTo(from.add(to).scale(0.5)).pose(new Matrix4f().rotate(ThunderDragonSpell.facing(to.subtract(from))).scale(width, width, (float) (len / 3 * 1.02)));
	}

	/** Sans allié : le fil fait une boucle aux genoux du lanceur, loin de ses yeux. */
	private static void loop(SpellContext ctx, State s, int t) {
		Vec3 c = ctx.caster().position();
		double r = 0.4 + 0.75 * Math.min(1, t / 6.0);
		for (int i = 0; i < SEGMENTS; i++) {
			span(s.thread[i], around(c, r, i, t), around(c, r, i + 1, t), t, 0.6F);
		}
		if (s.pearl != null) {
			s.pearl.moveTo(around(c, r, -t * 0.35, t)).pose(new Matrix4f().rotateY(t * 0.2F).scale(0.55F));
		}
		if (t % 3 == 0) {
			Vec3 on = around(c, r, ctx.level().getRandom().nextDouble() * SEGMENTS, t);
			ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, ctx.color(), 0.7F), on.x, on.y, on.z, 2, 0.08, 0.08, 0.08, 0.01);
		}
	}

	private static Vec3 around(Vec3 c, double r, double i, int t) {
		double a = Math.PI * 2 * i / SEGMENTS + t * 0.12;
		return c.add(Math.cos(a) * r, 0.5 + 0.12 * Math.sin(a * 2), Math.sin(a) * r);
	}

	// ---------- Fin ----------

	private static void snap(SpellContext ctx, State s) {
		s.broken = true;
		ctx.end();
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s == null) {
			return;
		}
		TIED.values().remove(ctx);
		if (s.ally != null && (s.broken || reason == EndReason.CANCELLED || reason == EndReason.DIED)) {
			Vec3 a = SpellFx.staffTip(ctx.caster());
			SpellFx.ownSound(ctx.level(), a, "life_thread.snap", 0.9F, 1F);
			for (int i = 1; i <= 3; i++) {
				Vec3 at = a.lerp(chest(s.ally), i / 4.0);
				ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 0.8F), at.x, at.y, at.z, 4, 0.1, 0.1, 0.1, 0.15);
			}
		}
	}
}
