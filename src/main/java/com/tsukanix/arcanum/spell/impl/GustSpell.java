package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
 * Bourrasque (docs/DESIGN-SORTS.md §7.1, n° 3) — CHARGE. Inspiré de « Wind ».
 * Le souffle s'élargit pendant la charge ; au relâchement il repousse tout, arrache herbes et feuilles, attise le feu.
 * Visé vers le sol (plus de 60°), il propulse le lanceur vers le haut.
 */
public class GustSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(6, 18, 25, 2, 10, 12);
	static final int NO_FALL_TICKS = 60;
	/** Vague 12 (demande de Tsukanix) : les créatures touchées sont projetées à 50 blocs (à plat) ; vague 13 : 100 blocs. */
	static final double LAUNCH_DISTANCE = 100;

	public GustSpell() {
		super(Arcanum.id("gust"));
	}

	@Override
	public CastMode mode() {
		return CastMode.CHARGE;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	@Override
	public void onTick(SpellContext ctx) {
		if (ctx.isHeld() && ctx.heldTicks() % 3 == 0) {
			Vec3 tip = SpellFx.staffTip(ctx.caster());
			double s = SpellFx.lerp(ctx.charge(), 0.08, 0.2);
			ctx.level().sendParticles(SoftParticles.CLOUD, tip.x, tip.y, tip.z, 2, s, s, s, 0.02);
			// Le vent s'enroule autour du lanceur, de plus en plus vite.
			Vec3 feet = ctx.caster().position();
			ParticleShapes.spiral(ctx.level(), SoftParticles.CLOUD, feet, SpellFx.lerp(ctx.charge(), 1.4, 0.8), 2.2, 1.5,
				6 + (int) (ctx.charge() * 10), ctx.heldTicks() * 0.4);
			ParticleShapes.spiral(ctx.level(), SpellColors.dust(ctx.color(), 1.0F), feet, SpellFx.lerp(ctx.charge(), 1.2, 0.7), 2.0,
				1.5, 4 + (int) (ctx.charge() * 6), ctx.heldTicks() * 0.4 + Math.PI);
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		float charge = ctx.charge();
		double range = SpellFx.lerp(charge, 6.0, STATS.range());
		double halfAngle = SpellFx.lerp(charge, 10.0, 30.0);
		double force = SpellFx.lerp(charge, 0.8, 2.4);
		float uproot = SpellFx.lerp(charge, 0.3F, 0.6F);
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();

		SpellFx.coneParticles(level, caster, SoftParticles.CLOUD, 20 + (int) (charge * 40), range, halfAngle, 0.5);
		SpellFx.coneParticles(level, caster, SoftParticles.GUST, 3 + (int) (charge * 6), range, halfAngle, 0.0);
		SpellFx.coneParticles(level, caster, SpellColors.dust(ctx.color(), 1.5F), 15 + (int) (charge * 25), range, halfAngle, 0.6);
		// Anneaux de vent qui partent le long du souffle : trois cercles face au regard, refermés l'un après l'autre.
		for (int i = 0; i < 3; i++) {
			double d = 1.5 + i * range * 0.22;
			double ringRadius = 0.6 + Math.tan(Math.toRadians(halfAngle)) * d;
			MagicCircle ring = ctx.fx().circle("gust", eye.add(look.scale(d)), look, (float) ringRadius, ctx.color());
			if (ring != null) {
				ring.flash().setSpin(18F - i * 4F).close(6 + i * 4);
			}
			ParticleShapes.circle(level, SoftParticles.CLOUD, eye.add(look.scale(d)), look, ringRadius, 18 + i * 6, 0);
		}
		SpellFx.sound(level, eye, "entity.breeze.shoot", 1.0F, 1.2F - charge * 0.4F);

		if (caster.getXRot() > 60.0F) {
			SpellFx.push(caster, new Vec3(0, SpellFx.lerp(charge, 0.6, 1.4), 0));
			caster.resetFallDistance();
			caster.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, NO_FALL_TICKS, 0, false, false), caster);
		}

		for (Entity e : level.getEntities(caster, caster.getBoundingBox().inflate(range),
				e -> (e instanceof LivingEntity || e instanceof ItemEntity || e instanceof Projectile) && ctx.canAffect(e))) {
			Vec3 center = e.getBoundingBox().getCenter();
			if (!SpellFx.inCone(caster, center, range, halfAngle)) {
				continue;
			}
			double falloff = 1.0 - 0.5 * (center.distanceTo(eye) / range);
			if (e instanceof LivingEntity living) {
				ctx.touch(living); // vent : ravive une brûlure
			}
			if (e instanceof Projectile) {
				e.setDeltaMovement(look.scale(e.getDeltaMovement().length() + 0.5)); // renvoyé
			} else if (e instanceof LivingEntity living) {
				Vec3 flat = new Vec3(look.x, 0, look.z);
				flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(center.x - eye.x, 0, center.z - eye.z) : flat;
				if (flat.lengthSqr() < 1.0E-4) {
					flat = new Vec3(1, 0, 0);
				}
				living.setDeltaMovement(CycloneSpell.ejectVelocity(flat.normalize(), 0,
					com.tsukanix.arcanum.arena.Colosseum.gustDistance(caster, LAUNCH_DISTANCE)));
				living.resetFallDistance();
				living.needsSync = true;
				if (living instanceof ServerPlayer player) {
					player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
				}
			} else {
				SpellFx.push(e, new Vec3(look.x * force * falloff, Math.max(0.2, look.y * force * falloff), look.z * force * falloff));
			}
		}

		BlockPos c = BlockPos.containing(eye);
		int r = (int) Math.ceil(range);
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
			if (!SpellFx.inCone(caster, pos, range, halfAngle)) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			if ((state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.LEAVES)
					|| state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) || state.is(BlockTags.CANDLES))
					&& level.getRandom().nextFloat() < uproot) {
				if (ctx.edits().breakWithDrops(p) && level.getRandom().nextInt(2) == 0) {
					// La plante arrachée s'envole dans le souffle (copie visuelle).
					Vec3 fly = look.scale(0.5 + charge * 0.6).add(0, 0.25 + level.getRandom().nextDouble() * 0.3, 0);
					ctx.fx().debrisThrown(state, Vec3.atCenterOf(p), fly, 30, 0.5F);
				}
			} else if (state.is(BlockTags.FIRE)) {
				for (Direction dir : Direction.Plane.HORIZONTAL) {
					BlockPos n = p.relative(dir);
					if (level.getRandom().nextInt(2) == 0 && level.getBlockState(n).isAir() && BaseFireBlock.canBePlacedAt(level, n, dir)) {
						ctx.edits().set(n, BaseFireBlock.getState(level, n)); // feu attisé
					}
				}
			}
		}
	}
}
