package com.tsukanix.arcanum.spell.impl;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Outils communs aux sorts de l'équipe J (vague 1).
 * Provisoire : la vérification des blocs sera remplacée par SpellWorldEdits (docs/DESIGN-SORTS.md §5).
 */
final class SpellHelper {
	private SpellHelper() {
	}

	/** Point visé : premier bloc touché par le regard, ou le point à {@code range} blocs. */
	static Vec3 aimPoint(ServerPlayer caster, double range) {
		Vec3 from = caster.getEyePosition();
		Vec3 to = from.add(caster.getLookAngle().scale(range));
		BlockHitResult hit = caster.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
		return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
	}

	/** Bloc visé (null si rien à portée). */
	static BlockHitResult aimBlock(ServerPlayer caster, double range, ClipContext.Fluid fluid) {
		Vec3 from = caster.getEyePosition();
		Vec3 to = from.add(caster.getLookAngle().scale(range));
		BlockHitResult hit = caster.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, fluid, caster));
		return hit.getType() == HitResult.Type.MISS ? null : hit;
	}

	/** Première entité vivante (autre que le lanceur) sur le segment from → to. */
	static LivingEntity firstEntityOnLine(ServerLevel level, ServerPlayer caster, Vec3 from, Vec3 to) {
		AABB box = new AABB(from, to).inflate(1.0);
		LivingEntity best = null;
		double bestDist = Double.MAX_VALUE;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != caster && e.isAlive())) {
			var clip = e.getBoundingBox().inflate(0.3).clip(from, to);
			if (clip.isPresent()) {
				double d = from.distanceToSqr(clip.get());
				if (d < bestDist) {
					bestDist = d;
					best = e;
				}
			}
		}
		return best;
	}

	/** Entités vivantes (sauf le lanceur) dans un cône partant des yeux du lanceur. */
	static List<LivingEntity> entitiesInCone(ServerLevel level, ServerPlayer caster, double range, double halfAngleDeg) {
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle().normalize();
		double cos = Math.cos(Math.toRadians(halfAngleDeg));
		return level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range), e -> {
			if (e == caster || !e.isAlive()) {
				return false;
			}
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double dist = to.length();
			return dist <= range && dist > 1.0E-4 && to.normalize().dot(look) >= cos;
		});
	}

	/** Le point (centre d'un bloc) est-il dans le cône ? */
	static boolean inCone(ServerPlayer caster, BlockPos pos, double range, double halfAngleDeg) {
		Vec3 eye = caster.getEyePosition();
		Vec3 to = Vec3.atCenterOf(pos).subtract(eye);
		double dist = to.length();
		return dist <= range && dist > 1.0E-4
			&& to.normalize().dot(caster.getLookAngle().normalize()) >= Math.cos(Math.toRadians(halfAngleDeg));
	}

	/** Le lanceur a-t-il le droit de modifier ce bloc ? (protection du spawn, mode aventure…) */
	static boolean canEdit(ServerLevel level, ServerPlayer caster, BlockPos pos) {
		return caster.mayBuild() && caster.mayInteract(level, pos) && level.getWorldBorder().isWithinBounds(pos);
	}

	/** Change un bloc si le lanceur en a le droit. Retourne true si c'est fait. */
	static boolean setBlock(ServerLevel level, ServerPlayer caster, BlockPos pos, BlockState state) {
		if (!canEdit(level, caster, pos) || level.getBlockEntity(pos) != null) {
			return false;
		}
		return level.setBlockAndUpdate(pos, state);
	}

	/** Pousse une entité ; marque le changement pour que les joueurs soient bien poussés côté client. */
	static void push(LivingEntity e, Vec3 force) {
		e.push(force.x, force.y, force.z);
		e.hurtMarked = true;
	}
}
