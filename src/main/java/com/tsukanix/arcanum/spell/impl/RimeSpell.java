package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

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

	/** Cercle de givre devant le bâton, recréé quand le regard tourne beaucoup (son orientation est fixe). */
	private static final class Front {
		MagicCircle circle;
		Vec3 normal;
	}

	@Override
	public void onTick(SpellContext ctx) {
		if (!ctx.isHeld()) {
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		double range = STATS.range();

		SpellFx.coneParticles(level, caster, SoftParticles.SNOWFLAKE, 14, range, HALF_ANGLE, 0.3);
		SpellFx.coneParticles(level, caster, SpellColors.dust(0xFFFFFF, 0.8F), 6, range, HALF_ANGLE, 0.2); // flocons blancs
		if (ctx.heldTicks() % 2 == 0) {
			SpellFx.coneParticles(level, caster, SpellColors.dust(ctx.color(), 1.3F), 6, range, HALF_ANGLE, 0.1);
		}
		if (ctx.heldTicks() % 2 == 0) { // l'haleine glacée, visible de loin ; jamais devant les yeux du lanceur
			Vec3 from = caster.getEyePosition().add(0, -0.4, 0);
			for (double d = 4; d < range; d += 2.5) {
				Vec3 at = from.add(caster.getLookAngle().scale(d));
				level.sendParticles(com.tsukanix.arcanum.particle.ArcanumParticles.of(com.tsukanix.arcanum.particle.ArcanumParticles.GLOW, 0xCFF2FF, (float) (1 + d * 0.14)), true, true,
					at.x, at.y, at.z, 1, d * 0.16, d * 0.1, d * 0.16, 0);
			}
		}
		stageFront(ctx, caster);
		if (ctx.heldTicks() % 10 == 1) {
			SpellFx.sound(level, caster.getEyePosition(), "block.powder_snow.step", 0.8F, 0.7F);
		}

		if (ctx.heldTicks() % ENTITY_EVERY == 0) {
			for (LivingEntity e : SpellFx.livingInCone(ctx, range, HALF_ANGLE)) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, 1), caster);
				e.setTicksFrozen(Math.min(e.getTicksFrozen() + FREEZE_PER_TICK * ENTITY_EVERY, 240));
				e.clearFire();
				if (ctx.heldTicks() % 10 == 0) {
					ParticleShapes.burst(level, SoftParticles.SNOWFLAKE, e.getBoundingBox().getCenter(), 10, 0.12);
				}
				if (ctx.heldTicks() % 20 == 0) {
					ctx.damage(e, 1.5F);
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
				// Lave figée : le cœur reste brûlant (magma), les coulées deviennent du basalte (#37).
				ctx.edits().set(p, (isSource ? Blocks.MAGMA_BLOCK : Blocks.BASALT).defaultBlockState());
			} else if (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(BlockTags.FLOWERS)) {
				ctx.edits().set(p, Blocks.SNOW.defaultBlockState());
			} else if (state.is(Blocks.SNOW) && state.getValue(SnowLayerBlock.LAYERS) < 4 && level.getRandom().nextInt(3) == 0) {
				ctx.edits().set(p, state.setValue(SnowLayerBlock.LAYERS, state.getValue(SnowLayerBlock.LAYERS) + 1)); // la neige s'empile
			} else if (state.is(Blocks.GRASS_BLOCK) && level.getBlockState(p.above()).isAir()) {
				ctx.edits().set(p.above(), Blocks.SNOW.defaultBlockState());
			}
		}
		if (froze) {
			SpellFx.sound(level, caster.getEyePosition(), "block.glass.break", 0.3F, 1.8F);
		}
	}

	private static void stageFront(SpellContext ctx, ServerPlayer caster) {
		Front front = ctx.state();
		if (front == null) {
			front = new Front();
			ctx.setState(front);
		}
		Vec3 look = caster.getLookAngle().normalize();
		// Vague 9 : le cercle se forme dans la main (bas à droite de l'écran), plus au centre de la vue.
		Vec3 at = SpellFx.hand(caster, 1.4, 0.75, 0.6);
		boolean turned = front.normal == null || front.normal.dot(look) < Math.cos(Math.toRadians(25));
		if (front.circle == null || front.circle.isRemoved() || turned) {
			if (front.circle != null && !front.circle.isRemoved()) {
				front.circle.close(4);
			}
			front.circle = ctx.fx().circle("rime", at, look, 0.3F, ctx.color());
			front.normal = look;
		} else if (ctx.heldTicks() % 3 == 0) {
			front.circle.moveTo(at).setRadius((float) SpellFx.lerp(Math.min(1F, ctx.heldTicks() / 40F), 0.3, 0.5))
				.setCharge(Math.min(1F, ctx.heldTicks() / 40F));
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		if (reason == EndReason.CANCELLED) {
			return;
		}
		// Le froid retombe : petite onde de givre aux pieds du lanceur.
		Vec3 feet = ctx.caster().position();
		ParticleShapes.shockwave(ctx.level(), SoftParticles.SNOWFLAKE, feet.add(0, 0.2, 0), 0.5, 48, 0.35);
		ParticleShapes.shockwave(ctx.level(), SpellColors.dust(ctx.color(), 1.4F), feet.add(0, 0.4, 0), 0.5, 32, 0.3);
		SpellFx.sound(ctx.level(), feet, "block.glass.break", 0.4F, 1.6F);
	}
}
