import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

/**
 * Lunette de Perce-soleil : grande croix fine avec repères de distance, lentille ronde, bords noirs ; et les balles.
 * Lancer depuis la racine : {@code java tools/textures/PerceSoleilLunette.java}
 */
public class PerceSoleilLunette {
	static final Path OUT = Path.of("src/main/resources/assets/arcanum/textures/fx");

	public static void main(String[] args) throws Exception {
		Files.createDirectories(OUT);
		save("sunpiercer_scope", 1024, 1024, PerceSoleilLunette::lens);
		save("sunpiercer_bullet", 72, 176, (x, y) -> bullet(x, y, true));
		save("sunpiercer_spent", 72, 176, (x, y) -> bullet(x, y, false));
	}

	interface Shade {
		/** x, y de −1 à 1 en hauteur ; renvoie r, v, b, a. */
		double[] at(double x, double y);
	}

	static void save(String name, int w, int h, Shade shade) throws Exception {
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		int n = 3;
		for (int py = 0; py < h; py++) {
			for (int px = 0; px < w; px++) {
				double r = 0, g = 0, b = 0, a = 0;
				for (int s = 0; s < n * n; s++) {
					double x = (2 * (px + (s % n + 0.5) / n) - w) / h;
					double y = (2 * (py + (s / n + 0.5) / n) - h) / h;
					double[] c = shade.at(x, y);
					r += c[0] * c[3];
					g += c[1] * c[3];
					b += c[2] * c[3];
					a += c[3];
				}
				if (a > 0) {
					img.setRGB(px, py, byt(a / (n * n)) << 24 | byt(r / a) << 16 | byt(g / a) << 8 | byt(b / a));
				}
			}
		}
		ImageIO.write(img, "png", OUT.resolve(name + ".png").toFile());
		Files.writeString(OUT.resolve(name + ".png.mcmeta"), "{\n\t\"texture\": {\n\t\t\"blur\": true\n\t}\n}\n");
	}

	static int byt(double v) {
		return (int) Math.round(Math.clamp(v, 0, 1) * 255);
	}

	static double ss(double a, double b, double x) {
		double t = Math.clamp((x - a) / (b - a), 0, 1);
		return t * t * (3 - 2 * t);
	}

	/** Trait : 1 dedans, 0 dehors. */
	static double line(double d, double half) {
		return 1 - ss(half - 0.001, half + 0.001, Math.abs(d));
	}

	static double[] over(double[] under, double r, double g, double b, double a) {
		double out = a + under[3] * (1 - a);
		if (out <= 0) {
			return under;
		}
		double k = under[3] * (1 - a);
		return new double[] { (r * a + under[0] * k) / out, (g * a + under[1] * k) / out, (b * a + under[2] * k) / out, out };
	}

