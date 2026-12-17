package com.tsukanix.arcanum.particle;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Formes de particules partagées par tous les sorts (étape 16 du plan, issue #11) :
 * anneau, arc de charge, traînée, sphère et dôme, spirale, cône, onde de choc, éclatement.
 *
 * <p>Tout est côté serveur : chaque point part vers les clients par {@link ServerLevel#sendParticles}.
 * Pour une particule à la couleur d'un sort : {@code SpellColors.dust("ember", 1.0F)}.
 *
 * <p>Pour éviter le lag, chaque appel envoie au plus {@link #MAX_POINTS} points.
 * Un anneau de 24 à 48 points par tick suffit en général.
 */
public final class ParticleShapes {
	/** Nombre maximal de points envoyés par un seul appel. */
	public static final int MAX_POINTS = 512;

	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final double GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));

	private ParticleShapes() {
	}

	// --- Points de base -------------------------------------------------------------------------

	/** Une particule immobile en {@code at}. */
	public static void point(ServerLevel level, ParticleOptions particle, Vec3 at) {
		level.sendParticles(particle, at.x, at.y, at.z, 1, 0, 0, 0, 0);
	}

	/** Une particule en {@code at} qui part dans la direction {@code dir} à la vitesse {@code speed}. */
	public static void moving(ServerLevel level, ParticleOptions particle, Vec3 at, Vec3 dir, double speed) {
		level.sendParticles(particle, at.x, at.y, at.z, 0, dir.x, dir.y, dir.z, speed);
	}

	// --- Cercles --------------------------------------------------------------------------------

	/**
	 * Anneau horizontal. {@code phase} (en radians) fait tourner l'anneau : passer par exemple
	 * {@code ticks * 0.15} pour qu'il tourne sur lui-même.
	 */
	public static void ring(ServerLevel level, ParticleOptions particle, Vec3 center, double radius, int points,
			double phase) {
		arc(level, particle, center, UP, radius, points, phase, 1.0);
	}

	/** Cercle dans le plan perpendiculaire à {@code normal} (ex. le regard du lanceur pour un cercle face à lui). */
	public static void circle(ServerLevel level, ParticleOptions particle, Vec3 center, Vec3 normal, double radius,
			int points, double phase) {
		arc(level, particle, center, normal, radius, points, phase, 1.0);
	}

	/**
	 * Portion de cercle : {@code fraction} de 0 à 1 (1 = cercle complet). Sert de jauge de charge visible
	 * par les autres joueurs : {@code arc(level, dust, tip, look, 0.6, 32, 0, ctx.charge())}.
	 */
	public static void arc(ServerLevel level, ParticleOptions particle, Vec3 center, Vec3 normal, double radius,
			int points, double phase, double fraction) {
		double f = clamp01(fraction);
		int n = clampPoints((int) Math.ceil(points * f));
		if (f <= 0) {
			return;
		}
		Vec3[] b = basis(normal);
		double step = (Math.PI * 2 * f) / n;
		for (int i = 0; i < n; i++) {
			double a = phase + step * i;
			point(level, particle, onCircle(center, b, radius, a));
		}
	}

	// --- Lignes ---------------------------------------------------------------------------------

	/** Ligne droite de {@code from} à {@code to}, un point tous les {@code spacing} blocs. */
	public static void line(ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to, double spacing) {
		trail(level, particle, from, to, spacing, 0);
	}

	/**
	 * Traînée de {@code from} à {@code to} (ex. position du projectile au tick précédent → maintenant),
	 * avec un léger écart aléatoire {@code jitter} (en blocs) autour de la ligne.
	 */
	public static void trail(ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to, double spacing,
			double jitter) {
		Vec3 d = to.subtract(from);
		double length = d.length();
		int n = clampPoints((int) Math.ceil(length / Math.max(0.05, spacing)) + 1);
		var random = level.getRandom();
		for (int i = 0; i < n; i++) {
			double t = n == 1 ? 0 : (double) i / (n - 1);
			Vec3 p = from.add(d.scale(t));
			if (jitter > 0) {
				p = p.add((random.nextDouble() - 0.5) * jitter, (random.nextDouble() - 0.5) * jitter,
					(random.nextDouble() - 0.5) * jitter);
			}
			point(level, particle, p);
		}
	}

	// --- Volumes --------------------------------------------------------------------------------

	/** Sphère creuse, points répartis régulièrement (spirale de Fibonacci). */
	public static void sphere(ServerLevel level, ParticleOptions particle, Vec3 center, double radius, int points) {
		shell(level, particle, center, radius, points, false);
	}

	/** Dôme : moitié haute d'une sphère, posée sur {@code center} (ex. un domaine autour du lanceur). */
	public static void dome(ServerLevel level, ParticleOptions particle, Vec3 center, double radius, int points) {
		shell(level, particle, center, radius, points, true);
	}

	/**
	 * Spirale verticale qui monte de {@code base} sur {@code height} blocs en {@code turns} tours
	 * (ex. tornade, aspiration, montée en puissance).
	 */
	public static void spiral(ServerLevel level, ParticleOptions particle, Vec3 base, double radius, double height,
			double turns, int points, double phase) {
		int n = clampPoints(points);
		for (int i = 0; i < n; i++) {
			double t = n == 1 ? 0 : (double) i / (n - 1);
			double a = phase + t * turns * Math.PI * 2;
			point(level, particle, base.add(Math.cos(a) * radius, t * height, Math.sin(a) * radius));
		}
	}

	/**
	 * Cône : sommet en {@code apex}, axe {@code direction}, longueur {@code range}, demi-angle en degrés.
	 * Les particules filent dans la direction de l'axe à la vitesse {@code speed} (0 = immobiles).
	 */
	public static void cone(ServerLevel level, ParticleOptions particle, Vec3 apex, Vec3 direction, double range,
			double halfAngleDeg, int count, double speed) {
		Vec3 axis = safeNormal(direction);
		Vec3[] b = basis(axis);
		double tan = Math.tan(Math.toRadians(Math.max(0, Math.min(89, halfAngleDeg))));
		var random = level.getRandom();
		int n = clampPoints(count);
		for (int i = 0; i < n; i++) {
			double d = random.nextDouble() * range;
			double r = d * tan * Math.sqrt(random.nextDouble());
			double a = random.nextDouble() * Math.PI * 2;
			Vec3 p = onCircle(apex.add(axis.scale(d)), b, r, a);
			if (speed > 0) {
				moving(level, particle, p, axis, speed);
			} else {
				point(level, particle, p);
			}
		}
	}

	// --- Effets d'impact ------------------------------------------------------------------------

	/**
	 * Onde de choc : un anneau horizontal dont chaque particule part vers l'extérieur.
	 * À appeler une seule fois à l'impact (les particules s'écartent toutes seules).
	 */
	public static void shockwave(ServerLevel level, ParticleOptions particle, Vec3 center, double radius, int points,
			double speed) {
		int n = clampPoints(points);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
			moving(level, particle, center.add(out.scale(radius)), out, speed);
		}
	}

	/** Éclatement : des particules partent du centre dans toutes les directions. */
	public static void burst(ServerLevel level, ParticleOptions particle, Vec3 center, int points, double speed) {
		int n = clampPoints(points);
		for (int i = 0; i < n; i++) {
			moving(level, particle, center, fibonacciDir(i, n, false), speed);
		}
	}

	// --- Outils internes ------------------------------------------------------------------------

	private static void shell(ServerLevel level, ParticleOptions particle, Vec3 center, double radius, int points,
			boolean upperHalf) {
		int n = clampPoints(points);
		for (int i = 0; i < n; i++) {
			point(level, particle, center.add(fibonacciDir(i, n, upperHalf).scale(radius)));
		}
	}

	/** i-ème direction sur n, répartie régulièrement sur la sphère (ou la demi-sphère haute). */
	private static Vec3 fibonacciDir(int i, int n, boolean upperHalf) {
		double t = (i + 0.5) / n;
		double y = upperHalf ? 1 - t : 1 - 2 * t;
		double r = Math.sqrt(Math.max(0, 1 - y * y));
		double a = GOLDEN_ANGLE * i;
		return new Vec3(Math.cos(a) * r, y, Math.sin(a) * r);
	}

	private static Vec3 onCircle(Vec3 center, Vec3[] basis, double radius, double angle) {
		return center.add(basis[0].scale(Math.cos(angle) * radius)).add(basis[1].scale(Math.sin(angle) * radius));
	}

	/** Deux vecteurs unitaires perpendiculaires entre eux et à {@code normal}. */
	private static Vec3[] basis(Vec3 normal) {
		Vec3 n = safeNormal(normal);
		Vec3 ref = Math.abs(n.y) < 0.99 ? UP : new Vec3(1, 0, 0);
		Vec3 u = ref.cross(n).normalize();
		Vec3 v = n.cross(u);
		return new Vec3[] { u, v };
	}

	private static Vec3 safeNormal(Vec3 v) {
		return v.lengthSqr() < 1.0E-8 ? UP : v.normalize();
	}

	private static int clampPoints(int points) {
		return Math.max(1, Math.min(MAX_POINTS, points));
	}

	private static double clamp01(double x) {
		return Math.max(0, Math.min(1, x));
	}
}
