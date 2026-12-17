package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Piqué (docs/DESIGN-SORTS.md §7.3, n° 15) — CHARGE. Inspiré de « Nadir ».
 * Pendant la charge, le lanceur puise dans l'herbe autour de lui (herbe → terre) et s'élève jusqu'à +40 blocs.
 * Au relâchement, il fonce sur le point visé : cratère, dégâts, projection. Jamais de dégâts de chute.
 */
public class PlungeSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(30, 45, 60, 30, 300, 96);
	static final double MAX_RISE = 40;
	static final int DRAIN_RADIUS = 6;
	static final double DIVE_SPEED = 2.5;
	static final int MAX_DIVE_TICKS = 80;
	static final double CRATER_RADIUS = 4;
	static final float DAMAGE = 14;

	public PlungeSpell() {
		super(Arcanum.id("plunge"));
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
		int diveTicks;
		boolean landed;
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		s.startY = ctx.caster().getY();
		ctx.setState(s);
	}

	@Override
	public void onTick(SpellContext ctx) {
		State s = ctx.state();
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		caster.fallDistance = 0;

		if (ctx.isHeld()) {
			// Puiser dans l'herbe.
			BlockPos feet = caster.blockPosition();
			for (int i = 0; i < 3; i++) {
				BlockPos p = feet.offset(level.getRandom().nextInt(2 * DRAIN_RADIUS + 1) - DRAIN_RADIUS,
					-(int) (caster.getY() - s.startY) - 1 - level.getRandom().nextInt(2),
					level.getRandom().nextInt(2 * DRAIN_RADIUS + 1) - DRAIN_RADIUS);
				if (level.getBlockState(p).is(Blocks.GRASS_BLOCK) && ctx.edits().set(p, Blocks.DIRT.defaultBlockState())) {
					level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 2, 0.3, 0.1, 0.3, 0);
				}
			}
			// S'élever.
			double targetY = s.startY + MAX_RISE * ctx.charge();
			double vy = Math.max(-0.2, Math.min(0.9, (targetY - caster.getY()) * 0.15));
			setMotion(caster, new Vec3(caster.getDeltaMovement().x * 0.5, vy, caster.getDeltaMovement().z * 0.5));
			level.sendParticles(ParticleTypes.CLOUD, caster.getX(), caster.getY() - 0.2, caster.getZ(), 2, 0.3, 0, 0.3, 0.01);
			return;
		}

		// Plongée.
		Vec3 to = s.target.subtract(caster.position());
		s.diveTicks++;
		if (to.length() < 2.0 || (s.diveTicks > 3 && caster.onGround()) || s.diveTicks > MAX_DIVE_TICKS) {
			impact(ctx);
			ctx.end();
			return;
		}
		setMotion(caster, to.normalize().scale(DIVE_SPEED));
		level.sendParticles(ParticleTypes.END_ROD, caster.getX(), caster.getY(), caster.getZ(), 3, 0.2, 0.2, 0.2, 0);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, caster.getX(), caster.getY() + 1, caster.getZ(), 4, 0.3, 0.3, 0.3, 0);
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		s.target = ctx.aimHit(STATS.range()).getLocation();
		ctx.keepAlive();
		SpellFx.sound(ctx.level(), ctx.caster().position(), "item.trident.riptide_3", 1.2F, 0.8F);
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		State s = ctx.state();
		ServerPlayer caster = ctx.caster();
		caster.fallDistance = 0;
		if (s != null && !s.landed) {
			// Annulé en l'air : on ne laisse pas le lanceur s'écraser.
			caster.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, true));
		}
	}

	private void impact(SpellContext ctx) {
		State s = ctx.state();
		s.landed = true;
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 at = caster.position();
		caster.fallDistance = 0;
		setMotion(caster, Vec3.ZERO);

		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + 1, at.z, 60, CRATER_RADIUS * 0.5, 1, CRATER_RADIUS * 0.5, 0.2);
		SpellFx.sound(level, at, "entity.generic.explode", 2.0F, 0.7F);

		var source = level.damageSources().indirectMagic(caster, caster);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(CRATER_RADIUS + 1),
				e -> e != caster && e.isAlive())) {
			double dist = e.position().distanceTo(at);
			if (dist <= CRATER_RADIUS + 1) {
				e.hurtServer(level, source, DAMAGE);
				SpellFx.push(e, e.position().subtract(at).add(0, 0.8, 0).normalize().scale(2.0));
			}
		}
		BlockPos center = BlockPos.containing(at).below();
		int r = (int) CRATER_RADIUS;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, 0, r))) {
			if (Vec3.atCenterOf(pos).distanceTo(Vec3.atCenterOf(center)) <= CRATER_RADIUS && !level.getBlockState(pos).isAir()) {
				ctx.edits().destroy(pos.immutable());
			}
		}
	}

	private static void setMotion(ServerPlayer player, Vec3 motion) {
		player.setDeltaMovement(motion);
		player.connection.send(new ClientboundSetEntityMotionPacket(player));
	}
}
