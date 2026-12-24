package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Ramparts;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;
import com.tsukanix.arcanum.summon.Summon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Obus-faucon (docs/FICHES-SORTS.md, n° 16) — STEER, tier 3, attaque.
 *
 * <p>L'obus se déplie sur l'épaule, part à {@link #LAUNCH} et tourne vers le regard de {@link #TURN} degrés par tick. Clic gauche : il
 * pique tout droit, plus vite. Relâché, il garde son cap. Contact ou {@link #LIFE} : explosion. {@link #HEALTH} dégâts l'abattent sans
 * explosion. Il passe les Deux-Portes, et l'Heure lente le ralentit.
 */
public class FalconShellSpell extends Spell {
	private static final SpellStats STATS = SpellStats.channel(40, 0.3F, 120, 260, 110);
	static final float DAMAGE = 48;
	static final int LAUNCH = 10;
	static final int LIFE = 130;
	static final double SLOW = 0.6;
	static final double FAST = 1.1;
	static final double DIVE = 1.8;
	static final double TURN = 4;
	static final double BLAST = 6;
	static final double CORE = 2;
	static final float HEALTH = 6;
	static final int CRATER = 60;
	private static final int SMOKE = 0x6A6E78;

	public FalconShellSpell() {
		super(Arcanum.id("falcon_shell"));
	}

	@Override
	public CastMode mode() {
		return CastMode.STEER;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class State {
		Vec3 at;
		Vec3 dir;
		double flown;
		float roll;
		boolean dive;
		boolean cried;
		boolean done;
		FxModel bird;
		Summon body;
		/** Blocs cassés par l'explosion (tests). */
		int broken = -1;
	}

	/** Où en est l'obus (tests) ; null s'il n'y en a pas. */
	public static Vec3 at(SpellContext ctx) {
		return ctx.state() instanceof State s ? s.at : null;
	}

	/** Blocs cassés par l'explosion, -1 s'il n'a pas explosé (tests). */
	public static int broken(SpellContext ctx) {
		return ctx.state() instanceof State s ? s.broken : -1;
	}

	private static Vec3 shoulder(ServerPlayer p) {
		return p.getEyePosition().add(SpellFx.right(p).scale(0.75)).add(0, 0.1, 0).add(p.getLookAngle().scale(0.3));
	}

	private static Matrix4f pose(State s, float size) {
		return new Matrix4f().rotate(ThunderDragonSpell.facing(s.dir)).rotateZ(s.roll).scale(size);
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		ctx.setState(s);
		ServerPlayer p = ctx.caster();
		s.at = shoulder(p);
		s.dir = p.getLookAngle();
		s.bird = ctx.fx().model("falcon_folded", s.at, pose(s, 0.3F), 0xFFFFFF, 7F);
		if (s.bird != null) {
			s.bird.everyTick().interpolation(1);
		}
		SpellFx.speed(p, "falcon_shell", -0.5);
		SpellFx.ownSound(ctx.level(), s.at, "falcon_shell.unfold", 1F, 1F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		if (s.done) {
			return;
		}
		if (t < LAUNCH) {
			s.at = shoulder(ctx.caster());
			s.dir = ctx.caster().getLookAngle();
			if (s.bird != null) {
				s.bird.moveTo(s.at).pose(pose(s, 0.3F + 0.5F * t / LAUNCH));
			}
			return;
		}
		if (t == LAUNCH) {
			launch(ctx, s);
		}
		fly(ctx, s, t);
	}

	private static void launch(SpellContext ctx, State s) {
		// Il part de l'épaule, mais jamais de l'autre côté d'un mur.
		Vec3 eye = ctx.caster().getEyePosition();
		HitResult wall = ctx.level().clip(new ClipContext(eye, s.at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster()));
		if (wall.getType() != HitResult.Type.MISS) {
			s.at = eye;
		}
		if (s.bird != null) {
			s.bird.swap("falcon_shell");
		}
		s.body = new Summon(Summon.FALCON, ctx.level()).setup(ctx, HEALTH, 1, 0, ctx.color(), 0).onBroken(m -> shot(ctx, s));
		s.body.carry(s.at.add(0, -Summon.FALCON.getHeight() / 2, 0));
		ctx.level().addFreshEntity(s.body);
		SpellFx.ownSound(ctx.level(), s.at, "falcon_shell.launch", 1.3F, 1F);
	}

	/** Abattu : il tombe en morceaux, sans explosion. */
	private static void shot(SpellContext ctx, State s) {
		s.done = true;
		ServerLevel level = ctx.level();
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.DRILL_SPARK, 0xFFE066, 1.1F), true, true, s.at.x, s.at.y, s.at.z, 24, 0.3, 0.3, 0.3, 0.35);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, SMOKE, 1.2F), true, true, s.at.x, s.at.y, s.at.z, 10, 0.3, 0.3, 0.3, 0.05);
		SpellFx.sound(level, s.at, "entity.iron_golem.damage", 1.3F, 1.3F);
		ctx.end();
	}

	private static void fly(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		Vec3 before = s.dir;
		if (!s.dive && ctx.isHeld()) {
			// Il vise ce que son maître regarde, pas une direction parallèle ; tout près du point, il garde son cap.
			Vec3 eye = ctx.caster().getEyePosition();
			Vec3 aim = SpellFx.aimPoint(ctx, STATS.range());
			LivingEntity prey = SpellFx.firstEntityOnLine(ctx, eye, aim, 0.8);
			Vec3 way = (prey != null ? prey.getBoundingBox().getCenter() : aim).subtract(s.at);
			s.dir = toward(s.dir, way.lengthSqr() < 9 ? s.dir : way.normalize(), TURN);
		}
		double speed = s.dive ? DIVE : SpellFx.lerp(Math.clamp((t - LAUNCH) / 30F, 0F, 1F), SLOW, FAST);
		speed *= SlowHourSpell.rate(ctx, s.at);
		s.roll += (float) (Math.clamp(before.cross(s.dir).y * -14, -0.9, 0.9) - s.roll) * 0.25F;
		Vec3 to = s.at.add(s.dir.scale(speed));
		if (!level.isLoaded(BlockPos.containing(to))) {
			s.done = true;
			ctx.end();
			return;
		}
		Vec3[] gate = TwinGatesSpell.through(level, s.at, to);
		if (gate != null) {
			s.at = gate[0];
			s.dir = gate[1];
			to = s.at.add(s.dir.scale(speed * 0.5));
		}
		HitResult wall = level.clip(new ClipContext(s.at, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster()));
		boolean hit = wall.getType() != HitResult.Type.MISS;
		if (hit) {
			to = wall.getLocation().subtract(s.dir.scale(0.15));
		}
		LivingEntity e = SpellFx.firstTouched(ctx, s.at, to, 0.45);
		if (e != null) {
			hit = true;
			Vec3 c = e.getBoundingBox().getCenter();
			to = s.at.add(s.dir.scale(Math.max(0, c.subtract(s.at).dot(s.dir))));
		}
		s.flown += speed;
		Vec3 from = s.at;
		s.at = to;
		s.body.carry(s.at.add(0, -Summon.FALCON.getHeight() / 2, 0));
		if (s.bird != null) {
			s.bird.moveTo(s.at).pose(pose(s, s.dive ? 0.85F : 1F));
			if (s.dive || t % 12 < 9) { // il bat des ailes, puis plane
				s.bird.swap(s.dive ? "falcon_folded" : t % 12 % 6 < 3 ? "falcon_shell" : "falcon_down");
			}
		}
		trail(ctx, s, from, t);
		if (!s.cried) { // un cri, une seconde avant l'impact
			Vec3 ahead = s.at.add(s.dir.scale(speed * 20));
			if (t >= LIFE - 20 || level.clip(new ClipContext(s.at, ahead, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster())).getType() != HitResult.Type.MISS
					|| SpellFx.firstEntityOnLine(ctx, s.at, ahead, 1) != null) {
				s.cried = true;
				SpellFx.ownSound(level, s.at, "falcon_shell.cry", 1.8F, 1F);
			}
		}
		if (hit || t >= LIFE || s.flown >= STATS.range()) {
			explode(ctx, s);
		}
	}

	/** Tourne {@code dir} vers {@code goal}, d'au plus {@code degrees}. */
	static Vec3 toward(Vec3 dir, Vec3 goal, double degrees) {
		double angle = Math.acos(Math.clamp(dir.dot(goal), -1, 1));
		if (angle < 1.0E-3) {
			return goal;
		}
		double k = Math.min(1, Math.toRadians(degrees) / angle);
		Vec3 side = goal.subtract(dir.scale(dir.dot(goal)));
		if (side.lengthSqr() < 1.0E-8) { // juste derrière : par la droite
			side = dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0));
		}
		return dir.scale(Math.cos(angle * k)).add(side.normalize().scale(Math.sin(angle * k))).normalize();
	}

	private static void trail(SpellContext ctx, State s, Vec3 from, int t) {
		ServerLevel level = ctx.level();
		for (int i = 0; i < 3; i++) {
			Vec3 at = from.lerp(s.at, i / 3.0).subtract(s.dir.scale(0.8));
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, SMOKE, s.dive ? 0.7F : 0.5F), true, true, at.x, at.y, at.z, 1, 0.06, 0.06, 0.06, 0.005);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, ctx.color(), 0.9F), true, true, at.x, at.y, at.z, 2, 0.08, 0.08, 0.08, 0.03);
		}
		if (t % 6 == 0) {
			SpellFx.ownSound(level, s.at, s.dive ? "falcon_shell.whistle" : "falcon_shell.wing", 0.9F, s.dive ? 1.3F - 0.02F * (t % 30) : 1F);
		}
	}

	private static void explode(SpellContext ctx, State s) {
		s.done = true;
		ServerLevel level = ctx.level();
		s.body.vanish();
		Vec3 c = s.at;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(BLAST), ctx::canAffect)) {
			Vec3 mid = e.getBoundingBox().getCenter();
			double d = Math.max(0, mid.distanceTo(c) - e.getBbWidth() / 2);
			if (d > BLAST || !open(ctx, c, mid) && !open(ctx, c, e.getEyePosition())) {
				continue;
			}
			float part = (float) Math.clamp(1 - 0.75 * (d - CORE) / (BLAST - CORE), 0.25, 1);
			if (ctx.damage(e, DAMAGE * part)) {
				Vec3 out = mid.subtract(c).multiply(1, 0, 1);
				SpellFx.push(e, (out.lengthSqr() < 0.01 ? s.dir : out.normalize()).scale(0.7 * part).add(0, 0.35 * part, 0));
			}
		}
		Ramparts.blast(ctx, c, 3);
		s.broken = crater(ctx, c);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.BLAST, ctx.color(), 2.4F), true, true, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, ctx.color(), 1.4F), true, true, c.x, c.y, c.z, 46, 0.6, 0.6, 0.6, 0.45);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, SMOKE, 2.2F), true, true, c.x, c.y + 0.4, c.z, 18, 1.3, 0.8, 1.3, 0.06);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.MAGMA, 0xFFE066, 1.2F), true, true, c.x, c.y, c.z, 14, 0.4, 0.4, 0.4, 0.35);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), true, true, c.x, c.y + 0.1, c.z, 0, BLAST, 0, 0, 1);
		SpellFx.ownSound(level, c, "falcon_shell.blast", 2.4F, 1F);
		ScreenFx.shake(level, c, 22, 0.7F, 12);
		ctx.end();
	}

	private static boolean open(SpellContext ctx, Vec3 from, Vec3 to) {
		return ctx.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster())).getType() == HitResult.Type.MISS;
	}

	/** Une cuvette de {@link #CRATER} blocs au plus, du plus proche au plus loin. */
	private static int crater(SpellContext ctx, Vec3 c) {
		List<BlockPos> near = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(c.add(-3, -3, -3)), BlockPos.containing(c.add(3, 3, 3)))) {
			if (Vec3.atCenterOf(p).distanceTo(c) <= 2.7 && !ctx.level().getBlockState(p).isAir()) {
				near.add(p.immutable());
			}
		}
		near.sort(Comparator.comparingDouble(p -> Vec3.atCenterOf(p).distanceToSqr(c)));
		int n = 0;
		for (BlockPos p : near) {
			if (n < CRATER && ctx.edits().canEdit(p) && ctx.edits().destroy(p)) {
				n++;
			}
		}
		return n;
	}

	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		if (!s.dive && !s.done && ctx.activeTicks() >= LAUNCH) {
			s.dive = true;
			SpellFx.speed(ctx.caster(), "falcon_shell", 0);
			SpellFx.ownSound(ctx.level(), s.at, "falcon_shell.whistle", 1.5F, 1.4F);
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		ctx.keepAlive(); // il continue tout droit
		SpellFx.speed(ctx.caster(), "falcon_shell", 0);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		SpellFx.speed(ctx.caster(), "falcon_shell", 0);
		if (ctx.state() instanceof State s && s.body != null) {
			s.body.vanish();
		}
	}
}
