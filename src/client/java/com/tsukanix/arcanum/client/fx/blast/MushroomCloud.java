package com.tsukanix.arcanum.client.fx.blast;

import java.util.Random;

import org.joml.Vector3f;

/**
 * Forme et mouvement du champignon du Soleil volé, calculés seulement à partir de la graine et de l'âge : aucun état
 * gardé d'une image à l'autre, donc le mouvement est lisse et identique chez tous les joueurs.
 *
 * <p>Unités : fractions de la hauteur totale (1 = sommet du nuage formé). Le chapeau est fait de grosses volutes (lobes)
 * qui montent au milieu, s'écartent sur le dessus, descendent sur les côtés et rentrent par-dessous ; chaque lobe porte
 * une grappe de sprites plus petits (relief de chou-fleur). La tige est faite de bouffées qui montent.
 */
final class MushroomCloud {
	private static final int LOBES = 50;
	private static final int PER_LOBE = 10;
	private static final int CORE = 36;
	private static final int LUMPS = 40;
	private static final int PER_LUMP = 5;
	private static final int SKIRT = 70;
	/** Sprites au plus haut réglage. */
	static final int SPRITES = LOBES * PER_LOBE + CORE + LUMPS * PER_LUMP + SKIRT;

	private static final double GOLDEN = Math.PI * (3 - Math.sqrt(5));
	/** Durée d'un tour de roulement du chapeau et d'une montée le long de la tige, en secondes. */
	private static final double ROLL_SECONDS = 46;
	private static final double CLIMB_SECONDS = 24;

	private static final Vector3f CREAM = new Vector3f(1.00F, 0.975F, 0.94F);
	private static final Vector3f PEACH = new Vector3f(1.00F, 0.87F, 0.76F);
	private static final Vector3f BELLY = new Vector3f(0.97F, 0.77F, 0.64F);
	private static final Vector3f TAN = new Vector3f(0.90F, 0.76F, 0.58F);
	private static final Vector3f DUST = new Vector3f(0.74F, 0.60F, 0.44F);

	/** Hasard fixe de chaque sprite : 8 nombres de 0 à 1. */
	private final float[][] rnd = new float[SPRITES + LOBES + LUMPS][8];
	private final SmokeBatch.Sprite s = new SmokeBatch.Sprite();

	// Dimensions à l'instant dessiné.
	private double t;
	private double capY;
	private double capR;
	private double capUp;
	private double capDown;
	private double grow;
	private float fade;
	private float cool;
	private float heat;
	private double height;
	private double ox;
	private double oy;
	private double oz;
	private float groundY;
	private float keep;
	private float night;

	MushroomCloud(long seed) {
		Random random = new Random(seed);
		for (float[] r : rnd) {
			for (int i = 0; i < r.length; i++) {
				r[i] = random.nextFloat();
			}
		}
	}

	/**
	 * Ajoute les sprites du nuage.
	 *
	 * @param age secondes depuis l'impact
	 * @param x position du centre au sol, relative à la caméra
	 * @param detail part des sprites dessinés, de 0 à 1 (les autres grossissent pour boucher les trous)
	 */
	void emit(SmokeBatch batch, double age, double x, double y, double z, double height, float detail) {
		this.t = age;
		this.height = height;
		this.ox = x;
		this.oy = y;
		this.oz = z;
		this.groundY = (float) y;
		this.keep = detail;
		this.night = batch.light.night;
		// 0 à 2 s : boule de feu ; 2 à 12 s : montée ; 12 à 45 s : le chapeau s'élargit ; puis il se dissipe en 15 s.
		double ball = 1 - Math.exp(-age * 2.6);
		double rise = easeRise((age - 0.7) / 11.3);
		double widen = Math.clamp((age - 12) / 33, 0, 1);
		double ending = Math.clamp((age - 45) / 15, 0, 1);
		capR = ball * (0.10 + 0.265 * rise) + 0.06 * widen + 0.05 * ending;
		capR = Math.min(capR, 0.004 + 0.10 * age); // au tout début, la boule reste à l'intérieur de l'onde de choc
		capUp = capR * (1 - 0.35 * rise);
		capDown = capR * (1 - 0.46 * rise);
		capY = 0.35 * capR + rise * 0.640 + 0.02 * widen + 0.03 * ending;
		grow = rise;
		fade = 1F - SmokeBatch.smooth((float) ending);
		cool = SmokeBatch.smooth((float) ((age - 1.2) / 9));
		heat = (float) (Math.exp(-Math.max(0, age - 1.3) / 2.6) + 0.85 * Math.exp(-Math.max(0, age - 4) / 38));
		// La fin : le vent emporte la fumée.
		ox += 0.10 * height * ending * ending;
		oz += 0.05 * height * ending * ending;
		if (fade <= 0.004F) {
			return;
		}
		int id = 0;
		id = cap(batch, id);
		id = core(batch, id);
		id = stem(batch, id);
		skirt(batch, id);
	}

