package com.tsukanix.arcanum.spell.impl;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Combat;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.FxScope;
import com.tsukanix.arcanum.fx.Lightning;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.FallGuard;
import com.tsukanix.arcanum.spell.Ramparts;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.spell.TempBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Orgue des tempêtes (docs/FICHES-SORTS.md, n° 29) — SEQUENCE, tier 4, attaque en rythme.
 *
 * <p>Pendant {@link #FIRST_NOTE} ticks, neuf tuyaux sortent du sol derrière le lanceur, qui s'élève : il faut tenir le clic,
 * et des coups reçus peuvent encore tout couper (rien n'est payé). Puis neuf notes, une toutes les {@link #BEAT} ticks :
 * chacune pose un cercle au point regardé, et la foudre y tombe {@link #DELAY} ticks plus tard, sur la musique. Clic gauche
 * à {@link #WINDOW} ticks près de la note : cercle plus large. Chaque éclair secoue aussi le sol jusqu'à {@link #AROUND} blocs.
 * Neuf notes justes : l'accord final repousse tout et déchaîne l'orage sur {@link #STORM} blocs ; un toit en protège.
 */
public class TempestOrganSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(80, 80, 0, 560, 0, 0, 40, 0, 48);
	static final int NOTES = 9;
	static final int FIRST_NOTE = 40;
	static final int BEAT = 12;
	static final int DELAY = 16;
	static final int WINDOW = 3;
	/** On peut lâcher le clic juste avant la première note. */
	static final int COMMITTED = FIRST_NOTE - 10;
	static final int LAST_STRIKE = FIRST_NOTE + BEAT * (NOTES - 1) + DELAY;
	static final int CHORD_END = LAST_STRIKE + 20;
	static final int END = CHORD_END + 28;
	static final float DAMAGE = 22.25F;
	/** Autour du cercle : jusqu'où l'éclair se répand, et quelle part de ses dégâts. */
	static final double AROUND = 10;
	static final float AROUND_PART = 0.3F;
	/** L'orage des neuf notes justes : rayon, dégâts, part au Colisée, cibles au plus, durée. */
	static final double STORM = 48;
	static final float STORM_DAMAGE = 20;
	private static final float STORM_PART = 0.2F;
	private static final int STORM_TARGETS = 40;
	private static final int STORM_TICKS = 38;
	static final double RADIUS = 4;
	static final double RADIUS_JUST = 5;
	static final double CENTER = 1.5;
	static final double LIFT = 1.5;
	private static final int SCORCH = 12;
	private static final int SCORCH_TICKS = 200;
	private static final double CHORD_REACH = 24;
	/** Notes jouées (MIDI), les mêmes que MELODY dans tools/audio/orgue_tempetes.py ; les échantillons sont des la. */
	private static final int[] MELODY = { 62, 65, 67, 69, 70, 74, 73, 76, 78 };
	private static final int BLUE = 0x7FD6FF;
	private static final int VIOLET = 0xA66BFF;
	private static final int WHITE = 0xE9DCFF;

	public TempestOrganSpell() {
		super(Arcanum.id("tempest_organ"));
	}

	@Override
	public CastMode mode() {
		return CastMode.SEQUENCE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	/** Coupé avant la première note : le bâton récupère son lancement. */
	@Override
	public boolean refundsUnused() {
		return true;
	}

	private static final class Note {
		Vec3 at;
		int strikeAt;
		boolean just;
		MagicCircle circle;
	}

	private static final class State {
		Vec3 ground;
		double lift;
		float yaw;
		final FxModel[] pipes = new FxModel[NOTES];
		final Vec3[] feet = new Vec3[NOTES];
		final float[] tall = new float[NOTES];
		FxModel cloud;
		FxModel score;
		Vec3 sky;
		final Note[] notes = new Note[NOTES];
		int right;
		/** Dernier clic gauche, et dernier clic à contretemps. */
		int click = -100;
		int wrong = -100;
		final SpellMusic.SpellScore music = new SpellMusic.SpellScore(SpellMusic.ORGAN_RISE, SpellMusic.ORGAN_STORM);
		boolean storm;
		/** Qui l'orage final va frapper, et à quel tick. */
		final Map<LivingEntity, Integer> doomed = new HashMap<>();
	}

	static int noteAt(int i) {
		return FIRST_NOTE + BEAT * i;
	}

	private static float pitch(int i) {
		return (float) Math.pow(2, (MELODY[i] - 69) / 12.0);
	}

	// ---------- Montée ----------

	@Override
	public void onPress(SpellContext ctx) {
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		State s = new State();
		ctx.setState(s);
		ctx.useControls();
		s.ground = p.position();
		s.yaw = p.getYRot();
		for (double up = 0.25; up <= LIFT + 0.01 && level.noCollision(p, p.getBoundingBox().move(0, up, 0)); up += 0.25) {
			s.lift = up;
		}
		Vec3 back = new Vec3(Math.sin(Math.toRadians(s.yaw)), 0, -Math.cos(Math.toRadians(s.yaw)));
		Vec3 side = SpellFx.right(p);
		for (int i = 0; i < NOTES; i++) {
			// En arc derrière le lanceur : le plus grand au milieu, les côtés s'avancent un peu.
			double a = Math.toRadians((i - 4) * 19);
			Vec3 at = s.ground.add(back.scale(Math.cos(a) * 7.5)).add(side.scale(Math.sin(a) * 9));
			s.feet[i] = settle(level, at);
			s.tall[i] = 3.9F - 0.36F * Math.abs(i - 4);
		}
		s.sky = s.ground.add(back.scale(3)).add(0, 17, 0);
		s.cloud = ctx.fx().model("tempest_cloud", s.sky, new Matrix4f().scale(0.5F, 1, 0.5F), 0xFFFFFF, 5F);
		s.score = ctx.fx().model("tempest_score", p.position().add(0, 0.6, 0), new Matrix4f().scale(0.05F), 0xFFFFFF, 2F);
		s.music.start(level, p, 64);
		SpellFx.sound(level, s.ground, "entity.warden.dig", 0.8F, 0.6F);
	}

	/** Le sol sous ce point, à quelques blocs près ; sinon la hauteur du lanceur. */
	private static Vec3 settle(ServerLevel level, Vec3 at) {
		for (int dy = 3; dy >= -8; dy--) {
			BlockPos p = BlockPos.containing(at.x, at.y + dy, at.z);
			if (level.isLoaded(p) && level.getBlockState(p).getCollisionShape(level, p).isEmpty() && !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) {
				return new Vec3(at.x, p.getY(), at.z);
			}
		}
		return at;
	}

	private static Matrix4f pipe(State s, int i, double up) {
		float h = s.tall[i];
		// La bouche (avant du modèle) regarde le lanceur.
		Vec3 to = s.ground.subtract(s.feet[i]);
		return new Matrix4f().translate(0, (float) (1.5 * h * (2 * up - 1)), 0).rotateY((float) Math.atan2(to.x, to.z)).scale(2.5F, h, 2.5F);
	}

	@Override
	public void onRelease(SpellContext ctx) {
		if (ctx.activeTicks() < COMMITTED) {
			ctx.cancel(); // lâché trop tôt : rien n'est payé
		} else {
			ctx.keepAlive();
		}
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		int t = ctx.activeTicks();
		if (t < CHORD_END) {
			hover(ctx, s, t);
		}
		if (t < FIRST_NOTE) {
			rise(ctx, s, t);
		} else if (t == FIRST_NOTE) {
			if (!ctx.spendMana(STATS.manaMin())) {
				ctx.cancel();
				return;
			}
			Combat.launched(ctx); // un ultime laisse son lanceur ouvert
			ctx.letGo();
		}
		sky(ctx, s, t);
		for (int i = 0; i < NOTES; i++) {
			if (t == noteAt(i)) {
				play(ctx, s, i, t);
			}
			Note n = s.notes[i];
			if (n != null && t == n.strikeAt) {
				if (!s.storm) {
					s.storm = true;
					s.music.finish(level);
				}
				strike(ctx, s, i, n);
			}
		}
		if (t > LAST_STRIKE && t <= LAST_STRIKE + STORM_TICKS && s.right == NOTES) {
			storm(ctx, s, t);
		}
		if (t == LAST_STRIKE) {
			chord(ctx, s);
		} else if (t == CHORD_END) {
			FallGuard.protect(ctx.caster(), 20);
			Combat.launched(ctx); // il retombe, à découvert
			sink(ctx, s);
		} else if (t > CHORD_END && t < END - 6 && t % 3 == 0) {
			int i = level.getRandom().nextInt(NOTES);
			Vec3 at = s.feet[i];
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, 0x6E7484, 1.8F), at.x, at.y + 0.5, at.z, 8, 0.8, 0.3, 0.8, 0.05);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, BLUE, 0.9F), at.x, at.y + 2, at.z, 6, 0.6, 1.5, 0.6, 0.15);
			SpellFx.sound(level, at, "block.copper.break", 1F, 0.5F);
		} else if (t >= END) {
			ctx.end();
		}
	}

	/** Le lanceur flotte au même endroit. */
	private static void hover(SpellContext ctx, State s, int t) {
		ServerPlayer p = ctx.caster();
		double k = Math.min(1, t / (double) FIRST_NOTE);
		Vec3 want = s.ground.add(0, s.lift * k * k * (3 - 2 * k) + (t > FIRST_NOTE ? 0.06 * Math.sin(t * 0.13) : 0), 0);
		Vec3 gap = want.subtract(p.position());
		if (gap.lengthSqr() > 64) {
			return; // téléporté ailleurs : on ne le ramène pas de force
		}
		Vec3 v = gap.scale(0.3);
		double len = v.length();
		SpellFx.motion(p, (len > 0.6 ? v.scale(0.6 / len) : v).add(0, 0.078, 0)); // compense la chute d'un tick
		p.resetFallDistance();
	}

	private static void rise(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		for (int k = 0; k < NOTES; k++) {
			int i = 4 + (k + 1) / 2 * (k % 2 == 0 ? -1 : 1); // du milieu vers les bords
			if (t != 2 + k * 3) {
				continue;
			}
			s.pipes[i] = ctx.fx().model("organ_pipe0", s.feet[i], pipe(s, i, 0), 0xFFFFFF, 5F);
			if (s.pipes[i] != null) {
				s.pipes[i].brightness(Math.max(7, level.getMaxLocalRawBrightness(BlockPos.containing(s.feet[i]).above(2)))).everyTick().interpolation(12).pose(pipe(s, i, 1));
			}
			Vec3 at = s.feet[i];
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, 0x9A93A8, 2F), true, true, at.x, at.y + 0.3, at.z, 14, 0.9, 0.2, 0.9, 0.08);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, BLUE, 1F), true, true, at.x, at.y + 0.4, at.z, 8, 0.7, 0.2, 0.7, 0.2);
			SpellFx.sound(level, at, "block.copper.place", 1.5F, 0.5F + 0.03F * k);
			SpellFx.sound(level, at, "block.deepslate.break", 1.4F, 0.5F);
			ScreenFx.shake(level, at, 20, 0.25F, 6);
		}
		// Runes aspirées vers le lanceur.
		Vec3 p = ctx.caster().position();
		RandomSource r = level.getRandom();
		for (int i = 0; i < 3; i++) {
			double a = r.nextDouble() * Math.PI * 2;
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.RUNE, i == 0 ? VIOLET : BLUE, 1.1F), p.x + Math.cos(a) * 2.6, p.y + 0.1, p.z + Math.sin(a) * 2.6, 0, 0, 1, 0, 0.08);
		}
	}

	/** Nuage en spirale au-dessus, et partition de lumière qui défile autour du lanceur. */
	private static void sky(SpellContext ctx, State s, int t) {
		float grow = Math.min(1, t / 40F);
		float fade = t > CHORD_END ? Math.max(0.05F, 1 - (t - CHORD_END) / 24F) : 1;
		if (s.cloud != null && t % 3 == 0) {
			float w = (2 + 10 * grow) * fade;
			s.cloud.pose(new Matrix4f().rotateY(-t * 0.035F).scale(w, 1, w));
		}
		if (s.score != null) {
			float w = Math.max(0.05F, Math.min(1, (t - 8) / 20F)) * 1.7F * (t > CHORD_END ? Math.max(0.02F, 1 - (t - CHORD_END) / 8F) : 1);
			s.score.moveTo(ctx.caster().position().add(0, -0.1, 0));
			if (t % 3 == 0) {
				s.score.pose(new Matrix4f().rotateY(t * 0.05F).scale(w));
			}
		}
	}

	// ---------- Notes ----------

	private static void play(SpellContext ctx, State s, int i, int t) {
		ServerLevel level = ctx.level();
		ServerPlayer p = ctx.caster();
		Note n = new Note();
		n.at = target(ctx);
		n.strikeAt = t + DELAY;
		s.notes[i] = n;
		n.circle = ctx.fx().circle(n.at.add(0, 0.1, 0), new Vec3(0, 1, 0), 0.8F, ctx.color());
		if (n.circle != null) {
			n.circle.setRadius((float) RADIUS).setSpin(4F);
		}
		Danger.disc(level, n.at, RADIUS, DELAY, p);
		if (s.pipes[i] != null) {
			s.pipes[i].swap("organ_pipe1").brightness(15);
		}
		Vec3 mouth = s.feet[i].add(0, s.tall[i] * 3, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, BLUE, 2.4F), true, true, mouth.x, mouth.y, mouth.z, 6, 0.4, 0.5, 0.4, 0.06);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, WHITE, 1.2F), true, true, mouth.x, mouth.y, mouth.z, 10, 0.4, 0.3, 0.4, 0.35);
		Lightning.arc(level, mouth, s.sky, BLUE, 1.4F);
		SpellFx.ownSound(level, p.position(), "tempest_organ.note", 3F, pitch(i));
		if (t - s.click <= WINDOW && s.click - s.wrong > 0 && s.click - s.wrong > 2 * WINDOW) {
			just(ctx, s, n, t);
		}
	}

	/** Le point regardé, posé au sol. */
	private static Vec3 target(SpellContext ctx) {
		Vec3 at = SpellFx.aimPoint(ctx, STATS.range());
		ServerLevel level = ctx.level();
		for (int dy = 0; dy <= 16; dy++) {
			BlockPos p = BlockPos.containing(at.x, at.y + 0.05 - dy, at.z);
			if (!level.isLoaded(p)) {
				break;
			}
			var shape = level.getBlockState(p.below()).getCollisionShape(level, p.below());
			if (!shape.isEmpty() && level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
				return new Vec3(at.x, p.getY() - 1 + shape.max(Direction.Axis.Y), at.z);
			}
		}
		return at;
	}

	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		s.click = t;
		int i = Math.clamp(Math.round((t - FIRST_NOTE) / (float) BEAT), 0, NOTES - 1);
		int gap = t - noteAt(i);
		if (Math.abs(gap) > WINDOW) {
			s.wrong = t; // à contretemps : marteler le clic ne sert à rien
			return;
		}
		Note n = s.notes[i];
		if (n != null && !n.just && t - s.wrong > 2 * WINDOW) {
			just(ctx, s, n, t);
			Danger.disc(ctx.level(), n.at, RADIUS_JUST, n.strikeAt - t, ctx.caster());
		}
	}

	private static void just(SpellContext ctx, State s, Note n, int t) {
		n.just = true;
		s.right++;
		if (n.circle != null) {
			n.circle.flash().setRadius((float) RADIUS_JUST).setSpin(9F);
		}
		Vec3 p = ctx.caster().position().add(0, 1, 0);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.GLINT, WHITE, 0.6F), p.x, p.y - 1.2, p.z, 10, 1.4, 0.1, 1.4, 0.03); // à ses pieds, jamais devant ses yeux
		SpellFx.sound(ctx.level(), p, "block.amethyst_block.chime", 1.4F, 1.4F);
	}

	private static void strike(SpellContext ctx, State s, int i, Note n) {
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		double radius = n.just ? RADIUS_JUST : RADIUS;
		Vec3 at = n.at;
		// Un éclair modelé (24 blocs), ses branches, et l'onde au sol.
		float h = 8;
		Matrix4f pose = new Matrix4f().translate(0, 1.5F * h, 0).rotateY(r.nextFloat() * 6.28F).scale(6F, h, 6F);
		FxModel bolt = ctx.fx().model("tempest_bolt" + i % 2, at, pose, 0xFFFFFF, 6F);
		if (bolt != null) {
			bolt.interpolation(6).lifetime(7);
			bolt.pose(new Matrix4f().translate(0, 1.5F * h, 0).rotateY(r.nextFloat() * 0.3F).scale(2.4F, h, 2.4F));
		}
		for (int k = 0; k < 3; k++) {
			double a = r.nextDouble() * Math.PI * 2;
			Vec3 out = at.add(Math.cos(a) * radius * 0.9, 0.1, Math.sin(a) * radius * 0.9);
			Lightning.arc(level, at.add(0, 1.5 + k, 0), out, k == 0 ? 0xFFFFFF : VIOLET, 1.1F);
		}
		if (n.circle != null) {
			n.circle.flash().close(8);
		}
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, WHITE, 1F), true, true, at.x, at.y + 0.15, at.z, 0, radius, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, BLUE, 1F), true, true, at.x, at.y + 0.1, at.z, 0, AROUND, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.LIGHTNING_SPARK, 0xFFFFFF, 1.3F), true, true, at.x, at.y + 0.6, at.z, 18, radius * 0.3, 0.6, radius * 0.3, 0.3);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, VIOLET, 1.4F), true, true, at.x, at.y + 0.4, at.z, 18, 0.4, 0.3, 0.4, 0.5);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, WHITE, 3F), true, true, at.x, at.y + 1, at.z, 5, 0.3, 0.8, 0.3, 0.02);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, 0x4A4660, 1.8F), true, true, at.x, at.y + 0.3, at.z, 8, radius * 0.3, 0.2, radius * 0.3, 0.05);
		ScreenFx.flash(level, at, 20, 0.22F, WHITE);
		ScreenFx.shake(level, at, 18, 0.5F, 6);
		SpellFx.ownSound(level, at, "tempest_organ.strike", 3.5F, pitch(i));
		SpellFx.sound(level, at, "entity.lightning_bolt.impact", 1.8F, 0.8F + 0.03F * i);
		Ramparts.blast(ctx, at, radius);

		AABB box = new AABB(at, at).inflate(AROUND + 1, 0, AROUND + 1).expandTowards(0, 5, 0).expandTowards(0, -1.5, 0);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, ctx::canAffect)) {
			double d = Math.hypot(e.getX() - at.x, e.getZ() - at.z);
			if (d > radius + e.getBbWidth() / 2) {
				if (d <= AROUND) {
					ctx.blast(e, DAMAGE * AROUND_PART, AROUND_PART / NOTES, 0, AROUND);
				}
				continue;
			}
			// Plein dégât jusqu'à 1,5 bloc, moitié au bord.
			float f = (float) (1 - 0.5 * Math.clamp((d - CENTER) / (radius - CENTER), 0, 1));
			ctx.blast(e, DAMAGE * f, f / NOTES, 0, radius);
		}
		scorch(ctx, at, r);
	}

	/** Herbe roussie, 12 blocs au plus, qui repousse 10 secondes plus tard ; une marque de brûlure au centre. */
	private static void scorch(SpellContext ctx, Vec3 at, RandomSource r) {
		ServerLevel level = ctx.level();
		FxModel mark = new FxScope(level, null).model("burn_mark", at, new Matrix4f().translate(0, 0.82F, 0).rotateY(r.nextFloat() * 6.28F).scale(1.6F), 0xFFFFFF, 2F);
		if (mark != null) {
			mark.lifetime(70);
		}
		BlockPos c = BlockPos.containing(at.x, at.y - 0.5, at.z);
		int done = 0;
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-2, 0, -2), c.offset(2, 0, 2))) {
			double d = p.distSqr(c);
			if (done >= SCORCH || d > 5 || d > 1.5 && r.nextInt(3) == 0 || !level.isLoaded(p)) {
				continue;
			}
			BlockState before = level.getBlockState(p);
			if (!before.is(Blocks.GRASS_BLOCK) && !before.is(Blocks.PODZOL) && !before.is(Blocks.MYCELIUM)) {
				continue;
			}
			BlockState burnt = Blocks.COARSE_DIRT.defaultBlockState();
			if (ctx.edits().set(p, burnt)) {
				TempBlocks.track(level, p, burnt, before, SCORCH_TICKS);
				done++;
			}
		}
	}

	// ---------- Accord final ----------

	private static void chord(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		Vec3 p = ctx.caster().position();
		for (int i = 0; i < NOTES; i++) {
			Vec3 mouth = s.feet[i].add(0, s.tall[i] * 3, 0);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, i % 2 == 0 ? BLUE : VIOLET, 3F), true, true, mouth.x, mouth.y + 0.5, mouth.z, 4, 0.4, 1, 0.4, 0.05);
			if (i % 2 == 0) {
				Lightning.arc(level, mouth, s.sky, WHITE, 1.6F);
			}
		}
		boolean perfect = s.right == NOTES;
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, perfect ? 0xFFFFFF : BLUE, 1F), true, true, s.ground.x, s.ground.y + 0.3, s.ground.z, 0, perfect ? STORM : 8, 0, 0, 1);
		ScreenFx.shake(level, p, 32, perfect ? 1.2F : 0.5F, 16);
		if (!perfect) {
			return;
		}
		doom(ctx, s);
		SpellFx.sound(level, p, "item.totem.use", 0.7F, 1.3F);
		SpellFx.sound(level, p, "entity.breeze.wind_burst", 2F, 0.6F);
		ScreenFx.flash(level, p, 48, 0.4F, WHITE);
		MagicCircle wave = ctx.fx().groundCircle(s.ground.add(0, 0.15, 0), 2F, ctx.color());
		if (wave != null) {
			wave.flash().setRadius(16F).setSpin(12F).close(20);
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(CHORD_REACH, 10, CHORD_REACH), ctx::canAffect)) {
			Vec3 out = e.position().subtract(s.ground).multiply(1, 0, 1);
			double d = out.length();
			double k = 1 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
			if (d < CHORD_REACH && k > 0) {
				SpellFx.motion(e, (d < 0.1 ? new Vec3(1, 0, 0) : out.scale(1 / d)).scale(0.95 * k).add(0, 0.4 * k, 0));
			}
		}
	}

	/** Qui est à découvert dans l'orage sera frappé une fois, les plus proches d'abord. */
	private static void doom(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		level.getEntitiesOfClass(LivingEntity.class, new AABB(s.ground, s.ground).inflate(STORM, 24, STORM), e -> ctx.canAffect(e) && flat(e, s) <= STORM && ZenithColumnSpell.open(level, e))
			.stream().sorted(Comparator.comparingDouble(e -> flat(e, s))).limit(STORM_TARGETS)
			.forEach(e -> s.doomed.put(e, LAST_STRIKE + 10 + (int) (flat(e, s) / STORM * (STORM_TICKS - 12))));
	}

	private static double flat(LivingEntity e, State s) {
		return e.position().subtract(s.ground).horizontalDistance();
	}

	/** L'orage s'éloigne du lanceur : des éclairs au hasard sur le front, et un pour chaque cible à découvert. */
	private static void storm(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		RandomSource r = level.getRandom();
		if (t % 2 == 0) {
			double d = 6 + (STORM - 6) * (t - LAST_STRIKE) / STORM_TICKS;
			double a = r.nextDouble() * Math.PI * 2;
			Vec3 at = s.ground.add(Math.cos(a) * d, 0, Math.sin(a) * d);
			if (level.isLoaded(BlockPos.containing(at))) {
				at = settle(level, at);
				bolt(level, at, VIOLET);
				scorch(ctx, at, r);
			}
		}
		s.doomed.forEach((e, when) -> {
			if (when == t && e.isAlive() && e.level() == level && ctx.canAffect(e) && ZenithColumnSpell.open(level, e)) {
				bolt(level, e.position(), WHITE);
				ctx.blast(e, STORM_DAMAGE, STORM_PART, 0, STORM);
			}
		});
	}

	private static void bolt(ServerLevel level, Vec3 at, int color) {
		Lightning.arc(level, at.add(0, 20, 0), at, color, 1.8F);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.LIGHTNING_SPARK, 0xFFFFFF, 1.3F), true, true, at.x, at.y + 0.5, at.z, 6, 0.5, 0.5, 0.5, 0.3);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, color, 1F), true, true, at.x, at.y + 0.15, at.z, 0, 3, 0, 0, 1);
		SpellFx.sound(level, at, "entity.lightning_bolt.impact", 2F, 0.7F + 0.3F * level.getRandom().nextFloat());
	}

	private static void sink(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		for (int i = 0; i < NOTES; i++) {
			if (s.pipes[i] != null) {
				s.pipes[i].swap("organ_pipe0").brightness(9).interpolation(20 + Math.abs(i - 4) * 2).pose(pipe(s, i, -0.05));
			}
		}
		SpellFx.sound(level, s.ground, "block.copper.break", 1.6F, 0.5F);
		SpellFx.sound(level, s.ground, "entity.warden.dig", 0.8F, 0.6F);
		SpellFx.sound(level, s.ground, "block.beacon.deactivate", 1.2F, 0.6F);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s == null) {
			return;
		}
		if (reason != EndReason.RELEASED || ctx.activeTicks() < END) {
			s.music.stop(ctx.level());
			FallGuard.protect(ctx.caster(), 20);
		}
	}

	/** Notes justes de ce lancement (tests). */
	static int rightNotes(SpellContext ctx) {
		return ctx.state() instanceof State s ? s.right : 0;
	}
}
