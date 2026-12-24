package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Ramparts;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;

/**
 * Faille (docs/DESIGN-SORTS.md §7.3, n° 10) — SEQUENCE. Inspiré de « Cleave ».
 *
 * <p><b>Tracé</b> (clic droit maintenu, 8 s max) : le lanceur est immobilisé, les entités autour très ralenties.
 * On dessine avec le <b>regard</b> (demande de Tommy-Jean) : clic gauche enfoncé = début du trait là où l'on regarde,
 * on tourne la tête, relâché = fin du trait (le clic-clic marche aussi). 3 traits au plus, dans n'importe quelle
 * direction : vers le ciel, sur l'horizon, vers le sol, à l'horizontale comme à la verticale. Chaque trait est
 * dessiné en trait plein rouge sur une sphère de {@value #PREVIEW_RADIUS} blocs autour du lanceur.
 *
 * <p><b>Coupe</b> (relâchement du clic droit) : pour chaque trait, une lame rouge pleine jaillit du corps du lanceur
 * jusqu'à {@value #REACH} blocs, puis balaie le trait. Tout ce qu'elle traverse dans ce secteur est tranché :
 * une fente de 3 blocs de large, de 2 à {@value #REACH} blocs du lanceur (arbres, montagnes, ciel…),
 * entités 14 dégâts (×2,5) par coupe qui les traverse. Le trait reste dessiné en rouge à {@value #REACH} blocs
 * (la coupe « dans le ciel ») un moment après la fin.
 */
