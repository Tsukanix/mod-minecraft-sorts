package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.Spell;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Frimas (docs/DESIGN-SORTS.md §7.1, n° 2). Inspiré de « Frost ».
 * Version API v0 : pas encore de canalisation ; chaque lancement = une bouffée de froid
 * équivalente à 1 s de canalisation.
 */
public class RimeSpell extends Spell {
	static final double RANGE = 7.0;
	static final double HALF_ANGLE = 35.0;
	static final int SLOW_TICKS = 40;
	static final int FREEZE_TICKS_ADDED = 80; // 4 / tick × 20 ticks
	static final float DAMAGE = 1.0F;

	public RimeSpell() {
		super(Arcanum.id("rime"));
	}

	@Override
	public void cast(ServerLevel level, ServerPlayer caster) {
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle();
		for (int i = 0; i < 40; i++) {
			double d = 1.0 + level.random.nextDouble() * (RANGE - 1.0);
			double spread = d * Math.tan(Math.toRadians(HALF_ANGLE)) * 0.8;
			Vec3 p = eye.add(look.scale(d)).add((level.random.nextDouble() - 0.5) * spread, (level.random.nextDouble() - 0.5) * spread,
				(level.random.nextDouble() - 0.5) * spread);
			level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
		level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.POWDER_SNOW_STEP, SoundSource.PLAYERS, 1.0F, 0.8F);

		var source = level.damageSources().indirectMagic(caster, caster);
		for (LivingEntity e : SpellHelper.entitiesInCone(level, caster, RANGE, HALF_ANGLE)) {
			e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, 1), caster);
			e.setTicksFrozen(Math.min(e.getTicksFrozen() + FREEZE_TICKS_ADDED, 300));
			e.clearFire();
			e.hurtServer(level, source, DAMAGE);
		}

		boolean froze = false;
		BlockPos c = caster.blockPosition();
		int r = (int) Math.ceil(RANGE);
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
			if (!SpellHelper.inCone(caster, pos, RANGE, HALF_ANGLE)) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			boolean source_ = level.getFluidState(p).isSource();
			if (state.is(Blocks.WATER) && source_ && level.getBlockState(p.above()).isAir()) {
				froze |= SpellHelper.setBlock(level, caster, p, Blocks.FROSTED_ICE.defaultBlockState());
			} else if (state.is(BlockTags.FIRE)) {
				SpellHelper.setBlock(level, caster, p, Blocks.AIR.defaultBlockState());
			} else if (state.is(Blocks.LAVA)) {
				SpellHelper.setBlock(level, caster, p, (source_ ? Blocks.OBSIDIAN : Blocks.STONE).defaultBlockState());
			} else if (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(BlockTags.FLOWERS)) {
				SpellHelper.setBlock(level, caster, p, Blocks.SNOW.defaultBlockState());
			} else if (state.is(Blocks.GRASS_BLOCK) && level.getBlockState(p.above()).isAir()) {
				SpellHelper.setBlock(level, caster, p.above(), Blocks.SNOW.defaultBlockState());
			}
		}
		if (froze) {
			level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.4F, 1.6F);
		}
	}
}
