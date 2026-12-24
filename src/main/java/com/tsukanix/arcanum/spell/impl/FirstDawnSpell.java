package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.arena.Colosseum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Control;
import com.tsukanix.arcanum.combat.Mark;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.raid.Raids;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Aube première (docs/FICHES-SORTS.md, n° 30) — PRIMED, tier 2, soutien.
 *
 * <p>Quatre secondes de prière immobile : la nuit tombe, une ligne claire paraît derrière le lanceur. Puis le soleil se lève :
 * les marques des alliés tombent, un bouclier les couvre, et la zone les soigne {@link #BEATS} fois. En raid, deux alliés à
 * terre se relèvent. Elle ne blesse personne ; les morts-vivants y marchent moins vite.
 */
public class FirstDawnSpell extends Spell {
	static final int CAST = 80;
	private static final SpellStats STATS = SpellStats.primed(45, CAST, 600, 0);
	static final double RADIUS = 24;
	static final int BEAT = 20;
	static final int BEATS = 10;
	/** Fin des soins et du bouclier ; fin des fleurs. */
	static final int DUSK = CAST + BEAT * BEATS;
	static final int END = DUSK + 60;
	static final float HEAL = 3;
	static final float HEAL_ARENA = 1.5F;
	static final float SHIELD = 10;
	static final float SHIELD_ARENA = 6;
	static final int RAISED = 2;
	/** Plus loin que cela de son point de départ, la prière est rompue. */
	private static final double STRAY = 1.6;
	private static final int EDGES = 24;
	private static final int FLOWERS = 40;
	private static final int RAYS = 8;
	private static final int BIRDS = 10;
	private static final double SUN_BACK = 22.5;
	/** Pans du voile de nuit, et rayons qui passent au-dessus de la zone. */
	private static final int VEILS = 12;
	private static final int BEAMS = 5;
	/** Vitesse de la vague de lumière au sol, en blocs par tick. */
	private static final double WAVE = 1.1;
	private static final int GOLD = 0xFFE8B8;
	private static final int PINK = 0xFFB7A8;
	private static final int NIGHT = 0x141C3C;
	private static final String[] BLOOMS = { "dawn_bed_a", "dawn_bed_b", "dawn_bed_c" };
	private static final Identifier SHIELD_ID = Arcanum.id("first_dawn_shield");

	public FirstDawnSpell() {
		super(Arcanum.id("first_dawn"));
	}

	@Override
	public CastMode mode() {
		return CastMode.PRIMED;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class State {
		Vec3 center;
		float yaw;
		Vec3 sun;
		FxModel line;
		FxModel disc;
		final FxModel[] rays = new FxModel[RAYS];
		final FxModel[] beams = new FxModel[BEAMS];
		final FxModel[] veils = new FxModel[VEILS];
		final FxModel[] edges = new FxModel[EDGES];
		final FxModel[] birds = new FxModel[BIRDS];
		final FxModel[] flowers = new FxModel[FLOWERS];
		final Vec3[] beds = new Vec3[FLOWERS];
		/** Protection qu'avait chaque allié avant le bouclier. */
		final Map<LivingEntity, Float> shielded = new HashMap<>();
		final Set<LivingEntity> seen = new HashSet<>();
		final SpellMusic.SpellScore music = new SpellMusic.SpellScore(SpellMusic.DAWN_RISE, CAST, SpellMusic.DAWN_THEME, 4000, SpellMusic.DAWN_END);
		boolean risen;
	}

	/** Repère du soleil : l'avant du modèle regarde le lanceur. */
	private static Matrix4f facing(State s) {
		return new Matrix4f().rotateY(-(float) Math.toRadians(s.yaw));
	}

	// ---------- Nuit ----------

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		ctx.fx().allowUpTo(128);
		ServerPlayer p = ctx.caster();
		s.center = p.position();
		s.yaw = p.getYRot();
		Vec3 f = Vec3.directionFromRotation(0, s.yaw);
		s.sun = SpellFx.ground(ctx.level(), s.center.subtract(f.scale(SUN_BACK)), 6, 10);
		if (Math.abs(s.sun.y - s.center.y) > 4) {
			s.sun = new Vec3(s.sun.x, s.center.y, s.sun.z);
		}
		s.line = everyTick(ctx.fx().model("dawn_line", s.sun.add(0, 0.6, 0), facing(s).scale(0.3F, 0.4F, 1), 0xFFFFFF, 6F), 4);
		for (int i = 0; i < VEILS; i++) {
			Vec3 out = veilOut(s, i);
			s.veils[i] = everyTick(ctx.fx().model("dawn_night", new Vec3(s.center.x + out.x, s.center.y - 0.8, s.center.z + out.z), veil(out, 0.01F), 0xFFFFFF, 6F), 6);
		}
		s.music.start(ctx.level(), p, 64);
	}

	private static Vec3 veilOut(State s, int i) {
		double a = Math.toRadians(s.yaw) + (i + 0.5) * Math.PI * 2 / VEILS;
		return new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(RADIUS + 0.6);
	}

	/** Un pan du voile, haut de 24 blocs à {@code k} = 1. */
	private static Matrix4f veil(Vec3 out, float k) {
		float w = (float) (2 * (RADIUS + 0.6) * Math.tan(Math.PI / VEILS) / 3);
		return new Matrix4f().rotateY((float) Math.atan2(-out.x, -out.z)).translate(0, 12 * k, 0).scale(w, 8 * k, 1);
	}

	private static FxModel everyTick(FxModel m, int blend) {
		return m == null ? null : m.everyTick().interpolation(blend);
	}

	private static void night(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		float k = t / (float) CAST;
		if (t % 10 == 1) {
			ScreenFx.vignette(level, s.center, RADIUS + 16, 0.25F + 0.35F * k, NIGHT, 16);
		}
		if (s.line != null && t % 4 == 0) {
			s.line.pose(facing(s).scale(0.6F + 14.4F * k * k, 0.5F + 1.6F * k, 1));
		}
		if (t % 6 == 0) { // la nuit monte de l'horizon
			for (int i = 0; i < VEILS; i++) {
				if (s.veils[i] != null) {
					s.veils[i].pose(veil(veilOut(s, i), Math.max(0.01F, ease(t / 60F))));
				}
			}
		}
		// Le bord de la zone se dessine des deux côtés à la fois, en partant du soleil.
		int half = EDGES / 2;
		for (int n = 0; n < half; n++) {
			if (t == 6 + n * 5) {
				edge(ctx, s, n);
				edge(ctx, s, EDGES - 1 - n);
			}
		}
		RandomSource r = level.getRandom();
		for (int i = 0; i < 3; i++) { // la rosée monte, quelques étoiles pâles
			double a = r.nextDouble() * Math.PI * 2;
			double d = 2.5 + Math.sqrt(r.nextDouble()) * (RADIUS - 3);
			Vec3 at = s.center.add(Math.cos(a) * d, i == 0 ? 0.2 : 4 + 7 * r.nextDouble(), Math.sin(a) * d);
			level.sendParticles(ArcanumParticles.of(i == 0 ? ArcanumParticles.GLINT : ArcanumParticles.STAR_SPARK, i == 0 ? GOLD : 0xC9D8FF, 0.8F), true, true, at.x, at.y, at.z, 0, 0, i == 0 ? 0.4 : 0.02, 0, 0.06);
		}
		if (t == CAST - 14) {
			SpellFx.sound(level, s.center, "block.amethyst_block.resonate", 1.6F, 0.6F);
		}
	}

	private static void edge(SpellContext ctx, State s, int i) {
		double a = Math.toRadians(s.yaw) + Math.PI + (i + 0.5) * Math.PI * 2 / EDGES;
		Vec3 out = new Vec3(-Math.sin(a), 0, Math.cos(a));
		Vec3 at = SpellFx.ground(ctx.level(), s.center.add(out.scale(RADIUS - 0.4)), 5, 8).add(0, 0.09, 0);
		float w = (float) (2 * RADIUS * Math.tan(Math.PI / EDGES) / 3);
		Matrix4f pose = new Matrix4f().rotateY((float) Math.atan2(-out.x, -out.z)).scale(w, 1, 0.9F);
		s.edges[i] = ctx.fx().model("dawn_edge", at, new Matrix4f(pose).scale(0.05F, 1, 0.3F), 0xFFFFFF, 4F);
		if (s.edges[i] != null) {
			s.edges[i].interpolation(6).pose(pose);
		}
	}

	// ---------- Lever ----------

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		ctx.keepAlive();
		s.risen = true;
		s.disc = everyTick(ctx.fx().model("dawn_disc", s.sun, sun(s, 0.4F), 0xFFFFFF, 8F), 6);
		for (int i = 0; i < RAYS; i++) {
			s.rays[i] = everyTick(ctx.fx().model("dawn_ray", s.sun, ray(s, i, 0, 0.1F), 0xFFFFFF, 8F), 4);
		}
		for (int i = 0; i < BEAMS; i++) {
			s.beams[i] = everyTick(ctx.fx().model("dawn_ray", s.sun.add(0, 6, 0), beam(s, i, 0, 0.05F), 0xFFFFFF, 8F), 4);
		}
		for (int i = 0; i < VEILS; i++) { // la nuit devient aurore ; derrière le soleil, elle s'ouvre pour ne pas le couper
			if (Math.abs(i - (VEILS - 1) / 2F) < 2) {
				close(s.veils[i], 12);
				s.veils[i] = null;
			} else if (s.veils[i] != null) {
				s.veils[i].swap(i == VEILS / 2 - 3 ? "dawn_sky_a" : i == VEILS / 2 + 2 ? "dawn_sky_b" : "dawn_sky");
			}
		}
		RandomSource r = level.getRandom();
		for (int i = 0; i < FLOWERS; i++) { // en spirale, pour couvrir la zone sans tas ni vide
			double d = 3 + Math.sqrt((i + 0.5) / FLOWERS) * (RADIUS - 4.5);
			double a = i * 2.399963 + r.nextDouble() * 0.4;
			s.beds[i] = SpellFx.ground(level, s.center.add(Math.cos(a) * d, 0, Math.sin(a) * d), 5, 8);
		}
		Vec3 c = s.center;
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, GOLD, 1F), true, true, c.x, c.y + 0.15, c.z, 0, RADIUS, 0, 0, 1);
		ScreenFx.vignette(level, c, RADIUS + 16, 0.35F, 0xFFC98A, 40);
		SpellFx.sound(level, c, "block.beacon.activate", 1.4F, 1.2F);
		SpellFx.sound(level, c, "block.amethyst_block.chime", 2F, 0.7F);
		boolean arena = Colosseum.decides(ctx.caster());
		if (!arena) {
			raise(ctx, s);
		}
		for (LivingEntity e : allies(ctx, s)) {
			bless(ctx, s, e);
		}
	}

	/** Deux alliés à terre au plus, les plus proches, se relèvent. */
	private static void raise(SpellContext ctx, State s) {
		ServerPlayer p = ctx.caster();
		List<ServerPlayer> fallen = new ArrayList<>();
		for (ServerPlayer o : ctx.level().players()) {
			if (o != p && Raids.together(p, o) && Raids.isDown(o) && inside(s, o)) {
				fallen.add(o);
			}
		}
		fallen.sort(Comparator.comparingDouble(o -> o.distanceToSqr(p)));
		int up = 0;
		for (ServerPlayer o : fallen) {
			if (up < RAISED && Raids.raise(o, p)) {
				SpellFx.ownSound(ctx.level(), o.position(), "first_dawn.bell", 2.5F, up == 0 ? 1F : 1.26F);
				ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, 0xFFF6DC, 2.2F), true, true, o.getX(), o.getY() + 1.6, o.getZ(), 20, 0.2, 1.4, 0.2, 0.02);
				up++;
			}
		}
	}

	private static boolean inside(State s, LivingEntity e) {
		return Math.hypot(e.getX() - s.center.x, e.getZ() - s.center.z) <= RADIUS && Math.abs(e.getY() - s.center.y) <= 12;
	}

	private static List<LivingEntity> allies(SpellContext ctx, State s) {
		AABB box = new AABB(s.center, s.center).inflate(RADIUS, 12, RADIUS);
		return ctx.level().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator() && inside(s, e)
			&& (e == ctx.caster() || LifeThreadSpell.friendly(ctx.caster(), e)) && !(e instanceof ServerPlayer o && Raids.isDown(o)));
	}

	/** Toutes les marques tombent, et un bouclier de lumière couvre l'allié. */
	private static void bless(SpellContext ctx, State s, LivingEntity e) {
		for (Mark m : Mark.values()) {
			Combat.unmark(e, m);
		}
		float more = Colosseum.decides(e) ? SHIELD_ARENA : SHIELD;
		AttributeInstance most = e.getAttribute(Attributes.MAX_ABSORPTION);
		if (most != null) {
			s.shielded.put(e, e.getAbsorptionAmount());
			most.addOrUpdateTransientModifier(new AttributeModifier(SHIELD_ID, more, AttributeModifier.Operation.ADD_VALUE));
			e.setAbsorptionAmount(e.getAbsorptionAmount() + more);
		}
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, GOLD, 1.4F), true, true, e.getX(), e.getY() + 0.3, e.getZ(), 6, 0.5, 0.1, 0.5, 0.02);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, 0xFFFFFF, 1F), true, true, e.getX(), e.getY() + 0.2, e.getZ(), 5, 0.4, 0.1, 0.4, 0.15);
	}

	private static void unshield(State s) {
		s.shielded.forEach((e, before) -> {
			AttributeInstance most = e.getAttribute(Attributes.MAX_ABSORPTION);
			if (most != null && most.getModifier(SHIELD_ID) != null) {
				float left = Math.min(before, e.getAbsorptionAmount());
				most.removeModifier(SHIELD_ID);
				e.setAbsorptionAmount(left);
			}
		});
		s.shielded.clear();
	}

	// ---------- Jour ----------

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		s.music.tick(ctx.level());
		if (ctx.isHeld()) {
			if (ctx.caster().position().distanceTo(s.center) > STRAY) {
				ctx.cancel(); // la prière se fait sur place
				return;
			}
			night(ctx, s, t);
			return;
		}
		int u = t - CAST;
		sky(s, u);
		birds(ctx, s, u);
		flowers(ctx, s, u);
		if (u > 0 && u % BEAT == 0 && u <= BEAT * BEATS) {
			beat(ctx, s, u);
		}
		if (t == DUSK) {
			unshield(s);
			s.music.finish(ctx.level());
			for (FxModel m : s.edges) {
				close(m, 30);
			}
		}
		if (u < DUSK - CAST && t % 2 == 0) {
			drift(ctx, s);
		}
		if (t >= END) {
			ctx.end();
		}
	}

	private static void close(FxModel m, int ticks) {
		if (m != null) {
			m.close(ticks);
		}
	}

	private static float ease(float t) {
		float c = Math.clamp(t, 0F, 1F);
		return c * c * (3 - 2 * c);
	}

	/** Le demi-disque : 25 blocs de large une fois levé, posé sur l'horizon. */
	private static Matrix4f sun(State s, float k) {
		return facing(s).translate(0, 10.5F * k, 0).scale(14 * k, 7 * k, 1);
	}

	/** Un rayon : son pied est au centre du soleil. */
	private static Matrix4f ray(State s, int i, int u, float k) {
		float a = (i - (RAYS - 1) / 2F) * 0.36F + 0.05F * (float) Math.sin(u * 0.04 + i * 1.7);
		float len = (10 + 2.4F * (i % 2)) * k;
		return facing(s).translate(0, 0, -0.12F - 0.03F * i).rotateZ(a).translate(0, 1.5F * len + 5 * k, 0).scale(2.6F + 0.8F * (i % 2) + 0.3F * (float) Math.sin(u * 0.07 + i), len, 1);
	}

	/** Un large rayon qui part du soleil et passe au-dessus de la zone, vu d'en dessous par le lanceur. */
	private static Matrix4f beam(State s, int i, int u, float k) {
		float a = (i - (BEAMS - 1) / 2F) * 0.30F + 0.03F * (float) Math.sin(u * 0.05 + i * 2.1);
		float len = 14 * k;
		return facing(s).rotateY(a).rotateX((float) Math.toRadians(76)).translate(0, 1.5F * len, 0).scale(2.4F + 0.5F * (i % 2), len, -1); // −1 : la face vue d'en dessous reçoit la lumière du dessus
	}

	private static void sky(State s, int u) {
		float up = ease(u / 34F);
		float down = 1 - ease((u - (DUSK - CAST)) / 40F);
		float k = Math.max(0.02F, up * down);
		if (s.disc != null && (u <= 40 && u % 4 == 0 || u > DUSK - CAST && u % 4 == 0)) {
			s.disc.pose(sun(s, Math.max(0.05F, (0.4F + 0.6F * up) * down)));
		}
		if (u % 4 == 0) {
			for (int i = 0; i < RAYS; i++) {
				if (s.rays[i] != null) {
					s.rays[i].pose(ray(s, i, u, Math.max(0.02F, ease((u - 6) / 30F) * down)));
				}
			}
			for (int i = 0; i < BEAMS; i++) {
				if (s.beams[i] != null) {
					s.beams[i].pose(beam(s, i, u, Math.max(0.02F, ease((u - 10) / 40F) * down)));
				}
			}
			for (int i = 0; i < VEILS; i++) { // l'aurore reste basse, puis s'efface
				if (s.veils[i] != null) {
					s.veils[i].pose(veil(veilOut(s, i), Math.max(0.01F, (1 - 0.45F * ease(u / 60F)) * down)));
				}
			}
			if (s.line != null) {
				s.line.pose(facing(s).scale(15F, 0.05F + 2.2F * k, 1));
			}
		}
	}

	/** Dix oiseaux de lumière quittent le soleil, passent au-dessus du lanceur et tournent dans la zone. */
	private static void birds(SpellContext ctx, State s, int u) {
		for (int i = 0; i < BIRDS; i++) {
			int v = u - 12 - i * 5;
			if (v < 0 || v > DUSK - CAST + 20 - i * 2) {
				close(s.birds[i], 8);
				continue;
			}
			Vec3 now = flight(s, i, v);
			Vec3 way = flight(s, i, v + 1).subtract(now);
			float size = 0.55F + 0.1F * (i % 3);
			Matrix4f pose = new Matrix4f().rotate(ThunderDragonSpell.facing(way.multiply(1, 0.6, 1))).rotateZ(i % 2 == 0 ? 0.3F : -0.3F).scale(size, -size, size); // −1 : clair vu d'en dessous
			if (s.birds[i] == null) {
				s.birds[i] = everyTick(ctx.fx().model("dawn_bird_a", now, pose, 0xFFFFFF, 5F), 2);
				if (i % 3 == 0) {
					SpellFx.ownSound(ctx.level(), now, "first_dawn.bird", 1.6F, 0.9F + 0.08F * i);
				}
			} else {
				s.birds[i].moveTo(now).pose(pose);
				if ((v + i) % 4 == 0) {
					s.birds[i].swap((v + i) % 8 == 0 ? "dawn_bird_a" : "dawn_bird_b");
				}
			}
			if (v % 5 == 0) {
				ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, GOLD, 0.7F), true, true, now.x, now.y, now.z, 1, 0.1, 0.1, 0.1, 0.01);
			}
		}
	}

	private static Vec3 flight(State s, int i, int v) {
		float in = ease(v / 45F);
		double spin = (i % 2 == 0 ? 1 : -1) * v * 0.028 + i * 0.63;
		double r = 9 + 1.1 * i;
		Vec3 orbit = s.center.add(Math.cos(spin) * r, 6.5 + 0.55 * i + 0.8 * Math.sin(v * 0.05 + i), Math.sin(spin) * r);
		Vec3 from = s.sun.add(0, 7, 0);
		return from.lerp(orbit, in);
	}

	/** Une vague de lumière part du soleil : l'herbe se redresse et les fleurs s'ouvrent sur son passage. */
	private static void flowers(SpellContext ctx, State s, int u) {
		RandomSource r = ctx.level().getRandom();
		for (int i = 0; i < FLOWERS; i++) {
			Vec3 at = s.beds[i];
			int born = (int) (Math.max(0, at.distanceTo(s.sun) - SUN_BACK + RADIUS) / WAVE);
			float size = 1F + 0.35F * ((i * 7) % 5) / 4F;
			if (u == born) {
				s.flowers[i] = ctx.fx().model(BLOOMS[i % BLOOMS.length], at, bed(i, 0.02F, size), 0xFFFFFF, 2F);
				if (s.flowers[i] != null) {
					s.flowers[i].interpolation(14).pose(bed(i, 1, size));
				}
				ctx.level().sendParticles(ArcanumParticles.of(i % 2 == 0 ? ArcanumParticles.PETAL : ArcanumParticles.GLINT, i % 3 == 0 ? PINK : GOLD, 0.9F), at.x, at.y + 0.5, at.z, 4, 0.3, 0.2, 0.3, 0.03);
			} else if (u == END - CAST - 22 + i % 8 && s.flowers[i] != null) {
				s.flowers[i].interpolation(12).pose(bed(i, 0.02F, size));
				if (i % 2 == 0) {
					ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.PETAL, r.nextBoolean() ? PINK : 0xFFFFFF, 0.8F), at.x, at.y + 0.6, at.z, 2, 0.2, 0.2, 0.2, 0.03);
				}
			}
		}
	}

	private static Matrix4f bed(int i, float k, float size) {
		return new Matrix4f().translate(0, 0.5F * size * k, 0).rotateY(i * 1.9F).scale(size * k);
	}

	private static void beat(SpellContext ctx, State s, int u) {
		ServerLevel level = ctx.level();
		for (LivingEntity e : allies(ctx, s)) {
			if (e.getHealth() < e.getMaxHealth()) {
				e.heal(Colosseum.decides(e) ? HEAL_ARENA : HEAL);
				double low = e == ctx.caster() ? 0.2 : 0.9; // jamais devant les yeux du lanceur
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, GOLD, 1F), true, true, e.getX(), e.getY() + low, e.getZ(), 4, 0.4, 0.2, 0.4, 0.01);
				level.sendParticles(ArcanumParticles.of(ArcanumParticles.PETAL, PINK, 0.8F), e.getX(), e.getY() + low, e.getZ(), 3, 0.4, 0.2, 0.4, 0.02);
			}
		}
		AABB box = new AABB(s.center, s.center).inflate(RADIUS, 12, RADIUS);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.is(EntityTypeTags.UNDEAD) && ctx.canAffect(e) && inside(s, e))) {
			if (!Control.immune(e) && !LifeThreadSpell.friendly(ctx.caster(), e)) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, BEAT + 5, 1, false, false), ctx.caster());
			}
		}
		if (u % (BEAT * 2) == 0) {
			SpellFx.sound(level, s.center, "block.amethyst_block.chime", 0.8F, u % (BEAT * 4) == 0 ? 0.8F : 1.0F);
		}
	}

	/** Pollen doré dans les rayons, jamais à moins de trois blocs du lanceur. */
	private static void drift(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		for (int i = 0; i < 6; i++) {
			double a = r.nextDouble() * Math.PI * 2;
			double d = 3 + Math.sqrt(r.nextDouble()) * (RADIUS - 3);
			level.sendParticles(ArcanumParticles.of(i % 3 == 0 ? ArcanumParticles.PETAL : ArcanumParticles.GLINT, i % 2 == 0 ? GOLD : PINK, 0.8F), s.center.x + Math.cos(a) * d, s.center.y + 0.4 + 3.5 * r.nextDouble(),
				s.center.z + Math.sin(a) * d, 0, 0, 0.5, 0, 0.03);
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s == null) {
			return;
		}
		unshield(s);
		if (!s.risen || ctx.activeTicks() < DUSK) {
			s.music.stop(ctx.level());
		}
	}
}
