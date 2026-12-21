import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.WritableRaster;
import java.io.File;
import java.util.Random;
import java.util.stream.IntStream;

import javax.imageio.ImageIO;

/**
 * Textures de fumée du champignon du Soleil volé : 4 volutes différentes, 16 images de 512 x 512 chacune, en boucle.
 * Une planche par volute (4 x 4 images, 2048 x 2048), en niveaux de gris + transparence : la couleur et le sens de la
 * lumière viennent du jeu (sommets), donc le relief ne contient que les creux et les bosses, sans direction d'éclairage
 * (les sprites sont tournés au hasard).
 *
 * <p>Recette : quatre tailles de bosses rondes et serrées (cellules à creux doux), du gros au fin, sur une boule au contour
 * bosselé ; les centres des bosses tournent en rond, donc la boucle est parfaite ; les bords sont défaits par un bruit animé
 * pour finir en filaments. Graine fixe : même résultat à chaque lancement.
 *
 * <p>Usage (JDK seul, rien à installer) : {@code java tools/textures/FumeeSoleil.java [dossier d'aperçu]}
 */
public final class FumeeSoleil {
	static final int SIZE = 512;
	static final int GRID = 4;
	static final int FRAMES = GRID * GRID;
	static final int BILLOWS = 4;
	/** Pas de quantification : invisible en jeu (des dizaines de sprites se superposent), divise le poids du PNG. */
	static final int STEP_L = 5;
	static final int STEP_A = 5;

	public static void main(String[] args) throws Exception {
		File out = new File("src/main/resources/assets/arcanum/textures/fx/smoke");
		out.mkdirs();
		long total = 0;
		BufferedImage preview = new BufferedImage(BILLOWS * SIZE, 2 * SIZE, BufferedImage.TYPE_INT_RGB);
		for (int b = 0; b < BILLOWS; b++) {
			float[][][] frames = billow(b);
			BufferedImage sheet = grayAlpha(GRID * SIZE);
			WritableRaster raster = sheet.getRaster();
			for (int f = 0; f < FRAMES; f++) {
				int ox = f % GRID * SIZE;
				int oy = f / GRID * SIZE;
				int[] px = new int[2];
				for (int i = 0; i < SIZE * SIZE; i++) {
					px[0] = quant(frames[f][0][i], STEP_L);
					px[1] = quant(frames[f][1][i], STEP_A);
					raster.setPixel(ox + i % SIZE, oy + i / SIZE, px);
				}
			}
			File file = new File(out, "billow_" + b + ".png");
			ImageIO.write(sheet, "png", file);
			total += file.length();
			System.out.println(file + " : " + file.length() / 1024 + " Ko");
			for (int k = 0; k < 2; k++) {
				paint(preview, frames[k * 5], b * SIZE, k * SIZE);
			}
		}
		System.out.println("Total : " + total / 1024 + " Ko");
		if (args.length > 0) {
			ImageIO.write(preview, "png", new File(args[0], "volutes.png"));
			ImageIO.write(cluster(), "png", new File(args[0], "amas.png"));
		}
	}

	private static int quant(float v, int step) {
		int i = Math.round(Math.clamp(v, 0F, 1F) * 255F);
		return i >= 254 ? 255 : Math.min(255, (i + step / 2) / step * step);
	}

