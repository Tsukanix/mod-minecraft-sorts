package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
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
	}

	@Override
	public void onTick(SpellContext ctx) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		if (ctx.isHeld()) {
			Vec3 tip = SpellFx.staffTip(caster);
			double size = SpellFx.lerp(ctx.charge(), 0.15, 0.6);
			level.sendParticles(ParticleTypes.FLAME, tip.x, tip.y, tip.z, 2 + (int) (ctx.charge() * 6), size, size, size, 0.0);
			// Le feu est aspiré vers le bout du bâton : flammes qui convergent, plus nombreuses avec la charge.
			var random = level.getRandom();
			int inflow = 3 + (int) (ctx.charge() * 9);
			for (int i = 0; i < inflow; i++) {
				Vec3 from = tip.add((random.nextDouble() - 0.5) * 2.4, (random.nextDouble() - 0.5) * 2.4, (random.nextDouble() - 0.5) * 2.4);
				ParticleShapes.moving(level, i % 3 == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME, from, tip.subtract(from), 0.09);
			}
			if (ctx.heldTicks() % 2 == 0) {
				level.sendParticles(SpellColors.dust(ctx.color(), 1.2F), tip.x, tip.y, tip.z, 2, size, size, size, 0.0);
			}
			if (ctx.heldTicks() == STATS.chargeTicks()) {
				SpellFx.sound(level, tip, "item.firecharge.use", 0.5F, 1.6F); // charge pleine
			}
			return;
		}
		Ball ball = ctx.state();
		if (ball == null) {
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

		level.sendParticles(ParticleTypes.FLAME, end.x, end.y, end.z, 4 + (int) (ball.charge * 8), radius * 0.4, radius * 0.4,
			radius * 0.4, 0.01);
		level.sendParticles(ParticleTypes.SMOKE, ball.pos.x, ball.pos.y, ball.pos.z, 1, 0.1, 0.1, 0.1, 0.0);
		// Traînée de braises.
		ParticleShapes.line(level, ParticleTypes.FLAME, ball.pos, end, 0.35);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, ball.pos.x, ball.pos.y, ball.pos.z, 1, 0.15, 0.15, 0.15, 0.01);
		if (ball.age % 2 == 0) {
			level.sendParticles(ParticleTypes.LAVA, ball.pos.x, ball.pos.y, ball.pos.z, 1, radius * 0.3, radius * 0.3, radius * 0.3, 0.0);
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
		Ball ball = new Ball();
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
		ParticleShapes.cone(ctx.level(), ParticleTypes.FLAME, ball.pos, ball.vel, 2.5, 25, 12 + (int) (ball.charge * 18), 0.25);
	}

	private void explode(SpellContext ctx, Vec3 at, LivingEntity direct, float charge) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		double radius = SpellFx.lerp(charge, 1.5, 3.5);
		float directDamage = SpellFx.lerp(charge, 4F, 10F);
		float splashDamage = SpellFx.lerp(charge, 2F, 5F);
		float burnSeconds = SpellFx.lerp(charge, 3F, 6F);

		level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 30 + (int) (charge * 50), radius * 0.4, radius * 0.3, radius * 0.4, 0.08);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 10, radius * 0.3, 0.4, radius * 0.3, 0.02);
		SpellFx.sound(level, at, "entity.generic.explode", 0.4F + charge * 0.4F, 1.4F);
		SpellFx.sound(level, at, "entity.blaze.hurt", 0.5F, 0.6F);

		// Explosion en couronne : onde de choc au sol, gerbe de lave, blocs projetés.
		level.sendParticles(charge > 0.6F ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		SpellStage.shockwave(ctx, "ember", at, (float) (radius * 2.2), ParticleTypes.FLAME);
		ParticleShapes.burst(level, ParticleTypes.LAVA, at, 8 + (int) (charge * 16), 0.4);
		ParticleShapes.burst(level, ParticleTypes.FLAME, at.add(0, 0.5, 0), 30 + (int) (charge * 40), 0.25);
		SpellStage.debrisBurst(ctx, at, radius, 3 + (int) (charge * 8), 1.0 + charge);

		var source = level.damageSources().indirectMagic(caster, caster);
		if (direct != null) {
			direct.hurtServer(level, source, directDamage);
			direct.igniteForSeconds(burnSeconds);
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
				e -> e != direct && ctx.canAffect(e) && e.distanceToSqr(at) <= radius * radius)) {
			e.hurtServer(level, source, splashDamage);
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
