# NB (HD lot 2) : les textures écrites ici sont remplacées en HD par tools/textures/hd/appliquer_hd_lot2.ps1 (et appliquer_hd.ps1) : relancer ceux-ci après.
# NB (vague 8b) : certaines textures écrites ici sont remplacées en HD par tools/textures/hd/appliquer_hd.ps1 : relancer celui-ci après.
# Vague 8 (docs/PROMPT-VAGUE8.md) : toutes les textures des trois sorts, dessin original et procédural.
#   particle/  lightning_spark_0..3, dragon_scale_0..1, spectral_flame_0..5, spiral_energy_0..3 (32 x 32), drill_spark (16)
#   item/fx/   dragon_*, afterimage, katana_*, burn_mark, spectral_*, mecha_*        (16 à 128 px)
#   spell/     thunder_dragon, spectral_colossus, titan_drill                        (icônes 16 x 16)
#   particles/ *.json
# Style : pixel art à tons comptés (ombrages en 3 à 5 tons), bords lumineux, petits détails (rivets, éraflures, gravures).
# Le dessin est fait en C# (compilé à la volée) pour aller vite sur les grandes textures.
# Usage : powershell -ExecutionPolicy Bypass -File tools\textures\vague8.ps1

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$assets = (Resolve-Path (Join-Path $PSScriptRoot '..\..\src\main\resources\assets\arcanum')).Path

Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;

public class Img {
	public int W, H;
	public double[] R, G, B, A;
	public Img(int w, int h) { W = w; H = h; R = new double[w * h]; G = new double[w * h]; B = new double[w * h]; A = new double[w * h]; }
	public bool In(int x, int y) { return x >= 0 && y >= 0 && x < W && y < H; }
	public void Set(int x, int y, int rgb, double a) {
		if (!In(x, y)) return;
		int i = y * W + x; R[i] = (rgb >> 16) & 255; G[i] = (rgb >> 8) & 255; B[i] = rgb & 255; A[i] = Math.Max(0, Math.Min(1, a));
	}
	/** Dépose une couleur par-dessus (mélange « over »). */
	public void Blend(int x, int y, int rgb, double a) {
		if (!In(x, y) || a <= 0) return;
		a = Math.Min(1, a);
		int i = y * W + x;
		double na = a + A[i] * (1 - a);
		if (na <= 0) return;
		R[i] = (((rgb >> 16) & 255) * a + R[i] * A[i] * (1 - a)) / na;
		G[i] = (((rgb >> 8) & 255) * a + G[i] * A[i] * (1 - a)) / na;
		B[i] = ((rgb & 255) * a + B[i] * A[i] * (1 - a)) / na;
		A[i] = na;
	}
	/** Ajoute de la lumière (couleurs qui s'additionnent : lueurs). */
	public void Add(int x, int y, int rgb, double k) {
		if (!In(x, y) || k <= 0) return;
		int i = y * W + x;
		R[i] = Math.Min(255, R[i] + ((rgb >> 16) & 255) * k);
		G[i] = Math.Min(255, G[i] + ((rgb >> 8) & 255) * k);
		B[i] = Math.Min(255, B[i] + (rgb & 255) * k);
		A[i] = Math.Min(1, A[i] + k * 0.6);
	}
	public double Alpha(int x, int y) { return In(x, y) ? A[y * W + x] : 0; }
	public void Save(string path) {
		Directory.CreateDirectory(Path.GetDirectoryName(path));
		using (Bitmap bmp = new Bitmap(W, H, PixelFormat.Format32bppArgb)) {
			for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
				int i = y * W + x;
				int a = (int)Math.Round(A[i] * 255);
				if (a <= 3) { bmp.SetPixel(x, y, Color.FromArgb(0, 0, 0, 0)); continue; }
				bmp.SetPixel(x, y, Color.FromArgb(a, Clamp(R[i]), Clamp(G[i]), Clamp(B[i])));
			}
			bmp.Save(path, ImageFormat.Png);
		}
	}
	static int Clamp(double v) { return (int)Math.Max(0, Math.Min(255, Math.Round(v))); }
}

