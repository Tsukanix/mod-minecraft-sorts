package com.tsukanix.arcanum.client.weapon;

import org.joml.Quaternionf;

import net.minecraft.util.Mth;

/**
 * Où est l'arme à un instant, vu par celui qui la tient (main droite). Les angles sont en degrés.
 *
 * @param x la main, vers la droite, depuis sa place de repos (blocs)
 * @param y la main, vers le haut
 * @param z la main, vers soi (négatif : bras tendu devant)
 * @param yaw où pointe l'arme : 0 devant, 90 à droite, -90 à gauche
 * @param pitch où pointe l'arme : 0 à plat, 90 vers le ciel, -90 vers le sol
 * @param roll où va son tranchant : 0 vers le bas, 90 vers la gauche, -90 vers la droite, 180 vers le haut
 * @param turn le corps entier tourne sur lui-même, vers la gauche
 */
record Pose(float x, float y, float z, float yaw, float pitch, float roll, float turn) {
	Pose(double x, double y, double z, double yaw, double pitch, double roll) {
		this((float) x, (float) y, (float) z, (float) yaw, (float) pitch, (float) roll, 0);
	}

	Pose turned(float degrees) {
		return new Pose(x, y, z, yaw, pitch, roll, degrees);
	}

	static Pose lerp(float t, Pose a, Pose b) {
		return new Pose(Mth.lerp(t, a.x, b.x), Mth.lerp(t, a.y, b.y), Mth.lerp(t, a.z, b.z), Mth.lerp(t, a.yaw, b.yaw), Mth.lerp(t, a.pitch, b.pitch), Mth.lerp(t, a.roll, b.roll),
			Mth.lerp(t, a.turn, b.turn));
	}

	/** L'orientation de l'arme dans la vue ; {@code side} vaut 1 pour la main droite, -1 pour la gauche (tout est en miroir). */
	Quaternionf facing(int side) {
		return new Quaternionf().rotateY(-side * yaw * Mth.DEG_TO_RAD).rotateX(pitch * Mth.DEG_TO_RAD).rotateZ(-side * roll * Mth.DEG_TO_RAD);
	}
}
