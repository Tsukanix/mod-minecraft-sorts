package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.ArcanumConfig;
import com.tsukanix.arcanum.fx.Beam;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.fx.SpellMusic;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.spell.BulkEdits;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * But cosmique (docs/PROMPT-BUT-COSMIQUE.md, demande de Tsukanix) — CHARGE. On maintient pour viser : un repère de
 * particules montre où le ballon va tomber. Au relâchement, la voiture-fusée « Comète » saute, fait un flip dans le ballon,
 * qui suit exactement la trajectoire annoncée. À l'impact : le but explose, puis « Nova », une chanteuse hologramme, sort du
 * cratère et chante 8 mesures ; au début de chaque mesure, une onde agrandit la zone démolie.
 *
 * <p>Voiture, chanteuse et chanson sont à nous (tools/textures/but_cosmique.py, tools/audio/but_cosmique.py). Tout est calé
 * sur la musique : 150 BPM, un temps = {@link #BEAT} ticks, l'hymne part au tick de l'impact.
 */
public class CosmicGoalSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(60, 60, 10, 10, 160, 120);
	/** Course, saut et flip : la voiture touche le ballon à ce tick après le relâchement. */
	static final int HIT = 16;
	static final int BEAT = 8;
	static final int BAR = 4 * BEAT;
	/** Mesures chantées (après une mesure d'entrée). */
	static final int BARS = 8;
	static final int FINALE = (BARS + 1) * BAR;
	static final int END = FINALE + 50;
	static final double GOAL_RADIUS = 14;
	static final double MAX_RADIUS = 48;
	/** Creux de la cuvette au centre (blocs). */
	static final int BOWL = 10;
	private static final float WAVE_DAMAGE = 9;
	/** +50 % (demande de Tsukanix) sur le réglage {@code cosmicGoal.damage}. */
	private static final float POWER = 1.5F;
	/** Au Colisée : part du sort qu'enlève le but en plein centre, puis chaque onde (le total reste sous le plafond du sort). */
	private static final float PVP_GOAL = 0.8F;
	private static final float PVP_WAVE = 0.05F;
	private static final float CAR_SCALE = 1.3F;
	private static final float BALL_SCALE = 1.5F;
	private static final float NOVA_SCALE = 4F;
	/** Redresse les modèles construits inclinés pour être bien éclairés de face (voir Model.tilt, but_cosmique.py). */
	private static final float UNTILT = (float) Math.toRadians(46);
	private static final int CORAL = 0xFF7A6E;
	private static final int VIOLET = 0xA04BFF;
	private static final int GOLD = 0xFFD25E;
	private static final int CYAN = 0x7CF6FF;
	private static final int[] CONFETTI = { CORAL, VIOLET, GOLD, CYAN };
	private static final Block[] LIGHTS = { Blocks.STAINED_GLASS.pink(), Blocks.STAINED_GLASS.purple(), Blocks.STAINED_GLASS.yellow(),
		Blocks.STAINED_GLASS.lightBlue() };

	public CosmicGoalSpell() {
		super(Arcanum.id("cosmic_goal"));
	}

	@Override
	public boolean combo() {
		return true;
	}

	@Override
	public CastMode mode() {
		return CastMode.CHARGE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class State {
		/** Ticks depuis le relâchement ; -1 tant qu'on vise. */
		int kick = -1;
		int flight = 20;
		/** Ticks depuis l'impact ; -1 avant. */
		int show = -1;
		Vec3 target;
		Vec3 car0;
		Vec3 ball0;
		float yaw;
		FxModel car;
		FxModel front;
		FxModel rear;
		FxModel flame;
		FxModel ball;
		float spin;
		MagicCircle outer;
		MagicCircle inner;
		// Nova
		float novaYaw;
		FxModel body;
		FxModel head;
		FxModel face;
		FxModel left;
		FxModel right;
		FxModel ribbonL;
		FxModel ribbonR;
		final List<Beam> lights = new ArrayList<>();
		Demolition demolition;
		Set<UUID> heard;
		boolean anthem;
	}

	// ---------- Viser ----------

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		ctx.fx().allowUpTo(72);
		place(ctx, s);
		Vec3 c = s.car0;
		s.car = model(ctx, "cosmic_car", c, 3F);
		s.front = model(ctx, "cosmic_axle", c, 3F);
		s.rear = model(ctx, "cosmic_axle", c, 3F);
		s.ball = model(ctx, "cosmic_ball", s.ball0, 6F);
		s.outer = ctx.fx().groundCircle(s.target.add(0, 0.15, 0), (float) GOAL_RADIUS, ctx.color());
		s.inner = ctx.fx().groundCircle(s.target.add(0, 0.2, 0), 5F, ctx.color());
		if (s.outer != null) s.outer.setSpin(2F);
		if (s.inner != null) s.inner.setSpin(-5F);
		poseCar(s, s.car0, 0, 0);
		poseBall(s, s.ball0);
		SpellFx.sound(ctx.level(), c, "block.beacon.activate", 1.0F, 1.6F);
		SpellFx.sound(ctx.level(), c, "block.piston.extend", 0.8F, 0.6F);
	}

	private static FxModel model(SpellContext ctx, String name, Vec3 at, float range) {
		FxModel m = ctx.fx().model(name, at, new Matrix4f().scale(0.02F), 0xFFFFFF, range);
		return m == null ? null : m.everyTick();
	}

	/** Voiture et ballon à droite de la vue (la visée reste dégagée), point de chute sous le regard. */
	private static void place(SpellContext ctx, State s) {
		ServerPlayer p = ctx.caster();
		s.target = aim(p);
		double yr = Math.toRadians(p.getYRot());
		Vec3 f = new Vec3(-Math.sin(yr), 0, Math.cos(yr));
		Vec3 r = SpellFx.right(p);
		Vec3 feet = p.position();
		s.car0 = feet.add(f.scale(4)).add(r.scale(4.6)).add(0, 0.65, 0);
		s.ball0 = feet.add(f.scale(12)).add(r.scale(3.8)).add(0, 1.4, 0);
		Vec3 d = s.ball0.subtract(s.car0);
		s.yaw = (float) Math.atan2(d.x, d.z);
	}

	/** Sol visé. Le rayon s'arrête aux tronçons chargés (viser ne doit rien charger) ; dans le vide, on descend jusqu'au sol. */
	static Vec3 aim(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle().normalize();
		double range = 0;
		while (range < STATS.range() && level.isLoaded(BlockPos.containing(eye.add(look.scale(range + 8))))) {
			range += 8;
		}
		var hit = p.pick(range, 1F, false);
		Vec3 at = hit.getLocation();
		if (hit.getType() != HitResult.Type.MISS || range <= 0) {
			return at;
		}
		int x = Mth.floor(at.x);
		int z = Mth.floor(at.z);
		int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		return ground <= level.getMinY() ? at : new Vec3(at.x, Math.min(at.y, ground), at.z);
	}

	/** Trajectoire du ballon : une cloche, de {@code from} (t = 0) à {@code to} (t = 1). */
	static Vec3 arc(Vec3 from, Vec3 to, double t) {
		double height = 5 + from.distanceTo(to) * 0.22;
		return from.lerp(to, t).add(0, 4 * height * t * (1 - t), 0);
	}

	private static void tickAim(SpellContext ctx, State s) {
		place(ctx, s);
		int t = ctx.activeTicks();
		poseCar(s, s.car0.add(0, Math.sin(t * 1.9) * 0.02, 0), 0, 0);
		poseBall(s, s.ball0.add(0, Math.sin(t * 0.2) * 0.12, 0));
		if (s.outer != null) s.outer.moveTo(s.target.add(0, 0.15, 0));
		if (s.inner != null) s.inner.moveTo(s.target.add(0, 0.2, 0));
		marker(ctx.level(), s, t, 1);
		if (t % 2 == 0) {
			for (int i = 1; i < 24; i++) {
				SpellStage.far(ctx.level(), ArcanumParticles.of(ArcanumParticles.GLINT, i % 2 == 0 ? GOLD : CYAN, 0.9F),
					arc(s.ball0, s.target, i / 24.0), 1, 0, 0);
			}
		}
		if (t % 6 == 0) {
			SpellFx.sound(ctx.level(), s.car0, "block.beacon.ambient", 0.6F, 1.6F);
		}
	}

	/** Le point de chute : couronne qui tourne au bord de l'explosion et colonne de lumière. {@code k} : 1 → 0 à l'impact. */
	private static void marker(ServerLevel level, State s, int t, double k) {
		double r = 2 + (GOAL_RADIUS - 2) * k;
		for (int i = 0; i < 10; i++) {
			double a = t * 0.09 + i * Math.PI / 5;
			SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.GLOW, CONFETTI[i % 4], 1.8F),
				s.target.add(Math.cos(a) * r, 0.4, Math.sin(a) * r), 1, 0, 0);
		}
		for (int i = 0; i < 5; i++) {
			SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.GLOW, i % 2 == 0 ? GOLD : CORAL, 1.6F),
				s.target.add(0, 0.5 + (t * 0.7 + i * 5) % 24, 0), 1, 0.12, 0);
		}
	}

	// ---------- Tirer ----------

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		ctx.keepAlive();
		place(ctx, s);
		s.kick = 0;
		s.flight = (int) Math.clamp(s.ball0.distanceTo(s.target) / 2.7, 20, 45);
		s.flame = model(ctx, "cosmic_flame", s.car0, 3F);
		if (ArcanumConfig.cosmicGoalMusic()) {
			s.heard = SpellMusic.play(level, s.car0, 96, SpellMusic.GOAL_RISE, ctx.caster());
		}
		SpellFx.sound(level, s.car0, "entity.firework_rocket.launch", 1.5F, 0.6F);
		SpellFx.sound(level, s.car0, "entity.blaze.shoot", 1.0F, 0.7F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		if (s.kick < 0) {
			tickAim(ctx, s);
			return;
		}
		if (s.show >= 0) {
			tickShow(ctx, s, ++s.show);
			return;
		}
		int k = ++s.kick;
		tickCar(ctx, s, k);
		if (k >= HIT) {
			tickBall(ctx, s, k - HIT);
		}
		marker(ctx.level(), s, k, k < HIT ? 1 : 1 - (k - HIT) / (double) s.flight);
	}

	private static void tickCar(SpellContext ctx, State s, int k) {
		if (s.car == null || s.car.isClosing()) {
			return;
		}
		ServerLevel level = ctx.level();
		Vec3 dir = s.ball0.subtract(s.car0).multiply(1, 0, 1).normalize();
		// Au contact, le nez de la voiture est contre le ballon.
		Vec3 hit = s.ball0.subtract(dir.scale(2.4));
		Vec3 at;
		if (k <= HIT) {
			double u = k / (double) HIT;
			at = new Vec3(Mth.lerp(u * u, s.car0.x, hit.x), s.car0.y, Mth.lerp(u * u, s.car0.z, hit.z));
		} else {
			at = new Vec3(hit.x, s.car0.y, hit.z).add(dir.scale((k - HIT) * 0.75));
		}
		// Saut du tick 5 au tick 27, un tour complet vers l'avant du tick 9 au tick 21.
		double jump = Math.clamp((k - 5) / 22.0, 0, 1);
		at = at.add(0, 2.2 * 4 * jump * (1 - jump), 0);
		float turn = Math.clamp((k - 9) / 12F, 0F, 1F);
		float flip = Mth.TWO_PI * turn * turn * (3 - 2 * turn);
		s.spin += 0.5F;
		poseCar(s, at, flip, s.spin);
		Vector3f n = carMatrix(s, flip).transformPosition(new Vector3f(0, 0, -1.6F));
		Vec3 nozzle = at.add(n.x, n.y, n.z);
		SpellStage.far(level, SoftParticles.FLAME, nozzle, 5, 0.12, 0.03);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.GLOW, CONFETTI[k & 3], 1.4F), nozzle.x, nozzle.y, nozzle.z, 4, 0.15, 0.15, 0.15, 0.04);
		if (k == 5) {
			SpellFx.sound(level, at, "entity.breeze.jump", 1.5F, 1.0F);
			ParticleShapes.shockwave(level, SoftParticles.CLOUD, at.add(0, -0.5, 0), 0.4, 20, 0.25);
		} else if (k == 9) {
			SpellFx.sound(level, at, "entity.breeze.shoot", 1.3F, 1.4F);
		} else if (k == HIT + 14) {
			for (FxModel m : new FxModel[] { s.car, s.front, s.rear, s.flame }) {
				if (m != null) m.close(5);
			}
			ParticleShapes.burst(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, GOLD, 1.2F), at, 30, 0.3);
		}
	}

	private static void tickBall(SpellContext ctx, State s, int f) {
		ServerLevel level = ctx.level();
		if (f == 0) {
			ScreenFx.flash(level, s.ball0, 30, 0.35F, 0xFFF3D0);
			ScreenFx.shake(level, s.ball0, 30, 1.6F, 8);
			ScreenFx.speed(level, s.ball0, 14, 0.7F, GOLD, 10);
			SpellFx.sound(level, s.ball0, "entity.generic.explode", 1.2F, 1.5F);
			SpellFx.sound(level, s.ball0, "entity.warden.sonic_boom", 0.8F, 1.7F);
			SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, GOLD, 1F), s.ball0, 1, 0, 0);
			ParticleShapes.burst(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, GOLD, 1.5F), s.ball0, 60, 0.7);
		}
		double t = Math.min(1, f / (double) s.flight);
		Vec3 at = arc(s.ball0, s.target, t);
		s.spin += 0.35F;
		poseBall(s, at);
		SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.GLOW, CONFETTI[f & 3], 3F), at, 6, 0.35, 0.02);
		SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, GOLD, 1.3F), at, 4, 0.5, 0.06);
		if (f % 5 == 0) {
			SpellFx.sound(level, s.target, "block.note_block.bell", 3.0F, 0.7F + (float) t * 1.3F);
		}
		if (f >= s.flight) {
			goal(ctx, s);
		}
	}

	// ---------- Le but ----------

	private static void goal(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 c = s.target;
		s.show = 0;
		for (FxModel m : new FxModel[] { s.ball, s.car, s.front, s.rear, s.flame }) {
			if (m != null) m.close(2);
		}
		if (s.outer != null) s.outer.flash().close(14);
		if (s.inner != null) s.inner.flash().close(14);
		if (ArcanumConfig.cosmicGoalMusic()) {
			SpellMusic.stop(level, SpellMusic.GOAL_RISE, s.heard);
			s.heard = SpellMusic.play(level, c, 160, SpellMusic.GOAL_ANTHEM, caster);
			s.anthem = true;
		}
		ScreenFx.flash(level, c, 140, 0.75F, 0xFFE9D0);
		ScreenFx.shake(level, c, 110, 4F, 24);
		SpellFx.sound(level, c, "entity.generic.explode", 8F, 0.6F);
		SpellFx.sound(level, c, "entity.firework_rocket.large_blast", 8F, 0.8F);
		// Éclat de lumière qui remplit la zone, et le mot géant au-dessus.
		FxModel burst = ctx.fx().model("cosmic_burst", c.add(0, 5, 0), new Matrix4f().scale(0.3F), 0xFFFFFF, 6F);
		if (burst != null) burst.faceViewer().interpolation(7).pose(new Matrix4f().scale(15F)).lifetime(12);
		FxModel text = ctx.fx().model("cosmic_text", c.add(0, 23, 0), new Matrix4f().scale(0.1F).rotateX(UNTILT), 0xFFFFFF, 6F);
		if (text != null) text.faceViewer().interpolation(6).pose(new Matrix4f().scale(5.5F).rotateX(UNTILT)).lifetime(70);
		SpellStage.far(level, SoftParticles.EXPLOSION_EMITTER, c, 2, 2, 0);
		for (int color : CONFETTI) {
			SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.GLOW, color, 4F), c.add(0, 2, 0), 40, 1.5, 0.9);
			SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, color, 2F), c.add(0, 3, 0), 25, 2, 0.8);
		}
		SpellStage.shockwave(ctx, ctx.spell().id().getPath(), c, (float) GOAL_RADIUS, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, GOLD, 1.5F));
		SpellStage.debrisBurst(ctx, c, 8, 14, 1.6);

		float base = ArcanumConfig.cosmicGoalDamage();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(GOAL_RADIUS), ctx::canAffect)) {
			double d = e.position().distanceTo(c);
			if (d <= GOAL_RADIUS) {
				ctx.blast(e, base * POWER * (float) (1 - 0.65 * d / GOAL_RADIUS), PVP_GOAL, d, GOAL_RADIUS);
				shove(e, c, 1.5, 0.8);
			}
		}
		s.demolition = new Demolition(caster, BlockPos.containing(c.x, c.y - 0.01, c.z));
		if (ArcanumConfig.cosmicGoalTerrain()) {
			BulkEdits.submit(s.demolition);
		}
		s.demolition.front = GOAL_RADIUS;
		Vec3 to = caster.position().subtract(c);
		s.novaYaw = (float) Math.atan2(to.x, to.z); // elle chante face au lanceur
	}

	private static void shove(LivingEntity e, Vec3 from, double out, double up) {
		Vec3 d = e.position().subtract(from).multiply(1, 0, 1);
		d = d.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : d.normalize();
		e.setDeltaMovement(e.getDeltaMovement().add(d.x * out, up, d.z * out));
		e.needsSync = true;
	}

	// ---------- Le concert ----------

	private static void tickShow(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		if (t == 6) {
			enterNova(ctx, s);
		}
		if (t > 6 && t <= END - 10 && t % 2 == 0) {
			poseNova(s, t);
		}
		if (t >= BAR && t < FINALE) {
			if (t % BAR == 0) {
				wave(ctx, s, t / BAR);
			} else if (t % BEAT == 0) {
				strike(ctx, s, t / BEAT);
			}
			tickLights(s, t);
		}
		Vec3 stage = s.target.add(0, 1, 0);
		if (t % 2 == 0 && t < FINALE) {
			double a = t * 0.13;
			for (int i = 0; i < 4; i++) {
				double b = a + i * Math.PI / 2;
				SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, CONFETTI[i], 1.6F),
					stage.add(Math.cos(b) * 5, (t * 0.25 + i * 3) % 14, Math.sin(b) * 5), 1, 0.1, 0.02);
			}
			SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.RUNE, CONFETTI[(t / 2) & 3], 2.5F), stage.add(0, 12, 0), 2, 3, 0.12);
		}
		if (t == FINALE) {
			ScreenFx.flash(level, s.target, 140, 0.5F, 0xFFD9F0);
			ScreenFx.shake(level, s.target, 110, 2.5F, 16);
			for (Beam b : s.lights) b.fadeOut(12);
			SpellFx.sound(level, s.target, "entity.firework_rocket.large_blast_far", 8F, 1F);
			for (int color : CONFETTI) {
				SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.STAR_SPARK, color, 2.4F), stage.add(0, 8, 0), 50, 3, 0.7);
			}
		}
		if (t == END - 10) {
			for (FxModel m : new FxModel[] { s.body, s.head, s.face, s.left, s.right, s.ribbonL, s.ribbonR }) {
				if (m != null) m.close(8);
			}
			for (int color : CONFETTI) {
				SpellStage.far(level, ArcanumParticles.of(ArcanumParticles.GLINT, color, 1.6F), stage.add(0, 6, 0), 40, 1.5, 3, 1.5, 0.15);
			}
		}
		if (t >= END) {
			ctx.end();
		}
	}

	private static void enterNova(SpellContext ctx, State s) {
		Vec3 at = s.target;
		s.body = model(ctx, "nova_body", at, 6F);
		s.head = model(ctx, "nova_head", at, 6F);
		s.face = model(ctx, "nova_face", at, 6F);
		s.right = model(ctx, "nova_arm_mic", at, 6F);
		s.left = model(ctx, "nova_arm", at, 6F);
		s.ribbonL = model(ctx, "nova_ribbon", at, 6F);
		s.ribbonR = model(ctx, "nova_ribbon", at, 6F);
		for (int i = 0; i < 12; i++) {
			Beam b = ctx.fx().beam(LIGHTS[i & 3].defaultBlockState(), at, at.add(0, 0.5, 0), 0.35F, -1);
			if (b != null) s.lights.add(b);
		}
		SpellFx.sound(ctx.level(), at, "block.beacon.power_select", 6F, 1.2F);
	}

	/** Douze faisceaux autour de la scène, qui battent comme un égaliseur. */
	private static void tickLights(State s, int t) {
		if (t % 2 != 0) {
			return;
		}
		double beat = 1 - t % BEAT / (double) BEAT;
		for (int i = 0; i < s.lights.size(); i++) {
			double a = i * Math.PI / 6 + t * 0.012;
			double h = 5 + 9 * beat * (0.55 + 0.45 * Math.sin(i * 2.4 + t * 0.21));
			Vec3 foot = s.target.add(Math.cos(a) * 9, 0.3, Math.sin(a) * 9);
			s.lights.get(i).set(foot, foot.add(Math.cos(a) * h * 0.35, h, Math.sin(a) * h * 0.35));
		}
	}

	/** Rayon démoli après la mesure {@code n} (0 = l'explosion du but). */
	static double radius(int n) {
		return GOAL_RADIUS + (MAX_RADIUS - GOAL_RADIUS) * Math.min(BARS, n) / BARS;
	}

	/** Début de mesure : la zone démolie grandit, tout ce qui s'y trouve est blessé et repoussé. */
	private static void wave(SpellContext ctx, State s, int n) {
		ServerLevel level = ctx.level();
		Vec3 c = s.target;
		double r = radius(n);
		s.demolition.front = r;
		int color = CONFETTI[n & 3];
		MagicCircle ring = ctx.fx().groundCircle(c.add(0, 1, 0), 6F, color);
		if (ring != null) ring.flash().setRadius((float) r).setSpin(9F).close(20);
		int points = (int) Math.min(150, r * 4);
		ParticleShapes.shockwave(level, ArcanumParticles.of(ArcanumParticles.GLOW, color, 3F), c.add(0, 1.5, 0), r * 0.5, points, 1.4);
		for (int i = 0; i < 36; i++) {
			double a = i * Math.PI / 18;
			SpellStage.far(level, SoftParticles.LARGE_SMOKE, c.add(Math.cos(a) * r, 1.5, Math.sin(a) * r), 1, 1.2, 0.04);
		}
		rubble(ctx, s, r, 6);
		ScreenFx.shake(level, c, r + 40, 2.2F, 10);
		SpellFx.sound(level, c, "entity.generic.explode", 7F, 0.7F + 0.04F * n);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r, 24, r), ctx::canAffect)) {
			Vec3 d = e.position().subtract(c);
			if (d.x * d.x + d.z * d.z <= r * r) {
				ctx.blast(e, WAVE_DAMAGE, PVP_WAVE, Math.sqrt(d.x * d.x + d.z * d.z), MAX_RADIUS);
				shove(e, c, 0.8, 0.4);
			}
		}
	}

	/** Les autres temps : un trait de lumière part du micro et fait sauter le bord de la zone (visuel). */
	private static void strike(SpellContext ctx, State s, int beat) {
		double r = s.demolition.front;
		double a = beat * 2.4;
		Vec3 to = s.target.add(Math.cos(a) * r, 1, Math.sin(a) * r);
		Vec3 mic = s.target.add(Math.sin(s.novaYaw) * 3.6, 10.4, Math.cos(s.novaYaw) * 3.6);
		Beam b = ctx.fx().beam(LIGHTS[beat & 3].defaultBlockState(), mic, to, 0.45F, CONFETTI[beat & 3]);
		if (b != null) b.fadeOut(7);
		SpellStage.far(ctx.level(), SoftParticles.EXPLOSION, to, 3, 1.2, 0);
		SpellStage.far(ctx.level(), ArcanumParticles.of(ArcanumParticles.STAR_SPARK, CONFETTI[beat & 3], 1.8F), to, 16, 0.6, 0.4);
		SpellStage.debrisBurst(ctx, to, 3, 3, 1.2);
	}

	/** Gravats lancés depuis le bord de la zone démolie. */
	private static void rubble(SpellContext ctx, State s, double r, int spots) {
		double shift = ctx.level().getRandom().nextDouble() * Math.PI;
		for (int i = 0; i < spots; i++) {
			double a = shift + i * Math.PI * 2 / spots;
			double x = s.target.x + Math.cos(a) * r;
			double z = s.target.z + Math.sin(a) * r;
			BlockPos column = BlockPos.containing(x, s.target.y, z);
			if (ctx.level().isLoaded(column)) {
				int y = ctx.level().getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
				SpellStage.debrisBurst(ctx, new Vec3(x, y, z), 3, 2, 1.8);
			}
		}
	}

	// ---------- Poses (l'avant d'un modèle regarde vers +z dans le repère de la pose) ----------

	private static Matrix4f carMatrix(State s, float flip) {
		return new Matrix4f().rotateY(s.yaw).rotateX(flip).scale(CAR_SCALE);
	}

	private static void poseCar(State s, Vec3 at, float flip, float spin) {
		set(s.car, at, carMatrix(s, flip), 1);
		set(s.front, at, carMatrix(s, flip).translate(0, -3.6F / 16, 12.5F / 16).rotateX(spin), 1);
		set(s.rear, at, carMatrix(s, flip).translate(0, -3.6F / 16, -11.5F / 16).rotateX(spin), 1);
		float flicker = 0.9F + 0.25F * Mth.sin(spin * 5);
		set(s.flame, at, carMatrix(s, flip).translate(0, -0.04F, -1.25F).rotateX(Mth.HALF_PI).scale(1, flicker, 1), 1);
	}

	private static void poseBall(State s, Vec3 at) {
		set(s.ball, at, new Matrix4f().rotateY(s.yaw).rotateX(s.spin).scale(BALL_SCALE), 1);
	}

	private static void set(FxModel m, Vec3 at, Matrix4f pose, int interpolation) {
		if (m != null && !m.isClosing()) {
			m.moveTo(at).interpolation(interpolation).pose(pose);
		}
	}

	/** Chorégraphie sur les temps : elle monte du cratère, balance, et abaisse le bras gauche au début de chaque mesure. */
	private static void poseNova(State s, int t) {
		float rise = Math.clamp((t - 6) / 24F, 0F, 1F);
		rise = 1 - (1 - rise) * (1 - rise);
		float beat = t * Mth.PI / BEAT;
		boolean finale = t >= FINALE;
		float bounce = finale ? 0 : 0.10F * Math.abs(Mth.cos(beat / 2));
		float sway = finale ? 0 : 0.09F * Mth.sin(beat / 2);
		float turn = finale ? 0 : 0.35F * Mth.sin(beat / 8);
		Vec3 at = s.target.add(0, (rise - 1) * 9 + 1 + bounce * NOVA_SCALE, 0);
		// Pieds au point visé : l'origine du corps est 1,5 bloc (× échelle) plus haut.
		Matrix4f body = new Matrix4f().rotateY(s.novaYaw + turn).scale(NOVA_SCALE * (0.3F + 0.7F * rise)).rotateZ(sway).translate(0, 1.5F, 0);
		set(s.body, at, body, 2);
		Matrix4f head = new Matrix4f(body).translate(0, 0.86F, 0).rotateZ(-sway * 1.6F).rotateX(finale ? -0.25F : 0.08F * Mth.sin(beat));
		set(s.head, at, head, 2);
		set(s.face, at, new Matrix4f(head).rotateX(UNTILT), 2);
		// Bras droit : le micro devant la bouche. Bras gauche : levé pendant la mesure, abattu sur l'onde.
		set(s.right, at, new Matrix4f(body).translate(-0.31F, 0.64F, 0).rotateZ(-0.5F).rotateX(-2.1F + 0.06F * Mth.sin(beat)), 2);
		float in = t % BAR / (float) BAR;
		float lift = finale ? 1 : in < 0.12F ? 0.15F : Math.clamp((in - 0.12F) / 0.7F, 0.15F, 1F);
		set(s.left, at, new Matrix4f(body).translate(0.31F, 0.64F, 0).rotateZ(0.35F + 2.35F * lift).rotateX(-0.35F), 2);
		float wind = 0.14F * Mth.sin(beat / 2 - 0.7F);
		set(s.ribbonL, at, new Matrix4f(head).translate(-0.40F, 0.62F, -0.05F).rotateZ(-0.30F + wind).rotateX(0.18F), 2);
		set(s.ribbonR, at, new Matrix4f(head).translate(0.40F, 0.62F, -0.05F).rotateZ(0.30F + wind).rotateX(0.18F), 2);
	}

	// ---------- Fin ----------

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s == null || reason == EndReason.RELEASED && s.show >= END) {
			return; // fini normalement : la chanson s'éteint d'elle-même
		}
		if (s.demolition != null) {
			s.demolition.cancelled = true;
		}
		if (s.heard != null) {
			SpellMusic.stop(ctx.level(), s.anthem ? SpellMusic.GOAL_ANTHEM : SpellMusic.GOAL_RISE, s.heard);
		}
	}

	// ---------- Démolition ----------

	/**
	 * Cuvette creusée du centre vers le bord, colonne par colonne, sans jamais dépasser {@link #front} (l'onde en cours) :
	 * tout ce qui dépasse au-dessus tombe aussi. Le sol sous le lanceur est épargné ; une colonne s'arrête au premier liquide.
	 */
	static final class Demolition implements BulkEdits.Job {
		private static final int MAX_ABOVE = 60;
		private static final int MAX_BELOW = 40;
		/** Décalages (dx, dz) triés par distance, communs à tous les lancements. */
		private static final int[][] COLUMNS = columns();
		private final BulkEdits.Writer writer;
		private final ServerPlayer caster;
		private final ServerLevel level;
		private final BlockPos center;
		private final BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		private int next;
		double front;
		boolean cancelled;

		Demolition(ServerPlayer caster, BlockPos center) {
			this.writer = new BulkEdits.Writer(caster).journal();
			this.caster = caster;
			this.level = caster.level();
			this.center = center;
		}

		private static int[][] columns() {
			int r = (int) MAX_RADIUS;
			List<int[]> list = new ArrayList<>();
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					if (x * x + z * z <= r * r) list.add(new int[] { x, z, x * x + z * z });
				}
			}
			list.sort((a, b) -> Integer.compare(a[2], b[2]));
			return list.toArray(new int[0][]);
		}

		@Override
		public boolean step(long deadline) {
			while (!cancelled && next < COLUMNS.length && COLUMNS[next][2] <= front * front) {
				int[] c = COLUMNS[next++];
				dig(center.getX() + c[0], center.getZ() + c[1], c[2]);
				if (System.nanoTime() >= deadline) {
					return false;
				}
			}
			return cancelled || next >= COLUMNS.length;
		}

		/** Sol naturel (pas un arbre ni une construction). */
		private static boolean natural(BlockState s) {
			return s.is(BlockTags.DIRT) || s.is(BlockTags.GRASS_BLOCKS) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD)
				|| s.is(BlockTags.BASE_STONE_NETHER) || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.GRAVEL) || s.is(Blocks.END_STONE)
				|| s.is(Blocks.SANDSTONE) || s.is(Blocks.SNOW_BLOCK);
		}

		private void dig(int x, int z, int d2) {
			if (caster.level() == level && Math.abs(caster.getX() - x - 0.5) < 2.5 && Math.abs(caster.getZ() - z - 0.5) < 2.5) {
				return;
			}
			LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
			if (chunk == null || !writer.allowed(x, z)) {
				return;
			}
			int top = Math.min(chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15), center.getY() + MAX_ABOVE);
			int floor = center.getY() - (int) Math.round(BOWL * (1 - d2 / (MAX_RADIUS * MAX_RADIUS)));
			// Terrain en contrebas : la cuvette suit le relief, 2 à 5 blocs sous le premier sol naturel (arbres et maisons tombent).
			int scrape = 2 + (int) Math.round(3 * (1 - Math.sqrt(d2) / MAX_RADIUS));
			int lowest = Math.max(level.getMinY(), center.getY() - MAX_BELOW);
			boolean ground = false;
			for (int y = top; y >= floor || !ground && y >= lowest; y--) {
				BlockState state = chunk.getBlockState(m.set(x, y, z));
				if (state.isAir()) {
					continue;
				}
				if (!ground && natural(state)) {
					ground = true;
					floor = Math.min(floor, y - scrape);
				}
				if (!state.getFluidState().isEmpty()) {
					return;
				}
				if (BulkEdits.Writer.editable(state)) {
					writer.set(m, Blocks.AIR.defaultBlockState());
				}
			}
		}
	}
}