public static class T {
	// ---------- Outils ----------
	public static int Mix(int a, int b, double t) {
		t = Math.Max(0, Math.Min(1, t));
		int r = (int)(((a >> 16) & 255) + ((((b >> 16) & 255) - ((a >> 16) & 255)) * t));
		int g = (int)(((a >> 8) & 255) + ((((b >> 8) & 255) - ((a >> 8) & 255)) * t));
		int bl = (int)((a & 255) + (((b & 255) - (a & 255)) * t));
		return (r << 16) | (g << 8) | bl;
	}
	public static int Shade(int c, double k) {
		int r = (int)Math.Min(255, ((c >> 16) & 255) * k);
		int g = (int)Math.Min(255, ((c >> 8) & 255) * k);
		int b = (int)Math.Min(255, (c & 255) * k);
		return (r << 16) | (g << 8) | b;
	}
	static double Hash(int x, int y, int s) {
		unchecked {
			uint h = (uint)(x * 374761393 + y * 668265263 + s * 1274126177);
			h = (h ^ (h >> 13)) * 1274126177u;
			h ^= h >> 16;
			return (h & 0xFFFFFF) / (double)0xFFFFFF;
		}
	}
	static double Smooth(double t) { return t * t * (3 - 2 * t); }
	/** Bruit de valeur lissé, périodique sur {@code period} (les textures se raccordent). */
	public static double Noise(double x, double y, int period, int seed) {
		int x0 = (int)Math.Floor(x), y0 = (int)Math.Floor(y);
		double fx = Smooth(x - x0), fy = Smooth(y - y0);
		Func<int, int> w = v => ((v % period) + period) % period;
		double a = Hash(w(x0), w(y0), seed), b = Hash(w(x0 + 1), w(y0), seed);
		double c = Hash(w(x0), w(y0 + 1), seed), d = Hash(w(x0 + 1), w(y0 + 1), seed);
		return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
	}
	public static double Fbm(double x, double y, int period, int seed, int oct) {
		double s = 0, amp = 0.5, tot = 0;
		for (int o = 0; o < oct; o++) { s += Noise(x, y, period, seed + o * 31) * amp; tot += amp; x *= 2; y *= 2; period *= 2; amp *= 0.5; }
		return s / tot;
	}
	/** Ramène une valeur 0..1 à {@code n} tons (aspect pixel art). */
	public static double Q(double v, int n) { return Math.Round(Math.Max(0, Math.Min(1, v)) * (n - 1)) / (n - 1); }
	public static double Rnd(int i, int s) { return Hash(i, i * 7 + 3, s); }
	public static void Line(Img im, double x0, double y0, double x1, double y1, int c, double a, double th) {
		double len = Math.Sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0));
		int n = Math.Max(1, (int)(len * 2));
		for (int k = 0; k <= n; k++) {
			double t = k / (double)n, px = x0 + (x1 - x0) * t, py = y0 + (y1 - y0) * t;
			for (int dy = (int)Math.Floor(-th / 2); dy <= (int)Math.Floor(th / 2); dy++)
				for (int dx = (int)Math.Floor(-th / 2); dx <= (int)Math.Floor(th / 2); dx++)
					im.Blend((int)Math.Round(px + dx), (int)Math.Round(py + dy), c, a);
		}
	}
	public static void Glow(Img im, double cx, double cy, double r, int c, double k) {
		for (int y = (int)(cy - r - 1); y <= (int)(cy + r + 1); y++)
			for (int x = (int)(cx - r - 1); x <= (int)(cx + r + 1); x++) {
				double d = Math.Sqrt((x + 0.5 - cx) * (x + 0.5 - cx) + (y + 0.5 - cy) * (y + 0.5 - cy)) / r;
				if (d < 1) im.Add(x, y, c, k * (1 - d) * (1 - d));
			}
	}
	/** Contour lumineux : pixels opaques qui touchent un pixel vide. */
	public static void Rim(Img im, int c, double a) {
		bool[] edge = new bool[im.W * im.H];
		for (int y = 0; y < im.H; y++) for (int x = 0; x < im.W; x++) {
			if (im.Alpha(x, y) < 0.3) continue;
			if (im.Alpha(x - 1, y) < 0.3 || im.Alpha(x + 1, y) < 0.3 || im.Alpha(x, y - 1) < 0.3 || im.Alpha(x, y + 1) < 0.3) edge[y * im.W + x] = true;
		}
		for (int y = 0; y < im.H; y++) for (int x = 0; x < im.W; x++) if (edge[y * im.W + x]) im.Blend(x, y, c, a);
	}
	/** Bordure intérieure biseautée : haut-gauche clair, bas-droite sombre (relief d'une plaque). */
	public static void Bevel(Img im, int x0, int y0, int x1, int y1, int w, int light, int dark, double a) {
		for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
			int dl = Math.Min(x - x0, y - y0), dr = Math.Min(x1 - x, y1 - y);
			if (dl < w && dl <= dr) im.Blend(x, y, light, a);
			else if (dr < w) im.Blend(x, y, dark, a);
		}
	}
	public static void Rivet(Img im, int cx, int cy, int r, int baseC) {
		for (int y = -r; y <= r; y++) for (int x = -r; x <= r; x++) {
			double d = Math.Sqrt(x * x + y * y);
			if (d > r + 0.3) continue;
			double l = 1.15 - (x + y) / (double)(2 * r + 1) * 0.5;
			im.Set(cx + x, cy + y, Shade(baseC, l), 1);
		}
		im.Set(cx - r / 2, cy - r / 2, 0xFFFFFF, 0.9);
		im.Blend(cx + r, cy + r + 1, 0x000000, 0.35);
	}

	// ---------- Particules (32 x 32) ----------

	/** Étincelle jaune à cœur blanc : 4 à 6 rayons en zigzag, chaque image tourne et change de taille. */
	public static Img LightningSpark(int frame) {
		Img im = new Img(32, 32);
		double c = 15.5;
		int rays = 5 + frame % 2;
		double rot = frame * 0.7;
		for (int i = 0; i < rays; i++) {
			double a = rot + i * Math.PI * 2 / rays + (Rnd(i, frame) - 0.5) * 0.5;
			double len = 9 + Rnd(i + 9, frame) * 6 - frame * 0.8;
			double px = c, py = c;
			int segs = 4;
			for (int s = 1; s <= segs; s++) {
				double f = s / (double)segs;
				double side = (Rnd(i * 13 + s, frame + 5) - 0.5) * 4 * (1 - f * 0.5);
				double nx = c + Math.Cos(a) * len * f - Math.Sin(a) * side;
				double ny = c + Math.Sin(a) * len * f + Math.Cos(a) * side;
				Line(im, px, py, nx, ny, 0xFFD700, 1, f < 0.5 ? 2 : 1);
				Line(im, px, py, nx, ny, 0xFFF4A3, 0.9, 0);
				px = nx; py = ny;
			}
		}
		Glow(im, c, c, 9 - frame, 0xFFD700, 0.5);
		Glow(im, c, c, 4.5, 0xFFFFFF, 1.6);
		for (int y = 13; y <= 18; y++) for (int x = 13; x <= 18; x++) if ((x - c) * (x - c) + (y - c) * (y - c) < 6) im.Set(x, y, 0xFFFFFF, 1);
		return im;
	}

	/** Écaille en losange, claire (teintée par la couleur du sort) : bord lumineux, 4 tons, reflet. */
	public static Img DragonScale(int v) {
		Img im = new Img(32, 32);
		for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
			double dx = Math.Abs(x + 0.5 - 16) / (v == 0 ? 14.0 : 11.0), dy = Math.Abs(y + 0.5 - 16) / 15.0;
			double d = dx + dy; // losange
			if (y > 16 && v == 0) d = dx + dy * 1.15; // pointe basse un peu plus longue
			if (d > 1) continue;
			double light = 1 - (x + y - 32) / 64.0 * 0.6; // lumière d'en haut à gauche
			double tone = Q(0.55 + 0.35 * (1 - d) * light + 0.08 * Fbm(x / 6.0, y / 6.0, 6, 7 + v, 2), 5);
			im.Set(x, y, Shade(0xFFFFFF, 0.55 + tone * 0.45), 1);
			if (d > 0.86) im.Set(x, y, 0xFFFFFF, 1); // bord lumineux
			else if (d > 0.78) im.Set(x, y, Shade(0xFFFFFF, 0.62), 1); // sillon sous le bord
		}
		// nervure centrale et reflet
		for (int y = 6; y < 26; y++) im.Blend(16, y, 0xFFFFFF, 0.55);
		for (int k = 0; k < 4; k++) im.Set(10 + k, 9 + k, 0xFFFFFF, 1);
		return im;
	}

	/** Flamme violette qui s'effile en montant (6 images) : couleurs cuites (pas de teinte). */
	public static Img SpectralFlame(int frame) {
		Img im = new Img(32, 32);
		double phase = frame / 6.0 * Math.PI * 2;
		for (int y = 0; y < 32; y++) {
			double h = 1 - y / 31.0; // 0 en bas, 1 en haut
			double width = 11 * Math.Pow(1 - h, 0.7) * (1 + 0.12 * Math.Sin(phase + h * 9));
			double sway = Math.Sin(phase + h * 5) * 3 * h;
			for (int x = 0; x < 32; x++) {
				double dx = (x + 0.5 - 16 - sway) / Math.Max(0.6, width);
				double n = Fbm(x / 5.0, (y + frame * 5.3) / 5.0, 7, 41, 3);
				double d = Math.Abs(dx) + (n - 0.5) * 0.6;
				if (d > 1 || y < 2) continue;
				double core = 1 - d;
				int col = core > 0.62 ? 0xF2E6FF : core > 0.4 ? 0xE6D2FF : core > 0.2 ? 0xB57BFF : 0x7B2FBE;
				double a = Math.Min(1, 0.35 + core * 1.2) * (y > 28 ? 0.6 : 1);
				im.Set(x, y, col, a);
			}
		}
		// étincelle qui se détache en haut
		int sx = 16 + (int)(Math.Sin(phase) * 5), sy = 3 + frame % 3;
		im.Set(sx, sy, 0xE6D2FF, 1); im.Set(sx, sy + 1, 0xB57BFF, 0.8);
		return im;
	}

	/** Énergie spirale verte à cœur blanc (4 images) : un tourbillon à deux bras. */
	public static Img SpiralEnergy(int frame) {
		Img im = new Img(32, 32);
		double c = 15.5, rot = frame * Math.PI / 2;
		for (int arm = 0; arm < 2; arm++)
			for (int k = 0; k < 60; k++) {
				double t = k / 60.0;
				double a = rot + arm * Math.PI + t * Math.PI * 2.2;
				double r = 2 + t * 12.5;
				int x = (int)Math.Round(c + Math.Cos(a) * r), y = (int)Math.Round(c + Math.Sin(a) * r);
				int col = t < 0.25 ? 0xFFFFFF : t < 0.5 ? 0xB6FFD0 : t < 0.8 ? 0x3CFF7A : 0x18B04C;
				double th = t < 0.6 ? 2 : 1;
				Line(im, x, y, x + 0.4, y + 0.4, col, 1 - t * 0.45, th);
			}
		Glow(im, c, c, 10, 0x3CFF7A, 0.45);
		Glow(im, c, c, 4, 0xFFFFFF, 1.4);
		return im;
	}

	/** Étincelle de perceuse : trait orange #FF9F1C à pointe jaune-blanc (16 x 16). */
	public static Img DrillSpark() {
		Img im = new Img(16, 16);
		Line(im, 3, 12, 11, 4, 0xFF9F1C, 1, 1);
		Line(im, 8, 7, 12, 3, 0xFFE08A, 1, 0);
		Glow(im, 11.5, 4.5, 4, 0xFFF4C0, 1.2);
		im.Set(12, 3, 0xFFFFFF, 1);
		return im;
	}

	// ---------- Dragon-Tonnerre ----------

	/** Peau du dragon : écailles jaune électrique en quinconce, bords clairs, 5 tons (64 x 64). */
	public static Img DragonSkin() {
		Img im = new Img(64, 64);
		int[] tones = { 0xB06A00, 0xE09A00, 0xFFC400, 0xFFE34D, 0xFFF6B0 };
		for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
			int row = y / 8;
			double ox = (row % 2) * 4;
			double lx = ((x + ox) % 8) - 3.5, ly = (y % 8) - 2.5;
			double d = Math.Sqrt(lx * lx / 16 + ly * ly / 12);
			double n = Fbm(x / 8.0, y / 8.0, 8, 3, 3);
			int col = (x + (int)ox) / 8;
			double own = (Hash(col, row, 5) - 0.5) * 0.35; // chaque écaille a sa nuance
			double v = 0.85 - d * 0.55 + (n - 0.5) * 0.3 + own - (ly > 2 ? 0.25 : 0);
			int ti = (int)Math.Round(Q(v, 5) * 4);
			im.Set(x, y, tones[ti], 1);
			if (d > 0.95 && ly > 0) im.Set(x, y, tones[0], 1); // ombre sous chaque écaille
			if (Math.Abs(ly + 2) < 0.6 && Math.Abs(lx) < 2) im.Set(x, y, tones[4], 1); // reflet en haut de l'écaille
		}
		// veines électriques
		for (int k = 0; k < 5; k++) {
			double px = Rnd(k, 1) * 64, py = Rnd(k, 2) * 64;
			for (int s = 0; s < 6; s++) {
				double nx = px + (Rnd(k * 9 + s, 3) - 0.3) * 14, ny = py + (Rnd(k * 9 + s, 4) - 0.5) * 10;
				Line(im, px, py, nx, ny, 0xFFFFFF, 0.55, 0);
				px = nx; py = ny;
			}
		}
		return im;
	}
	/** Ventre du dragon (64 x 64) : plaques horizontales crème et or pâle, sillons sombres, reflet en haut de chaque plaque. */
	public static Img DragonBelly() {
		Img im = new Img(64, 64);
		for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
			int band = y % 10;
			double n = Fbm(x / 7.0, y / 7.0, 9, 73, 2);
			double curve = Math.Abs(x - 31.5) / 32.0; // plaques bombées : bords plus sombres
			double v = Q(0.85 - curve * 0.35 + (n - 0.5) * 0.2 - (band > 7 ? 0.3 : 0), 5);
			int c = Mix(0xC88A1E, 0xFFF3C4, v);
			if (band == 9) c = 0x6A4208;
			else if (band == 0) c = 0xFFFBE6;
			im.Set(x, y, c, 1);
		}
		return im;
	}
	public static Img Solid(int size, int c0, int c1, int seed) {
		Img im = new Img(size, size);
		for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
			double t = Q((double)y / (size - 1) * 0.7 + Fbm(x / 4.0, y / 4.0, 4, seed, 2) * 0.3, 4);
			im.Set(x, y, Mix(c0, c1, t), 1);
		}
		return im;
	}
	/** Œil blanc brillant (pupille fendue bleu pâle). */
	public static Img DragonEye() {
		Img im = new Img(16, 16);
		for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
			double d = Math.Sqrt((x - 7.5) * (x - 7.5) / 1.2 + (y - 7.5) * (y - 7.5));
			im.Set(x, y, d < 5 ? 0xFFFFFF : d < 7 ? 0xFFF6C8 : 0xFFE34D, 1);
		}
		for (int y = 4; y < 12; y++) im.Set(7, y, 0xBFE8FF, 1);
		im.Set(5, 5, 0xFFFFFF, 1);
		return im;
	}
	public static Img DragonTooth() {
		Img im = new Img(16, 16);
		for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
			double t = y / 15.0;
			im.Set(x, y, Mix(0xFFFFFF, 0xE8DCC0, Q(t * 0.8 + (x > 10 ? 0.25 : 0), 4)), 1);
		}
		return im;
	}
	public static Img DragonHorn() {
		Img im = new Img(32, 32);
		for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
			double t = 1 - y / 31.0; // haut = pointe
			double ring = (y % 6 == 0) ? 0.75 : 1;
			int c = Mix(0xE09A00, 0xFFFDE8, Q(t, 5));
			im.Set(x, y, Shade(c, ring * (x < 4 ? 1.12 : x > 26 ? 0.82 : 1)), 1);
		}
		return im;
	}
	/** Intérieur de la gueule : foudre en fusion (orange, jaune, blanc au fond). */
	public static Img DragonMouth() {
		Img im = new Img(32, 32);
		for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
			double n = Fbm(x / 6.0, y / 6.0, 6, 19, 3);
			double v = Q(n * 0.7 + (1 - Math.Abs(y - 15.5) / 16) * 0.5, 5);
			im.Set(x, y, v > 0.8 ? 0xFFFFFF : v > 0.6 ? 0xFFF4A3 : v > 0.4 ? 0xFFD700 : v > 0.2 ? 0xFF8C00 : 0xC24A00, 1);
		}
		return im;
	}

	/** Silhouette : jaune translucide, bords plus lumineux, lignes de vitesse horizontales (64 x 64). */
	public static Img Afterimage() {
		Img im = new Img(64, 64);
		for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
			int edge = Math.Min(Math.Min(x, y), Math.Min(63 - x, 63 - y));
			double streak = (Hash(0, y / 3, 77) > 0.55) ? 0.12 : 0;
			double a = edge < 3 ? 0.85 : edge < 7 ? 0.55 : 0.32 + streak;
			int c = edge < 3 ? 0xFFF4A3 : edge < 7 ? 0xFFE34D : 0xFFD700;
			im.Set(x, y, c, a);
		}
		return im;
	}

	/** Lame du katana (32 x 128) : acier, fil blanc, éclair doré gravé en zigzag, pointe en haut. */
	public static Img KatanaBlade() {
		Img im = new Img(32, 128);
		for (int y = 0; y < 128; y++) for (int x = 0; x < 32; x++) {
			int c = x < 5 ? 0xFFFFFF : x < 9 ? 0xE4E7EC : x > 27 ? 0x8E939C : 0xC8CCD4;
			double n = Fbm(x / 4.0, y / 10.0, 8, 23, 2);
			im.Set(x, y, Shade(c, 0.94 + n * 0.12), 1);
			if (x >= 9 && x <= 11 && (y / 4) % 2 == 0) im.Set(x, y, 0xF2F4F7, 1); // hamon (ligne de trempe)
		}
		double px = 18, py = 120;
		for (int s = 0; s < 14; s++) {
			double nx = 14 + (s % 2 == 0 ? 8 : 0), ny = py - 8;
			Line(im, px, py, nx, ny, 0xFFD700, 1, 2);
			Line(im, px, py, nx, ny, 0xFFF4A3, 1, 0);
			px = nx; py = ny;
		}
		return im;
	}
	/** Fourreau laqué noir à viroles dorées (32 x 128). */
	public static Img KatanaSheath() {
		Img im = new Img(32, 128);
		for (int y = 0; y < 128; y++) for (int x = 0; x < 32; x++) {
			int c = x < 4 ? 0x3A3A44 : x > 27 ? 0x0C0C10 : 0x1C1C22;
			if (y % 40 < 4 || y > 122) c = (y % 40 < 1) ? 0xFFF4A3 : 0xE8B923;
			if (x > 6 && x < 9 && y % 40 > 6) c = 0x4A4A58; // reflet de laque
			im.Set(x, y, c, 1);
		}
		return im;
	}
	public static Img KatanaTsuba() {
		Img im = new Img(32, 32);
		for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
			int edge = Math.Min(Math.Min(x, y), Math.Min(31 - x, 31 - y));
			int c = edge < 2 ? 0xFFD700 : edge < 3 ? 0xB08A00 : 0x1C1C1C;
			if (edge >= 3 && ((x + y) % 9 == 0)) c = 0x2E2E32;
			im.Set(x, y, c, 1);
		}
		return im;
	}
	/** Poignée : tressage en losanges jaune et noir (32 x 32). */
	public static Img KatanaGrip() {
		Img im = new Img(32, 32);
		for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
			int lx = (x + y) % 16, ly = (x - y + 64) % 16;
			bool band = lx < 3 || ly < 3;
			int c = band ? (lx < 1 || ly < 1 ? 0xFFE27A : 0xE8B923) : 0x141414;
			if (!band && (lx + ly) % 7 == 0) c = 0x26262A;
			im.Set(x, y, c, 1);
		}
		return im;
	}
	/** Brûlure au sol (64 x 64) : tache noire irrégulière, braises orange, bord transparent. */
	public static Img BurnMark() {
		Img im = new Img(64, 64);
		for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
			double dx = (x - 31.5) / 30, dy = (y - 31.5) / 30;
			double d = Math.Sqrt(dx * dx + dy * dy) + (Fbm(x / 9.0, y / 9.0, 8, 61, 3) - 0.5) * 0.7;
			if (d > 0.95) continue;
			double a = d > 0.75 ? (0.95 - d) / 0.2 * 0.8 : 0.92;
			int c = d < 0.35 ? 0x0A0806 : d < 0.6 ? 0x16110C : 0x2A2018;
			im.Set(x, y, c, a);
			double e = Fbm(x / 4.0, y / 4.0, 16, 62, 2);
			if (d < 0.7 && e > 0.66) im.Set(x, y, e > 0.74 ? 0xFFB040 : 0xE05A10, 1);
		}
		return im;
	}

	// ---------- Colosse spectral ----------

	/** Os spectral (64 x 64) : violet translucide, bords lilas lumineux, stries. */
	public static Img SpectralBone() {
		Img im = new Img(64, 64);
		for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
			int edge = Math.Min(Math.Min(x, y), Math.Min(63 - x, 63 - y));
			double n = Fbm(x / 7.0, y / 7.0, 8, 91, 3);
			double v = Q(0.5 + (n - 0.5) * 0.8 + (x % 16 < 2 ? -0.2 : 0), 4);
			int c = Mix(0x7B2FBE, 0xB57BFF, v);
			double a = 0.72;
			if (edge < 3) { c = 0xE6D2FF; a = 0.95; } else if (edge < 6) { c = Mix(c, 0xE6D2FF, 0.5); a = 0.85; }
			im.Set(x, y, c, a);
		}
		return im;
	}
	/** Chair de flammes (128 x 128) : intérieur sombre translucide, langues de flammes violettes qui montent. */
	/** Coque de flammes du géant (64 x 64, translucide) : langues de feu violettes qui montent, voile plus clair. */
	public static Img GiantAura() {
		Img im = new Img(64, 64);
		for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
			double n = Fbm(x / 9.0, y / 15.0, 11, 211, 4);
			double tongue = Math.Sin(x / 64.0 * Math.PI * 8 + n * 7 + y / 64.0 * 2) * 0.5 + 0.5;
			double v = tongue * 0.55 + n * 0.65 - y / 63.0 * 0.2;
			int c; double a;
			if (v > 0.95) { c = 0xF6EEFF; a = 0.75; }
			else if (v > 0.82) { c = 0xE6D2FF; a = 0.55; }
			else if (v > 0.66) { c = 0xB57BFF; a = 0.38; }
			else if (v > 0.5) { c = 0x8A3FD6; a = 0.24; }
			else { c = 0x5A1F9A; a = 0.12; }
			im.Set(x, y, c, a);
		}
		for (int i = 0; i < 64; i++) { im.Blend(i, 0, 0xE6D2FF, 0.5); im.Blend(i, 63, 0xE6D2FF, 0.5); im.Blend(0, i, 0xE6D2FF, 0.5); im.Blend(63, i, 0xE6D2FF, 0.5); }
		return im;
	}

	public static Img SpectralFlesh() {
		Img im = new Img(128, 128);
		for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
			double n = Fbm(x / 14.0, y / 22.0, 9, 101, 4);
			double tongue = Math.Sin(x / 128.0 * Math.PI * 12 + n * 6 + y / 128.0 * 3) * 0.5 + 0.5;
			double v = tongue * 0.6 + n * 0.6 - (1 - y / 127.0) * 0.15;
			int c; double a;
			if (v > 0.92) { c = 0xF2E6FF; a = 0.95; }
			else if (v > 0.8) { c = 0xE6D2FF; a = 0.9; }
			else if (v > 0.66) { c = 0xB57BFF; a = 0.82; }
			else if (v > 0.5) { c = 0x7B2FBE; a = 0.7; }
			else { c = 0x2A0A45; a = 0.6; }
			im.Set(x, y, c, a);
		}
		Rim(im, 0xE6D2FF, 0.0);
		for (int x = 0; x < 128; x++) { im.Blend(x, 0, 0xE6D2FF, 0.8); im.Blend(x, 127, 0xB57BFF, 0.6); }
		for (int y = 0; y < 128; y++) { im.Blend(0, y, 0xE6D2FF, 0.8); im.Blend(127, y, 0xB57BFF, 0.6); }
		return im;
	}
	public static Img SpectralEye() {
		Img im = new Img(16, 16);
		for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
			double d = Math.Abs(y - 7.5) / 7.5;
			im.Set(x, y, d < 0.3 ? 0xFFFFFF : d < 0.6 ? 0xFFF27A : 0xFFC400, 1);
		}
		return im;
	}
	/** Plaque d'armure spectrale (128 x 128) : bordure gravée #E6D2FF, frise, rivets, laque violette translucide. */
	public static Img SpectralArmor() {
		Img im = new Img(128, 128);
		for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
			double n = Fbm(x / 16.0, y / 16.0, 8, 111, 3);
			double lac = Q(0.45 + (1 - y / 127.0) * 0.35 + (n - 0.5) * 0.3 + ((y / 6) % 2 == 0 ? 0.04 : 0), 5);
			im.Set(x, y, Mix(0x4A1580, 0xB57BFF, lac), 0.8);
		}
		Bevel(im, 0, 0, 127, 127, 4, 0xF2E6FF, 0x2A0A45, 0.9);
		// gravure : double filet + frise de vagues
		for (int k = 0; k < 128; k++) {
			foreach (int off in new int[] { 9, 118 }) { im.Set(k, off, 0xE6D2FF, 1); im.Set(off, k, 0xE6D2FF, 1); }
			foreach (int off in new int[] { 12, 115 }) { if (k > 12 && k < 115) { im.Set(k, off, 0xC9A6FF, 1); im.Set(off, k, 0xC9A6FF, 1); } }
			int wy = 14 + (int)Math.Round(Math.Sin(k / 5.0) * 1.5);
			if (k > 14 && k < 113) { im.Set(k, wy, 0xE6D2FF, 0.9); im.Set(k, 127 - wy, 0xE6D2FF, 0.9); }
		}
		foreach (int rx in new int[] { 6, 121 }) foreach (int ry in new int[] { 6, 121 }) Rivet(im, rx, ry, 2, 0xE6D2FF);
		// emblème central : cercle et croissant gravés
		for (int a = 0; a < 360; a += 2) {
			double r = a * Math.PI / 180;
			im.Set(64 + (int)Math.Round(Math.Cos(r) * 18), 64 + (int)Math.Round(Math.Sin(r) * 18), 0xE6D2FF, 0.9);
			if (a > 200 && a < 340) im.Set(64 + (int)Math.Round(Math.Cos(r) * 11), 70 + (int)Math.Round(Math.Sin(r) * 11), 0xF2E6FF, 1);
		}
		return im;
	}
	public static Img SpectralHorn() {
		Img im = new Img(32, 32);
		for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
			double t = 1 - y / 31.0;
			im.Set(x, y, Mix(0x7B2FBE, 0xF2E6FF, Q(t * 0.8 + (x < 6 ? 0.2 : 0), 5)), 0.95);
		}
		return im;
	}
	/** Lame de flamme liquide (32 x 128) : violet à la garde, blanc à la pointe, filets de flamme qui ondulent. */
	public static Img SpectralSword() {
		Img im = new Img(32, 128);
		for (int y = 0; y < 128; y++) for (int x = 0; x < 32; x++) {
			double t = 1 - y / 127.0; // 1 = pointe (haut)
			double n = Fbm(x / 5.0, y / 9.0, 8, 131, 3);
			double flow = Math.Sin(y / 6.0 + x / 3.0 + n * 4) * 0.5 + 0.5;
			double v = Q(t * 0.75 + flow * 0.25, 6);
			int c = v > 0.85 ? 0xFFFFFF : v > 0.68 ? 0xF2E6FF : v > 0.5 ? 0xE6D2FF : v > 0.34 ? 0xB57BFF : v > 0.17 ? 0x9B4FE0 : 0x7B2FBE;
			im.Set(x, y, c, 0.9);
			if (x < 3 || x > 28) im.Set(x, y, 0xF2E6FF, 1);
		}
		return im;
	}
	/** Bouclier rond (128 x 128) : anneaux concentriques gravés, rayons, umbo central ; transparent hors du disque. */
	public static Img SpectralShield() {
		Img im = new Img(128, 128);
		for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
			double dx = x - 63.5, dy = y - 63.5, d = Math.Sqrt(dx * dx + dy * dy);
			if (d > 63) continue;
			double n = Fbm(x / 14.0, y / 14.0, 9, 141, 3);
			double light = 1 - (dx + dy) / 180.0;
			int c = Mix(0x4A1580, 0xB57BFF, Q((0.45 + (n - 0.5) * 0.3) * light, 5));
			double a = 0.82;
			if (d > 58) { c = 0xE6D2FF; a = 0.98; }
			else if (d > 55) { c = 0x7B2FBE; a = 0.9; }
			else if (Math.Abs(d - 44) < 1.2 || Math.Abs(d - 30) < 1.2) { c = 0xE6D2FF; a = 0.95; }
			else if (d > 30 && d < 44) {
				double ang = Math.Atan2(dy, dx) * 180 / Math.PI + 180;
				if (ang % 30 < 3) { c = 0xC9A6FF; a = 0.95; } // rayons gravés
			}
			if (d < 14) { c = Mix(0xF2E6FF, 0xB57BFF, Q(d / 14 + (dx + dy) / 60.0, 4)); a = 1; } // umbo
			im.Set(x, y, c, a);
		}
		return im;
	}

	// ---------- Mecha de la Foreuse titan ----------

	/** Carrosserie rouge (128 x 128) : biseau, lignes de panneaux, rivets argentés, éraflures, taches d'huile. */
	public static Img MechaPlate() {
		Img im = new Img(128, 128);
		for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
			double n = Fbm(x / 20.0, y / 20.0, 7, 151, 3);
			double v = Q(0.55 + (1 - (x + y) / 254.0) * 0.3 + (n - 0.5) * 0.25, 5);
			im.Set(x, y, Mix(0x8E1B1B, 0xF04040, v), 1);
		}
		Bevel(im, 0, 0, 127, 127, 5, 0xFF7A6E, 0x5A0E0E, 0.85);
		// panneaux
		for (int k = 6; k < 122; k++) { im.Set(k, 64, 0x5A0E0E, 1); im.Set(k, 65, 0xFF8A80, 0.6); im.Set(64, k, 0x5A0E0E, 1); im.Set(65, k, 0xFF8A80, 0.6); }
		foreach (int rx in new int[] { 10, 54, 74, 117 }) foreach (int ry in new int[] { 10, 54, 74, 117 }) Rivet(im, rx, ry, 2, 0xB8BCC4);
		// éraflures (métal qui apparaît)
		for (int k = 0; k < 14; k++) {
			double x0 = Rnd(k, 5) * 120 + 4, y0 = Rnd(k, 6) * 120 + 4, len = 4 + Rnd(k, 7) * 12, ang = -0.5 + Rnd(k, 8) * 0.4;
			Line(im, x0, y0, x0 + Math.Cos(ang) * len, y0 + Math.Sin(ang) * len, 0xD8DCE4, 0.85, 0);
			Line(im, x0, y0 + 1, x0 + Math.Cos(ang) * len, y0 + 1 + Math.Sin(ang) * len, 0x6A1010, 0.6, 0);
		}
		// taches d'huile et usure
		for (int k = 0; k < 5; k++) {
			double cx = Rnd(k, 9) * 110 + 9, cy = Rnd(k, 10) * 110 + 9, r = 3 + Rnd(k, 11) * 5;
			for (int y = (int)(cy - r); y <= (int)(cy + r * 2); y++) for (int x = (int)(cx - r); x <= (int)(cx + r); x++) {
				double dd = Math.Sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy) * (y > cy ? 0.3 : 1)) / r;
				if (dd < 1) im.Blend(x, y, 0x1A0A08, 0.55 * (1 - dd * 0.6));
			}
		}
		return im;
	}
	/** Métal des articulations (64 x 64) : argent #B8BCC4, cannelures, rivets. */
	public static Img MechaMetal() {
		Img im = new Img(64, 64);
		for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
			double n = Fbm(x / 10.0, y / 3.0, 7, 161, 2);
			double groove = (y % 8 == 0) ? 0.55 : (y % 8 == 1) ? 1.12 : 1;
			im.Set(x, y, Shade(Mix(0x7E838C, 0xD6DAE2, Q(0.5 + (n - 0.5) * 0.5 + (1 - x / 63.0) * 0.2, 5)), groove), 1);
		}
		Bevel(im, 0, 0, 63, 63, 2, 0xF0F2F6, 0x4A4E56, 0.8);
		foreach (int rx in new int[] { 5, 58 }) foreach (int ry in new int[] { 5, 58 }) Rivet(im, rx, ry, 2, 0x9EA3AC);
		return im;
	}
	/** Noyau vert de la poitrine (32 x 32) : cœur blanc, anneaux verts, cadre sombre. */
	public static Img MechaCore() {
		Img im = new Img(32, 32);
		for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
			double d = Math.Sqrt((x - 15.5) * (x - 15.5) + (y - 15.5) * (y - 15.5));
			int c = d < 4 ? 0xFFFFFF : d < 7 ? 0xB6FFD0 : d < 10 ? 0x3CFF7A : d < 12 ? 0x18B04C : d < 14 ? 0x0B3A1C : 0x2A2E34;
			im.Set(x, y, c, 1);
		}
		return im;
	}
	/** Visière jaune d'une pièce (64 x 32) : reflets en biais, lignes de balayage. */
	public static Img MechaVisor() {
		Img im = new Img(64, 32);
		for (int y = 0; y < 32; y++) for (int x = 0; x < 64; x++) {
			int c = y % 4 == 0 ? 0xE0B020 : 0xFFD23F;
			if (((x + y * 2) % 40) < 5) c = 0xFFF2B0;
			if (y < 2 || y > 29 || x < 2 || x > 61) c = 0x2A2E34;
			im.Set(x, y, c, 1);
		}
		return im;
	}
	/** Métal sombre parcouru de lignes d'énergie vertes (64 x 64). */
	public static Img MechaEnergy() {
		Img im = new Img(64, 64);
		for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) im.Set(x, y, Mix(0x24282E, 0x3A4048, Q(Fbm(x / 8.0, y / 8.0, 8, 171, 2), 4)), 1);
		foreach (int lx in new int[] { 20, 43 }) for (int y = 0; y < 64; y++) {
			im.Set(lx, y, 0xFFFFFF, 1); im.Set(lx - 1, y, 0x3CFF7A, 1); im.Set(lx + 1, y, 0x3CFF7A, 1);
			im.Blend(lx - 2, y, 0x3CFF7A, 0.45); im.Blend(lx + 2, y, 0x3CFF7A, 0.45);
		}
		for (int x = 20; x <= 43; x++) { im.Set(x, 32, 0x3CFF7A, 1); }
		return im;
	}
	/** Perceuse (64 x 64) : acier gris, rainures en spirale (diagonales), arêtes claires. */
	public static Img MechaDrill() {
		Img im = new Img(64, 64);
		for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
			int s = (x + y) % 16;
			double v = s < 3 ? 0.35 : s < 5 ? 1.0 : 0.55 + (s / 16.0) * 0.35;
			double n = Fbm(x / 6.0, y / 6.0, 10, 181, 2);
			im.Set(x, y, Shade(Mix(0x5A5E66, 0xC8CCD4, Q(v + (n - 0.5) * 0.2, 5)), 1), 1);
		}
		return im;
	}

	// ---------- Icônes de sort (16 x 16) ----------
	/** Contour pixel art : chaque pixel vide qui touche la forme devient {@code c}. */
	public static void Outline(Img im, int c) {
		bool[] o = new bool[im.W * im.H];
		for (int y = 0; y < im.H; y++) for (int x = 0; x < im.W; x++) {
			if (im.Alpha(x, y) >= 0.3) continue;
			if (im.Alpha(x - 1, y) >= 0.3 || im.Alpha(x + 1, y) >= 0.3 || im.Alpha(x, y - 1) >= 0.3 || im.Alpha(x, y + 1) >= 0.3) o[y * im.W + x] = true;
		}
		for (int y = 0; y < im.H; y++) for (int x = 0; x < im.W; x++) if (o[y * im.W + x]) im.Set(x, y, c, 1);
	}
	/** Dragon-Tonnerre : un corps en S jaune (épais, reflet clair), tête à cornes et œil blanc, étincelles. */
	public static Img IconThunderDragon() {
		Img im = new Img(16, 16);
		double[,] p = { { 2, 13 }, { 5, 12 }, { 7, 9 }, { 5, 7 }, { 7, 4 }, { 10, 3 } };
		for (int i = 0; i < p.GetLength(0) - 1; i++) Line(im, p[i, 0], p[i, 1], p[i + 1, 0], p[i + 1, 1], 0xE8A800, 1, 1);
		for (int i = 0; i < p.GetLength(0) - 1; i++) Line(im, p[i, 0], p[i, 1], p[i + 1, 0], p[i + 1, 1], 0xFFE34D, 1, 0);
		for (int y = 2; y <= 5; y++) for (int x = 9; x <= 13; x++) im.Set(x, y, y == 5 ? 0xE8A800 : 0xFFD700, 1);
		im.Set(14, 4, 0xFFD700, 1); im.Set(14, 5, 0xFF8C00, 1); // museau, gueule
		im.Set(11, 3, 0xFFFFFF, 1); // œil
		im.Set(9, 1, 0xFFF4A3, 1); im.Set(10, 1, 0xFFF4A3, 1); im.Set(8, 0, 0xFFF4A3, 1); // corne
		Outline(im, 0x4A2E00);
		im.Set(13, 9, 0xFFFFFF, 1); im.Set(12, 10, 0xFFD700, 1); im.Set(14, 10, 0xFFD700, 1); im.Set(13, 11, 0xFFD700, 1); // étincelle
		return im;
	}
	/** Colosse spectral : buste violet à cornes, yeux jaunes, aura claire. */
	public static Img IconColossus() {
		Img im = new Img(16, 16);
		for (int y = 4; y <= 14; y++) for (int x = 3; x <= 12; x++) {
			double half = y < 8 ? 2.5 + (y - 4) * 0.6 : y < 10 ? 4.6 : 5;
			if (Math.Abs(x - 7.5) > half) continue;
			int c = y < 8 ? (x < 7 ? 0xC9A6FF : 0xB57BFF) : (x < 7 ? 0x9B4FE0 : 0x7B2FBE);
			if (y == 9) c = 0xE6D2FF; // épaulière
			im.Set(x, y, c, 1);
		}
		im.Set(6, 6, 0xFFF27A, 1); im.Set(9, 6, 0xFFF27A, 1);
		im.Set(4, 3, 0xE6D2FF, 1); im.Set(3, 2, 0xE6D2FF, 1); im.Set(11, 3, 0xE6D2FF, 1); im.Set(12, 2, 0xE6D2FF, 1);
		for (int y = 11; y <= 13; y++) im.Set(7 + (y % 2), y, 0xE6D2FF, 1); // nervure du plastron
		Outline(im, 0x2A0A45);
		return im;
	}
	/** Foreuse titan : cône d'acier en spirale, poing rouge, éclats verts. */
	public static Img IconDrill() {
		Img im = new Img(16, 16);
		// cône le long de la diagonale bas-gauche → haut-droite
		for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
			double u = ((x - 4) + (11 - y)) / 2.0; // le long de l'axe (0 = base)
			double v = ((x - 4) - (11 - y)) / 2.0; // en travers
			if (u < 0 || u > 9.5) continue;
			double half = 3.2 * (1 - u / 10.0);
			if (Math.Abs(v) > half) continue;
			bool groove = ((int)Math.Floor(u * 1.2 + v * 0.8) % 2) == 0;
			im.Set(x, y, groove ? (v < 0 ? 0xE4E7EC : 0xB8BCC4) : 0x6A6E76, 1);
		}
		for (int y = 11; y <= 14; y++) for (int x = 1; x <= 4; x++) im.Set(x, y, (x + y) % 5 == 0 ? 0xFF7A6E : 0xD62828, 1);
		im.Set(2, 12, 0xB8BCC4, 1);
		Outline(im, 0x1A1A20);
		im.Set(15, 0, 0x3CFF7A, 1); im.Set(13, 0, 0xB6FFD0, 1); im.Set(15, 2, 0x3CFF7A, 1);
		return im;
	}
}
'@

