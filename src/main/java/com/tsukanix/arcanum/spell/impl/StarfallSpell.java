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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Chute d'étoile (docs/DESIGN-SORTS.md §7.2, n° 5) — PRIMED. Inspiré de « Explosion ».
 * Maintenir 2 s : un anneau doré se resserre 20 blocs au-dessus du point visé (qu'on peut déplacer).
 * À la fin : explosion, dégâts décroissants, cratère sans objets.
 */
public class StarfallSpell extends Spell {
	private static final SpellStats STATS = SpellStats.primed(35, 40, 100, 48);
	static final double RADIUS = 4;
	static final double CRATER_DEPTH = 3;
	static final float CENTER_DAMAGE = 16;
	static final double RING_HEIGHT = 20;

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
		ctx.setState(ctx.aimHit(STATS.range()).getLocation());
		SpellFx.sound(ctx.level(), ctx.caster().position(), "block.beacon.activate", 1.0F, 1.4F);
	}

	@Override
	public void onTick(SpellContext ctx) {
		if (!ctx.isHeld()) {
			return;
		}
		Vec3 target = ctx.aimHit(STATS.range()).getLocation();
		ctx.setState(target);
		ServerLevel level = ctx.level();
		double ringRadius = SpellFx.lerp(ctx.charge(), RADIUS * 1.5, 0.5);
		int points = 24;
		for (int i = 0; i < points; i++) {
			double a = (Math.PI * 2 * i / points) + ctx.heldTicks() * 0.15;
			level.sendParticles(ParticleTypes.END_ROD, target.x + Math.cos(a) * ringRadius, target.y + RING_HEIGHT,
				target.z + Math.sin(a) * ringRadius, 1, 0, 0, 0, 0);
		}
		// Repère au sol pour voir où ça va tomber.
		level.sendParticles(ParticleTypes.WAX_ON, target.x, target.y + 0.2, target.z, 3, RADIUS * 0.4, 0, RADIUS * 0.4, 0);
	}

	@Override
	public void onRelease(SpellContext ctx) {
		Vec3 at = ctx.state();
		if (at == null) {
			return;
		}
		ServerLevel level = ctx.level();
		ServerPlayer caster = ctx.caster();

		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 80, RADIUS * 0.5, 1.5, RADIUS * 0.5, 0.25);
		for (double y = 0; y < RING_HEIGHT; y += 0.7) {
			level.sendParticles(ParticleTypes.FIREWORK, at.x, at.y + y, at.z, 1, 0.1, 0, 0.1, 0);
		}
		SpellFx.sound(level, at, "entity.generic.explode", 2.0F, 0.8F);
		SpellFx.sound(level, at, "entity.lightning_bolt.thunder", 1.5F, 1.2F);

		var source = level.damageSources().indirectMagic(caster, caster);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(RADIUS),
				e -> e != caster && e.isAlive())) {
			double dist = e.position().distanceTo(at);
			if (dist > RADIUS) {
				continue;
			}
			float falloff = (float) (1.0 - dist / RADIUS);
			e.hurtServer(level, source, CENTER_DAMAGE * Math.max(0.25F, falloff));
			Vec3 away = e.position().subtract(at).add(0, 0.5, 0).normalize();
			SpellFx.push(e, away.scale(0.6 + falloff));
		}

		// Cratère : demi-ellipsoïde aplati (rayon 4, profondeur 3), plus le dégagement au-dessus.
		BlockPos center = BlockPos.containing(at);
		int r = (int) Math.ceil(RADIUS);
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -(int) CRATER_DEPTH, -r), center.offset(r, 2, r))) {
			double dx = pos.getX() - center.getX();
			double dy = pos.getY() - center.getY();
			double dz = pos.getZ() - center.getZ();
			double vertical = dy < 0 ? CRATER_DEPTH : 2.5;
			if ((dx * dx + dz * dz) / (RADIUS * RADIUS) + (dy * dy) / (vertical * vertical) <= 1.0) {
				BlockPos p = pos.immutable();
				if (!level.getBlockState(p).isAir()) {
					ctx.edits().destroy(p);
				}
			}
		}
	}
}
