package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.combat.Danger;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.spell.BulkEdits;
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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Mur levé (docs/FICHES-SORTS.md, n° 14) — SEQUENCE, tier 2, défense.
 *
 * <p>Sept colonnes de quatre blocs sortent du sol l'une après l'autre (elles soulèvent qui se tient dessus), et tiennent
 * {@link #STAND_UNTIL} ticks. Le mur est fait de barrières invisibles ({@link TempBlocks}) sous des modèles de pierre ; ce
 * qu'il encaisse est compté par {@link Ramparts}. Clic gauche : il s'arrache et file de {@link #PUSH_DISTANCE} blocs, un coup
 * par victime. Le lanceur peut lancer autre chose à l'abri (combo).
 */
public class RaisedRampartSpell extends Spell {
	private static final SpellStats STATS = new SpellStats(26, 26, 0, 220, 0, 0, 0, 0, 10);
	static final int HALF = 3;
	static final int HEIGHT = 4;
	static final int RISE_TICKS = 2;
	static final int STAND_UNTIL = 240;
	static final int SINK_TICKS = 10;
	static final int WINDUP = 4;
	static final int PUSH_TICKS = 10;
	static final double PUSH_DISTANCE = 12;
	static final float DAMAGE = 14;
	/** Élan donné à qui se tient sur une colonne : environ 5 blocs, de quoi retomber sur le mur. */
	private static final double LIFT = 0.95;
	private static final double KNOCKBACK = 0.86;
	private static final int DUST = 0xB9A98E;
	/** Gamme montante, une note par colonne (pentatonique de ré). */
	private static final int[] SCALE = { 0, 3, 5, 7, 10, 12, 15 };

	public RaisedRampartSpell() {
		super(Arcanum.id("raised_rampart"));
	}

	@Override
	public CastMode mode() {
		return CastMode.SEQUENCE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	/** On lance d'autres sorts derrière le mur. */
	@Override
	public boolean combo() {
		return true;
	}

	private static final class Column {
		BlockPos base;
		int start;
		FxModel model;
		String look;
		/** Pendant la poussée. */
		double travelled;
		boolean stuck;
	}

	private enum Phase { STAND, WINDUP, PUSH, SINK }

	private static final class State {
		final List<Column> columns = new ArrayList<>();
		Direction normal;
		Direction.Axis along;
		BulkEdits.Writer writer;
		Ramparts.Wall wall;
		Phase phase = Phase.STAND;
		int since;
		int crack;
		Vec3 push;
		final Set<LivingEntity> struck = new HashSet<>();
	}

	@Override
	public void onPress(SpellContext ctx) {
		ServerPlayer p = ctx.caster();
		ServerLevel level = ctx.level();
		State s = new State();
		s.writer = new BulkEdits.Writer(p);
		s.normal = p.getDirection();
		s.along = s.normal.getClockWise().getAxis();
		Vec3 aim = SpellFx.aimPoint(ctx, STATS.range());
		// Jamais sur le lanceur : au moins 2 blocs devant lui.
		double ahead = aim.subtract(p.position()).dot(new Vec3(s.normal.step()));
		if (ahead < 2) {
			aim = aim.add(new Vec3(s.normal.step()).scale(2 - ahead));
		}
		BlockPos center = BlockPos.containing(aim.x, Math.min(aim.y, p.getY() + 6) + 0.1, aim.z);
		int order = 0;
		for (int k = 0; k <= 2 * HALF; k++) {
			int off = (k + 1) / 2 * (k % 2 == 0 ? -1 : 1); // 0, 1, -1, 2, -2, 3, -3
			BlockPos base = footing(level, center.relative(s.along, off));
			if (base == null || !s.writer.allowed(base.getX(), base.getZ())) {
				continue;
			}
			Column c = new Column();
			c.base = base;
			c.start = order++;
			c.look = Math.floorMod(off, 2) == 0 ? "rampart_a" : "rampart_b";
			s.columns.add(c);
		}
		if (s.columns.size() < 3) {
			p.sendSystemMessage(Component.translatable("message.arcanum.no_wall_room"), true);
			ctx.cancel();
			return;
		}
		if (!ctx.spendMana(STATS.manaMin())) {
			ctx.cancel();
			return;
		}
		ctx.setState(s);
		ctx.keepAlive();
		ctx.useControls();
		s.wall = Ramparts.raise(p);
		Vec3 mid = Vec3.atBottomCenterOf(s.columns.getFirst().base);
		var circle = ctx.fx().groundCircle(mid.add(0, 0.08, 0), 1F, ctx.color());
		if (circle != null) {
			circle.flash().setRadius(4.2F).setSpin(3F).close(26);
		}
		SpellFx.sound(level, mid, "entity.warden.dig", 0.8F, 1.3F);
	}

	/** Premier endroit libre au-dessus du sol, à 4 blocs près. */
	private static BlockPos footing(ServerLevel level, BlockPos at) {
		if (!level.isLoaded(at)) {
			return null;
		}
		for (int dy = 3; dy >= -5; dy--) {
			BlockPos p = at.above(dy);
			if (free(level, p) && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
				return p;
			}
		}
		return null;
	}

	private static boolean free(ServerLevel level, BlockPos p) {
		BlockState b = level.getBlockState(p);
		return b.canBeReplaced() && b.getFluidState().isEmpty();
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		int t = ctx.activeTicks();
		s.since++;
		switch (s.phase) {
			case STAND -> stand(ctx, s, t);
			case WINDUP -> windup(ctx, s);
			case PUSH -> push(ctx, s);
			case SINK -> {
				if (s.since >= SINK_TICKS) {
					ctx.end();
				}
			}
		}
	}

	// ---------- Debout ----------

	private static Matrix4f pose(State s, double down, float lean) {
		Matrix4f m = new Matrix4f().translate(0, (float) (HEIGHT / 2.0 - down), 0);
		if (s.along == Direction.Axis.Z) {
			m.rotateY((float) Math.PI / 2);
		}
		return m.rotateX(lean).scale(1F, HEIGHT / 3F, 1F);
	}

	private static void stand(SpellContext ctx, State s, int t) {
		ServerLevel level = ctx.level();
		for (Column c : s.columns) {
			if (t == c.start + 1) {
				rise(ctx, s, c);
			}
			if (t >= c.start + RISE_TICKS && t < STAND_UNTIL) {
				fill(ctx, s, c, t);
			}
			if (c.model != null && t % 40 == 0) {
				c.model.brightness(light(level, c.base));
			}
		}
		s.wall.tick();
		Vec3 hit = s.wall.takeHit();
		if (hit != null) {
			SpellFx.sound(level, hit, "block.deepslate_bricks.hit", 1.4F, 0.6F);
			SpellFx.sound(level, hit, "block.stone.break", 1.2F, 0.7F);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, DUST, 1.2F), hit.x, hit.y, hit.z, 10, 0.3, 0.3, 0.3, 0.05);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 0.9F), hit.x, hit.y, hit.z, 10, 0.3, 0.3, 0.3, 0.15);
			float part = s.wall.part();
			int crack = part <= 0.34F ? 2 : part <= 0.67F ? 1 : 0;
			if (crack != s.crack) {
				s.crack = crack;
				s.columns.forEach(c -> {
					if (c.model != null) {
						c.model.swap(c.look + crack);
					}
				});
				SpellFx.sound(level, hit, "block.deepslate_bricks.break", 1.6F, 0.5F);
			}
			if (part <= 0) {
				crumble(ctx, s);
				return;
			}
		}
		if (t >= STAND_UNTIL) {
			s.phase = Phase.SINK;
			s.since = 0;
			open(ctx, s);
			for (Column c : s.columns) {
				if (c.model != null) {
					c.model.interpolation(SINK_TICKS).pose(pose(s, HEIGHT + 0.2, 0));
				}
				dust(level, Vec3.atBottomCenterOf(c.base), 5);
			}
			SpellFx.sound(level, Vec3.atCenterOf(s.columns.getFirst().base), "entity.warden.dig", 0.7F, 0.8F);
		}
	}

	private static int light(ServerLevel level, BlockPos at) {
		return Math.max(3, level.getMaxLocalRawBrightness(at.above(HEIGHT)));
	}

	private static void rise(SpellContext ctx, State s, Column c) {
		ServerLevel level = ctx.level();
		Vec3 foot = Vec3.atBottomCenterOf(c.base);
		c.model = ctx.fx().model(c.look + "0", foot, pose(s, HEIGHT + 0.1, 0), 0xFFFFFF, 2.5F);
		if (c.model != null) {
			c.model.brightness(light(level, c.base)).everyTick().interpolation(RISE_TICKS + 1).pose(pose(s, 0, 0));
		}
		// Tremplin : le lanceur et ses alliés aussi. Un joueur protégé n'est pas bousculé (et la colonne l'évite).
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c.base).inflate(0.05, 0.4, 0.05))) {
			if (e == ctx.caster() || ctx.canAffect(e) || e.isAlliedTo(ctx.caster())) {
				Vec3 v = e.getDeltaMovement();
				SpellFx.motion(e, new Vec3(v.x, LIFT, v.z));
				FallGuard.protect(e, 40);
			}
		}
		dust(level, foot, 7);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 0.8F), foot.x, foot.y + 0.2, foot.z, 5, 0.4, 0.1, 0.4, 0.12);
		if (c.start % 2 == 0) {
			ctx.fx().debrisThrown(level.getBlockState(c.base.below()), foot.add(0, 0.3, 0),
				new Vec3((level.getRandom().nextDouble() - 0.5) * 0.25, 0.35, (level.getRandom().nextDouble() - 0.5) * 0.25), 30, 0.35F);
		}
		SpellFx.sound(level, foot, "block.deepslate_bricks.place", 1.3F, 0.6F + c.start * 0.05F);
		SpellFx.sound(level, foot, "block.note_block.bass", 1.1F, (float) Math.pow(2, (SCALE[c.start] - 9) / 12.0));
	}

	private static void dust(ServerLevel level, Vec3 at, int n) {
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, DUST, 1.5F), at.x, at.y + 0.2, at.z, n, 0.5, 0.15, 0.5, 0.05);
	}

	/** Pose les blocs de la colonne, là où personne ne se trouve ; le reste attend le tick suivant. */
	private static void fill(SpellContext ctx, State s, Column c, int t) {
		ServerLevel level = ctx.level();
		for (int dy = 0; dy < HEIGHT; dy++) {
			BlockPos p = c.base.above(dy);
			if (s.wall.blocks().contains(p) || !free(level, p)) {
				continue;
			}
			if (level.getEntitiesOfClass(LivingEntity.class, new AABB(p)).isEmpty()
					&& TempBlocks.place(s.writer, p, Blocks.BARRIER.defaultBlockState(), STAND_UNTIL + 20 - t)) {
				s.wall.add(p);
			}
		}
	}

	/** Retire les blocs : le mur ne porte et n'arrête plus rien. */
	private static void open(SpellContext ctx, State s) {
		s.wall.close();
		s.wall.blocks().forEach(p -> TempBlocks.restore(ctx.level(), p));
	}

	/** Le mur se brise ou finit sa course : gravats et poussière. */
	private static void crumble(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		open(ctx, s);
		Vec3 mid = Vec3.ZERO;
		for (Column c : s.columns) {
			Vec3 at = c.model != null ? c.model.position() : Vec3.atBottomCenterOf(c.base);
			mid = mid.add(at.scale(1.0 / s.columns.size()));
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, DUST, 2F), true, true, at.x, at.y + 1.6, at.z, 8, 0.5, 1.2, 0.5, 0.06);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 1F), true, true, at.x, at.y + 1.6, at.z, 4, 0.4, 1.2, 0.4, 0.2);
			for (int i = 0; i < 3; i++) {
				Vec3 v = new Vec3((level.getRandom().nextDouble() - 0.5) * 0.4, 0.15 + level.getRandom().nextDouble() * 0.3, (level.getRandom().nextDouble() - 0.5) * 0.4);
				ctx.fx().debrisThrown((i == 0 ? Blocks.STONE_BRICKS : Blocks.STONE).defaultBlockState(), at.add(0, 0.6 + i * 1.2, 0), v, 40, 0.3F + level.getRandom().nextFloat() * 0.3F);
			}
			if (c.model != null) {
				c.model.close(3);
			}
		}
		SpellFx.sound(level, mid, "block.deepslate_bricks.break", 2F, 0.5F);
		SpellFx.sound(level, mid, "entity.iron_golem.damage", 1.2F, 0.5F);
		SpellFx.sound(level, mid, "block.gravel.break", 1.6F, 0.6F);
		s.phase = Phase.SINK;
		s.since = 0;
	}

	// ---------- Poussée ----------

	@Override
	public void onSecondary(SpellContext ctx) {
		State s = ctx.state();
		if (s == null || s.phase != Phase.STAND || ctx.activeTicks() < 9) {
			return;
		}
		// Le mur part du côté où regarde le lanceur.
		Vec3 n = new Vec3(s.normal.step());
		s.push = ctx.caster().getLookAngle().dot(n) >= 0 ? n : n.scale(-1);
		s.phase = Phase.WINDUP;
		s.since = 0;
		Vec3 mid = Vec3.atBottomCenterOf(s.columns.getFirst().base);
		float yaw = (float) Math.toDegrees(Math.atan2(-s.push.x, s.push.z));
		Danger.lane(ctx.level(), mid, PUSH_DISTANCE + 0.5, 2 * HALF + 1, yaw, WINDUP + PUSH_TICKS, ctx.caster());
		SpellFx.sound(ctx.level(), mid, "block.deepslate_bricks.break", 1.5F, 0.6F);
		SpellFx.sound(ctx.level(), mid, "entity.iron_golem.attack", 1.2F, 0.6F);
	}

	private static void windup(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		// Il se penche en arrière avant de partir.
		float lean = (float) (-0.06 * s.since * (s.push.x + s.push.z));
		for (Column c : s.columns) {
			if (c.model != null) {
				c.model.pose(pose(s, 0, lean).translate(0, (float) ((s.since % 2) * 0.04), 0));
			}
			dust(level, Vec3.atBottomCenterOf(c.base), 4);
		}
		if (s.since >= WINDUP) {
			open(ctx, s);
			s.phase = Phase.PUSH;
			s.since = 0;
			Vec3 mid = Vec3.atCenterOf(s.columns.getFirst().base);
			SpellFx.sound(level, mid, "entity.ravager.attack", 1.4F, 0.6F);
			SpellFx.sound(level, mid, "item.mace.smash_ground_heavy", 1.2F, 0.8F);
			ScreenFx.shake(level, mid, 20, 0.7F, 10);
			for (Column c : s.columns) {
				if (c.model != null) {
					c.model.interpolation(2).pose(pose(s, 0, 0));
				}
			}
		}
	}

	private static void push(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		double step = PUSH_DISTANCE / PUSH_TICKS;
		boolean moving = false;
		for (Column c : s.columns) {
			if (c.stuck) {
				continue;
			}
			Vec3 foot = Vec3.atBottomCenterOf(c.base);
			double next = c.travelled + step;
			BlockPos front = BlockPos.containing(foot.add(s.push.scale(next + 0.5)));
			if (!level.isLoaded(front) || solid(level, front) || solid(level, front.above())) {
				c.stuck = true; // un obstacle arrête cette colonne
				dust(level, foot.add(s.push.scale(c.travelled)), 3);
				continue;
			}
			Vec3 a = foot.add(s.push.scale(c.travelled));
			Vec3 b = foot.add(s.push.scale(next));
			c.travelled = next;
			moving = true;
			if (c.model != null) {
				c.model.moveTo(b);
			}
			AABB path = new AABB(a, b).inflate(0.5, 0, 0.5).expandTowards(0, HEIGHT, 0);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, path, e -> ctx.canAffect(e) && !s.struck.contains(e))) {
				hit(ctx, s, e);
			}
			if (s.since >= PUSH_TICKS) {
				continue; // il se brise à ce tick : les gravats suffisent
			}
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.PUFF, DUST, 1.6F), true, true, b.x, b.y + 0.2, b.z, 6, 0.5, 0.15, 0.5, 0.06);
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.DRILL_SPARK, ctx.color(), 0.9F), b.x, b.y + 0.1, b.z, 3, 0.5, 0.05, 0.5, 0.15);
		}
		if (s.since % 3 == 0) {
			SpellFx.sound(level, Vec3.atBottomCenterOf(s.columns.getFirst().base).add(s.push.scale(step * s.since)), "block.gravel.break", 1.6F, 0.5F);
		}
		if (!moving || s.since >= PUSH_TICKS) {
			crumble(ctx, s);
		}
	}

	private static boolean solid(ServerLevel level, BlockPos p) {
		return !level.getBlockState(p).getCollisionShape(level, p).isEmpty();
	}

	private static void hit(SpellContext ctx, State s, LivingEntity e) {
		s.struck.add(e);
		if (!ctx.damage(e, DAMAGE)) {
			return; // paré ou esquivé : pas de recul non plus
		}
		double k = 1 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
		if (k > 0) {
			SpellFx.motion(e, s.push.scale(KNOCKBACK * k).add(0, 0.34 * k, 0));
		}
		Vec3 at = e.getBoundingBox().getCenter();
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 1.2F), true, true, at.x, at.y, at.z, 14, 0.3, 0.4, 0.3, 0.3);
		SpellFx.sound(ctx.level(), at, "item.mace.smash_ground", 1.2F, 0.7F);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		if (s != null) {
			open(ctx, s);
		}
	}
}