function Save-Img($img, $rel) { $img.Save((Join-Path $assets $rel)) }

for ($i = 0; $i -lt 4; $i++) { Save-Img ([T]::LightningSpark($i)) "textures\particle\lightning_spark_$i.png" }
for ($i = 0; $i -lt 2; $i++) { Save-Img ([T]::DragonScale($i)) "textures\particle\dragon_scale_$i.png" }
for ($i = 0; $i -lt 6; $i++) { Save-Img ([T]::SpectralFlame($i)) "textures\particle\spectral_flame_$i.png" }
for ($i = 0; $i -lt 4; $i++) { Save-Img ([T]::SpiralEnergy($i)) "textures\particle\spiral_energy_$i.png" }
Save-Img ([T]::DrillSpark()) 'textures\particle\drill_spark.png'

$fx = 'textures\item\fx'
Save-Img ([T]::DragonSkin()) "$fx\dragon_skin.png"
Save-Img ([T]::DragonBelly()) "$fx\dragon_belly.png"
Save-Img ([T]::DragonEye()) "$fx\dragon_eye.png"
Save-Img ([T]::DragonTooth()) "$fx\dragon_tooth.png"
Save-Img ([T]::DragonHorn()) "$fx\dragon_horn.png"
Save-Img ([T]::DragonMouth()) "$fx\dragon_mouth.png"
Save-Img ([T]::Afterimage()) "$fx\afterimage.png"
Save-Img ([T]::KatanaBlade()) "$fx\katana_blade.png"
Save-Img ([T]::KatanaSheath()) "$fx\katana_sheath.png"
Save-Img ([T]::KatanaTsuba()) "$fx\katana_tsuba.png"
Save-Img ([T]::KatanaGrip()) "$fx\katana_grip.png"
Save-Img ([T]::BurnMark()) "$fx\burn_mark.png"
Save-Img ([T]::SpectralBone()) "$fx\spectral_bone.png"
Save-Img ([T]::SpectralFlesh()) "$fx\spectral_flesh.png"
Save-Img ([T]::GiantAura()) "$fx\giant_aura.png"
Save-Img ([T]::SpectralEye()) "$fx\spectral_eye.png"
Save-Img ([T]::SpectralArmor()) "$fx\spectral_armor.png"
Save-Img ([T]::SpectralHorn()) "$fx\spectral_horn.png"
Save-Img ([T]::SpectralSword()) "$fx\spectral_sword.png"
Save-Img ([T]::SpectralShield()) "$fx\spectral_shield.png"
Save-Img ([T]::MechaPlate()) "$fx\mecha_plate.png"
Save-Img ([T]::MechaMetal()) "$fx\mecha_metal.png"
Save-Img ([T]::MechaCore()) "$fx\mecha_core.png"
Save-Img ([T]::MechaVisor()) "$fx\mecha_visor.png"
Save-Img ([T]::MechaEnergy()) "$fx\mecha_energy.png"
Save-Img ([T]::MechaDrill()) "$fx\mecha_drill.png"

