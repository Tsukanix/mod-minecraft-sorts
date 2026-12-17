package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import java.util.ArrayList;
import java.util.List;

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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Orbe abyssal (docs/DESIGN-SORTS.md §7.2, n° 8) — STEER. Inspiré de « Blue ».
 * Un orbe suit le regard à 8 blocs, absorbe les blocs tendres et attire les entités ;
 * au relâchement, il explose d'autant plus fort qu'il a absorbé de blocs.
 *
 * <p>Mise en scène (#37) : un cercle tourne autour de l'orbe face au lanceur ; les blocs absorbés restent visibles
 * en orbite (anneau de débris qui grossit), et l'explosion les projette dans toutes les directions.
 */
public class AbyssOrbSpell extends Spell {
	private static final SpellStats STATS = SpellStats.channel(15, 0.5F, 200, 200, 8);
	static final double MAX_SPEED = 0.6;
	static final double ABSORB_RADIUS = 2.5;
	static final float MAX_HARDNESS = 3;
	static final int MAX_BLOCKS = 400;
	static final int BLOCKS_PER_TICK = 12;
	static final double PULL_RADIUS = 6;
	static final int MAX_ORBITING = 18;

	public AbyssOrbSpell() {
		super(Arcanum.id("abyss_orb"));
	}

	@Override
	public CastMode mode() {
		return CastMode.STEER;
	}

	@Override
	public SpellStats stats() {
		return STATS;
	}

	private static final class Orb {
		Vec3 pos;
		int absorbed;
		boolean exploded;
		MagicCircle ring;
		final List<BlockDebris> orbiting = new ArrayList<>();
	}

	@Override
	public void onPress(SpellContext ctx) {
		Orb orb = new Orb();
		orb.pos = target(ctx.caster());
		orb.ring = ctx.fx().circle(orb.pos, ctx.caster().getLookAngle(), 0.9F, ctx.color());
		if (orb.ring != null) {
			orb.ring.setSpin(6F);
		}
		ctx.setState(orb);
	}

	@Override
	public void onTick(SpellContext ctx) {
		Orb orb = ctx.state();
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();

		Vec3 to = target(caster).subtract(orb.pos);
		if (to.length() > MAX_SPEED) {
			to = to.normalize().scale(MAX_SPEED);
		}
		orb.pos = orb.pos.add(to);
		Vec3 c = orb.pos;
		double size = 0.4 + Math.min(1.5, orb.absorbed / 150.0);
		if (orb.ring != null) {
			orb.ring.moveTo(c).setRadius((float) (size + 0.6)).setCharge(Math.min(1F, orb.absorbed / (float) MAX_BLOCKS));
		}
		for (int i = 0; i < orb.orbiting.size(); i++) {
			// Anneau de débris incliné qui s'élargit avec la taille de l'orbe.
			orb.orbiting.get(i).setCenter(c).setOrbit(size + 0.9 + (i % 3) * 0.35, ((i % 5) - 2) * 0.22 * size);
		}

		level.sendParticles(ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 1.2F), c.x, c.y, c.z, 8, size * 0.4, size * 0.4, size * 0.4, 0.0);
		level.sendParticles(SoftParticles.GLOW, c.x, c.y, c.z, 3, size * 0.3, size * 0.3, size * 0.3, 0.0);
		if (ctx.activeTicks() % 40 == 1) {
			SpellFx.sound(level, c, "block.conduit.ambient", 1.0F, 0.7F);
		}

		// Absorption des blocs tendres.
		if (orb.absorbed < MAX_BLOCKS) {
			BlockPos center = BlockPos.containing(c);
			int r = (int) Math.ceil(ABSORB_RADIUS);
			int thisTick = 0;
			for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
				if (thisTick >= BLOCKS_PER_TICK || orb.absorbed >= MAX_BLOCKS) {
					break;
				}
				if (Vec3.atCenterOf(pos).distanceToSqr(c) > ABSORB_RADIUS * ABSORB_RADIUS || level.getBlockState(pos).isAir()
						|| !level.getBlockState(pos).getFluidState().isEmpty()) {
					continue;
				}
				BlockPos p = pos.immutable();
				BlockState state = level.getBlockState(p);
				if (ctx.edits().canEdit(p, MAX_HARDNESS) && ctx.edits().destroy(p)) {
					orb.absorbed++;
					thisTick++;
					absorbFx(ctx, orb, state, Vec3.atCenterOf(p));
					level.sendParticles(ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 0.8F), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 2, 0.2, 0.2, 0.2, 0.1);
				}
			}
		}

		// Attraction.
		for (Entity e : level.getEntities(caster, new AABB(c, c).inflate(PULL_RADIUS),
				e -> (e instanceof LivingEntity || e instanceof ItemEntity) && ctx.canAffect(e))) {
			Vec3 pull = c.subtract(e.position());
			double dist = pull.length();
			if (dist < PULL_RADIUS && dist > 0.5) {
				SpellFx.push(e, pull.normalize().scale(0.12 * (1 - dist / PULL_RADIUS) + 0.03));
			}
		}
	}

	@Override
	public void onEnd(SpellContext ctx, EndReason reason) {
		Orb orb = ctx.state();
		if (orb == null || orb.exploded || reason == EndReason.CANCELLED) {
			return;
		}
		orb.exploded = true;
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();
		Vec3 c = orb.pos;
		double radius = Math.min(10, 2 + orb.absorbed / 40.0);
		float damage = Math.min(24, 8 + orb.absorbed / 20F);

		// Les débris en orbite sont projetés par l'explosion, le cercle éclate.
		var random = level.getRandom();
		for (BlockDebris d : orb.orbiting) {
			Vec3 out = d.position().subtract(c);
			Vec3 dir = out.lengthSqr() < 1.0E-4 ? new Vec3(random.nextDouble() - 0.5, 1, random.nextDouble() - 0.5) : out;
			d.launch(dir.normalize().scale(0.6 + random.nextDouble() * 0.5).add(0, 0.35, 0), 45);
		}
		if (orb.ring != null) {
			orb.ring.setRadius((float) radius).flash().close(8);
		}
		level.sendParticles(SoftParticles.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		ScreenFx.shake(level, c, radius * 4, (float) Math.min(2.0, 0.6 + orb.absorbed / 150.0), 12);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.SHOCKWAVE, ctx.color(), 1F), c.x, c.y, c.z, 0, radius * 1.5, 0, 0, 1);
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.VOID_WISP, ctx.color(), 1.5F), c.x, c.y, c.z, 60, radius * 0.4, radius * 0.4, radius * 0.4, 0.2);
		SpellFx.sound(level, c, "entity.generic.explode", 2.0F, 0.6F);

		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius),
				e -> ctx.canAffect(e))) {
			double dist = e.position().distanceTo(c);
			if (dist <= radius) {
				float falloff = (float) (1 - dist / radius);
				ctx.damage(e, damage * Math.max(0.3F, falloff));
				SpellFx.push(e, e.position().subtract(c).add(0, 0.5, 0).normalize().scale(0.5 + falloff * 1.5));
			}
		}
	}

	/** Bloc absorbé : il rejoint l'anneau en orbite (les premiers), sinon il est aspiré et disparaît dans l'orbe. */
	private static void absorbFx(SpellContext ctx, Orb orb, BlockState state, Vec3 from) {
		if (orb.orbiting.size() < MAX_ORBITING) {
			BlockDebris d = ctx.fx().debrisOrbit(state, orb.pos, 1.2, 0, 10F + orb.orbiting.size() % 4 * 3F, 0.4F);
			if (d != null) {
				orb.orbiting.add(d);
			}
		} else if (orb.absorbed % 3 == 0) {
			BlockDebris d = ctx.fx().debrisTo(state, from, orb.pos, 8, 0.5F);
			if (d != null) {
				d.shrink();
			}
		}
	}

	private static Vec3 target(ServerPlayer caster) {
		return caster.getEyePosition().add(caster.getLookAngle().normalize().scale(STATS.range()));
	}
}
