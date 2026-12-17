package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Floraison (docs/DESIGN-SORTS.md §7.1, n° 4) — CHANNEL. Inspiré de « Growth ».
 * Une zone au point visé (rayon 2 → 6 en 3 s) répare ce que les autres sorts abîment et fait pousser la vie.
 */
public class BloomSpell extends Spell {
	private static final SpellStats STATS = SpellStats.channel(2, 0.25F, 200, 20, 20);
	static final int GROW_TICKS = 60;
	static final float PLANT_CHANCE = 0.05F;
	static final int GROWTH_PER_PULSE = 1;

	private static final BlockState[] PLANTS = {
		Blocks.SHORT_GRASS.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(),
		Blocks.DANDELION.defaultBlockState(), Blocks.POPPY.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState(),
		Blocks.OXEYE_DAISY.defaultBlockState(),
	};

	public BloomSpell() {
		super(Arcanum.id("bloom"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHANNEL;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	@Override
	public void onTick(SpellContext ctx) {
		if (!ctx.isHeld()) {
			return;
		}
		boolean particles = ctx.heldTicks() % 4 == 0;
		boolean pulse = ctx.heldTicks() % 20 == 1; // les effets agissent une fois par seconde
		if (!particles && !pulse) {
			return; // rien à faire ce tick : pas de lancer de rayon
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		HitResult aim = ctx.aimHit(STATS.range());
		if (aim.getType() == HitResult.Type.MISS) {
			return;
		}
		Vec3 center = aim.getLocation();
		double radius = SpellFx.lerp(Math.min(1F, ctx.heldTicks() / (float) GROW_TICKS), 2.0, 6.0);

		if (particles) {
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, center.x, center.y + 0.3, center.z, (int) (radius * 3), radius * 0.5, 0.3,
				radius * 0.5, 0.0);
		}
		if (!pulse) {
			return;
		}
		SpellFx.sound(level, center, "item.bone_meal.use", 1.0F, 1.0F);

		var source = level.damageSources().indirectMagic(caster, caster);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
				e -> e.isAlive() && !e.isSpectator() && e.distanceToSqr(center) <= radius * radius)) {
			// Les soins touchent aussi les alliés (même sans PvP) ; les dégâts aux morts-vivants passent par canAffect.
			if (e.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD)) {
				if (!ctx.canAffect(e)) {
					continue;
				}
				e.hurtServer(level, source, 1.0F);
			} else if (!(e instanceof Enemy)) {
				e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 30, 0), caster);
			}
		}

		BlockPos c = BlockPos.containing(center);
		int r = (int) Math.ceil(radius);
		int grown = 0;
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -3, -r), c.offset(r, 3, r))) {
			if (pos.distSqr(c) > radius * radius) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			BlockState above = level.getBlockState(p.above());
			if ((state.is(Blocks.COARSE_DIRT) || state.is(Blocks.DIRT) || state.is(Blocks.DIRT_PATH))
					&& (above.isAir() || above.is(Blocks.SNOW))) {
				ctx.edits().set(p, Blocks.GRASS_BLOCK.defaultBlockState());
			} else if (state.is(Blocks.SNOW) || state.is(BlockTags.FIRE)) {
				ctx.edits().destroy(p);
			} else if (state.is(Blocks.FROSTED_ICE)) {
				ctx.edits().set(p, Blocks.WATER.defaultBlockState());
			} else if (state.is(Blocks.GRASS_BLOCK) && above.isAir() && level.getRandom().nextFloat() < PLANT_CHANCE) {
				ctx.edits().set(p.above(), PLANTS[level.getRandom().nextInt(PLANTS.length)]);
			} else if (grown < GROWTH_PER_PULSE && !state.is(Blocks.GRASS_BLOCK) && state.getBlock() instanceof BonemealableBlock
					&& state.isRandomlyTicking() && ctx.edits().canEdit(p)) {
				// Effet « poudre d'os » : quelques ticks aléatoires accélèrent la pousse.
				for (int i = 0; i < 4; i++) {
					level.getBlockState(p).randomTick(level, p, level.getRandom());
				}
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.0);
				grown++;
			}
		}
	}
}