public class RiftSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(40, 40, 0, 300, 0, 0, 0, 0, 100);
	static final int MAX_TRACE_TICKS = 160;
	static final int MAX_LINES = 3;
	static final double SLOW_RADIUS = 24;
	/** Portée de la coupe autour du lanceur (demande de Tommy-Jean). */
	static final double REACH = 100;
	/**
	 * Vague 15 (demande de Tsukanix) : dès que la lame touche un bloc, la coupe continue {@value #BEYOND} blocs plus loin
	 * dans la même direction (même fente, mêmes dégâts) : on tranche une montagne de part en part.
	 */
	static final double BEYOND = 200;
	/** Rien n'est coupé à moins de 2 blocs des yeux. */
	static final double MIN_REACH = 2.0;
	/** Demi-épaisseur de la fente et de la zone de dégâts : 3 blocs de large (demande de Tommy-Jean). */
	static final double HALF_THICKNESS = 1.5;
	/** Pas des échantillons à travers l'épaisseur (moins d'un bloc : aucun bloc sauté). */
	static final double THICKNESS_STEP = 0.75;
	/** Pas d'échantillonnage du secteur coupé (blocs). */
	static final double STEP = 0.6;
	static final float CUT_DAMAGE = 21;
	/** Rayon de la sphère sur laquelle on voit les traits pendant le tracé. */
	static final double PREVIEW_RADIUS = 12;
	/** En dessous, ce n'est pas un trait (simple clic : le clic-clic prend le relais). */
	static final double MIN_ANGLE = Math.toRadians(3);
	/** Au-delà, le trait est ambigu (demi-tour complet) : refusé. */
	static final double MAX_ANGLE = Math.toRadians(175);
	/** Un trait plein par tranche de 12° (cordes de l'arc). */
	static final double SEGMENT_ANGLE = Math.toRadians(12);
	static final int PREVIEW_SEGMENTS = 6;
	static final int TRAIL_SEGMENTS = 8;
	/** Largeur des traits (le modèle, halo compris, fait trois quarts de bloc). */
	static final float PREVIEW_THICKNESS = 0.8F;
	static final float TRAIL_THICKNESS = 5F;
	/** Vitesse de balayage de la lame (radians par tick) ; une coupe dure au moins {@link #MIN_SWEEP_TICKS} ticks. */
	static final double SWEEP_RAD_PER_TICK = 0.16;
	static final int MIN_SWEEP_TICKS = 4;
	/** La lame jaillit du corps (0 → 100 blocs) en 3 ticks, se rétracte en 4 entre deux coupes. */
	static final int EXTEND_TICKS = 3;
	static final int GAP_TICKS = 4;
	/** Les traits rouges dans le ciel restent 1,5 s après la dernière coupe. */
	static final int LINGER_TICKS = 30;
	static final int MAX_SHARDS = 12;
	static final int MAX_SPARKS_PER_TICK = 24;
	/** La lame part à deux blocs et demi du torse et s'élargit avec la distance : rien ne bouche la vue du lanceur. */
	private static final double BLADE_FROM = 2.5;
	private static final float BLADE_WIDTH = 4.6F;

	public RiftSpell() {
		super(Arcanum.id("rift"));
	}

	@Override
	public boolean combo() {
		return true;
	}

	@Override
	public CastMode mode() {
		return CastMode.SEQUENCE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	/** Un trait : origine (les yeux), directions de début et de fin, et le plan de coupe qui va de l'une à l'autre. */
	private static final class Cut {
		final Vec3 origin;
		final Vec3 a;
		/** Dans le plan de coupe, perpendiculaire à {@link #a}, du côté de la fin du trait. */
		final Vec3 side;
		final Vec3 normal;
		final double angle;
		final List<FxModel> preview = new ArrayList<>();
		final List<FxModel> trail = new ArrayList<>();
		final LongOpenHashSet visited = new LongOpenHashSet();
		final Set<Integer> hit = new HashSet<>();

		Cut(Vec3 origin, Vec3 a, Vec3 side, double angle) {
			this.origin = origin;
			this.a = a;
			this.side = side;
			this.normal = a.cross(side).normalize();
			this.angle = angle;
		}

		Vec3 dir(double phi) {
			return RiftSpell.dir(a, side, phi);
		}
	}

	private enum Phase {
		EXTEND, SWEEP, GAP, LINGER
	}

	private static final class State {
		final List<Cut> cuts = new ArrayList<>();
		/** Trait en cours de tracé (clic gauche enfoncé) : direction de départ et origine, sinon null. */
		Vec3 dragStart;
		Vec3 dragOrigin;
		final List<FxModel> live = new ArrayList<>();
		// Coupe animée
		boolean sweeping;
		int cutIndex;
		Phase phase;
		int phaseTicks;
		int sweepTicks;
		double cutPhi;
		FxModel blade;
		int shards;
	}

	@Override
	public void onPress(SpellContext ctx) {
		ctx.setState(new State());
		ctx.fx().allowUpTo(64);
		SpellFx.sound(ctx.level(), ctx.caster().position(), "block.beacon.power_select", 1.0F, 1.8F);
	}

	// ---------- Géométrie ----------

	private static Vec3 look(SpellContext ctx) {
		return ctx.caster().getLookAngle().normalize();
	}

	private static double angle(Vec3 a, Vec3 b) {
		return Math.acos(Math.clamp(a.dot(b), -1.0, 1.0));
	}

	/** Perpendiculaire à {@code a} dans le plan (a, b), du côté de b ; null si a et b sont alignés. */
	private static Vec3 side(Vec3 a, Vec3 b) {
		Vec3 n = a.cross(b);
		if (n.lengthSqr() < 1.0E-8) {
			return null;
		}
		return n.normalize().cross(a).normalize();
	}

	private static Vec3 dir(Vec3 a, Vec3 side, double phi) {
		return a.scale(Math.cos(phi)).add(side.scale(Math.sin(phi)));
	}

	private static Vec3 chest(ServerPlayer caster) {
		return caster.position().add(0, caster.getBbHeight() * 0.6, 0);
	}

	/** Particule visible de loin (jusqu'à 512 blocs, même avec les particules réduites). */
	private static void far(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double spread, double speed) {
		level.sendParticles(particle, true, true, at.x, at.y, at.z, count, spread, spread, spread, speed);
	}

	/** Un trait de {@code p0} à {@code p1}, une face tournée vers {@code center}. */
	private static Matrix4f strip(Vec3 p0, Vec3 p1, Vec3 center, float thickness) {
		Vec3 x = p1.subtract(p0);
		Vec3 z = center.subtract(p0.lerp(p1, 0.5)).normalize();
		Vec3 y = z.cross(x).normalize().scale(thickness);
		x = x.scale(1.01 / 3); // le modèle fait trois blocs
		z = z.scale(thickness);
		return new Matrix4f((float) x.x, (float) x.y, (float) x.z, 0, (float) y.x, (float) y.y, (float) y.z, 0, (float) z.x, (float) z.y, (float) z.z, 0, 0, 0, 0, 1);
	}

	/**
	 * Arc de cercle en traits pleins (une corde par tranche de 12°), de {@code a} sur {@code angle} radians, dessiné
	 * jusqu'à {@code upTo}. Crée, déplace ou efface les traits de {@code beams} pour qu'ils suivent.
	 */
	private static void syncArc(SpellContext ctx, List<FxModel> beams, Vec3 center, Vec3 a, Vec3 side, double angle,
			double radius, float thickness, int maxSegments, double upTo) {
		int n = angle < 1.0E-3 ? 0 : Math.clamp((long) Math.ceil(angle / SEGMENT_ANGLE), 1, maxSegments);
		int used = 0;
		for (int i = 0; i < n; i++) {
			double s0 = angle * i / n;
			if (s0 >= upTo) {
				break;
			}
			double s1 = Math.min(angle * (i + 1) / n, upTo);
			Vec3 p0 = center.add(dir(a, side, s0).scale(radius));
			Vec3 p1 = center.add(dir(a, side, s1).scale(radius));
			if (p0.distanceToSqr(p1) < 1.0E-6) {
				break;
			}
			Vec3 mid = p0.lerp(p1, 0.5);
			Matrix4f pose = strip(p0, p1, center, thickness);
			if (i < beams.size()) {
				beams.get(i).moveTo(mid).pose(pose);
			} else {
				FxModel beam = ctx.fx().model("rift_line", mid, pose, 0xFFFFFF, 10F);
				if (beam == null) {
					break;
				}
				beams.add(beam.everyTick().interpolation(1));
			}
			used = i + 1;
		}
		while (beams.size() > used) {
			beams.remove(beams.size() - 1).swap("rift_line_fade").fade(3);
		}
	}

	private static void clear(List<FxModel> beams, int fadeTicks) {
		for (FxModel beam : beams) {
			beam.swap("rift_line_fade").fade(fadeTicks);
		}
		beams.clear();
	}

	// ---------- Tracé ----------

	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		if (s == null || !ctx.isHeld() || s.sweeping) {
			return;
		}
		Vec3 look = look(ctx);
		if (s.dragStart == null) {
			if (s.cuts.size() >= MAX_LINES) {
				return;
			}
			s.dragStart = look;
			s.dragOrigin = ctx.caster().getEyePosition();
			Vec3 at = s.dragOrigin.add(look.scale(PREVIEW_RADIUS));
			ParticleShapes.burst(ctx.level(), ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, ctx.color(), 1.0F), at, 8, 0.1);
			SpellFx.sound(ctx.level(), ctx.caster().position(), "block.amethyst_block.hit", 1.0F, 1.4F + s.cuts.size() * 0.15F);
		} else {
			finishCut(ctx, s, look, true); // clic-clic : le 2e clic ferme le trait
		}
	}

	@Override
	public void onSecondaryRelease(SpellContext ctx) {
		State s = ctx.state();
		if (s == null || !ctx.isHeld() || s.sweeping || s.dragStart == null) {
			return;
		}
		Vec3 look = look(ctx);
		if (angle(s.dragStart, look) >= MIN_ANGLE) {
			finishCut(ctx, s, look, false);
		}
	}

	/** Ferme le trait en cours. Trop court ou demi-tour : refusé (et effacé si {@code discardIfInvalid}). */
	private static void finishCut(SpellContext ctx, State s, Vec3 end, boolean discardIfInvalid) {
		double angle = angle(s.dragStart, end);
		Vec3 side = side(s.dragStart, end);
		if (side == null || angle < MIN_ANGLE || angle > MAX_ANGLE) {
			if (discardIfInvalid) {
				s.dragStart = null;
				clear(s.live, 3);
				SpellFx.sound(ctx.level(), ctx.caster().position(), "block.fire.extinguish", 0.5F, 1.6F);
			}
			return;
		}
		Cut cut = new Cut(s.dragOrigin, s.dragStart, side, angle);
		cut.preview.addAll(s.live);
		s.live.clear();
		syncArc(ctx, cut.preview, cut.origin, cut.a, cut.side, cut.angle, PREVIEW_RADIUS, PREVIEW_THICKNESS, PREVIEW_SEGMENTS,
			cut.angle);
		s.cuts.add(cut);
		s.dragStart = null;
		ServerLevel level = ctx.level();
		Vec3 at = cut.origin.add(end.scale(PREVIEW_RADIUS));
		SpellFx.sound(level, ctx.caster().position(), "entity.player.attack.sweep", 0.9F, 1.4F);
		ParticleShapes.burst(level, ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, ctx.color(), 1.2F), at, 10, 0.15);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		// Immobilisation du lanceur (pendant le tracé et la coupe) et ralentissement des autres pendant le tracé.
		caster.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 5, 9, false, false));
		if (s.sweeping) {
			tickSweep(ctx, s);
			return;
		}
		if (!ctx.isHeld()) {
			return;
		}
		if (ctx.heldTicks() % 10 == 1) {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(SLOW_RADIUS),
					e -> ctx.canAffect(e))) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 15, 3, false, false));
			}
		}

		Vec3 look = look(ctx);
		// Trait en cours : arc plein du début du glissé jusqu'au regard.
		if (s.dragStart != null) {
			double angle = angle(s.dragStart, look);
			Vec3 side = side(s.dragStart, look);
			if (side == null || angle > MAX_ANGLE) {
				clear(s.live, 2);
			} else {
				syncArc(ctx, s.live, s.dragOrigin, s.dragStart, side, angle, PREVIEW_RADIUS, PREVIEW_THICKNESS, PREVIEW_SEGMENTS,
					angle);
			}
			Vec3 start = s.dragOrigin.add(s.dragStart.scale(PREVIEW_RADIUS));
			level.sendParticles(SpellColors.dust(ctx.color(), 1.4F), start.x, start.y, start.z, 2, 0.04, 0.04, 0.04, 0);
		}
		// Viseur : point rouge là où le regard croise la sphère de tracé.
		Vec3 aim = caster.getEyePosition().add(look.scale(PREVIEW_RADIUS));
		level.sendParticles(SpellColors.dust(ctx.color(), 1.2F), aim.x, aim.y, aim.z, 2, 0.03, 0.03, 0.03, 0);
		level.sendParticles(SoftParticles.CRIT, aim.x, aim.y, aim.z, 1, 0.03, 0.03, 0.03, 0);
		// Braises qui s'échappent des traits posés.
		if (ctx.activeTicks() % 3 == 0) {
			RandomSource random = level.getRandom();
			for (Cut cut : s.cuts) {
				Vec3 p = cut.origin.add(cut.dir(random.nextDouble() * cut.angle).scale(PREVIEW_RADIUS));
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, ctx.color(), 0.7F), p.x, p.y, p.z, 0,
					0, 1, 0, 0.08);
			}
		}

		if (ctx.heldTicks() >= MAX_TRACE_TICKS) {
			startSweep(ctx, s);
		}
	}

	// ---------- Coupe ----------

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		if (s == null || s.sweeping) {
			return;
		}
		startSweep(ctx, s);
	}

	private void startSweep(SpellContext ctx, State s) {
		if (s.dragStart != null) {
			finishCut(ctx, s, look(ctx), true); // relâché les deux clics ensemble : le trait en cours compte
		}
		s.dragStart = null;
		clear(s.live, 2);
		if (s.cuts.isEmpty() || !ctx.spendMana(STATS.manaMin())) {
			ctx.cancel();
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		s.sweeping = true;
		ctx.keepAlive();
		Vec3 at = caster.position();
		SpellFx.sound(level, at, "entity.warden.sonic_boom", 1.0F, 1.6F);
		SpellFx.sound(level, at, "item.trident.riptide_3", 1.2F, 1.3F);
		ScreenFx.flash(level, at, 24, 0.35F, ctx.color());
		ScreenFx.shake(level, at, 24, 0.8F, 6);
		ParticleShapes.burst(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 0.6F), chest(caster), 24, 0.3);
		beginCut(ctx, s);
	}

	private static void beginCut(SpellContext ctx, State s) {
		Cut cut = s.cuts.get(s.cutIndex);
		s.phase = Phase.EXTEND;
		s.phaseTicks = 0;
		s.cutPhi = 0;
		s.sweepTicks = Math.max(MIN_SWEEP_TICKS, (int) Math.ceil(cut.angle / SWEEP_RAD_PER_TICK));
		// Le trait d'aperçu laisse la place à la lame et au trait dans le ciel.
		clear(cut.preview, 4);
		ServerLevel level = ctx.level();
		Vec3 at = ctx.caster().position();
		SpellFx.sound(level, at, "entity.warden.sonic_boom", 0.8F, 1.9F);
		SpellFx.sound(level, at, "item.trident.throw", 1.2F, 0.6F);
		ScreenFx.shake(level, at, 32, 1.2F, 10);
		ScreenFx.flash(level, at, 16, 0.25F, ctx.color());
	}

	private void tickSweep(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		s.phaseTicks++;
		Cut cut = s.cutIndex < s.cuts.size() ? s.cuts.get(s.cutIndex) : null;
		switch (s.phase) {
			case EXTEND -> {
				// La lame jaillit du corps du lanceur jusqu'à 100 blocs, au début du trait.
				double len = REACH * Math.min(1.0, s.phaseTicks / (double) EXTEND_TICKS);
				setBlade(ctx, s, cut.a, len);
				if (s.phaseTicks == 1) {
					ParticleShapes.burst(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 0.6F), chest(caster), 16, 0.35);
				}
				if (s.phaseTicks >= EXTEND_TICKS) {
					s.phase = Phase.SWEEP;
					s.phaseTicks = 0;
				}
			}
			case SWEEP -> {
				double target = cut.angle * Math.min(1.0, s.phaseTicks / (double) s.sweepTicks);
				cutRange(ctx, s, cut, s.cutPhi, target);
				s.cutPhi = target;
				Vec3 d = cut.dir(target);
				setBlade(ctx, s, d, REACH);
				// Le trait dans le ciel (ou sur l'horizon) se dessine derrière la lame, à 100 blocs.
				syncArc(ctx, cut.trail, cut.origin, cut.a, cut.side, cut.angle, REACH, TRAIL_THICKNESS, TRAIL_SEGMENTS, target);
				bladeFx(ctx, d);
				if (s.phaseTicks % 2 == 1) {
					SpellFx.sound(level, caster.position(), "entity.player.attack.sweep", 1.5F, 0.5F + 0.1F * s.phaseTicks);
				}
				if (s.phaseTicks >= s.sweepTicks) {
					s.phase = Phase.GAP;
					s.phaseTicks = 0;
					cut.visited.clear();
					cut.visited.trim();
					SpellFx.sound(level, caster.position(), "entity.generic.explode", 0.7F, 1.6F);
				}
			}
			case GAP -> {
				// La lame rentre dans le corps avant le trait suivant.
				double len = REACH * Math.max(0.0, 1.0 - s.phaseTicks / (double) GAP_TICKS);
				setBlade(ctx, s, cut.dir(cut.angle), len);
				if (s.phaseTicks >= GAP_TICKS) {
					s.cutIndex++;
					if (s.cutIndex < s.cuts.size()) {
						beginCut(ctx, s);
					} else {
						s.phase = Phase.LINGER;
						s.phaseTicks = 0;
						if (s.blade != null) {
							s.blade.close(1);
						}
						SpellFx.sound(level, caster.position(), "block.glass.break", 1.0F, 0.5F);
					}
				}
			}
			case LINGER -> {
				// Les traits restent dans le ciel ; des braises en tombent.
				if (s.phaseTicks % 3 == 0) {
					RandomSource random = level.getRandom();
					for (Cut c : s.cuts) {
						Vec3 p = c.origin.add(c.dir(random.nextDouble() * c.angle).scale(REACH));
						far(level, ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, ctx.color(), 2.0F), p, 2, 0.5, 0.02);
					}
				}
				if (s.phaseTicks >= LINGER_TICKS) {
					ctx.end();
				}
			}
		}
	}

	/** Place la lame : devant le torse du lanceur, le long de {@code d}, jusqu'à {@code length} blocs. */
	private static void setBlade(SpellContext ctx, State s, Vec3 d, double length) {
		Vec3 from = chest(ctx.caster()).add(d.scale(BLADE_FROM));
		float long3 = (float) Math.max(0.01, (length - BLADE_FROM) / 3); // le modèle fait trois blocs
		float wide = BLADE_WIDTH * (float) Math.max(0.05, length / REACH);
		Matrix4f pose = new Matrix4f().rotate(ThunderDragonSpell.facing(d)).translate(0, 0, 1.5F * long3).scale(wide, wide, long3);
		if (s.blade == null || s.blade.isRemoved()) {
			s.blade = ctx.fx().model("rift_blade", from, pose, 0xFFFFFF, 10F);
			if (s.blade != null) {
				s.blade.everyTick().interpolation(1);
			}
		} else {
			s.blade.moveTo(from).pose(pose);
		}
	}

	/** Étincelles et éclats le long de la lame pendant qu'elle balaie. */
	private static void bladeFx(SpellContext ctx, Vec3 d) {
		ServerLevel level = ctx.level();
		RandomSource random = level.getRandom();
		Vec3 from = chest(ctx.caster());
		for (int i = 0; i < 6; i++) {
			Vec3 p = from.add(d.scale(8 + random.nextDouble() * (REACH - 8)));
			far(level, ArcanumParticles.of(ArcanumParticles.BLADE_SLASH, ctx.color(), 1.6F), p, 1, 0.2, 0);
			far(level, SoftParticles.CRIT, p, 3, 0.3, 0.3);
		}
		far(level, SpellColors.dust(ctx.color(), 3.0F), from.add(d.scale(REACH)), 6, 0.6, 0);
	}

	/**
	 * Tranche le secteur du trait entre les angles {@code p0} et {@code p1} : chaque bloc à moins de 1,5 bloc du plan
	 * de coupe, de 2 à 100 blocs du lanceur, est détruit (sans objets, via le budget). Puis les entités du secteur.
	 */
	private static void cutRange(SpellContext ctx, State s, Cut cut, double p0, double p1) {
		ServerLevel level = ctx.level();
		RandomSource random = level.getRandom();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		// Pas d'angle assez fin pour qu'il n'y ait pas de trou dans la fente au bout de la coupe (300 blocs).
		double dphi = STEP / (REACH + BEYOND);
		Vec3 n = cut.normal;
		Vec3 o = cut.origin;
		int sparks = 0;
		for (double phi = p0;; phi += dphi) {
			double ph = Math.min(phi, p1);
			double c = Math.cos(ph);
			double sn = Math.sin(ph);
			double dx = cut.a.x * c + cut.side.x * sn;
			double dy = cut.a.y * c + cut.side.y * sn;
			double dz = cut.a.z * c + cut.side.z * sn;
			double limit = REACH; // sans bloc touché, la lame s'arrête à 100 blocs ; dès un bloc, 200 de plus
			Vec3 wall = Ramparts.stop(ctx, o, o.add(dx * (REACH + BEYOND), dy * (REACH + BEYOND), dz * (REACH + BEYOND)));
			double stop = wall == null ? Double.MAX_VALUE : wall.distanceTo(o); // un mur levé adverse arrête la lame
			if (wall != null && stop <= REACH) {
				Ramparts.hit(ctx, wall);
			}
			for (double r = MIN_REACH; r <= Math.min(limit, stop); r += STEP) {
				for (double off = -HALF_THICKNESS; off <= HALF_THICKNESS + 1.0E-6; off += THICKNESS_STEP) {
					int bx = Mth.floor(o.x + dx * r + n.x * off);
					int by = Mth.floor(o.y + dy * r + n.y * off);
					int bz = Mth.floor(o.z + dz * r + n.z * off);
					if (!cut.visited.add(BlockPos.asLong(bx, by, bz))) {
						continue;
					}
					pos.set(bx, by, bz);
					if (!level.isInWorldBounds(pos) || !level.isLoaded(pos)) {
						continue;
					}
					BlockState state = level.getBlockState(pos);
					if (state.isAir()) {
						continue;
					}
					if (limit == REACH && r <= REACH) {
						limit = r + BEYOND;
					}
					BlockPos at = pos.immutable();
					if (!ctx.edits().destroy(at)) {
						continue;
					}
					Vec3 center = Vec3.atCenterOf(at);
					if (sparks < MAX_SPARKS_PER_TICK && random.nextInt(5) == 0) {
						sparks++;
						far(level, SoftParticles.LAVA, center, 1, 0.2, 0);
						far(level, SpellColors.dust(ctx.color(), 2.0F), center, 2, 0.3, 0);
						far(level, SoftParticles.LARGE_SMOKE, center, 1, 0.3, 0.02);
					}
					if (s.shards < MAX_SHARDS && r < 40 && random.nextInt(30) == 0) {
						// Éclat projeté de part et d'autre de la fente.
						Vec3 out = n.scale(random.nextBoolean() ? 0.35 : -0.35).add(0, 0.3, 0);
						if (ctx.fx().debrisThrown(state, center, out, 30, 0.5F) != null) {
							s.shards++;
						}
					}
				}
			}
			if (ph >= p1) {
				break;
			}
		}
		hitEntities(ctx, cut, p0, p1);
	}

	/** Entités dans le secteur balayé ce tick : touchées une fois par coupe. */
	private static void hitEntities(SpellContext ctx, Cut cut, double p0, double p1) {
		ServerLevel level = ctx.level();
		Vec3 o = cut.origin;
		Vec3 e0 = o.add(cut.dir(p0).scale(REACH + BEYOND));
		Vec3 e1 = o.add(cut.dir(p1).scale(REACH + BEYOND));
		Vec3 em = o.add(cut.dir((p0 + p1) / 2).scale(REACH + BEYOND));
		AABB box = new AABB(o, e0).minmax(new AABB(e1, em)).inflate(2.0);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
				e -> ctx.canAffect(e) && !cut.hit.contains(e.getId()))) {
			Vec3 v = e.getBoundingBox().getCenter().subtract(o);
			double size = Math.max(e.getBbWidth(), e.getBbHeight()) / 2.0;
			if (Math.abs(v.dot(cut.normal)) > HALF_THICKNESS + size) {
				continue;
			}
			double x = v.dot(cut.a);
			double y = v.dot(cut.side);
			double dist = Math.sqrt(x * x + y * y);
			if (dist < MIN_REACH - size || dist > REACH + BEYOND + size) {
				continue;
			}
			double phi = Math.atan2(y, x);
			double tol = size / Math.max(dist, 1.0);
			if (phi < p0 - tol || phi > p1 + tol) {
				continue;
			}
			if (Ramparts.stop(ctx, o, e.getBoundingBox().getCenter()) != null) {
				continue; // à l'abri derrière un mur levé
			}
			cut.hit.add(e.getId());
			ctx.damage(e, CUT_DAMAGE);
			far(level, SpellColors.dust(0x8A0010, 2.0F), e.getBoundingBox().getCenter(), 20, 0.35, 0);
			SpellFx.sound(level, e.position(), "entity.player.attack.crit", 1.0F, 0.8F);
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		ctx.caster().removeEffect(MobEffects.SLOWNESS);
	}
}
