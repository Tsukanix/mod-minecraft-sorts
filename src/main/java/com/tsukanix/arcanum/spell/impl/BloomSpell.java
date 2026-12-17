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
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Floraison (docs/DESIGN-SORTS.md §7.1, n° 4). Inspiré de « Growth ».
 * Version API v0 : pas encore de canalisation ; chaque lancement = une vague de soin
 * de rayon maximal, équivalente à 1 s de canalisation.
 */
public class BloomSpell extends Spell {
	static final double RANGE = 20.0;
	static final int RADIUS = 6;
	static final int REGEN_TICKS = 60;
	static final float UNDEAD_DAMAGE = 1.0F;
	static final float PLANT_CHANCE = 0.05F;
	static final int BONEMEAL_PER_CAST = 3;

	private static final BlockState[] PLANTS = {
		Blocks.SHORT_GRASS.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(), Blocks.DANDELION.defaultBlockState(),
		Blocks.POPPY.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState(),
	};

	public BloomSpell() {
		super(Arcanum.id("bloom"));
	}

	@Override
	public void cast(ServerLevel level, ServerPlayer caster) {
		Vec3 center = SpellHelper.aimPoint(caster, RANGE);
		BlockPos c = BlockPos.containing(center);

		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, center.x, center.y + 0.5, center.z, 60, RADIUS * 0.5, 0.5, RADIUS * 0.5, 0.0);
		level.playSound(null, center.x, center.y, center.z, SoundEvents.BONE_MEAL_USE, SoundSource.PLAYERS, 1.0F, 1.0F);

		var source = level.damageSources().indirectMagic(caster, caster);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c).inflate(RADIUS),
				e -> e.isAlive() && e.distanceToSqr(center) <= RADIUS * RADIUS)) {
			if (e.getType().is(EntityTypeTags.UNDEAD)) {
				e.hurtServer(level, source, UNDEAD_DAMAGE);
			} else if (!(e instanceof Enemy)) {
				e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REGEN_TICKS, 0), caster);
			}
		}

		int bonemeal = 0;
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-RADIUS, -3, -RADIUS), c.offset(RADIUS, 3, RADIUS))) {
			if (pos.distSqr(c) > RADIUS * RADIUS) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			if (state.is(Blocks.COARSE_DIRT) || state.is(Blocks.DIRT) || state.is(Blocks.DIRT_PATH)) {
				if (level.getBlockState(p.above()).isAir() || level.getBlockState(p.above()).is(Blocks.SNOW)) {
					SpellHelper.setBlock(level, caster, p, Blocks.GRASS_BLOCK.defaultBlockState());
				}
			} else if (state.is(Blocks.SNOW) || state.is(BlockTags.FIRE)) {
				SpellHelper.setBlock(level, caster, p, Blocks.AIR.defaultBlockState());
			} else if (state.is(Blocks.FROSTED_ICE)) {
				SpellHelper.setBlock(level, caster, p, Blocks.WATER.defaultBlockState());
			} else if (state.is(Blocks.GRASS_BLOCK) && level.getBlockState(p.above()).isAir() && level.random.nextFloat() < PLANT_CHANCE) {
				SpellHelper.setBlock(level, caster, p.above(), PLANTS[level.random.nextInt(PLANTS.length)]);
			} else if (bonemeal < BONEMEAL_PER_CAST && !state.is(Blocks.GRASS_BLOCK) && state.getBlock() instanceof BonemealableBlock plant
					&& plant.isValidBonemealTarget(level, p, state) && SpellHelper.canEdit(level, caster, p)) {
				plant.performBonemeal(level, level.random, p, state);
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.0);
				bonemeal++;
			}
		}
	}
}
