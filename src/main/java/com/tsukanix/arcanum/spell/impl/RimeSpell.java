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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Frimas (docs/DESIGN-SORTS.md §7.1, n° 2) — CHANNEL. Inspiré de « Frost ».
 * Un cône de froid continu : gèle l'eau, éteint le feu, fige la lave, blanchit l'herbe, ralentit et gèle les entités.
 */
public class RimeSpell extends Spell {
	private static final SpellStats STATS = SpellStats.channel(4, 0.5F, 120, 20, 7);
	static final double HALF_ANGLE = 17.5; // cône de 35°
	static final int FREEZE_PER_TICK = 4;
	static final int BLOCK_EVERY = 4; // blocs traités tous les 4 ticks (performance)
	static final int ENTITY_EVERY = 2; // entités cherchées tous les 2 ticks (performance), effets doublés d'autant

	public RimeSpell() {
		super(Arcanum.id("rime"));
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
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		double range = STATS.range();

		SpellFx.coneParticles(level, caster, ParticleTypes.SNOWFLAKE, 6, range, HALF_ANGLE, 0.3);
		if (ctx.heldTicks() % 10 == 1) {
			SpellFx.sound(level, caster.getEyePosition(), "block.powder_snow.step", 0.8F, 0.7F);
		}

		if (ctx.heldTicks() % ENTITY_EVERY == 0) {
			var source = level.damageSources().indirectMagic(caster, caster);
			for (LivingEntity e : SpellFx.livingInCone(level, caster, range, HALF_ANGLE)) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, 1), caster);
				e.setTicksFrozen(Math.min(e.getTicksFrozen() + FREEZE_PER_TICK * ENTITY_EVERY, 240));
				e.clearFire();
				if (ctx.heldTicks() % 20 == 0) {
					e.hurtServer(level, source, 1.0F);
				}
			}
		}

		if (ctx.heldTicks() % BLOCK_EVERY != 0) {
			return;
		}
		boolean froze = false;
		BlockPos c = BlockPos.containing(caster.getEyePosition());
		int r = (int) Math.ceil(range);
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
			if (!SpellFx.inCone(caster, pos, range, HALF_ANGLE)) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			boolean isSource = level.getFluidState(p).isSource();
			if (state.is(Blocks.WATER) && isSource && level.getBlockState(p.above()).isAir()) {
				froze |= ctx.edits().set(p, Blocks.FROSTED_ICE.defaultBlockState());
			} else if (state.is(BlockTags.FIRE)) {
				ctx.edits().destroy(p);
			} else if (state.is(Blocks.LAVA)) {
				ctx.edits().set(p, (isSource ? Blocks.OBSIDIAN : Blocks.STONE).defaultBlockState());
			} else if (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(BlockTags.FLOWERS)) {
				ctx.edits().set(p, Blocks.SNOW.defaultBlockState());
			} else if (state.is(Blocks.GRASS_BLOCK) && level.getBlockState(p.above()).isAir()) {
				ctx.edits().set(p.above(), Blocks.SNOW.defaultBlockState());
			}
		}
		if (froze) {
			SpellFx.sound(level, caster.getEyePosition(), "block.glass.break", 0.3F, 1.8F);
		}
	}
}
