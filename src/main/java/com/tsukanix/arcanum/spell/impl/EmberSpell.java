package com.tsukanix.arcanum.spell.impl;

import org.joml.Matrix4f;

import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.FxModel;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Braise (docs/DESIGN-SORTS.md §7.1, n° 1) — CHARGE. Inspiré de « Fire ».
 * Maintenir : une boule de feu grossit au bout du bâton. Relâcher : elle part, éclate à l'impact et enflamme le sec.
 * La boule est simulée par le sort lui-même (keepAlive + onTick), sans entité.
 */
public class EmberSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(8, 25, 30, 4, 15, 48);
	static final double SPEED = 1.6;
	static final double GRAVITY = 0.01;
	static final int MAX_FLIGHT_TICKS = 60;

	/** Petite flamme, pour la charge : la grande bouche la vue de près. */
	private static final ParticleOptions SPARK = ArcanumParticles.of(ArcanumParticles.FLARE, 0xFFFFFF, 0.2F);

	public EmberSpell() {
		super(Arcanum.id("ember"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHARGE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	/** La boule en vol. */
	private static final class Ball {
		Vec3 pos;
		Vec3 vel;
		float charge;
		int age;
		FxModel model;
	}

	/** Boule de feu de {@code wide} blocs, tournée vers chacun ; {@code t} la fait tourner sur elle-même. */
	private static Matrix4f fireball(double wide, int t) {
		return new Matrix4f().rotateZ(t * 0.45F).scale((float) (wide / 2)); // le modèle fait deux blocs
	}

	private static void send(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double spread, double speed) {
		level.sendParticles(particle, true, true, at.x, at.y, at.z, count, spread, spread, spread, speed); // visible de loin
	}

	@Override
	public void onTick(SpellContext ctx) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		if (ctx.isHeld()) {
			Vec3 tip = SpellFx.staffTip(caster);
			double size = SpellFx.lerp(ctx.charge(), 0.08, 0.2); // vague 9 : boule plus compacte, la vue reste libre
			Ball held = ctx.state();
			if (held == null) {
				held = new Ball();
				held.model = ctx.fx().model("ember_ball", tip, fireball(0.05, 0), 0xFFFFFF, 4F);
				if (held.model != null) {
					held.model.faceViewer().everyTick().interpolation(1);
				}
				ctx.setState(held);
			}
			if (held.model != null) {
				held.model.moveTo(tip).pose(fireball(SpellFx.lerp(ctx.charge(), 0.12, 0.42), ctx.heldTicks()));
			}
			// Le feu est aspiré vers le bout du bâton : flammes qui convergent, plus nombreuses avec la charge.
			var random = level.getRandom();
			int inflow = ctx.heldTicks() % 2 == 0 ? 1 + (int) (ctx.charge() * 3) : 0;
			for (int i = 0; i < inflow; i++) {
				Vec3 from = tip.add((random.nextDouble() - 0.5) * 1.4, (random.nextDouble() - 0.5) * 1.4, (random.nextDouble() - 0.5) * 1.4);
				ParticleShapes.moving(level, SPARK, from, tip.subtract(from), 0.09);
			}
			if (ctx.heldTicks() % 2 == 0) {
				level.sendParticles(SpellColors.dust(ctx.color(), 0.5F), tip.x, tip.y, tip.z, 2, size, size, size, 0.0);
			}
			if (ctx.heldTicks() == STATS.chargeTicks()) {
				SpellFx.sound(level, tip, "item.firecharge.use", 0.5F, 1.6F); // charge pleine
			}
			return;
		}
		Ball ball = ctx.state();
		if (ball == null || ball.vel == null) {
			ctx.end();
			return;
		}
		Vec3 next = ball.pos.add(ball.vel);
		if (!level.isLoaded(BlockPos.containing(next))) {
			ctx.end(); // ne jamais lire de blocs dans un chunk non chargé : la boule s'éteint
			return;
		}
		BlockHitResult blockHit = level.clip(new ClipContext(ball.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, caster));
		Vec3 end = blockHit.getType() == HitResult.Type.MISS ? next : blockHit.getLocation();
		double radius = SpellFx.lerp(ball.charge, 0.3, 1.2);
		LivingEntity target = SpellFx.firstEntityOnLine(ctx, ball.pos, end, radius * 0.5);

		if (ball.model != null) {
			ball.model.moveTo(end).pose(fireball(radius * 1.9, ball.age));
		}
		if (ball.age > 1) {
			send(level, SoftParticles.FLAME, end, 3 + (int) (ball.charge * 5), radius * 0.35, 0.01); // traînée de braises et de fumée, pas devant les yeux du lanceur
			for (int i = 0; i < 5; i++) {
				send(level, SoftParticles.FLAME, ball.pos.lerp(end, i / 5.0), 1, radius * 0.12, 0.0);
			}
			send(level, SoftParticles.LARGE_SMOKE, ball.pos, 1, 0.15, 0.01);
		}
		if (ball.age > 1 && ball.age % 2 == 0) {
			level.sendParticles(SoftParticles.LAVA, ball.pos.x, ball.pos.y, ball.pos.z, 1, radius * 0.3, radius * 0.3, radius * 0.3, 0.0);
		}

		if (target != null || blockHit.getType() != HitResult.Type.MISS) {
			explode(ctx, target != null ? target.getBoundingBox().getCenter() : end, target, ball.charge);
			ctx.end();
			return;
		}
		ball.pos = next;
		ball.vel = ball.vel.add(0, -GRAVITY, 0);
		if (++ball.age > MAX_FLIGHT_TICKS) {
			ctx.end();
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		ServerPlayer caster = ctx.caster();
		Ball ball = ctx.state() instanceof Ball held ? held : new Ball();
		if (ball.model == null) { // relâché sans tick de maintien
			ball.model = ctx.fx().model("ember_ball", SpellFx.staffTip(caster), fireball(0.05, 0), 0xFFFFFF, 4F);
			if (ball.model != null) {
				ball.model.faceViewer().everyTick().interpolation(1);
			}
		}
		ball.pos = SpellFx.staffTip(caster);
		ball.vel = caster.getLookAngle().normalize().scale(SPEED);
		ball.charge = ctx.charge();
		ctx.setState(ball);
		ctx.keepAlive();
		SpellFx.sound(ctx.level(), ball.pos, "item.firecharge.use", 1.0F, 1.0F);
		SpellFx.sound(ctx.level(), ball.pos, "entity.blaze.shoot", 0.6F, 0.8F);
		// Cercle de feu devant le bâton, face au tir, qui éclate au départ de la boule.
		MagicCircle front = ctx.fx().circle("ember", ball.pos, ball.vel, (float) SpellFx.lerp(ball.charge, 0.5, 1.2), ctx.color());
		if (front != null) {
			front.flash().setSpin(14F).close(8);
		}
		ParticleShapes.cone(ctx.level(), SPARK, ball.pos, ball.vel, 2.5, 25, 8 + (int) (ball.charge * 8), 0.25);
	}

	private void explode(SpellContext ctx, Vec3 at, LivingEntity direct, float charge) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		double radius = SpellFx.lerp(charge, 1.5, 3.5);
		float directDamage = SpellFx.lerp(charge, 6F, 15F);
		float splashDamage = SpellFx.lerp(charge, 3F, 7.5F);
		float burnSeconds = SpellFx.lerp(charge, 3F, 6F);

		send(level, SoftParticles.FLAME, at, 30 + (int) (charge * 50), radius * 0.4, 0.08);
		level.sendParticles(SoftParticles.LARGE_SMOKE, at.x, at.y, at.z, 10, radius * 0.3, 0.4, radius * 0.3, 0.02);
		SpellFx.sound(level, at, "entity.generic.explode", 0.4F + charge * 0.4F, 1.4F);
		SpellFx.sound(level, at, "entity.blaze.hurt", 0.5F, 0.6F);

		// Explosion en couronne : onde de choc au sol, gerbe de lave, blocs projetés.
		send(level, charge > 0.6F ? SoftParticles.EXPLOSION_EMITTER : SoftParticles.EXPLOSION, at, 1, 0, 0);
		SpellStage.shockwave(ctx, "ember", at, (float) (radius * 2.2), SoftParticles.FLAME);
		ParticleShapes.burst(level, SoftParticles.LAVA, at, 8 + (int) (charge * 16), 0.4);
		ParticleShapes.burst(level, SoftParticles.FLAME, at.add(0, 0.5, 0), 30 + (int) (charge * 40), 0.25);
		SpellStage.debrisBurst(ctx, at, radius, 3 + (int) (charge * 8), 1.0 + charge);

		if (direct != null) {
			ctx.damage(direct, directDamage);
			direct.igniteForSeconds(burnSeconds);
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
				e -> e != direct && ctx.canAffect(e) && e.distanceToSqr(at) <= radius * radius)) {
			ctx.damage(e, splashDamage);
			e.igniteForSeconds(burnSeconds);
		}

		BlockPos center = BlockPos.containing(at);
		int r = (int) Math.ceil(radius);
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
			if (pos.distSqr(center) > radius * radius) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM)) {
				ctx.edits().set(p, Blocks.COARSE_DIRT.defaultBlockState()); // « sol brûlé », réparé par Floraison
			} else if (state.is(BlockTags.LEAVES) || state.is(Blocks.SNOW) || state.is(Blocks.POWDER_SNOW)) {
				ctx.edits().destroy(p);
			} else if (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE)) {
				ctx.edits().set(p, Blocks.WATER.defaultBlockState());
			} else if (state.isAir() && level.getRandom().nextInt(3) == 0 && BaseFireBlock.canBePlacedAt(level, p, Direction.UP)) {
				ctx.edits().set(p, BaseFireBlock.getState(level, p));
			}
		}
	}
}