	private static BufferedImage grayAlpha(int size) {
		ComponentColorModel cm = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_GRAY), true, false,
			Transparency.TRANSLUCENT, DataBuffer.TYPE_BYTE);
		return new BufferedImage(cm, cm.createCompatibleWritableRaster(size, size), false, null);
	}

	/** Les 16 images d'une volute : [image][0 = relief, 1 = transparence][pixel]. */
	static float[][][] billow(int index) {
		int seed = 1000 * (index + 1);
		float[][][] frames = new float[FRAMES][][];
		IntStream.range(0, FRAMES).parallel().forEach(f -> frames[f] = frame(seed, f / (double) FRAMES));
		return frames;
	}

	/** Tailles des bosses (cellules sur la demi-largeur) et leur poids dans le relief : du chou-fleur, du gros au fin. */
	private static final double[] SCALE = {1.9, 4.3, 9.5, 20};
	private static final double[] RELIEF = {0.50, 0.40, 0.24, 0.13};

	private static float[][] frame(int seed, double t) {
		int n = SIZE * SIZE;
		double c = 0.35 * Math.cos(t * Math.PI * 2);
		double s = 0.35 * Math.sin(t * Math.PI * 2);
		float[][] out = new float[2][n];
		for (int i = 0; i < n; i++) {
			double x = (i % SIZE + 0.5) / SIZE * 2 - 1;
			double y = (i / SIZE + 0.5) / SIZE * 2 - 1;
			double d = Math.hypot(x, y);
			if (d >= 1) {
				out[0][i] = 0.75F;
				continue;
			}
			// Déformation du plan : les bosses ne sont jamais des cercles parfaits, et se tordent en bouillonnant.
			double wx = x + 0.10 * noise(x * 2.3, y * 2.3, c, s, seed) + 0.035 * noise(x * 7, y * 7, c, s, seed + 1);
			double wy = y + 0.10 * noise(x * 2.3, y * 2.3, c, s, seed + 2) + 0.035 * noise(x * 7, y * 7, c, s, seed + 3);
			// Les bosses se resserrent vers le bord, comme sur une boule vue de face.
			double bulge = 1 + 0.35 * d * d;
			double relief = 0;
			double lump = 0;
			for (int o = 0; o < SCALE.length; o++) {
				double bump = bump(wx * bulge * SCALE[o], wy * bulge * SCALE[o], t, seed + 10 + o);
				relief += RELIEF[o] * (bump - 0.62);
				if (o < 2) {
					lump += (o == 0 ? 0.20 : 0.10) * (bump - 0.55);
				} else {
					lump += 0.035 * (bump - 0.55);
				}
			}
			double grain = noise(x * 6, y * 6, c * 1.5, s * 1.5, seed + 5) * 0.5 + noise(x * 14, y * 14, c * 2, s * 2, seed + 6) * 0.3
				+ noise(x * 31, y * 31, c * 2, s * 2, seed + 7) * 0.2;
			// Contour : une boule bosselée, dont le bord se défait en filaments.
			double reach = 0.70 + lump + 0.10 * grain;
			double a = smooth((reach - d) / 0.30) * smooth((1 - d) / 0.12);
			double v = Math.max(0.22, 0.70 + 0.52 * relief + 0.03 * grain);
			out[0][i] = (float) Math.min(1, (1 - Math.exp(-2 * v)) / 0.9); // clair, sans jamais brûler les bosses
			out[1][i] = (float) a;
		}
		out[0] = blur(out[0], 1); // un soupçon de flou : de la fumée, pas de la pierre
		for (int i = 0; i < n; i++) {
			if (out[1][i] < 0.008F) {
				out[1][i] = 0;
				out[0][i] = Math.round(out[0][i] * 8) / 8F; // zones vides : presque plates, donc légères
			}
		}
		return out;
	}

	/** Bosse ronde (1 au centre d'une cellule, creux doux entre deux) ; les centres tournent en rond : boucle parfaite. */
	private static double bump(double x, double y, double t, int seed) {
		int xi = (int) Math.floor(x);
		int yi = (int) Math.floor(y);
		double sum = 0;
		for (int cy = yi - 1; cy <= yi + 1; cy++) {
			for (int cx = xi - 1; cx <= xi + 1; cx++) {
				int h = hash(cx, cy, 3, 7, seed);
				double phase = (h & 255) / 255.0 * Math.PI * 2 + t * Math.PI * 2 * ((h >> 8 & 1) == 0 ? 1 : -1);
				double px = cx + 0.25 + 0.5 * (h >> 9 & 255) / 255.0 + 0.17 * Math.cos(phase);
				double py = cy + 0.25 + 0.5 * (h >> 17 & 127) / 127.0 + 0.17 * Math.sin(phase);
				double q = (x - px) * (x - px) + (y - py) * (y - py);
				sum += Math.exp(-9 * q); // minimum doux des distances : pas d'arête vive entre les bosses
			}
		}
		double q = -Math.log(sum + 1e-9) / 9;
		return Math.clamp(1 - 1.15 * q, -0.2, 1.1);
	}

	private static double smooth(double x) {
		x = Math.clamp(x, 0, 1);
		return x * x * (3 - 2 * x);
	}

	/** Flou presque gaussien : trois moyennes glissantes. */
	private static float[] blur(float[] src, int radius) {
		float[] a = src.clone();
		float[] b = new float[a.length];
		for (int pass = 0; pass < 3; pass++) {
			line(a, b, radius, 1, SIZE);
			line(b, a, radius, SIZE, 1);
		}
		return a;
	}

	private static void line(float[] in, float[] out, int r, int step, int stride) {
		int w = 2 * r + 1;
		for (int l = 0; l < SIZE; l++) {
			int o = l * stride;
			double sum = 0;
			for (int k = -r; k <= r; k++) {
				sum += in[o + Math.clamp(k, 0, SIZE - 1) * step];
			}
			for (int k = 0; k < SIZE; k++) {
				out[o + k * step] = (float) (sum / w);
				sum += in[o + Math.min(SIZE - 1, k + r + 1) * step] - in[o + Math.max(0, k - r) * step];
			}
		}
	}

	/** Bruit de gradient à 4 dimensions ; les deux dernières tournent en rond, donc l'animation boucle. */
	private static double noise(double x, double y, double z, double w, int seed) {
		int xi = (int) Math.floor(x);
		int yi = (int) Math.floor(y);
		int zi = (int) Math.floor(z);
		int wi = (int) Math.floor(w);
		double fx = x - xi;
		double fy = y - yi;
		double fz = z - zi;
		double fw = w - wi;
		double ux = fade(fx);
		double uy = fade(fy);
		double uz = fade(fz);
		double uw = fade(fw);
		double sum = 0;
		for (int c = 0; c < 16; c++) {
			int dx = c & 1;
			int dy = c >> 1 & 1;
			int dz = c >> 2 & 1;
			int dw = c >> 3 & 1;
			int g = hash(xi + dx, yi + dy, zi + dz, wi + dw, seed);
			double dot = ((g & 1) == 0 ? 1 : -1) * (fx - dx) + ((g & 2) == 0 ? 1 : -1) * (fy - dy)
				+ ((g & 4) == 0 ? 1 : -1) * (fz - dz) + ((g & 8) == 0 ? 1 : -1) * (fw - dw);
			sum += dot * (dx == 0 ? 1 - ux : ux) * (dy == 0 ? 1 - uy : uy) * (dz == 0 ? 1 - uz : uz) * (dw == 0 ? 1 - uw : uw);
		}
		return Math.clamp(sum, -1, 1);
	}

	private static double fade(double t) {
		return t * t * t * (t * (t * 6 - 15) + 10);
	}

	private static int hash(int x, int y, int z, int w, int seed) {
		int h = x * 0x27d4eb2d ^ y * 0x165667b1 ^ z * 0x9e3779b1 ^ w * 0x85ebca77 ^ seed * 0xc2b2ae3d;
		h = (h ^ h >>> 15) * 0x2c1b3c6d;
		h = (h ^ h >>> 12) * 0x297a2d39;
		return (h ^ h >>> 15) >>> 7;
	}

	// ---------- Aperçus (pour juger à l'œil, jamais livrés) ----------

	private static void paint(BufferedImage img, float[][] f, int ox, int oy) {
		for (int i = 0; i < SIZE * SIZE; i++) {
			double a = f[1][i];
			double l = f[0][i];
			int r = (int) (255 * (0.36 * (1 - a) + a * l));
			int g = (int) (255 * (0.62 * (1 - a) + a * l * 0.93));
			int b = (int) (255 * (0.80 * (1 - a) + a * l * 0.82));
			img.setRGB(ox + i % SIZE, oy + i / SIZE, r << 16 | g << 8 | b);
		}
	}

	/** Un amas de sprites tournés, pour voir si la superposition ressemble à un volume de fumée. */
	private static BufferedImage cluster() {
		BufferedImage img = new BufferedImage(1000, 800, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = img.createGraphics();
		g.setColor(new Color(92, 158, 204));
		g.fillRect(0, 0, 1000, 800);
		g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		BufferedImage[] sprites = new BufferedImage[8];
		for (int k = 0; k < 8; k++) {
			float[][] f = billow(k % 4)[k * 2];
			sprites[k] = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
			for (int i = 0; i < SIZE * SIZE; i++) {
				int l = (int) (f[0][i] * 255);
				sprites[k].setRGB(i % SIZE, i / SIZE, (int) (f[1][i] * 255) << 24 | l << 16 | (int) (l * 0.92) << 8 | (int) (l * 0.8));
			}
		}
		Random r = new Random(5);
		for (int i = 0; i < 90; i++) {
			double a = r.nextDouble() * Math.PI * 2;
			double d = Math.sqrt(1 - i / 90.0) * 270;
			double scale = 0.35 + 0.25 * r.nextDouble();
			java.awt.geom.AffineTransform at = new java.awt.geom.AffineTransform();
			at.translate(500 + d * Math.cos(a) * 1.2, 400 + d * Math.sin(a));
			at.rotate(r.nextDouble() * 6.28);
			at.scale(scale, scale);
			at.translate(-SIZE / 2.0, -SIZE / 2.0);
			g.drawImage(sprites[i % 8], at, null);
		}
		g.dispose();
		return img;
	}
}
