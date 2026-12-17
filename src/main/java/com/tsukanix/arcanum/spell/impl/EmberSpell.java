package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.Spell;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * Braise (docs/DESIGN-SORTS.md §7.1, n° 1). Inspiré de « Fire ».
 * Version API v0 : pas encore de charge, le sort part comme à charge pleine,
 * et la boule de feu est instantanée (pas encore d'entité projectile).
 */
public class EmberSpell extends Spell {
	// Valeurs à charge pleine (§7.1). À déplacer dans SpellStats quand l'API v1 arrive.
	static final double RANGE = 48.0;
	static final float DIRECT_DAMAGE = 10.0F;
	static final float SPLASH_DAMAGE = 5.0F;
	static final double SPLASH_RADIUS = 3.5;
	static final float BURN_SECONDS = 6.0F;
	static final int FIRE_ONE_IN = 3;

	public EmberSpell() {
		super(Arcanum.id("ember"));
	}

	@Override
	public void cast(ServerLevel level, ServerPlayer caster) {
		Vec3 from = caster.getEyePosition();
		Vec3 to = from.add(caster.getLookAngle().scale(RANGE));
		BlockHitResult blockHit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, caster));
		Vec3 end = blockHit.getType() == HitResult.Type.MISS ? to : blockHit.getLocation();
		LivingEntity target = SpellHelper.firstEntityOnLine(level, caster, from, end);
		Vec3 impact = target != null ? target.getBoundingBox().getCenter() : end;

		// Traînée de feu.
		Vec3 step = impact.subtract(from);
		int points = (int) Math.max(1, step.length() * 2);
		for (int i = 1; i <= points; i++) {
			Vec3 p = from.add(step.scale(i / (double) points));
			level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
		}
		level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 1.0F);

		if (blockHit.getType() == HitResult.Type.MISS && target == null) {
			return;
		}

		// Éclatement.
		level.sendParticles(ParticleTypes.FLAME, impact.x, impact.y, impact.z, 60, 1.2, 0.8, 1.2, 0.08);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, impact.x, impact.y, impact.z, 15, 1.0, 0.6, 1.0, 0.02);
		level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.5F, 0.6F);

		var source = level.damageSources().indirectMagic(caster, caster);
		if (target != null) {
			target.hurtServer(level, source, DIRECT_DAMAGE);
			target.igniteForSeconds(BURN_SECONDS);
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(impact, impact).inflate(SPLASH_RADIUS),
				e -> e != caster && e != target && e.isAlive() && e.distanceToSqr(impact) <= SPLASH_RADIUS * SPLASH_RADIUS)) {
			e.hurtServer(level, source, SPLASH_DAMAGE);
			e.igniteForSeconds(BURN_SECONDS / 2);
		}

		// Effets sur les blocs : sol brûlé, feuilles détruites, neige et glace fondues, feu.
		BlockPos center = BlockPos.containing(impact);
		int r = (int) Math.ceil(SPLASH_RADIUS);
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
			if (pos.distSqr(center) > SPLASH_RADIUS * SPLASH_RADIUS) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM)) {
				SpellHelper.setBlock(level, caster, p, Blocks.COARSE_DIRT.defaultBlockState());
			} else if (state.is(BlockTags.LEAVES)) {
				SpellHelper.setBlock(level, caster, p, Blocks.AIR.defaultBlockState());
			} else if (state.is(Blocks.SNOW) || state.is(Blocks.POWDER_SNOW)) {
				SpellHelper.setBlock(level, caster, p, Blocks.AIR.defaultBlockState());
			} else if (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE)) {
				SpellHelper.setBlock(level, caster, p, Blocks.WATER.defaultBlockState());
			} else if (state.isAir() && level.random.nextInt(FIRE_ONE_IN) == 0 && BaseFireBlock.canBePlacedAt(level, p, Direction.UP)) {
				SpellHelper.setBlock(level, caster, p, BaseFireBlock.getState(level, p));
			}
		}
	}
}
