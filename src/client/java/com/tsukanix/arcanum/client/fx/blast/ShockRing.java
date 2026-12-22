package com.tsukanix.arcanum.client.fx.blast;

import java.util.Arrays;

import org.joml.Vector3f;

import com.tsukanix.arcanum.fx.BlastCloud;

import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Onde de choc du Soleil volé : un mur de poussière qui suit le relief sur tout le cercle du front
 * ({@link BlastCloud#waveRadius}), la poussière qu'il laisse derrière lui et qui retombe en 3 s, et un mince anneau de
 * pression blanc au-dessus pendant les 3 premières secondes.
 *
 * <p>Le cercle fait jusqu'à 6 km de tour : on met des sprites serrés près de la caméra et espacés au loin (chaque niveau
 * double le nombre, avec un fondu), étirés le long du mur pour qu'il n'ait jamais de trou. Au plus {@link #BUDGET} sprites.
 */
final class ShockRing {
	static final int BUDGET = 500;
	/** Rayon où l'onde s'éteint, et début de son effacement. */
	private static final double END = 1000;
	private static final double FADE_FROM = 900;
	/** Poussière laissée derrière : un cercle tous les tant de blocs, qui vit tant de secondes. */
	private static final double WAKE_STEP = 24;
	private static final double WAKE_SECONDS = 3;
	private static final double PRESSURE_SECONDS = 3;
	/** Sprites d'un cercle au niveau 0 ; chaque niveau double. */
	private static final int BASE = 24;
	private static final int MAX_LEVEL = 9;
	private static final int GRID = 8;
	private static final int BINS = 256;

	private static final Vector3f DUST = new Vector3f(0.74F, 0.62F, 0.49F);
	private static final Vector3f EDGE = new Vector3f(1.00F, 0.93F, 0.82F);
	private static final Vector3f WHITE = new Vector3f(1F, 1F, 1F);

	/** Hauteur du sol lue une fois, juste avant que le front n'arrive : le cratère qui se creuse ne fait pas tomber le mur. */
	private final Long2FloatOpenHashMap heights = new Long2FloatOpenHashMap();
	/** Dernière hauteur connue dans chaque direction, pour les endroits pas chargés. */
	private final float[] known = new float[BINS];
	private final SmokeBatch.Sprite s = new SmokeBatch.Sprite();

	private ClientLevel level;
	private SmokeBatch batch;
	private double centerX;
	private double centerZ;
	private double camX;
	private double camY;
	private double camZ;
	private Vector3f forward;
	private double t;
	private int used;
	/** Espacement des sprites : augmente tout seul si le budget est dépassé. */
	private double coarse = 1;

	// Rangée en cours.
	private int row;
	private double radius;
	private double wallHeight;
	private Shape shape;
	private double rowAge;
	private float rowAlpha;

	private enum Shape {
		CREST, CROWN, BODY, WAKE, PRESSURE
	}

	ShockRing(double x, double y, double z) {
		centerX = x;
		centerZ = z;
		Arrays.fill(known, (float) y);
		heights.defaultReturnValue(Float.NaN);
	}

	/** Hauteur du mur quand le front est à ce rayon : grandit au départ, 40 blocs près du cratère, 12 à 1000 blocs. */
	static double wallHeight(double front) {
		double grown = Math.min(40, 5 + front * 0.6);
		double far = Math.clamp((front - 120) / (END - 120), 0, 1);
		return Math.min(grown, Mth.lerp(Math.pow(far, 0.8), 40, 12));
	}

	int emit(SmokeBatch batch, ClientLevel level, double age, double cx, double cy, double cz, Vector3f forward, float detail) {
		used = 0;
		double front = BlastCloud.waveRadius(age);
		if (front < 2 || front > END + (WAKE_SECONDS + 0.5) * BlastCloud.WAVE_SPEED) {
			return 0;
		}
		this.batch = batch;
		this.level = level;
		this.t = age;
		this.camX = cx;
		this.camY = cy;
		this.camZ = cz;
		this.forward = forward;
		double spread = coarse / Math.sqrt(detail);
		float fade = 1F - SmokeBatch.smooth((float) ((front - FADE_FROM) / (END - FADE_FROM)));
		if (fade > 0.004F) {
			double h = wallHeight(front);
			ring(0, Shape.CREST, front, h, 0, fade, spread);
			ring(1, Shape.CROWN, front - h * 0.14, h, 0, fade, spread * 1.15);
			ring(2, Shape.BODY, front - h * 0.42, h, 0, fade, spread * 1.3);
			if (age < PRESSURE_SECONDS) {
				float thin = 1F - SmokeBatch.smooth((float) ((age - 1.6) / (PRESSURE_SECONDS - 1.6)));
				ring(3, Shape.PRESSURE, front + h * 0.10, h, 0, thin, spread * 1.2);
			}
		}
		int last = (int) Math.floor(Math.min(END, front - 10) / WAKE_STEP);
		int first = Math.max(1, (int) Math.ceil((front - WAKE_SECONDS * BlastCloud.WAVE_SPEED) / WAKE_STEP));
		for (int k = last; k >= first; k--) {
			double born = k * WAKE_STEP;
			double since = (front - born) / BlastCloud.WAVE_SPEED;
			float late = 1F - SmokeBatch.smooth((float) ((born - FADE_FROM) / (END - FADE_FROM)));
			ring(16 + k, Shape.WAKE, born + 16 * (1 - Math.exp(-1.3 * since)), wallHeight(born), since, late, spread * 1.7);
		}
		// Trop de sprites : on espace un peu plus à l'image suivante (fondu entre niveaux, donc sans à-coup).
		if (used > BUDGET * 0.94) {
			coarse *= 1.03;
		} else if (used < BUDGET * 0.8) {
			coarse = Math.max(1, coarse * 0.995);
		}
		return used;
	}

	private void ring(int row, Shape shape, double radius, double wall, double since, float alpha, double spread) {
		if (radius < 1 || alpha <= 0.004F) {
			return;
		}
		this.row = row;
		this.shape = shape;
		this.radius = radius;
		this.wallHeight = wall;
		this.rowAge = since;
		this.rowAlpha = alpha;
		double step = Math.PI * 2 / BASE;
		for (int i = 0; i < BASE; i++) {
			double a = i * step;
			puff(a, i, 1F, spread);
			split(a, step, 1, i, spread);
		}
	}

	/** Coupe ce morceau de cercle en deux tant que ses sprites y seraient trop espacés. */
	private void split(double from, double width, int depth, int index, double spread) {
		if (depth > MAX_LEVEL) {
			return;
		}
		double mid = from + width / 2;
		double d = Math.max(1, distance(mid) - radius * width / 2);
		if (levels(d, spread) <= depth - 1) {
			return;
		}
		int id = index * 2 + 1;
		float weight = SmokeBatch.smooth((float) (levels(distance(mid), spread) - (depth - 1)));
		if (weight > 0.004F) {
			puff(mid, id * 31 + depth, weight, spread);
		}
		split(from, width / 2, depth + 1, index * 2, spread);
		split(mid, width / 2, depth + 1, id, spread);
	}

	private double distance(double angle) {
		double x = centerX + Math.cos(angle) * radius - camX;
		double z = centerZ + Math.sin(angle) * radius - camZ;
		double y = known[bin(angle)] - camY;
		return Math.sqrt(x * x + y * y + z * z);
	}

	private double spacing(double d, double spread) {
		return Math.max(wallHeight * 0.50, d * 0.042) * spread;
	}

	private double levels(double d, double spread) {
		return Math.log(Math.PI * 2 * radius / (spacing(d, spread) * BASE)) / Math.log(2);
	}

	private void puff(double angle, int id, float weight, double spread) {
		if (used >= BUDGET) {
			return;
		}
		int h0 = mix(row * 7919 + id * 104729);
		float r0 = (h0 & 0xFF) / 255F;
		float r1 = (h0 >>> 8 & 0xFF) / 255F;
		float r2 = (h0 >>> 16 & 0xFF) / 255F;
		float r3 = (h0 >>> 24 & 0xFF) / 255F;
		double nx = Math.cos(angle);
		double nz = Math.sin(angle);
		double wx = centerX + nx * radius;
		double wz = centerZ + nz * radius;
		double x = wx - camX;
		double z = wz - camZ;
		double flat = Math.sqrt(x * x + z * z);
		double d = Math.sqrt(flat * flat + (known[bin(angle)] - camY) * (known[bin(angle)] - camY));
		// Hors du champ de vision (large) : rien, et ça ne compte pas.
		double gap = Math.min(Math.PI * 2 * radius / BASE, spacing(d, spread));
		if (d > gap * 3 + 60 && (x * forward.x + (known[bin(angle)] - camY) * forward.y + z * forward.z) / d < 0.25) {
			return;
		}
		double ground = ground(wx, wz, angle) - camY;
		float size;
		double lift;
		float alpha;
		float self = batch.light.night;
		float bright;
		switch (shape) {
			case CREST -> {
				size = (float) (wallHeight * (0.27 + 0.07 * r0));
				lift = wallHeight * (0.20 + 0.10 * r1);
				alpha = 0.95F;
				bright = 1F;
			}
			case CROWN -> {
				size = (float) (wallHeight * (0.29 + 0.12 * r0));
				lift = wallHeight * (0.50 + 0.24 * r1);
				alpha = 0.92F;
				bright = 0.72F;
			}
			case BODY -> {
				size = (float) (wallHeight * (0.40 + 0.12 * r0));
				lift = wallHeight * (0.30 + 0.18 * r1);
				alpha = 0.85F;
				bright = 0.42F;
			}
			case WAKE -> {
				// La poussière gonfle, retombe et s'efface.
				float left = 1F - (float) (rowAge / WAKE_SECONDS);
				size = (float) (wallHeight * (0.34 + 0.12 * r0) * (1 + 0.16 * rowAge));
				lift = wallHeight * (0.12 + 0.30 * r1) * (0.35 + 0.65 * left);
				alpha = 0.62F * SmokeBatch.smooth(left * 1.25F) * SmokeBatch.smooth((float) (rowAge / 0.25));
				bright = 0.22F * left;
			}
			default -> {
				size = (float) (1.0 + wallHeight * 0.035);
				lift = wallHeight * 1.12;
				alpha = 0.80F;
				bright = 1F;
			}
		}
		// Étiré le long du mur : assez long pour toucher ses voisins.
		s.stretch = (float) (gap * (shape == Shape.PRESSURE ? 1.4 : 1.5));
		s.alongX = (float) -nz;
		s.alongZ = (float) nx;
		s.x = x;
		s.y = ground + lift;
		s.z = z;
		s.size = size;
		s.roll = shape == Shape.PRESSURE ? Float.NaN : r2 * 6.2832F + (float) t * 0.5F * (r0 - 0.5F);
		s.billow = (int) (r3 * SmokeTexture.BILLOWS) % SmokeTexture.BILLOWS;
		s.frame = (float) (t * (7 + 3 * r1)) + r0 * SmokeTexture.FRAMES;
		s.alpha = alpha * weight * rowAlpha;
		double ny = shape == Shape.CROWN ? 0.9 : 0.35;
		double l = 1 / Math.sqrt(1 + ny * ny);
		s.nx = (float) (nx * l);
		s.ny = (float) (ny * l);
		s.nz = (float) (nz * l);
		s.open = shape == Shape.WAKE || shape == Shape.BODY ? 0.55F : 0.95F;
		if (shape == Shape.PRESSURE) {
			s.core.set(WHITE);
			s.rim.set(WHITE);
			s.heat.set(0.34F, 0.35F, 0.37F);
			s.ground = Float.NaN;
		} else {
			s.core.set(DUST).lerp(EDGE, 0.55F * bright);
			s.rim.set(EDGE);
			// Toujours un peu clair, même la nuit : la nuit tombe à l'impact et l'onde doit se voir de loin.
			float glow = bright * (0.05F + 0.30F * self) + 0.10F * self;
			s.heat.set(glow, glow * 0.90F, glow * 0.78F);
			s.ground = (float) ground;
		}
		// Près du centre, le mur est éclairé par la boule de feu, puis par le nuage.
		float fire = (float) (Math.exp(-radius / 260) * (0.25 + 0.75 * Math.exp(-t / 3)) * (0.25 + 0.75 * self));
		s.fire.set(fire * 0.95F, fire * 0.55F, fire * 0.28F);
		if (batch.add(s)) {
			used++;
		}
	}

	private static int bin(double angle) {
		return Math.floorMod((int) (angle / (Math.PI * 2) * BINS), BINS);
	}

	/** Sol lissé : moyenne des 4 points voisins d'une grille de 8 blocs ; pas chargé : la dernière hauteur connue par là. */
	private float ground(double x, double z, double angle) {
		int gx = Mth.floor(x / GRID);
		int gz = Mth.floor(z / GRID);
		float fx = (float) (x / GRID - gx);
		float fz = (float) (z / GRID - gz);
		int bin = bin(angle);
		float a = node(gx, gz, bin);
		float b = node(gx + 1, gz, bin);
		float c = node(gx, gz + 1, bin);
		float d = node(gx + 1, gz + 1, bin);
		float y = Mth.lerp(fz, Mth.lerp(fx, a, b), Mth.lerp(fx, c, d));
		if (shape == Shape.CREST) {
			known[bin] += (y - known[bin]) * 0.2F;
		}
		return y;
	}

	private float node(int gx, int gz, int bin) {
		long key = (long) gx << 32 | gz & 0xFFFFFFFFL;
		float y = heights.get(key);
		if (Float.isNaN(y)) {
			int x = gx * GRID;
			int z = gz * GRID;
			if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
				return known[bin];
			}
			y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			heights.put(key, y);
		}
		return y;
	}

	private static int mix(int x) {
		x ^= x >>> 16;
		x *= 0x7feb352d;
		x ^= x >>> 15;
		x *= 0x846ca68b;
		return x ^ x >>> 16;
	}
}
