package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.Arcanum;
import com.tsukanix.arcanum.fx.ScreenFx;
import com.tsukanix.arcanum.particle.ArcanumParticles;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.spell.CastMode;
import com.tsukanix.arcanum.spell.Spell;
import com.tsukanix.arcanum.spell.SpellContext;
import com.tsukanix.arcanum.spell.SpellStats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Chute d'étoile (docs/DESIGN-SORTS.md §7.2, n° 5) — PRIMED. Inspiré de « Explosion ».
 * Maintenir 2 s : un anneau doré se resserre 20 blocs au-dessus du point visé (qu'on peut déplacer).
 * À la fin : explosion, dégâts décroissants, cratère sans objets.
 *
 * <p>Mise en scène (#37) : un grand cercle doré dans le ciel se resserre et accélère, un cercle cible au sol ;
 * à l'impact, onde de choc circulaire et éjecta (les blocs du cratère volent en débris visuels).
 */
public class StarfallSpell extends Spell {
	private static final SpellStats STATS = SpellStats.primed(35, 40, 100, 48);
	static final double RADIUS = 5;
	static final double CRATER_DEPTH = 4;
	static final float CENTER_DAMAGE = 16;
	static final double RING_HEIGHT = 20;
	static final int MAX_EJECTA = 24;

	private static final class Fall {
		Vec3 target;
		MagicCircle sky;
		MagicCircle mark;
	}

	public StarfallSpell() {
		super(Arcanum.id("starfall"));
	}

	@Override
	public CastMode mode() {
		return CastMode.PRIMED;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	@Override
	public void onPress(SpellContext ctx) {
		Fall fall = new Fall();
		fall.target = ctx.aimHit(STATS.range()).getLocation();
		fall.sky = ctx.fx().groundCircle(fall.target.add(0, RING_HEIGHT, 0), (float) (RADIUS * 1.8), ctx.color());
		fall.mark = ctx.fx().groundCircle(fall.target.add(0, 0.08, 0), (float) RADIUS, ctx.color());
		ctx.setState(fall);
		SpellFx.sound(ctx.level(), ctx.caster().position(), "block.beacon.activate", 1.0F, 1.4F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		if (!ctx.isHeld()) {
			return;
		}
		Fall fall = ctx.state();
		Vec3 target = ctx.aimHit(STATS.range()).getLocation();
		fall.target = target;
		ServerLevel level = ctx.level();
		double ringRadius = SpellFx.lerp(ctx.charge(), RADIUS * 1.5, 0.5);
		if (fall.sky != null) {
			// Le cercle du ciel se resserre et tourne de plus en plus vite : l'étoile arrive.
			fall.sky.moveTo(target.add(0, RING_HEIGHT, 0)).setCharge(ctx.charge())
				.setRadius((float) SpellFx.lerp(ctx.charge(), RADIUS * 1.8, 1.2));
		}
		if (fall.mark != null) {
			fall.mark.moveTo(target.add(0, 0.08, 0)).setCharge(ctx.charge());
		}
		int points = 12;
		for (int i = 0; i < points; i++) {
			double a = (Math.PI * 2 * i / points) + ctx.heldTicks() * 0.15;
			level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 1.2F), target.x + Math.cos(a) * ringRadius, target.y + RING_HEIGHT,
				target.z + Math.sin(a) * ringRadius, 1, 0, 0, 0, 0);
		}
		// Repère au sol pour voir où ça va tomber.
		level.sendParticles(SoftParticles.WAX_ON, target.x, target.y + 0.2, target.z, 3, RADIUS * 0.4, 0, RADIUS * 0.4, 0);
	}

	@Override
	public void onRelease(SpellContext ctx) {
		Fall fall = ctx.state();
		if (fall == null) {
			return;
		}
		Vec3 at = fall.target;
		if (fall.sky != null) {
			fall.sky.flash().close(6);
		}
		if (fall.mark != null) {
			fall.mark.flash().close(16);
		}
		// Onde de choc : un cercle qui s'ouvre d'un coup au ras du sol.
		MagicCircle wave = ctx.fx().groundCircle(at.add(0, 0.15, 0), 1F, ctx.color());
		if (wave != null) {
			wave.setRadius((float) (RADIUS * 2.6)).setSpin(9F).close(14);
		}
		ScreenFx.shake(ctx.level(), at, 40, 2.0F, 14);
		ScreenFx.flash(ctx.level(), at, 30, 0.7F, 0xFFF4D0);
		ctx.level().sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), at.x, at.y + 0.3, at.z, 0, RADIUS * 3, 0, 0, 1);
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();

		level.sendParticles(SoftParticles.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.STAR_SPARK, ctx.color(), 1.4F), at.x, at.y + 1, at.z, 80, RADIUS * 0.5, 1.5, RADIUS * 0.5, 0.25);
		for (double y = 0; y < RING_HEIGHT; y += 0.7) {
			level.sendParticles(SoftParticles.FIREWORK, at.x, at.y + y, at.z, 1, 0.1, 0, 0.1, 0);
		}
		SpellFx.sound(level, at, "entity.generic.explode", 2.0F, 0.8F);
		SpellFx.sound(level, at, "entity.lightning_bolt.thunder", 1.5F, 1.2F);

		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(RADIUS),
				e -> ctx.canAffect(e))) {
			double dist = e.position().distanceTo(at);
			if (dist > RADIUS) {
				continue;
			}
			float falloff = (float) (1.0 - dist / RADIUS);
			ctx.damage(e, CENTER_DAMAGE * Math.max(0.25F, falloff));
			Vec3 away = e.position().subtract(at).add(0, 0.5, 0).normalize();
			SpellFx.push(e, away.scale(0.6 + falloff));
		}

		// Cratère : demi-ellipsoïde aplati ({@link #CRATER_DEPTH} de profondeur), plus le dégagement au-dessus.
		BlockPos center = BlockPos.containing(at);
		int r = (int) Math.ceil(RADIUS);
		int ejecta = 0;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -(int) CRATER_DEPTH, -r), center.offset(r, 2, r))) {
			double dx = pos.getX() - center.getX();
			double dy = pos.getY() - center.getY();
			double dz = pos.getZ() - center.getZ();
			double vertical = dy < 0 ? CRATER_DEPTH : 2.5;
			if ((dx * dx + dz * dz) / (RADIUS * RADIUS) + (dy * dy) / (vertical * vertical) <= 1.0) {
				BlockPos p = pos.immutable();
				BlockState state = level.getBlockState(p);
				if (!state.isAir() && ctx.edits().destroy(p) && ejecta < MAX_EJECTA && state.getFluidState().isEmpty()
						&& level.getRandom().nextInt(3) == 0) {
					// Éjecta : le bloc arraché part en l'air (purement visuel).
					Vec3 out = new Vec3(dx, 0, dz).normalize().scale(0.25 + level.getRandom().nextDouble() * 0.35);
					ctx.fx().debrisThrown(state, Vec3.atCenterOf(p), out.add(0, 0.55 + level.getRandom().nextDouble() * 0.45, 0),
						50, 0.45F + level.getRandom().nextFloat() * 0.4F);
					ejecta++;
				}
			}
		}
	}
}