	private static double easeRise(double u) {
		double c = Math.clamp(u, 0, 1);
		return 1 - Math.pow(1 - c, 2.1);
	}

	/** Part de ce sprite gardée au niveau de détail courant (fondu, pas de disparition brusque). */
	private float kept(float rank) {
		return keep >= 0.999F ? 1F : SmokeBatch.smooth((keep - rank * 0.94F) / 0.06F);
	}

	private int cap(SmokeBatch batch, int id) {
		float bigger = (float) Math.pow(keep, -0.42);
		for (int l = 0; l < LOBES; l++) {
			float[] lr = rnd[SPRITES + l];
			// Position le long du roulement : répartition égale en surface, du sommet (0) au dessous (1).
			double u = ((l + 0.5) / LOBES + t / ROLL_SECONDS) % 1.0;
			double turn = Math.floor((l + 0.5) / LOBES + t / ROLL_SECONDS);
			double phi = (l + turn * 7) * GOLDEN + lr[0] * 0.35;
			double cosT = 1 - 2 * u;
			double sinT = Math.sqrt(Math.max(0, 1 - cosT * cosT));
			// Les lobes naissent dans la masse au sommet et rentrent dans la tige par-dessous.
			double life = SmokeBatch.smooth((float) (u / 0.07)) * SmokeBatch.smooth((float) ((1 - u) / 0.07));
			double nx = sinT * Math.cos(phi);
			double nz = sinT * Math.sin(phi);
			double ny = cosT;
			double lobe = capR * (0.27 + 0.24 * lr[1]) * (0.55 + 0.45 * life);
			double shell = 1 - 0.70 * lobe / capR - 0.25 * (1 - life);
			// Dessous creusé près de la tige, épaules bien rondes.
			double cx = nx * capR * shell;
			double cz = nz * capR * shell;
			double cy = capY + (ny > 0 ? ny * capUp : ny * capDown * (0.62 + 0.38 * sinT)) * shell;
			// Repère du lobe : il tourne avec le roulement.
			double tx = cosT * Math.cos(phi);
			double tz = cosT * Math.sin(phi);
			double ty = -sinT;
			double bx = ny * tz - nz * ty;
			double by = nz * tx - nx * tz;
			double bz = nx * ty - ny * tx;
			float under = SmokeBatch.smooth((float) (-ny * 1.15 + 0.18));
			for (int k = 0; k < PER_LOBE; k++, id++) {
				float[] r = rnd[id];
				float show = kept(r[7]);
				if (show <= 0) {
					continue;
				}
				// Points répartis sur la moitié extérieure du lobe, qui roulent lentement avec lui.
				double h = 1 - 1.15 * (k + 0.5) / PER_LOBE;
				double w = Math.sqrt(Math.max(0, 1 - h * h));
				double a = k * GOLDEN + lr[2] * 6.28 + 0.22 * Math.sin(t * 0.35 + lr[3] * 6.28);
				double p = w * Math.cos(a);
				double q = w * Math.sin(a);
				double dx = nx * h + tx * p + bx * q;
				double dy = ny * h + ty * p + by * q;
				double dz = nz * h + tz * p + bz * q;
				double reach = lobe * (0.70 + 0.16 * r[0]);
				float size = (float) (lobe * (0.62 + 0.30 * r[1])) * bigger;
				place(cx + dx * reach, cy + dy * reach, cz + dz * reach, size, r);
				normal(dx * 0.62 + nx * 0.55, dy * 0.62 + ny * 0.55, dz * 0.62 + nz * 0.55);
				s.open = Math.clamp((float) (0.35 + 0.75 * h) * (1 - 0.55F * under), 0F, 1F);
				s.alpha = fade * show * (float) life * 0.96F;
				mix(s.core, PEACH, BELLY, under);
				mix(s.rim, CREAM, BELLY, under * 0.7F);
				warmUp(s.core, 0.8F);
				warmUp(s.rim, 0.6F);
				glow(cx + dx * reach, cy + dy * reach, cz + dz * reach, (float) h, r[2]);
				halo(cx + dx * reach, cy + dy * reach, cz + dz * reach);
				s.ground = Float.NaN;
				batch.add(s);
			}
		}
		return id;
	}

