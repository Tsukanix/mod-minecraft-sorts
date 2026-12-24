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
import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Ramparts;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellCaster;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellControls;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.spell.SpellTiers;
import com.tsukanix.arcanum.summon.Summon;
import com.tsukanix.arcanum.summon.SummonPose;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Cohorte de pierre (docs/FICHES-SORTS.md, n° 28) — PRIMED, tier 4, invocation.
 *
 * <p>Cinquante soldats de calcaire sortent d'un quadrillage de lumière, en cinq rangs de dix, et marchent vers le regard du lanceur :
 * leurs boucliers arrêtent les tirs venus de face. Clic gauche : halte ou marche. Q (ou {@link #AUTO} ticks) : les lances
 * s'abaissent {@link #WARN} ticks, puis tous chargent sur {@code 24} blocs. Chacun ne frappe qu'une fois, puis se brise.
 * On peut lancer d'autres sorts pendant la marche.
 */
public class StoneCohortSpell extends Spell {
	static final int CAST = 50;
	private static final SpellStats STATS = SpellStats.primed(70, CAST, 560, 28);
	static final int RANKS = 5;
	static final int FILES = 10;
	/** Fin de la levée ; charge sans ordre ; annonce ; durée de la charge ; fin des dernières poussières. */
	static final int RISEN = 90;
	static final int AUTO = 410;
	static final int WARN = 10;
	static final int CHARGE = 30;
	private static final int TAIL = 34;
	static final float DAMAGE = 8;
	/** Coups au plus sur une même victime. */
	static final int MAX_HITS = 25;
	/** Au Colisée, le plafond est atteint dès ce nombre de coups : un ou deux soldats peuvent manquer leur cible. */
	private static final int FULL_HITS = 20;
	static final float HEALTH = 40;
	static final float HEALTH_ARENA = 12;
	static final double PACE = 0.25;
	static final double RUN = 0.8;
	private static final float TURN = 2;
	private static final double AHEAD = 9;
	private static final double SIDE_GAP = 2.1;
	private static final double RANK_GAP = 2.3;
	private static final double SCALE = 1.35;
	/** Largeur balayée de part et d'autre de l'axe pendant la charge. */
	private static final double SWEEP = 11.5;
	/** Tirs droits de nos sorts (tiers 1 à 3) que les boucliers arrêtent, en plus des flèches et boules de feu. */
	private static final Set<String> SHOTS = Set.of("ember", "scarlet_shot", "steel_fan", "wind_crescent", "thunder_lance", "sunpiercer");
	private static final int STONE = 0xCFC7B4;
	private static final int MOSS = 0x7E9A63;
	private static final int EYES = 0x8FE8FF;
	/** Cohortes debout : pour les boucliers. */
	private static final List<SpellContext> STANDING = new ArrayList<>();

	public StoneCohortSpell() {
		super(Arcanum.id("stone_cohort"));
	}

	/** Q ordonne la charge même si un autre sort est en main. */
	public static void init() {
		SpellControls.register(p -> marching(p) != null, p -> {
			SpellContext ctx = marching(p);
			if (ctx != null) {
				ctx.spell().onAbility(ctx);
			}
		});
	}

	private static SpellContext marching(ServerPlayer p) {
		for (SpellContext ctx : SpellCaster.background(p)) {
			if (ctx.spell() instanceof StoneCohortSpell && ((State) ctx.state()).chargeAt < 0 && ctx.activeTicks() >= RISEN) {
				return ctx;
			}
		}
		return null;
	}

	@Override
	public CastMode mode() {
		return CastMode.PRIMED;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	/** La cohorte marche seule : le lanceur peut préparer sa charge avec un autre sort. */
	@Override
	public boolean combo() {
		return true;
	}

	private static final class State {
		final FxModel[] cells = new FxModel[RANKS * FILES];
		Vec3 center = Vec3.ZERO;
		float yaw;
		final Summon[] men = new Summon[RANKS * FILES];
		boolean halted;
		/** Tick où les lances s'abaissent ; -1 : pas encore. */
		int chargeAt = -1;
		boolean raised;
		boolean crumbled;
		final Map<LivingEntity, Integer> hits = new HashMap<>();
		final Set<LivingEntity> struck = new HashSet<>();
		int crashes;
		int broken;
		final SpellMusic.SpellScore music = new SpellMusic.SpellScore(SpellMusic.COHORT_RISE, RISEN, SpellMusic.COHORT_MARCH, 4000, SpellMusic.COHORT_CHARGE);
	}

	private static Vec3 heading(float yaw) {
		return Vec3.directionFromRotation(0, yaw);
	}

	/** Place du soldat {@code i} : rang 0 devant. */
	private static Vec3 slot(Vec3 center, float yaw, int i) {
		Vec3 f = heading(yaw);
		double side = (i % FILES - (FILES - 1) / 2.0) * SIDE_GAP;
		double along = ((RANKS - 1) / 2.0 - i / FILES) * RANK_GAP;
		return center.add(f.scale(along)).add(-f.z * side, 0, f.x * side);
	}

	/** Ticks avant que ce soldat commence à sortir : par rang, puis de gauche à droite. */
	private static int delay(int i) {
		return i / FILES * 2 + i % FILES * 2 / 3;
	}

	// ---------- Levée ----------

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		ctx.fx().allowUpTo(128); // cinquante cases, puis les éclats
		s.music.start(ctx.level(), ctx.caster(), 64);
		SpellFx.sound(ctx.level(), ctx.caster().position(), "block.deepslate.place", 1.2F, 0.5F);
	}

	/** Le sol se quadrille devant le lanceur, case par case ; il suit encore son regard. */
	private static void grid(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		s.yaw = ctx.caster().getYRot();
		s.center = ctx.caster().position().add(heading(s.yaw).scale(AHEAD));
		for (int i = 0; i < s.cells.length; i++) {
			int born = 2 + i * (CAST - 8) / s.cells.length;
			if (t < born || t % 2 != 0 && t != born) {
				continue;
			}
			Vec3 at = SpellFx.ground(level, slot(s.center, s.yaw, i), 4, 6).add(0, 0.07, 0);
			float k = Math.min(1, (t - born) / 6F);
			Matrix4f pose = new Matrix4f().rotateY(-(float) Math.toRadians(s.yaw)).scale((float) (SIDE_GAP / 3) * (0.3F + 0.7F * k), 1, (float) (RANK_GAP / 3) * (0.3F + 0.7F * k));
			if (s.cells[i] == null) {
				s.cells[i] = ctx.fx().model("cohort_cell", at, pose, 0xFFFFFF, 3F);
				if (s.cells[i] == null) {
					continue;
				}
				s.cells[i].everyTick().interpolation(2);
				if (i % 3 == 0) {
					SpellFx.sound(level, at, "block.stone.break", 0.9F, 0.5F + 0.008F * i);
				}
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, STONE, 0.9F), at.x, at.y + 0.1, at.z, 3, 0.7, 0.05, 0.7, 0.02);
			} else {
				s.cells[i].moveTo(at).pose(pose);
			}
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		ctx.keepAlive();
		ctx.useControls();
		grid(ctx, s, CAST);
		int color = p.getTeamColor() == 0xFFFFFF ? 0xF4EAD0 : p.getTeamColor();
		float health = Colosseum.decides(p) ? HEALTH_ARENA : HEALTH;
		for (int i = 0; i < s.men.length; i++) {
			Vec3 at = SpellFx.ground(level, slot(s.center, s.yaw, i), 4, 6);
			if (!level.isLoaded(BlockPos.containing(at))) {
				continue;
			}
			// Une bannière au bout de chaque rang extérieur.
			Summon man = new Summon(Summon.SOLDIER, level).setup(ctx, health, SCALE, i == 0 || i == FILES - 1 ? 1 : 0, color, delay(i))
				.shield(0.5F).onStopped(hit -> clang(level, hit)).onBroken(m -> shatter(ctx, s, m, true));
			man.snapTo(at.x, at.y, at.z, s.yaw, 0);
			man.face(s.yaw, 0);
			man.gesture(SummonPose.RISE, 26);
			level.addFreshEntity(man);
			s.men[i] = man;
		}
		STANDING.add(ctx);
		ScreenFx.shake(level, s.center, 30, 0.5F, 36);
		SpellFx.sound(level, s.center, "entity.warden.emerge", 1.2F, 0.6F);
	}

	private static void rise(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		int u = t - CAST;
		for (int i = 0; i < s.men.length; i++) {
			Summon man = s.men[i];
			if (man == null || man.isRemoved()) {
				continue;
			}
			man.walk(Vec3.ZERO);
			int from = delay(i);
			if (u == from + 2) {
				Vec3 at = man.position();
				if (i % 4 == 0) {
					SpellFx.sound(level, at, "block.deepslate.break", 1.6F, 0.55F + 0.005F * i);
				}
				if (i % 2 == 0) {
					double a = level.getRandom().nextDouble() * Math.PI * 2;
					ctx.fx().debrisThrown((i % 4 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE).defaultBlockState(), at.add(0, 0.3, 0),
						new Vec3(Math.cos(a) * 0.12, 0.28, Math.sin(a) * 0.12), 24, 0.35F);
				}
				if (s.cells[i] != null) {
					s.cells[i].close(14);
					s.cells[i] = null;
				}
			}
			if (u >= from && u <= from + 22 && u % 4 == i % 4) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, i % 3 == 0 ? MOSS : STONE, 1.3F), true, true, man.getX(), man.getY() + 0.2, man.getZ(), 3, 0.6, 0.15, 0.6, 0.04);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, EYES, 0.7F), man.getX(), man.getY() + 0.3, man.getZ(), 1, 0.5, 0.1, 0.5, 0.05);
			}
		}
	}

	// ---------- Marche ----------

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		int t = ctx.activeTicks();
		s.music.tick(level);
		if (ctx.isHeld()) {
			grid(ctx, s, t);
			return;
		}
		if (t < RISEN) {
			rise(ctx, s, t);
			return;
		}
		if (!s.raised) {
			s.raised = true;
			gesture(s, SummonPose.MARCH, 20);
			SpellFx.ownSound(level, s.center, "stone_cohort.step", 2.5F, 0.9F);
		}
		if (s.chargeAt < 0 && t >= AUTO) {
			lances(ctx, s, t);
		}
		int c = s.chargeAt < 0 ? -1 : t - s.chargeAt;
		if (c < 0) {
			march(ctx, s, t);
		} else if (c < WARN) {
			hold(s);
		} else if (c < WARN + CHARGE) {
			if (c == WARN) {
				gesture(s, SummonPose.CHARGE, CHARGE);
				ScreenFx.shake(level, s.center, 26, 0.5F, CHARGE);
				SpellFx.sound(level, s.center, "entity.ravager.roar", 1.4F, 0.55F);
			}
			charge(ctx, s, c - WARN);
		} else if (!s.crumbled) {
			s.crumbled = true; // ceux qui n'ont rien touché redeviennent poussière
			for (Summon man : s.men) {
				if (man != null && !man.isRemoved()) {
					man.vanish();
					shatter(ctx, s, man, false);
				}
			}
		} else if (c >= WARN + CHARGE + TAIL) {
			ctx.end();
		}
		if (c < WARN + CHARGE) {
			shields(ctx, s);
			if (alive(s) == 0 && c < WARN + CHARGE - 1) {
				// Tous brisés avant l'heure : la fin de la musique, et c'est tout.
				if (s.chargeAt < 0) {
					s.music.stop(level);
				}
				s.chargeAt = t - WARN - CHARGE;
			}
		}
	}

	private static int alive(State s) {
		int n = 0;
		for (Summon man : s.men) {
			n += man != null && !man.isRemoved() ? 1 : 0;
		}
		return n;
	}

	private static void gesture(State s, SummonPose pose, int ticks) {
		for (Summon man : s.men) {
			if (man != null && !man.isRemoved()) {
				man.gesture(pose, ticks);
			}
		}
	}

	private static void hold(State s) {
		for (Summon man : s.men) {
			if (man != null && !man.isRemoved()) {
				man.walk(Vec3.ZERO);
			}
		}
	}

	private static void march(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		ServerPlayer p = ctx.caster();
		s.yaw += Math.clamp(Mth.wrapDegrees(p.getYRot() - s.yaw), -TURN, TURN);
		Vec3 next = s.center.add(heading(s.yaw).scale(PACE));
		double now = Math.hypot(s.center.x - p.getX(), s.center.z - p.getZ());
		double then = Math.hypot(next.x - p.getX(), next.z - p.getZ());
		boolean far = then > STATS.range() - RANK_GAP && then > now;
		double late = 0;
		int n = 0;
		for (int i = 0; i < s.men.length; i++) {
			Summon man = s.men[i];
			if (man == null || man.isRemoved()) {
				continue;
			}
			Vec3 gap = slot(s.center, s.yaw, i).subtract(man.position()).multiply(1, 0, 1);
			double d = gap.length();
			late += d;
			n++;
			man.face(s.yaw, 0);
			man.walk(d < 0.02 ? Vec3.ZERO : gap.scale(Math.min(1, PACE * 1.5 / d)));
		}
		// Le centre attend ceux qu'un mur retient, et ne sort jamais du monde chargé.
		if (!s.halted && !far && n > 0 && late / n < 2.2 && level.isLoaded(BlockPos.containing(next))) {
			s.center = next;
			if ((t - RISEN) % 10 == 0) {
				step(level, s);
			}
		}
	}

	/** Un pas : cinquante pieds, un seul choc, un peu de poussière. */
	private static void step(ServerLevel level, State s) {
		SpellFx.ownSound(level, s.center, "stone_cohort.step", 2.2F, 0.96F + 0.08F * level.getRandom().nextFloat());
		ScreenFx.shake(level, s.center, 14, 0.12F, 4);
		for (Summon man : s.men) {
			if (man != null && !man.isRemoved()) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, STONE, 0.7F), man.getX(), man.getY() + 0.08, man.getZ(), 1, 0.3, 0.02, 0.3, 0.01);
			}
		}
	}

	/** Clic gauche : halte, ou en avant. */
	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		if (!s.raised || s.chargeAt >= 0) {
			return;
		}
		s.halted = !s.halted;
		gesture(s, s.halted ? SummonPose.STAND : SummonPose.MARCH, 20);
		SpellFx.ownSound(ctx.level(), s.center, "stone_cohort.step", 2.5F, s.halted ? 0.7F : 1.1F);
	}

	/** Q : la charge. */
	@Override
	public void onAbility(SpellContext ctx) {
		State s = ctx.state();
		if (s.raised && s.chargeAt < 0) {
			lances(ctx, s, ctx.activeTicks());
		}
	}

	// ---------- Boucliers ----------

	/** Une recherche par rang : les flèches et boules de feu adverses venues de face s'écrasent sur les boucliers. */
	private static void shields(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		Vec3 f = heading(s.yaw);
		for (int r = 0; r < RANKS; r++) {
			AABB box = null;
			for (int i = r * FILES; i < (r + 1) * FILES; i++) {
				Summon man = s.men[i];
				if (man != null && !man.isRemoved()) {
					box = box == null ? man.getBoundingBox() : box.minmax(man.getBoundingBox());
				}
			}
			if (box == null) {
				continue;
			}
			for (Projectile q : level.getEntitiesOfClass(Projectile.class, box.inflate(1.6, 0.4, 1.6))) {
				Vec3 v = q.getDeltaMovement();
				if (v.lengthSqr() < 0.01 || v.dot(f) >= 0 || q.isRemoved() || q.getOwner() == null || !enemy(ctx, q.getOwner()) || cover(s, q.position(), 1.4) == null) {
					continue;
				}
				clang(level, q.position());
				Summon.stop(q);
			}
		}
	}

	private static boolean enemy(SpellContext ctx, Entity e) {
		return e instanceof Player p ? p != ctx.caster() && p.canHarmPlayer(ctx.caster()) : !(e instanceof Summon m && m.owner() == ctx.caster());
	}

	/** Le soldat dont le bouclier couvre ce point (écart de côté d'au plus {@code reach}), ou null. */
	private static Summon cover(State s, Vec3 at, double reach) {
		Vec3 f = heading(s.yaw);
		for (Summon man : s.men) {
			if (man == null || man.isRemoved()) {
				continue;
			}
			Vec3 to = at.subtract(man.position());
			if (Math.abs(to.x * -f.z + to.z * f.x) <= reach && Math.abs(to.dot(f)) < 1.8 && to.y > -0.3 && to.y < 3) {
				return man;
			}
		}
		return null;
	}

	/**
	 * Appelé avant chaque coup de sort. Vrai : un tir droit de tier 1 à 3 venu de face visait quelqu'un du camp de la cohorte,
	 * et un bouclier est sur sa route.
	 */
	public static boolean covers(SpellContext attack, LivingEntity target) {
		if (STANDING.isEmpty() || target instanceof Summon || !SHOTS.contains(attack.spell().id().getPath()) || SpellTiers.of(attack.spell()) > 3) {
			return false;
		}
		Vec3 from = attack.caster().getEyePosition();
		Vec3 to = target.getBoundingBox().getCenter();
		for (SpellContext ctx : STANDING) {
			State s = ctx.state();
			if (ctx.level() != attack.level() || !enemy(ctx, attack.caster()) || target != ctx.caster() && attack.canAffect(target) && enemy(ctx, target)) {
				continue;
			}
			Vec3 f = heading(s.yaw);
			Vec3 line = to.subtract(from);
			double speed = line.dot(f);
			if (speed > -0.2) {
				continue; // tir venu du dos ou du côté
			}
			for (int r = 0; r < RANKS; r++) {
				double k = slot(s.center, s.yaw, r * FILES).subtract(from).dot(f) / speed;
				if (k > 0 && k < 1) {
					Vec3 at = from.add(line.scale(k));
					if (cover(s, at, 1.4) != null) {
						clang(attack.level(), at);
						return true;
					}
				}
			}
		}
		return false;
	}

	private static void clang(ServerLevel level, Vec3 at) {
		SpellFx.ownSound(level, at, "stone_cohort.shield", 1.4F, 0.9F + 0.2F * level.getRandom().nextFloat());
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, EYES, 1F), at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0.2);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, STONE, 0.7F), at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.03);
	}

	// ---------- Charge ----------

	private static void lances(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		s.chargeAt = t;
		gesture(s, SummonPose.LANCES, WARN);
		s.music.finish(level);
		Vec3 f = heading(s.yaw);
		Vec3 front = SpellFx.ground(level, s.center.add(f.scale(RANK_GAP * (RANKS - 1) / 2)), 3, 6);
		Danger.lane(level, front, RUN * CHARGE, SWEEP * 2, s.yaw, WARN + 6, ctx.caster());
		SpellFx.sound(level, s.center, "block.grindstone.use", 1.6F, 0.5F);
		for (Summon man : s.men) {
			if (man != null && !man.isRemoved()) {
				Vec3 tip = man.position().add(f.scale(2)).add(0, 1.9, 0);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, EYES, 1.1F), true, true, tip.x, tip.y, tip.z, 1, 0.05, 0.05, 0.05, 0.08);
			}
		}
	}

	private static void charge(SpellContext ctx, State s, int c) {
		ServerLevel level = ctx.level();
		Vec3 f = heading(s.yaw);
		Vec3 side = new Vec3(-f.z, 0, f.x);
		s.center = s.center.add(f.scale(RUN));
		AABB lane = new AABB(s.center, s.center).inflate(17, 4, 17);
		List<LivingEntity> foes = level.getEntitiesOfClass(LivingEntity.class, lane, e -> ctx.canAffect(e) && !(e instanceof Summon m && m.owner() == ctx.caster()));
		foes.removeIf(e -> Math.abs(e.position().subtract(s.center).dot(side)) > SWEEP + e.getBbWidth() / 2);
		for (int i = 0; i < s.men.length; i++) {
			Summon man = s.men[i];
			if (man == null || man.isRemoved()) {
				continue;
			}
			// Il court droit, et se rabat sur l'ennemi le plus proche devant lui.
			LivingEntity goal = null;
			double best = Double.MAX_VALUE;
			for (LivingEntity e : foes) {
				Vec3 to = e.position().subtract(man.position());
				double along = to.dot(f);
				if (along > -0.6 && to.y < 1 && to.lengthSqr() < best && s.hits.getOrDefault(e, 0) < MAX_HITS && e.isAlive()) {
					best = to.lengthSqr();
					goal = e;
				}
			}
			double shift = goal == null ? 0 : Math.clamp(goal.position().subtract(man.position()).dot(side), -0.45, 0.45);
			boolean arrived = goal != null && Math.sqrt(best) < 0.9 + goal.getBbWidth() / 2 + RUN;
			man.face(s.yaw, 0);
			double done = man.walk(f.scale(RUN).add(side.scale(shift)));
			if (arrived && goal.getY() < man.getY() + 1 && goal.getY() + goal.getBbHeight() > man.getY()) {
				hit(ctx, s, man, goal, f);
			} else if (done < RUN * 0.3) {
				Ramparts.blast(ctx, man.position().add(f), 1.2); // un mur : il s'y brise
				man.vanish();
				shatter(ctx, s, man, true);
			} else if (c % 4 == i % 4) {
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, STONE, 1.2F), true, true, man.getX(), man.getY() + 0.15, man.getZ(), 3, 0.3, 0.05, 0.3, 0.03);
			}
		}
		if (c % 4 == 0) {
			SpellFx.ownSound(level, s.center, "stone_cohort.step", 2.6F, 1.25F);
		}
	}

	private static void hit(SpellContext ctx, State s, Summon man, LivingEntity e, Vec3 f) {
		int n = s.hits.merge(e, 1, Integer::sum);
		SpellFx.again(e, s.struck);
		ctx.blast(e, DAMAGE, 1F / FULL_HITS, 0, 1);
		if (!Control.immune(e)) {
			SpellFx.push(e, f.scale(n == 1 ? 0.35 : 0.02).add(0, n == 1 ? 0.12 : 0, 0));
		}
		man.vanish();
		shatter(ctx, s, man, true);
		ServerLevel level = ctx.level();
		Vec3 at = e.getBoundingBox().getCenter();
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, EYES, 1.3F), true, true, at.x, at.y, at.z, 4, 0.3, 0.4, 0.3, 0.4);
		if (s.crashes++ % 8 == 0) {
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, 0xF4EAD0, 1F), true, true, at.x, e.getY() + 0.12, at.z, 0, 4.5, 0, 0, 1);
			ScreenFx.shake(level, at, 20, 0.9F, 8);
			ScreenFx.flash(level, at, 12, 0.12F, 0xF4EAD0);
		}
	}

	/** Il se brise en blocs et en poussière ({@code hard}), ou retombe en sable. */
	private static void shatter(SpellContext ctx, State s, Summon man, boolean hard) {
		ServerLevel level = ctx.level();
		Vec3 at = man.position();
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, STONE, hard ? 1.8F : 1.5F), true, true, at.x, at.y + 1.3, at.z, hard ? 5 : 3, 0.35, 0.8, 0.35, hard ? 0.09 : 0.02);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, EYES, 0.9F), true, true, at.x, at.y + 1.6, at.z, hard ? 2 : 1, 0.3, 0.6, 0.3, 0.12);
		boolean heard = s.broken++ % 3 == 0;
		if (hard) {
			if (heard) {
				SpellFx.ownSound(level, at, "stone_cohort.break", 2F, 0.85F + 0.3F * level.getRandom().nextFloat());
			}
			for (int k = 0; k < 3; k++) {
				double a = level.getRandom().nextDouble() * Math.PI * 2;
				ctx.fx().debrisThrown((k == 0 ? Blocks.MOSSY_COBBLESTONE : k == 1 ? Blocks.STONE : Blocks.DIORITE).defaultBlockState(), at.add(0, 0.8 + 0.6 * k, 0),
					heading(man.getYRot()).scale(0.2).add(Math.cos(a) * 0.16, 0.22 + 0.06 * k, Math.sin(a) * 0.16), 26, 0.42F);
			}
		} else if (heard) {
			SpellFx.sound(level, at, "block.sand.break", 1.3F, 0.6F);
		}
	}

	// ---------- Fin ----------

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		STANDING.remove(ctx);
		if (s == null) {
			return;
		}
		for (Summon man : s.men) {
			if (man != null && !man.isRemoved()) {
				man.vanish();
				ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, STONE, 1.5F), man.getX(), man.getY() + 1.2, man.getZ(), 3, 0.3, 0.7, 0.3, 0.02);
			}
		}
		if (s.chargeAt < 0) {
			s.music.stop(ctx.level());
		}
	}
}
