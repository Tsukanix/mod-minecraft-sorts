package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Amas (docs/DESIGN-SORTS.md §7.3, n° 18) — CHARGE. Inspiré de « Gather ».
 * De jour, en regardant vers le ciel : des perles noires arrachent herbe, terre, pierre et bois autour du lanceur
 * et les agglomèrent en une boule au-dessus de lui. Au relâchement, la boule est lancée et s'écrase en tas.
 *
 * <p>Écart : « regarder à moins de 30° du soleil » est simplifié en « faire jour et regarder à plus de 20° vers le haut ».
 */
public class AmassSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(20, 45, 60, 10, 300, 64);
	static final int RADIUS = 10;
	static final float MAX_HARDNESS = 2;
	static final int MAX_BLOCKS = 150;
	static final int BLOCKS_PER_TICK = 4;
	static final double SPEED = 1.2;
	static final double GRAVITY = 0.03;
	static final double IMPACT_RADIUS = 3;

	public AmassSpell() {
		super(Arcanum.id("amass"));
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
		final List<BlockState> blocks = new ArrayList<>();
		Vec3 pos;
		Vec3 vel;
		int age;
	}

	@Override
	public void onPress(SpellContext ctx) {
		ServerPlayer caster = ctx.caster();
		if (!ctx.level().isBrightOutside() || caster.getXRot() > -20) {
			SpellFx.sound(ctx.level(), caster.position(), "block.fire.extinguish", 0.8F, 1.2F);
			ctx.cancel();
			return;
		}
		ctx.setState(new State());
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();

		if (ctx.isHeld()) {
			Vec3 ball = caster.position().add(0, 4 + s.blocks.size() / 50.0, 0);
			double size = 0.3 + s.blocks.size() / 60.0;
			level.sendParticles(ParticleTypes.SQUID_INK, ball.x, ball.y, ball.z, 4, size, size, size, 0);
			level.sendParticles(ParticleTypes.SMOKE, caster.getX(), caster.getY() + 2, caster.getZ(), 6, 3, 1, 3, 0.02);
			for (int i = 0; i < BLOCKS_PER_TICK && s.blocks.size() < MAX_BLOCKS; i++) {
				BlockPos p = caster.blockPosition().offset(level.getRandom().nextInt(2 * RADIUS + 1) - RADIUS,
					level.getRandom().nextInt(5) - 3, level.getRandom().nextInt(2 * RADIUS + 1) - RADIUS);
				BlockState state = level.getBlockState(p);
				// Blocs pleins seulement : une moitié de porte ou de lit casserait l'autre moitié (objet en plus).
				if (state.isAir() || !state.getFluidState().isEmpty() || !state.isCollisionShapeFullBlock(level, p)) {
					continue;
				}
				// take() : jamais mis en file ni rembobiné par la Stase (sinon bloc dupliqué).
				if (ctx.edits().take(p, MAX_HARDNESS) != null) {
					s.blocks.add(state);
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
						6, 0.3, 0.3, 0.3, 0.1);
				}
			}
			return;
		}

		// Vol de la boule.
		Vec3 next = s.pos.add(s.vel);
		BlockHitResult hit = level.clip(new ClipContext(s.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, caster));
		LivingEntity target = SpellFx.firstEntityOnLine(level, caster, s.pos, next, 0.8);
		level.sendParticles(ParticleTypes.SQUID_INK, s.pos.x, s.pos.y, s.pos.z, 6, 0.6, 0.6, 0.6, 0);
		if (hit.getType() != HitResult.Type.MISS || target != null || ++s.age > 100) {
			impact(ctx, hit.getType() != HitResult.Type.MISS ? hit.getLocation() : next);
			ctx.end();
			return;
		}
		s.pos = next;
		s.vel = s.vel.add(0, -GRAVITY, 0);
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		ServerPlayer caster = ctx.caster();
		s.pos = caster.position().add(0, 4 + s.blocks.size() / 50.0, 0);
		Vec3 aim = ctx.aimHit(STATS.range()).getLocation();
		s.vel = aim.subtract(s.pos).normalize().scale(SPEED);
		ctx.keepAlive();
		SpellFx.sound(ctx.level(), s.pos, "entity.ender_dragon.flap", 1.0F, 0.6F);
	}

	private void impact(SpellContext ctx, Vec3 at) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		float damage = 6 + s.blocks.size() / 10F;

		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 4, 1, 0.5, 1, 0);
		SpellFx.sound(level, at, "entity.generic.explode", 1.5F, 0.6F);
		var source = level.damageSources().indirectMagic(caster, caster);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(IMPACT_RADIUS),
				e -> ctx.canAffect(e) && e.position().distanceTo(at) <= IMPACT_RADIUS)) {
			e.hurtServer(level, source, damage);
			SpellFx.push(e, e.position().subtract(at).add(0, 0.5, 0).normalize().scale(1.0));
		}
		// Les blocs retombent en tas.
		BlockPos base = BlockPos.containing(at).above(2);
		int i = 0;
		for (BlockState state : s.blocks) {
			BlockPos p = base.offset(level.getRandom().nextInt(5) - 2, i / 12, level.getRandom().nextInt(5) - 2);
			i++;
			if (level.getBlockState(p).isAir() && ctx.edits().set(p, state)) {
				ctx.edits().fall(p);
			}
		}
	}
}