	/** Cœur du chapeau : quelques très grands sprites, pour qu'on ne voie jamais le ciel à travers. */
	private int core(SmokeBatch batch, int id) {
		for (int i = 0; i < CORE; i++, id++) {
			float[] r = rnd[id];
			double cosT = 1 - 2 * (i + 0.5) / CORE;
			double sinT = Math.sqrt(1 - cosT * cosT);
			double phi = i * GOLDEN + t * 0.03;
			double d = capR * 0.44 * Math.cbrt(0.2 + 0.8 * r[0]);
			double nx = sinT * Math.cos(phi);
			double nz = sinT * Math.sin(phi);
			place(nx * d, capY + cosT * d * 0.85, nz * d, (float) (capR * (0.44 + 0.14 * r[1])), r);
			normal(nx, cosT, nz);
			s.open = 0.25F;
			s.alpha = fade * 0.95F;
			mix(s.core, PEACH, BELLY, 0.45F);
			mix(s.rim, PEACH, BELLY, 0.2F);
			warmUp(s.core, 0.8F);
			warmUp(s.rim, 0.8F);
			glow(nx * d, capY + cosT * d * 0.85, nz * d, -0.3F, r[2]);
			s.ground = Float.NaN;
			batch.add(s);
		}
		return id;
	}

	/** Rayon de la tige à la hauteur v (0 = sol, 1 = entrée dans le chapeau). */
	private double stemRadius(double v) {
		return (0.084 + 0.135 * Math.pow(1 - v, 1.6) + 0.012 * Math.pow(v, 6)) * (0.55 + 0.45 * grow);
	}

