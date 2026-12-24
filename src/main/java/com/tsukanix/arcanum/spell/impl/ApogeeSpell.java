package com.tsukanix.arcanum.spell.impl;

import java.util.ArrayList;
import java.util.List;

import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Apogée (docs/DESIGN-SORTS.md §7.3, n° 14) — CHARGE. Inspiré de « Zenith ».
 * Pendant la charge, un petit soleil grossit au bout du bâton et soulève le lanceur (jusqu'à 12 blocs, il plane).
 * Au relâchement, le lanceur est projeté vers le point visé (portée 40) ; jamais de dégâts de chute.
 * Impact : cratère de rayon 3, 10 dégâts autour, feu sur l'herbe. Si le cratère touche de l'eau, il s'en remplit ;
 * une Apogée qui atterrit dans l'eau fait un nuage de vapeur (cécité 3 s autour).
 */
public class ApogeeSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(25, 40, 40, 10, 200, 40);
	static final double MAX_RISE = 12;
	static final double FLIGHT_SPEED = 2.0;
	static final int MAX_FLIGHT_TICKS = 60;
	static final double CRATER_RADIUS = 3;
	static final double DAMAGE_RADIUS = 5;
	static final float DAMAGE = 15F;
	static final double STEAM_RADIUS = 6;
	static final int STEAM_BLIND_TICKS = 60;

	public ApogeeSpell() {
		super(Arcanum.id("apogee"));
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
		double startY;
		Vec3 target;
		int flightTicks;
		boolean landed;
		boolean launched;
		MagicCircle sun;
		MagicCircle landing;
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		s.startY = ctx.caster().getY();
		ctx.setState(s);
		SpellFx.sound(ctx.level(), ctx.caster().position(), "block.beacon.activate", 0.8F, 1.4F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		if (s == null) {
			ctx.end();
			return;
		}
		ServerPlayer caster = ctx.caster();
		caster.fallDistance = 0;
		if (ctx.isHeld()) {
			tickCharge(ctx, s);
		} else if (s.launched) {
			tickFlight(ctx, s);
		}
	}

	private void tickCharge(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		float k = ctx.charge();
		// Le petit soleil au bout du bâton : cœur blanc-orangé, couronne qui tourne, flammèches. Vague 9 : en bas à droite
		// de l'écran et plus petit, pour voir où l'on s'élève et où l'on vise.
		Vec3 tip = SpellFx.hand(caster, 2.0, 1.1, 0.6);
		double r = SpellFx.lerp(k, 0.12, 0.4);
		ParticleShapes.sphere(level, SpellColors.dust(ctx.color(), 1.0F + k), tip, r, 10 + (int) (k * 20));
		level.sendParticles(SpellColors.dust(0xFFF4D6, 1.2F + k), tip.x, tip.y, tip.z, 2, r * 0.2, r * 0.2, r * 0.2, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, ctx.color(), 0.8F), tip.x, tip.y, tip.z, 1 + (int) (k * 3), r, r, r, 0.02);
		if (s.sun == null || s.sun.isRemoved()) {
			s.sun = ctx.fx().circle("apogee", tip, caster.getLookAngle(), (float) (r + 0.25), ctx.color());
		} else if (ctx.heldTicks() % 2 == 0) {
			s.sun.moveTo(tip).setRadius((float) (r + 0.25)).setSpin(8F + 12F * k).setCharge(k);
		}
		// S'élever doucement et planer.
		double targetY = s.startY + MAX_RISE * k;
		double vy = Math.max(-0.1, Math.min(0.6, (targetY - caster.getY()) * 0.2));
		setMotion(caster, new Vec3(caster.getDeltaMovement().x * 0.6, vy, caster.getDeltaMovement().z * 0.6));
		level.sendParticles(SoftParticles.FLAME, caster.getX(), caster.getY() - 0.1, caster.getZ(), 2, 0.25, 0.05, 0.25, 0.01);
		if (ctx.heldTicks() % 10 == 0) {
			SpellFx.sound(level, tip, "block.fire.ambient", 0.8F, 0.6F + k);
		}
		if (ctx.heldTicks() == STATS.chargeTicks()) {
			SpellFx.sound(level, tip, "item.firecharge.use", 0.8F, 1.6F); // charge pleine
		}
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		s.target = ctx.aimHit(STATS.range()).getLocation();
		s.launched = true;
		ctx.keepAlive();
		if (s.sun != null && !s.sun.isRemoved()) {
			s.sun.flash().close(8);
		}
		s.landing = ctx.fx().groundCircle(s.target.add(0, 0.1, 0), (float) CRATER_RADIUS, ctx.color());
		if (s.landing != null) {
			s.landing.setCharge(1F).setSpin(10F);
		}
		SpellFx.sound(ctx.level(), ctx.caster().position(), "entity.blaze.shoot", 1.2F, 0.7F);
		SpellFx.sound(ctx.level(), ctx.caster().position(), "item.trident.riptide_2", 1.0F, 1.1F);
	}

	private void tickFlight(SpellContext ctx, State s) {
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 to = s.target.subtract(caster.position());
		s.flightTicks++;
		if (to.length() < 1.6 || (s.flightTicks > 3 && caster.onGround()) || s.flightTicks > MAX_FLIGHT_TICKS
				|| (s.flightTicks > 3 && caster.isInWater())) {
			impact(ctx, s);
			ctx.end();
			return;
		}
		setMotion(caster, to.normalize().scale(Math.min(FLIGHT_SPEED, to.length())));
		// Comète : traînée de feu derrière le lanceur.
		Vec3 p = caster.position().add(0, 0.8, 0);
		level.sendParticles(SoftParticles.FLAME, p.x, p.y, p.z, 6, 0.3, 0.3, 0.3, 0.02);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.EMBER, ctx.color(), 1.1F), p.x, p.y, p.z, 4, 0.3, 0.3, 0.3, 0.03);
		level.sendParticles(SpellColors.dust(ctx.color(), 1.6F), p.x, p.y, p.z, 3, 0.2, 0.2, 0.2, 0);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		ServerPlayer caster = ctx.caster();
		caster.fallDistance = 0;
		if (s != null && !s.landed && !caster.onGround()) {
			// Annulé en l'air : on ne laisse pas le lanceur s'écraser.
			caster.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, true));
		}
	}

	private void impact(SpellContext ctx, State s) {
		s.landed = true;
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 at = caster.position();
		caster.fallDistance = 0;
		setMotion(caster, Vec3.ZERO);
		if (s.landing != null && !s.landing.isRemoved()) {
			s.landing.flash().close(8);
		}

		BlockPos center = BlockPos.containing(at);
		boolean landedInWater = level.getFluidState(center).is(FluidTags.WATER) || level.getFluidState(center.below()).is(FluidTags.WATER);

		// Image : explosion de feu, onde de choc, éjecta.
		level.sendParticles(SoftParticles.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		ParticleShapes.burst(level, SoftParticles.FLAME, at.add(0, 0.5, 0), 60, 0.35);
		ParticleShapes.burst(level, ArcanumParticles.of(ArcanumParticles.EMBER, ctx.color(), 1.3F), at.add(0, 0.5, 0), 40, 0.3);
		SpellStage.shockwave(ctx, "apogee", at, (float) (DAMAGE_RADIUS * 2), SoftParticles.FLAME);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), at.x, at.y + 0.3, at.z, 0, DAMAGE_RADIUS * 2.5, 0, 0, 1);
		SpellStage.debrisBurst(ctx, at, CRATER_RADIUS + 1, 10, 1.6);
		ScreenFx.shake(level, at, 28, 1.4F, 12);
		ScreenFx.flash(level, at, 14, 0.4F, ctx.color());
		SpellFx.sound(level, at, "entity.generic.explode", 2.0F, 0.9F);
		SpellFx.sound(level, at, "item.firecharge.use", 1.5F, 0.6F);

		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(DAMAGE_RADIUS),
				e -> ctx.canAffect(e) && e.position().distanceTo(at) <= DAMAGE_RADIUS)) {
			ctx.damage(e, DAMAGE);
			e.igniteForSeconds(4F);
			SpellFx.push(e, e.position().subtract(at).add(0, 1.0, 0).normalize().scale(1.2));
		}

		if (landedInWater) {
			steam(ctx, at);
		}
		crater(ctx, center);
	}

	/** Cratère de rayon 3 ; s'il touche de l'eau, il s'en remplit (jusqu'au niveau de l'eau trouvée) ; feu sur l'herbe autour. */
	private static void crater(SpellContext ctx, BlockPos center) {
		ServerLevel level = ctx.level();
		int r = (int) Math.ceil(CRATER_RADIUS);
		Vec3 c = Vec3.atCenterOf(center);
		int waterLevel = Integer.MIN_VALUE;
		List<BlockPos> carved = new ArrayList<>();
		// Eau au bord : le cratère (et un bloc autour) touche-t-il de l'eau ?
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r - 1, -r - 1, -r - 1), center.offset(r + 1, r + 1, r + 1))) {
			if (!level.isLoaded(pos) || Vec3.atCenterOf(pos).distanceTo(c) > CRATER_RADIUS + 1) {
				continue;
			}
			if (level.getFluidState(pos).is(FluidTags.WATER)) {
				waterLevel = Math.max(waterLevel, pos.getY());
			}
		}
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
			if (Vec3.atCenterOf(pos).distanceTo(c) > CRATER_RADIUS || !level.isLoaded(pos)) {
				continue;
			}
			BlockPos p = pos.immutable();
			BlockState state = level.getBlockState(p);
			if (state.isAir() || !state.getFluidState().isEmpty()) {
				if (state.isAir()) {
					carved.add(p);
				}
				continue;
			}
			if (ctx.edits().destroy(p)) {
				carved.add(p);
			}
		}
		if (waterLevel != Integer.MIN_VALUE) {
			for (BlockPos p : carved) {
				if (p.getY() <= waterLevel) {
					ctx.edits().set(p, Blocks.WATER.defaultBlockState());
				}
			}
			return; // cratère noyé : pas de feu
		}
		// Feu sur l'herbe autour du cratère (1 bloc sur 2).
		var random = level.getRandom();
		int fr = r + 2;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-fr, -r, -fr), center.offset(fr, 2, fr))) {
			BlockPos p = pos.immutable();
			if (!level.isLoaded(p) || random.nextInt(2) != 0) {
				continue;
			}
			BlockState below = level.getBlockState(p.below());
			if (level.getBlockState(p).isAir() && (below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.SHORT_GRASS))
					&& BaseFireBlock.canBePlacedAt(level, p, Direction.UP)) {
				ctx.edits().set(p, BaseFireBlock.getState(level, p));
			}
		}
	}

	/** Atterrissage dans l'eau : nuage de vapeur, cécité 3 s pour ceux qui sont autour (pas le lanceur). */
	private static void steam(SpellContext ctx, Vec3 at) {
		ServerLevel level = ctx.level();
		level.sendParticles(SoftParticles.CLOUD, at.x, at.y + 1, at.z, 120, STEAM_RADIUS * 0.5, 1.5, STEAM_RADIUS * 0.5, 0.05);
		level.sendParticles(SoftParticles.CAMPFIRE_COSY_SMOKE, at.x, at.y + 1, at.z, 40, STEAM_RADIUS * 0.4, 1.0, STEAM_RADIUS * 0.4, 0.02);
		SpellFx.sound(level, at, "block.fire.extinguish", 2.0F, 0.6F);
		SpellFx.sound(level, at, "block.lava.extinguish", 1.5F, 0.8F);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(STEAM_RADIUS),
				e -> ctx.canAffect(e) && e.position().distanceTo(at) <= STEAM_RADIUS)) {
			e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, STEAM_BLIND_TICKS, 0), ctx.caster());
		}
	}

	private static void setMotion(ServerPlayer player, Vec3 motion) {
		player.setDeltaMovement(motion);
		player.connection.send(new ClientboundSetEntityMotionPacket(player));
	}
}
