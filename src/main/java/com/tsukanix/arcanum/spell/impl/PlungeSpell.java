package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.fx.BlockDebris;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.EndReason;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Piqué (docs/DESIGN-SORTS.md §7.3, n° 15) — CHARGE. Inspiré de « Nadir ».
 * Pendant la charge, le lanceur puise dans l'herbe autour de lui (herbe → terre) et s'élève jusqu'à +40 blocs.
 * Au relâchement, il fonce sur le point visé : cratère, dégâts, projection. Jamais de dégâts de chute.
 *
 * <p>Mise en scène (#37) : un cercle vert reste au sol pendant la montée (le cercle de lancement suit les pieds) ;
 * des mottes d'herbe volent vers le lanceur ; un cercle marque le point d'impact ; à l'impact, onde de choc,
 * éjecta, et les blocs de surface autour du cratère sautent.
 */
public class PlungeSpell extends Spell {
	private static final SpellStats STATS = SpellStats.charge(30, 45, 60, 30, 300, 96);
	static final double MAX_RISE = 40;
	static final int DRAIN_RADIUS = 6;
	static final double DIVE_SPEED = 2.5;
	static final int MAX_DIVE_TICKS = 80;
	static final double CRATER_RADIUS = 5;
	static final float DAMAGE = 21;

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

	/** Comme au tier 1, d'où il vient : il continue pendant qu'on lance un autre sort. */
	@Override
	public boolean combo() {
		return true;
	}

	private static final class State {
		double startY;
		Vec3 target;
		int diveTicks;
		boolean landed;
		MagicCircle drain;
		MagicCircle landing;
	}

	@Override
	public void onPress(SpellContext ctx) {
		State s = new State();
		s.startY = ctx.caster().getY();
		s.drain = ctx.fx().groundCircle(ctx.caster().position().add(0, 0.08, 0), DRAIN_RADIUS, ctx.color());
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
					// La force de l'herbe monte vers le lanceur.
					BlockDebris d = ctx.fx().debrisTo(Blocks.MOSS_BLOCK.defaultBlockState(), Vec3.atCenterOf(p).add(0, 0.6, 0),
						caster.position().add(0, 0.8, 0), 12, 0.35F);
					if (d != null) {
						d.shrink().swirl(120F);
					}
					level.sendParticles(SoftParticles.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 2, 0.3, 0.1, 0.3, 0);
				}
			}
			// S'élever.
			double targetY = s.startY + MAX_RISE * ctx.charge();
			if (s.drain != null) {
				s.drain.setCharge(ctx.charge());
			}
			double vy = Math.max(-0.2, Math.min(0.9, (targetY - caster.getY()) * 0.15));
			setMotion(caster, new Vec3(caster.getDeltaMovement().x * 0.5, vy, caster.getDeltaMovement().z * 0.5));
			level.sendParticles(SoftParticles.CLOUD, caster.getX(), caster.getY() - 0.2, caster.getZ(), 2, 0.3, 0, 0.3, 0.01);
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
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 1F), caster.getX(), caster.getY(), caster.getZ(), 3, 0.2, 0.2, 0.2, 0);
		level.sendParticles(SoftParticles.HAPPY_VILLAGER, caster.getX(), caster.getY() + 1, caster.getZ(), 4, 0.3, 0.3, 0.3, 0);
	}

	@Override
	public void onRelease(SpellContext ctx) {
		State s = ctx.state();
		s.target = ctx.aimHit(STATS.range()).getLocation();
		ctx.keepAlive();
		if (s.drain != null) {
			s.drain.close(12);
		}
		s.landing = ctx.fx().groundCircle(s.target.add(0, 0.1, 0), (float) CRATER_RADIUS, ctx.color());
		if (s.landing != null) {
			s.landing.setCharge(1F);
		}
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

		if (s.landing != null) {
			s.landing.flash().close(8);
		}
		MagicCircle wave = ctx.fx().groundCircle(at.add(0, 0.15, 0), 1F, ctx.color());
		if (wave != null) {
			wave.setRadius((float) (CRATER_RADIUS * 3)).setSpin(10F).close(14);
		}
		shockwave(ctx, at);
		ScreenFx.shake(level, at, 30, 1.6F, 12);
		ScreenFx.flash(level, at, 12, 0.3F, ctx.color());
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), at.x, at.y + 0.3, at.z, 0, CRATER_RADIUS * 3, 0, 0, 1);
		level.sendParticles(SoftParticles.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.PETAL, ctx.color(), 1.2F), at.x, at.y + 1, at.z, 60, CRATER_RADIUS * 0.5, 1, CRATER_RADIUS * 0.5, 0.2);
		SpellFx.sound(level, at, "entity.generic.explode", 2.0F, 0.7F);

		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(CRATER_RADIUS + 1),
				e -> ctx.canAffect(e))) {
			double dist = e.position().distanceTo(at);
			if (dist <= CRATER_RADIUS + 1) {
				ctx.damage(e, DAMAGE);
				SpellFx.push(e, e.position().subtract(at).add(0, 0.8, 0).normalize().scale(2.0));
			}
		}
		BlockPos center = BlockPos.containing(at).below();
		int r = (int) CRATER_RADIUS;
		int ejecta = 0;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, 0, r))) {
			if (Vec3.atCenterOf(pos).distanceTo(Vec3.atCenterOf(center)) <= CRATER_RADIUS && !level.getBlockState(pos).isAir()) {
				BlockPos p = pos.immutable();
				BlockState state = level.getBlockState(p);
				if (ctx.edits().destroy(p) && ejecta < 16 && level.getRandom().nextInt(3) == 0 && state.getFluidState().isEmpty()) {
					Vec3 out = Vec3.atCenterOf(p).subtract(at).multiply(1, 0, 1);
					Vec3 dir = out.lengthSqr() < 1.0E-4 ? Vec3.ZERO : out.normalize().scale(0.3);
					ctx.fx().debrisThrown(state, Vec3.atCenterOf(p), dir.add(0, 0.6 + level.getRandom().nextDouble() * 0.4, 0), 45, 0.5F);
					ejecta++;
				}
			}
		}
	}

	/** Les blocs de surface autour du cratère sautent (image), en anneau. */
	private static void shockwave(SpellContext ctx, Vec3 at) {
		ServerLevel level = ctx.level();
		int count = 14;
		for (int i = 0; i < count; i++) {
			double a = Math.PI * 2 * i / count;
			double r = CRATER_RADIUS + 1.5 + level.getRandom().nextDouble() * 1.5;
			int x = (int) Math.floor(at.x + Math.cos(a) * r);
			int z = (int) Math.floor(at.z + Math.sin(a) * r);
			BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
			BlockState state = level.getBlockState(top);
			if (!state.isAir() && state.getFluidState().isEmpty()) {
				ctx.fx().debrisThrown(state, Vec3.atCenterOf(top).add(0, 0.6, 0), new Vec3(Math.cos(a) * 0.08, 0.42, Math.sin(a) * 0.08), 20, 0.9F);
			}
		}
	}

	private static void setMotion(ServerPlayer player, Vec3 motion) {
		player.setDeltaMovement(motion);
		player.connection.send(new ClientboundSetEntityMotionPacket(player));
	}
}