	private int stem(SmokeBatch batch, int id) {
		float born = SmokeBatch.smooth((float) ((t - 1.0) / 2.0));
		double top = Math.max(0.02, capY - capDown * 0.45);
		float bigger = (float) Math.pow(keep, -0.42);
		for (int l = 0; l < LUMPS; l++) {
			float[] lr = rnd[SPRITES + LOBES + l];
			double climb = (l + 0.5) / LUMPS + t / CLIMB_SECONDS;
			double v = climb % 1.0;
			double phi = (l + Math.floor(climb) * 5) * GOLDEN + 0.12 * v;
			v = Math.pow(v, 1.12); // un peu plus de bouffées en bas, où la tige est large
			double radius = stemRadius(v);
			double lump = radius * (0.50 + 0.22 * lr[1]);
			double nx = Math.cos(phi);
			double nz = Math.sin(phi);
			double d = radius - lump * 0.55;
			double cy = v * top;
			float life = SmokeBatch.smooth((float) (v / 0.06)) * SmokeBatch.smooth((float) ((1 - v) / 0.05));
			float upper = SmokeBatch.smooth((float) ((v - 0.70) / 0.3));
			for (int k = 0; k < PER_LUMP; k++, id++) {
				float[] r = rnd[id];
				float show = kept(r[7]);
				if (show <= 0 || born <= 0) {
					continue;
				}
				double h = k == 0 ? 0.9 : 0.35;
				double a = k * Math.PI / 2 + lr[2] * 6.28;
				double w = Math.sqrt(1 - h * h);
				double dx = nx * h - nz * w * Math.cos(a);
				double dy = w * Math.sin(a);
				double dz = nz * h + nx * w * Math.cos(a);
				double reach = lump * (0.60 + 0.2 * r[0]);
				double px = nx * d + dx * reach;
				double py = cy + dy * reach * 1.15;
				double pz = nz * d + dz * reach;
				place(px, py, pz, (float) (lump * (0.66 + 0.26 * r[1])) * bigger, r);
				normal(dx * 0.6 + nx * 0.6, dy * 0.6 + 0.12, dz * 0.6 + nz * 0.6);
				s.open = Math.clamp(0.80F - 0.50F * upper - (k == 0 ? 0F : 0.18F), 0F, 1F);
				s.alpha = fade * show * born * life * 0.96F;
				mix(s.core, DUST, BELLY, upper * 0.6F);
				mix(s.rim, TAN, BELLY, upper * 0.5F);
				warmUp(s.core, 0.5F);
				warmUp(s.rim, 0.5F);
				glow(px, py, pz, (float) h - 0.3F, r[2]);
				s.ground = groundY;
				batch.add(s);
			}
		}
		return id;
	}

	/** Jupe de poussière au pied de la tige, qui s'étale lentement. */
	private void skirt(SmokeBatch batch, int id) {
		double spread = 0.10 + 0.15 * (1 - Math.exp(-t / 5.0)) + 0.02 * Math.clamp(t / 45, 0, 1);
		spread = Math.min(spread, 0.12 * t);
		float born = SmokeBatch.smooth((float) (t / 0.9));
		float bigger = (float) Math.pow(keep, -0.42);
		for (int i = 0; i < SKIRT; i++, id++) {
			float[] r = rnd[id];
			float show = kept(r[7]);
			if (show <= 0) {
				continue;
			}
			double phi = i * GOLDEN + 0.01 * t;
			double out = 0.62 + 0.38 * Math.sqrt(r[0]);
			double d = spread * out;
			double nx = Math.cos(phi);
			double nz = Math.sin(phi);
			float size = (float) (0.042 + 0.028 * r[1]) * (0.6F + 0.4F * born) * bigger;
			double py = size * 0.45 + 0.05 * (1 - out) + 0.006 * Math.sin(t * 0.4 + r[3] * 6.28);
			place(nx * d, py, nz * d, size, r);
			normal(nx * 0.7, 0.55, nz * 0.7);
			s.open = 0.7F;
			s.alpha = fade * show * born * 0.85F;
			s.core.set(DUST);
			s.rim.set(TAN);
			warmUp(s.core, 0.5F);
			warmUp(s.rim, 0.5F);
			glow(nx * d, py, nz * d, 0F, r[2]);
			s.ground = groundY;
			batch.add(s);
		}
	}

