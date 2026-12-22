package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Jet doré (n° 22) — CHARGE. Idée de Tommy-Jean.
 * Maintenir : des particules jaunes tourbillonnent et se concentrent au bout du bâton. Relâcher : un jet de liquide
 * jaune continu, en arc, jusqu'à 50 blocs, pendant 3 s. Il suit le regard, repousse et trempe tout ce qu'il touche
 * et éteint le feu. Là où il frappe, il efface une sphère de blocs (rayon 1 à 3,5 selon la charge, comme la
 * première version d'Annihilation) : en restant sur un mur, on le creuse.
 */
public class GoldenStreamSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(10, 30, 40, 8, 200, 50);
	static final int STREAM_TICKS = 60;
	/** Chute du jet (blocs) au bout de sa portée. */
	static final double DROP = 9.0;
	static final double STEP = 1.0;
	static final int YELLOW_DARK = 0xC9A100;
	static final double MIN_RADIUS = 1.0;
	static final double MAX_RADIUS = 3.5;
	/** Débris visuels projetés au plus, par tick. */
	static final int DEBRIS_PER_TICK = 3;

	public GoldenStreamSpell() {
		super(Arcanum.id("golden_stream"));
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

	private static final class Stream {
		int ticks;
		float charge;
	}

	@Override
	public void onTick(SpellContext ctx) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		if (ctx.isHeld()) {
			// Charge : une spirale de particules jaunes qui se resserre autour du lanceur et monte vers le bâton.
			float k = ctx.charge();
			Vec3 tip = SpellFx.staffTip(caster);
			ParticleShapes.spiral(level, SpellColors.dust(ctx.color(), 1.2F), caster.position(), SpellFx.lerp(k, 1.6, 0.6), 2.0,
				2.0, 10 + (int) (k * 14), ctx.heldTicks() * 0.35);
			ParticleShapes.ring(level, SpellColors.dust(YELLOW_DARK, 1.0F), caster.position().add(0, 0.1, 0), SpellFx.lerp(k, 2.0, 1.0),
				12 + (int) (k * 12), -ctx.heldTicks() * 0.2);
			level.sendParticles(ParticleTypes.FALLING_HONEY, tip.x, tip.y, tip.z, 1 + (int) (k * 3), 0.15, 0.15, 0.15, 0.0);
			if (ctx.heldTicks() % 8 == 0) {
				SpellFx.sound(level, tip, "block.bubble_column.upwards_ambient", 0.6F, 0.8F + k);
			}
			if (ctx.heldTicks() == STATS.chargeTicks()) {
				SpellFx.sound(level, tip, "block.brewing_stand.brew", 1.0F, 1.4F);
			}
			return;
		}
		Stream s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		if (s.ticks++ >= STREAM_TICKS) {
			ctx.end();
			return;
		}
		spray(ctx, s);
	}

	@Override
	public void onRelease(SpellContext ctx) {
		Stream s = new Stream();
		s.charge = ctx.charge();
		ctx.setState(s);
		ctx.keepAlive();
		Vec3 tip = SpellFx.staffTip(ctx.caster());
		ParticleShapes.burst(ctx.level(), SpellColors.dust(ctx.color(), 1.6F), tip, 30, 0.3);
		SpellFx.sound(ctx.level(), tip, "entity.generic.splash", 1.0F, 1.2F);
	}

	/** Un tick de jet : l'arc part du bâton dans la direction du regard et retombe avec la distance. */
	private void spray(SpellContext ctx, Stream s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		double length = SpellFx.lerp(s.charge, 20.0, STATS.range());
		Vec3 look = caster.getLookAngle().normalize();
		Vec3 start = SpellFx.staffTip(caster);
		var random = level.getRandom();
		float push = SpellFx.lerp(s.charge, 0.25F, 0.6F);

		java.util.Set<Integer> hurt = new java.util.HashSet<>();
		Vec3 prev = start;
		Vec3 end = null;
		for (double d = STEP; d <= length; d += STEP) {
			double t = d / length;
			Vec3 p = start.add(look.scale(d)).add(0, -DROP * t * t * (length / STATS.range()), 0);
			if (!level.isLoaded(BlockPos.containing(p))) {
				end = prev;
				break;
			}
			BlockHitResult hit = level.clip(new ClipContext(prev, p, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, caster));
			Vec3 seg = hit.getType() == HitResult.Type.MISS ? p : hit.getLocation();
			// Le liquide : deux tailles de gouttes jaunes, un peu de dispersion qui grandit avec la distance.
			double spread = 0.05 + t * 0.25;
			level.sendParticles(SpellColors.dust(ctx.color(), 1.4F), seg.x, seg.y, seg.z, 2, spread, spread, spread, 0.0);
			if (random.nextInt(3) == 0) {
				level.sendParticles(SpellColors.dust(YELLOW_DARK, 1.0F), seg.x, seg.y, seg.z, 1, spread, spread, spread, 0.0);
			}
			if (random.nextInt(6) == 0) {
				level.sendParticles(ParticleTypes.FALLING_HONEY, seg.x, seg.y, seg.z, 1, spread, spread, spread, 0.0);
			}
			if (s.ticks % 2 == 0) {
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(prev, seg).inflate(0.6),
						e -> ctx.canAffect(e))) {
					SpellFx.push(e, look.scale(push).add(0, 0.08, 0));
					e.clearFire();
					e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), caster);
					if (s.ticks % 10 == 0 && hurt.add(e.getId())) { // deux bouts de l'arc peuvent toucher la même cible
						ctx.damage(e, 1.5F);
						e.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0), caster);
					}
				}
			}
			if (hit.getType() != HitResult.Type.MISS) {
				end = seg;
				break;
			}
			prev = p;
		}
		if (end == null) {
			end = prev;
		}

		// Éclaboussures à l'impact ; le feu touché s'éteint.
		level.sendParticles(ParticleTypes.SPLASH, end.x, end.y + 0.2, end.z, 12, 0.6, 0.1, 0.6, 0.2);
		level.sendParticles(SpellColors.dust(ctx.color(), 1.8F), end.x, end.y + 0.1, end.z, 8, 0.8, 0.05, 0.8, 0.0);
		if (s.ticks % 4 == 0) {
			ParticleShapes.shockwave(level, SpellColors.dust(YELLOW_DARK, 1.2F), end.add(0, 0.1, 0), 0.3, 16, 0.15);
			SpellFx.sound(level, end, "entity.generic.splash", 0.4F, 1.4F + random.nextFloat() * 0.3F);
		}
		BlockPos at = BlockPos.containing(end);
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
			if (level.isLoaded(pos) && level.getBlockState(pos).is(BlockTags.FIRE)) {
				ctx.edits().destroy(pos.immutable());
			}
		}
		erode(ctx, end, look, SpellFx.lerp(s.charge, MIN_RADIUS, MAX_RADIUS));
	}

	/** Le jet efface une sphère de blocs au point d'impact ; quelques copies sont projetées en arrière (débris). */
	private static void erode(SpellContext ctx, Vec3 center, Vec3 look, double radius) {
		ServerLevel level = ctx.level();
		var random = level.getRandom();
		int rr = (int) Math.ceil(radius);
		BlockPos c = BlockPos.containing(center);
		int debris = 0;
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-rr, -rr, -rr), c.offset(rr, rr, rr))) {
			if (Vec3.atCenterOf(pos).distanceToSqr(center) > radius * radius || !level.isLoaded(pos)) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			if (state.isAir()) {
				continue;
			}
			if (ctx.edits().destroyQuiet(p) && debris < DEBRIS_PER_TICK && state.getFluidState().isEmpty()) {
				Vec3 back = look.scale(-0.5).add((random.nextDouble() - 0.5) * 0.6, 0.5 + random.nextDouble() * 0.4,
					(random.nextDouble() - 0.5) * 0.6);
				if (ctx.fx().debrisThrown(state, Vec3.atCenterOf(p), back, 30, 0.5F) != null) {
					debris++;
				}
				level.sendParticles(SpellColors.dust(YELLOW_DARK, 1.6F), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, 0.3,
					0.3, 0.3, 0.0);
			}
		}
	}
}
