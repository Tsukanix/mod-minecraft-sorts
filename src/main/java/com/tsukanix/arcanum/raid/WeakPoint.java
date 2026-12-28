package com.tsukanix.arcanum.raid;

import java.util.List;
import java.util.Map;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Un point faible : un cristal rose posé sur le corps d'un gardien. Le client le dessine sur l'os {@code bone}, le serveur vérifie
 * qu'on l'a visé ({@link RaidCreature#hurtServer}). Une arme y gagne plus qu'un sort, et trois coups d'arme y coupent une attaque.
 *
 * <p>Les mesures sont celles des modèles ({@code tools/raid/atelier.py}), debout et au repos : 16 par bloc, le sol à y = 24, l'avant vers -z,
 * la droite de la créature vers -x.
 *
 * @param size côté du cristal
 * @param around se touche de tous les côtés ; sinon, seulement du côté où il dépasse du corps
 */
public record WeakPoint(String bone, float x, float y, float z, float size, boolean around) {
	/** Ce que voit le joueur : rien, un cristal rose, ou un cristal doré qui clignote (l'attaque en cours se coupe). */
	public static final int HIDDEN = 0;
	public static final int SHOWN = 1;
	public static final int CUT = 2;

	/** Dégâts d'un coup d'arme, puis d'un sort, qui touche un point faible. */
	public static final float WEAPON = 1.6F;
	public static final float SPELL = 1.15F;
	/** Marge autour du cristal : le corps bouge pendant ses gestes. En blocs. */
	private static final double MARGIN = 0.3;
	private static final float FLOOR = 24;
	private static final float UNIT = 16;

	private static final Map<String, List<WeakPoint>> ALL = Map.ofEntries(
		Map.entry("champion", List.of(front("body", 5, -4, 5))),
		Map.entry("siegewright", List.of(new WeakPoint("body", 0, 4, 5, 6, false))), // dans le dos, comme la faille de son armure
		Map.entry("living_anvil", List.of(front("tilt", 11, -8, 6))),
		Map.entry("magma_smith", List.of(front("body", 5, -5, 6))),
		Map.entry("rootheart", List.of(front("root", 5, -7, 7))),
		Map.entry("cantor", List.of(front("body", 15, -4, 6))),
		Map.entry("storm_nest", List.of(front("beat", 13, -7, 6), new WeakPoint("beat", 0, 13, 7, 6, false), new WeakPoint("beat", -7, 13, 0, 6, false), new WeakPoint("beat", 7, 13, 0, 6, false))),
		Map.entry("leviathan", List.of(front("root", 12, -42, 8))),
		Map.entry("corvin", List.of(front("root", 9, -2, 5))),
		Map.entry("gravedigger", List.of(front("body", 5, -4, 5))),
		Map.entry("tombless_king", List.of(front("body", 6, -4, 5))),
		Map.entry("sand_beast", List.of(front("body", 5, -7, 6))),
		Map.entry("thousand_eyed", List.of(front("root", 1, -7, 6))),
		Map.entry("jailer", List.of(front("body", 5, -6, 6))),
		Map.entry("chained_titan", List.of(front("root", 15, -6, 8))),
		Map.entry("titan_hand", List.of(new WeakPoint("root", 0, 13, 3, 8, true))),
		Map.entry("index_swarm", List.of(front("root", 4, -9, 6))),
		Map.entry("archivist", List.of(front("body", 5, -5, 5))),
		Map.entry("ashen_general", List.of(front("body", 5, -4, 5))),
		Map.entry("ash_lieutenant", List.of(front("body", 5, -4, 5))));

	private static WeakPoint front(String bone, float y, float z, float size) {
		return new WeakPoint(bone, 0, y, z, size, false);
	}

	/** Les points faibles de ce modèle ; vide s'il n'en a pas. */
	public static List<WeakPoint> of(String model) {
		return ALL.getOrDefault(model, List.of());
	}

	/** Tous les modèles qui en ont (tests, laboratoire). */
	public static java.util.Set<String> models() {
		return ALL.keySet();
	}

	/** Son milieu dans le monde, pour un corps à cet endroit, tourné ainsi, à cette taille. */
	public Vec3 at(Vec3 feet, float yaw, float scale) {
		return feet.add(turned(yaw).scale(scale / UNIT)).add(0, (FLOOR - y) / UNIT * scale, 0);
	}

	/** Cette ligne, tirée d'un joueur ou d'une flèche, touche-t-elle le cristal par son bon côté ? */
	boolean hit(Vec3 feet, float yaw, float scale, Vec3 from, Vec3 to) {
		Vec3 middle = at(feet, yaw, scale);
		if (!around && from.subtract(middle).dot(turned(yaw)) <= 0) {
			return false; // le corps est entre les deux
		}
		AABB box = AABB.ofSize(middle, 0, 0, 0).inflate(size / 2 / UNIT * scale + MARGIN);
		return box.contains(from) || box.clip(from, to).isPresent();
	}

	private Vec3 turned(float yaw) {
		Vec3 ahead = Vec3.directionFromRotation(0, yaw);
		return ahead.scale(-z).add(new Vec3(-ahead.z, 0, ahead.x).scale(-x));
	}
}
