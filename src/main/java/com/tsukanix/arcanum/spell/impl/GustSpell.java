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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Bourrasque (docs/DESIGN-SORTS.md §7.1, n° 3). Inspiré de « Wind ».
 * Version API v0 : pas encore de charge, le sort part comme à charge pleine.
 */
public class GustSpell extends Spell {
	static final double RANGE = 12.0;
	static final double HALF_ANGLE = 30.0; // cône de 60° à charge pleine
	static final double FORCE = 2.4;
	static final float UPROOT_CHANCE = 0.6F;
	static final double SELF_LAUNCH = 1.4;
	static final int NO_FALL_TICKS = 60;

	public GustSpell() {
		super(Arcanum.id("gust"));
	}

	@Override
	public void cast(ServerLevel level, ServerPlayer caster) {
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();

		for (int i = 0; i < 50; i++) {
			double d = 1.0 + level.random.nextDouble() * (RANGE - 1.0);
			double spread = d * Math.tan(Math.toRadians(HALF_ANGLE)) * 0.8;
			Vec3 p = eye.add(look.scale(d)).add((level.random.nextDouble() - 0.5) * spread, (level.random.nextDouble() - 0.5) * spread,
				(level.random.nextDouble() - 0.5) * spread);
			level.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 0, look.x, look.y, look.z, 0.4);
		}
		level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);

		// Viser le sol (plus de 60° vers le bas) : le lanceur bondit.
		if (caster.getXRot() > 60.0F) {
			caster.push(0.0, SELF_LAUNCH, 0.0);
			caster.hurtMarked = true;
			caster.resetFallDistance();
			caster.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, NO_FALL_TICKS, 0, false, false), caster);
		}

		// Entités vivantes, objets au sol et projectiles.
		for (Entity e : level.getEntities(caster, caster.getBoundingBox().inflate(RANGE),
				e -> e instanceof LivingEntity || e instanceof ItemEntity || e instanceof Projectile)) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double dist = to.length();
			if (dist > RANGE || dist < 1.0E-4 || to.normalize().dot(look) < Math.cos(Math.toRadians(HALF_ANGLE))) {
				continue;
			}
			double falloff = 1.0 - 0.5 * (dist / RANGE);
			if (e instanceof Projectile) {
				e.setDeltaMovement(look.scale(e.getDeltaMovement().length() + 0.5));
			} else {
				e.push(look.x * FORCE * falloff, Math.max(0.2, look.y * FORCE * falloff), look.z * FORCE * falloff);
			}
			e.hurtMarked = true;
		}

		// Blocs : herbes, fleurs et feuilles arrachées ; torches et bougies éteintes ; feu attisé.
		BlockPos c = caster.blockPosition();
		int r = (int) Math.ceil(RANGE);
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
			if (!SpellHelper.inCone(caster, pos, RANGE, HALF_ANGLE)) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			if ((state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.LEAVES)
					|| state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) || state.is(BlockTags.CANDLES))
					&& level.random.nextFloat() < UPROOT_CHANCE && SpellHelper.canEdit(level, caster, p)) {
				level.destroyBlock(p, true, caster);
			} else if (state.is(BlockTags.FIRE)) {
				for (Direction dir : Direction.Plane.HORIZONTAL) {
					BlockPos n = p.relative(dir);
					if (level.random.nextInt(2) == 0 && level.getBlockState(n).isAir() && BaseFireBlock.canBePlacedAt(level, n, dir)) {
						SpellHelper.setBlock(level, caster, n, BaseFireBlock.getState(level, n));
					}
				}
			}
		}
	}
}