Save-Img ([T]::IconThunderDragon()) 'textures\spell\thunder_dragon.png'
Save-Img ([T]::IconColossus()) 'textures\spell\spectral_colossus.png'
Save-Img ([T]::IconDrill()) 'textures\spell\titan_drill.png'

# Particules : listes d'images. Les émetteurs (dragon, helix) ne s'affichent pas, ils pointent sur une image existante.
$utf8 = New-Object System.Text.UTF8Encoding $false
function Write-Particle($name, $textures) {
	$list = ($textures | ForEach-Object { """arcanum:$_""" }) -join ', '
	[IO.File]::WriteAllText((Join-Path $assets "particles\$name.json"), "{`n`t""textures"": [$list]`n}`n", $utf8)
}
Write-Particle 'lightning_spark' (0..3 | ForEach-Object { "lightning_spark_$_" })
Write-Particle 'dragon_scale' (0..1 | ForEach-Object { "dragon_scale_$_" })
Write-Particle 'dragon' @('dragon_scale_0')
Write-Particle 'spectral_flame' (0..5 | ForEach-Object { "spectral_flame_$_" })
Write-Particle 'spiral_energy' (0..3 | ForEach-Object { "spiral_energy_$_" })
Write-Particle 'helix' @('spiral_energy_0')
Write-Particle 'drill_spark' @('drill_spark')
Write-Output 'vague 8 : textures et particules écrites'