	static double[] lens(double x, double y) {
		double r = Math.hypot(x, y);
		double angle = Math.atan2(y, x);
		// Verre : presque clair, assombri et un peu chaud vers le bord.
		double[] c = { 0.05, 0.02, 0.01, 0.62 * Math.pow(ss(0.62, 0.93, r), 2) };
		c = over(c, 1, 0.75, 0.45, 0.05 * Math.exp(-Math.pow((r - 0.86) / 0.04, 2)));

		// Croix : fine au centre, épaisse vers les bords, un trou au milieu avec un point.
		double ax = Math.abs(x);
		double ay = Math.abs(y);
		double dark = 0;
		if (r < 0.93) {
			dark = Math.max(dark, ax > 0.035 ? line(y, ax > 0.6 ? 0.011 : 0.0028) : 0);
			dark = Math.max(dark, ay > 0.035 ? line(x, ay > 0.6 ? 0.011 : 0.0028) : 0);
			// Repères de distance : courts, un sur deux plus long.
			for (int i = 1; i <= 10; i++) {
				double at = i * 0.055;
				double half = i % 2 == 0 ? 0.026 : 0.014;
				if (ay < half) {
					dark = Math.max(dark, line(ax - at, 0.0024));
				}
				if (ax < half) {
					dark = Math.max(dark, line(ay - at, 0.0024));
				}
			}
			// Chute de tir : des barres de plus en plus étroites sous le centre.
			for (int i = 1; i <= 4; i++) {
				if (ax < 0.13 - i * 0.022) {
					dark = Math.max(dark, line(y - i * 0.11, 0.0032));
				}
			}
			// Grand cercle fin, coupé en quatre arcs.
			double quarter = Math.abs(((angle + Math.PI * 2) % (Math.PI / 2)) - Math.PI / 4);
			if (quarter < 0.55) {
				dark = Math.max(dark, 0.8 * line(r - 0.33, 0.003));
			}
		}
		c = over(c, 0.03, 0.02, 0.02, 0.92 * dark);
		// Point central et petits triangles rouge-orangé, lumineux.
		c = over(c, 1, 0.28, 0.08, 0.35 * Math.exp(-r * r / 0.00025));
		c = over(c, 1, 0.42, 0.14, 1 - ss(0.0055, 0.0085, r));
		for (int k = 0; k < 4; k++) {
			double t = k * Math.PI / 2;
			double u = x * Math.cos(t) + y * Math.sin(t);
			double v = -x * Math.sin(t) + y * Math.cos(t);
			double inside = Math.max(Math.abs(v) - (u - 0.6) * 0.45, u - 0.635);
			c = over(c, 1, 0.42, 0.14, 0.95 * (1 - ss(-0.001, 0.001, inside)));
		}

		// Monture : anneau de métal sombre, liseré d'or, puis noir.
		double light = 0.5 + 0.5 * Math.cos(angle + 2.3);
		c = over(c, 0, 0, 0, ss(0.925, 0.932, r));
		c = over(c, 0.10 + 0.16 * light, 0.09 + 0.14 * light, 0.10 + 0.13 * light, line(r - 0.952, 0.012));
		c = over(c, 0.62 + 0.38 * light, 0.38 + 0.42 * light, 0.12 + 0.35 * light, line(r - 0.935, 0.0042));
		return c;
	}

	/** Balle de lumière : douille d'or, pointe incandescente. Tirée : il ne reste que la silhouette. */
	static double[] bullet(double x, double y, boolean loaded) {
		double tip = y < -0.15 ? 0.25 * Math.sqrt(Math.max(0, 1 - Math.pow((y + 0.15) / -0.68, 2))) : 0.25;
		double body = Math.max(ax(x) - tip, Math.max(y - 0.82, -0.83 - y));
		double rim = Math.max(ax(x) - 0.29, Math.max(0.7 - y, y - 0.84));
		double d = Math.min(body, rim);
		double[] c = { 0, 0, 0, 0 };
		if (!loaded) {
			c = over(c, 0.35, 0.30, 0.28, 0.30 * (1 - ss(-0.01, 0.01, d)));
			return over(c, 0.75, 0.65, 0.58, 0.75 * line(d + 0.02, 0.022));
		}
		c = over(c, 1, 0.42, 0.10, 0.55 * Math.exp(-Math.max(0, d) / 0.06) * ss(0.4, -0.5, y));
		double shine = Math.exp(-Math.pow((x + 0.08) / 0.07, 2));
		double in = 1 - ss(-0.01, 0.01, d);
		boolean point = y < -0.08;
		double heat = ss(-0.05, -0.75, y);
		c = point ? over(c, 1, 0.40 + 0.5 * heat + 0.3 * shine, 0.10 + 0.65 * heat + 0.4 * shine, in)
			: over(c, 0.62 + 0.38 * shine, 0.40 + 0.48 * shine, 0.13 + 0.55 * shine, in);
		if (!point && (Math.abs(y + 0.04) < 0.03 || Math.abs(y - 0.66) < 0.025)) {
			c = over(c, 0.30, 0.17, 0.05, in * 0.8);
		}
		return c;
	}

	static double ax(double x) {
		return Math.abs(x);
	}
}
