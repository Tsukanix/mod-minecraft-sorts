package com.tsukanix.arcanum.spell.impl;

import com.tsukanix.arcanum.particle.SoftParticles;
import com.tsukanix.arcanum.fx.MagicCircle;
import com.tsukanix.arcanum.particle.ParticleShapes;
import com.tsukanix.arcanum.particle.SpellColors;
import com.tsukanix.arcanum.spell.Ramparts;
import com.tsukanix.arcanum.spell.SpellContext;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Mise en scène commune aux sorts de l'équipe J (#37) : ondes de choc, débris d'impact, particules visibles de loin.
 * Aucun bloc n'est modifié ici (les vrais changements passent par {@code ctx.edits()}). Un seul effet n'est pas visuel :
 * {@link #shockwave} abîme les murs levés à portée ({@link Ramparts#blast}).
 * Plafond de #29 : au plus 200 particules par envoi, et 320 pour une onde de choc entière.
 */
final class SpellStage {
	private SpellStage() {
	}

	/**
	 * Onde de choc au sol : un cercle magique du style du sort qui s'ouvre d'un coup jusqu'à {@code radius},
	 * plus deux anneaux de particules qui filent vers l'extérieur (poussière + couleur du sort) et un anneau de fumée.
	 */
	static void shockwave(SpellContext ctx, String style, Vec3 at, float radius, ParticleOptions accent) {
		ServerLevel level = ctx.level();
		Ramparts.blast(ctx, at, Math.min(radius, 6)); // un mur levé à portée encaisse
		MagicCircle wave = ctx.fx().circle(style, at.add(0, 0.12, 0), new Vec3(0, 1, 0), Math.max(1F, radius * 0.15F), ctx.color());
		if (wave != null) {
			wave.flash().setRadius(radius).setSpin(10F).close(12 + (int) Math.min(18, radius));
		}
		int points = (int) Math.min(160, 24 + radius * 10);
		double speed = Math.min(2.2, 0.25 + radius * 0.06);
		ParticleShapes.shockwave(level, SoftParticles.CLOUD, at.add(0, 0.2, 0), 0.6, points, speed);
		ParticleShapes.shockwave(level, accent, at.add(0, 0.5, 0), 0.4, points / 2, speed * 0.8);
		ParticleShapes.shockwave(level, SpellColors.dust(ctx.color(), 1.6F), at.add(0, 0.35, 0), 0.5, points / 2, speed * 0.9);
	}

	/** Anneau de particules qui grandit d'un tick à l'autre (onde lente, pour les gros impacts maintenus en vie). */
	static void expandingRing(ServerLevel level, ParticleOptions particle, Vec3 at, double radius, int points, double rise) {
		ParticleShapes.ring(level, particle, at, radius, Math.min(200, points), 0);
		if (rise > 0) {
			ParticleShapes.ring(level, particle, at.add(0, rise, 0), radius * 0.97, Math.min(120, points / 2), 0.1);
		}
	}

	/**
	 * Éjecta : quelques blocs de surface autour de {@code at} sont projetés en l'air (copies visuelles, le terrain ne change pas).
	 * Ne lit que des chunks chargés.
	 */
	static void debrisBurst(SpellContext ctx, Vec3 at, double radius, int count, double power) {
		ServerLevel level = ctx.level();
		var random = level.getRandom();
		BlockPos c = BlockPos.containing(at);
		int thrown = 0;
		for (int tries = 0; tries < count * 4 && thrown < count; tries++) {
			double a = random.nextDouble() * Math.PI * 2;
			double d = random.nextDouble() * radius;
			BlockPos column = c.offset((int) Math.round(Math.cos(a) * d), 0, (int) Math.round(Math.sin(a) * d));
			BlockPos surface = null;
			for (int dy = 2; dy >= -3; dy--) {
				BlockPos p = column.above(dy);
				if (!level.isLoaded(p)) {
					break;
				}
				BlockState s = level.getBlockState(p);
				if (!s.isAir() && s.getFluidState().isEmpty() && !s.getCollisionShape(level, p).isEmpty()) {
					surface = p;
					break;
				}
			}
			if (surface == null) {
				continue;
			}
			Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a)).scale(0.15 + random.nextDouble() * 0.25 * power);
			Vec3 vel = out.add(0, 0.45 + random.nextDouble() * 0.4 * power, 0);
			if (ctx.fx().debrisThrown(level.getBlockState(surface), Vec3.atCenterOf(surface).add(0, 0.6, 0), vel, 45,
					0.35F + random.nextFloat() * 0.35F) == null) {
				return; // plafond d'entités d'effet atteint
			}
			thrown++;
		}
	}

	/** Particules visibles de loin (jusqu'à 512 blocs) : réservé aux ultimes. */
	static void far(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double spread, double speed) {
		level.sendParticles(particle, true, true, at.x, at.y, at.z, Math.min(200, count), spread, spread, spread, speed);
	}

	static void far(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double dx, double dy, double dz, double speed) {
		level.sendParticles(particle, true, true, at.x, at.y, at.z, Math.min(200, count), dx, dy, dz, speed);
	}
}
