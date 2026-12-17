package com.tsukanix.arcanum.fx;

import com.tsukanix.arcanum.particle.ArcanumParticles;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.phys.Vec3;

/**
 * Éclairs (vague 6) : pour les vortex (Cyclone, Gueule du vide) et tout sort qui en veut.
 * <ul>
 * <li>{@link #arc} : arc électrique en zigzag, à la couleur voulue. <b>Un seul paquet réseau</b> par arc :
 * le client trace lui-même le zigzag et sa branche (particule {@code arcanum:arc}).</li>
 * <li>{@link #strike} : gros éclair vanilla venu du ciel, avec tonnerre, <b>purement visuel</b> (ni feu ni dégâts) :
 * les dégâts restent au sort, par {@code ctx.damage} (et donc {@code ctx.canAffect}).</li>
 * </ul>
 */
public final class Lightning {
	private Lightning() {
	}

	/** Arc de {@code from} à {@code to}. {@code thickness} : 1 = normal, 2 = gros arc. */
	public static void arc(ServerLevel level, Vec3 from, Vec3 to, int color, float thickness) {
		Vec3 v = to.subtract(from);
		// count = 0 : (dx, dy, dz) × vitesse arrive tel quel côté client = le vecteur jusqu'à la fin de l'arc.
		level.sendParticles(ArcanumParticles.of(ArcanumParticles.ARC, color, thickness), from.x, from.y, from.z, 0, v.x, v.y, v.z, 1.0);
	}

	/** Éclair du ciel, visuel seulement, au point {@code at}. */
	public static void strike(ServerLevel level, Vec3 at) {
		LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt == null) {
			return;
		}
		bolt.setVisualOnly(true);
		bolt.setPos(at.x, at.y, at.z);
		level.addFreshEntity(bolt);
	}
}