	/**
	 * Contre-jour, comme sur l'image de référence : le bord du chapeau vu d'ici est presque blanc (la lumière traverse la
	 * fumée mince), le milieu reste pêche, et la lueur du foyer se devine à travers la fumée au-dessus de la tige.
	 */
	private void halo(double x, double y, double z) {
		// Direction de la vue vers le milieu du chapeau, en unités du nuage.
		double vx = ox / height;
		double vy = oy / height + capY;
		double vz = oz / height;
		double far = Math.sqrt(vx * vx + vy * vy + vz * vz);
		if (far < capR * 1.2) {
			return; // caméra dans le nuage
		}
		vx /= far;
		vy /= far;
		vz /= far;
		double qy = (y - capY) * capR / (y > capY ? capUp : capDown);
		double along = x * vx + qy * vy + z * vz;
		double off = Math.sqrt(Math.max(0, x * x + qy * qy + z * z - along * along)) / capR;
		float edge = SmokeBatch.smooth((float) ((off - 0.52) / 0.38)) * cool;
		s.core.lerp(CREAM, 0.80F * edge);
		s.rim.lerp(CREAM, 0.90F * edge);
		float day = 1F - night;
		float thin = fade * cool * (0.08F + 0.24F * edge) * day;
		float moon = fade * edge * night * (0.10F + 0.10F * (float) Math.exp(-t / 25));
		s.heat.add(thin + moon, thin * 0.98F + moon * 0.80F, thin * 0.97F + moon * 0.66F);
		// Foyer vu à travers la fumée, du côté de la caméra.
		double jy = y - (capY - capDown * 0.80);
		double d = x * vx + jy * vy + z * vz;
		double seen = (x * x + jy * jy + z * z - d * d) / (0.115 * 0.115);
		if (d < 0) {
			float through = (float) Math.exp(-seen) * heat * 0.70F;
			s.heat.add(through * 0.50F, through * 0.10F, through * 0.01F);
			s.core.lerp(new Vector3f(1F, 0.55F, 0.36F), Math.min(0.8F, through * 1.5F));
		}
	}

	private void place(double x, double y, double z, float size, float[] r) {
		s.x = ox + x * height;
		s.y = oy + y * height;
		s.z = oz + z * height;
		s.size = (float) (size * height) * (1F + 0.35F * (1F - fade));
		s.roll = r[4] * 6.2832F + (float) t * 0.05F * (r[5] - 0.5F);
		s.billow = (int) (r[6] * SmokeTexture.BILLOWS) % SmokeTexture.BILLOWS;
		s.frame = (float) (t * (3.2 + 1.4 * r[5])) + r[3] * SmokeTexture.FRAMES;
	}

	private void normal(double x, double y, double z) {
		double l = 1 / Math.max(1e-4, Math.sqrt(x * x + y * y + z * z));
		s.nx = (float) (x * l);
		s.ny = (float) (y * l);
		s.nz = (float) (z * l);
	}

	private static void mix(Vector3f out, Vector3f a, Vector3f b, float k) {
		out.set(a).lerp(b, Math.clamp(k, 0F, 1F));
	}

	/** Fumée encore jeune : plus rousse et plus sombre, puis elle s'éclaircit en refroidissant. */
	private void warmUp(Vector3f color, float amount) {
		float k = (1 - cool) * amount;
		color.lerp(new Vector3f(0.55F, 0.36F, 0.24F), k);
	}

	/** Chaleur : toute la boule au début, puis une lueur rouge là où la tige entre dans le chapeau. */
	private void glow(double x, double y, double z, float outward, float jitter) {
		float body = (float) Math.exp(-Math.max(0, t - 1.0) / 2.3);
		double jy = y - (capY - capDown * 0.62);
		double jd = (x * x + z * z + jy * jy * 1.3) / (0.135 * 0.135);
		float joint = (float) Math.exp(-jd) * heat;
		float k = body * (0.95F - 0.35F * outward * (1 - body) + 0.12F * (jitter - 0.5F));
		// Blanc brûlant, puis orange, puis rouge sombre.
		s.heat.set(k * 1.05F, k * k * 0.80F + k * 0.12F, k * k * k * 0.55F);
		s.heat.add(joint * 0.62F, joint * 0.17F, joint * 0.035F);
		// La fumée éclairée de l'intérieur : du foyer (là où la tige entre dans le chapeau) vers les bords. De jour, presque rien.
		float near = (float) Math.exp(-Math.sqrt(x * x + z * z + jy * jy) / 0.30);
		float ember = (0.42F + 0.58F * (float) Math.exp(-t / 24)) * (0.10F + 0.90F * night) * fade;
		float lit = ember * (0.30F + 0.95F * near) * (1.05F - 0.35F * outward);
		s.fire.set(lit * 0.96F, lit * 0.54F, lit * 0.32F);
	}
}
