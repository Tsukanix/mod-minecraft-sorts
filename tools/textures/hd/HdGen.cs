// Propositions de textures HD (vague 8b) : procédural pur, nos propres designs. C# 5 (Add-Type de PowerShell 5.1).
using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Imaging;

public struct M {
	public double D, R, G, B, E, A, H;
}

public class Img {
	public int W, Ht;
	public double[] R, G, B, A;
	public Img(int w, int h) { W = w; Ht = h; R = new double[w * h]; G = new double[w * h]; B = new double[w * h]; A = new double[w * h]; }
	public void Set(int x, int y, double r, double g, double b, double a) { int i = y * W + x; R[i] = r; G[i] = g; B[i] = b; A[i] = a; }
	static int B8(double v) { return Math.Max(0, Math.Min(255, (int)Math.Round(v * 255))); }
	public Bitmap Bmp() {
		var bmp = new Bitmap(W, Ht, PixelFormat.Format32bppArgb);
		var data = bmp.LockBits(new Rectangle(0, 0, W, Ht), ImageLockMode.WriteOnly, PixelFormat.Format32bppArgb);
		var px = new byte[W * Ht * 4];
		for (int i = 0; i < W * Ht; i++) { px[i * 4] = (byte)B8(B[i]); px[i * 4 + 1] = (byte)B8(G[i]); px[i * 4 + 2] = (byte)B8(R[i]); px[i * 4 + 3] = (byte)B8(A[i]); }
		System.Runtime.InteropServices.Marshal.Copy(px, 0, data.Scan0, px.Length);
		bmp.UnlockBits(data);
		return bmp;
	}
	public void Save(string path) { using (var b = Bmp()) b.Save(path, ImageFormat.Png); }
}

public class Buf {
	public int S;
	public double[] H, R, G, B, A, Sp, ER, EG, EB;
	public Buf(int s) {
		S = s; int n = s * s;
		H = new double[n]; R = new double[n]; G = new double[n]; B = new double[n]; A = new double[n]; Sp = new double[n];
		ER = new double[n]; EG = new double[n]; EB = new double[n];
		for (int i = 0; i < n; i++) A[i] = 1;
	}
	public void Alb(int i, double[] c) { R[i] = c[0]; G[i] = c[1]; B[i] = c[2]; }
	public void Em(int i, double[] c, double k) { ER[i] += c[0] * k; EG[i] += c[1] * k; EB[i] += c[2] * k; }
}

public static class Hd {
	// ------------------------------------------------------------------ outils
	public static double Cl(double v) { return v < 0 ? 0 : (v > 1 ? 1 : v); }
	public static double SS(double a, double b, double x) { double t = Cl((x - a) / (b - a)); return t * t * (3 - 2 * t); }
	public static double Mix(double a, double b, double t) { return a + (b - a) * t; }
	public static double[] C(int rgb) { return new double[] { ((rgb >> 16) & 255) / 255.0, ((rgb >> 8) & 255) / 255.0, (rgb & 255) / 255.0 }; }
	public static double[] MixC(double[] a, double[] b, double t) { return new double[] { Mix(a[0], b[0], t), Mix(a[1], b[1], t), Mix(a[2], b[2], t) }; }
	public static double[] Ramp(double t, params int[] cols) {
		t = Cl(t) * (cols.Length - 1);
		int i = Math.Min(cols.Length - 2, (int)Math.Floor(t));
		return MixC(C(cols[i]), C(cols[i + 1]), t - i);
	}
	public static double Len(double x, double y) { return Math.Sqrt(x * x + y * y); }

	// ------------------------------------------------------------------ bruit
	static int Hh(int x, int y, int s) { unchecked { int h = x * 374761393 + y * 668265263 + s * 1442695041; h = (h ^ (h >> 13)) * 1274126177; return h ^ (h >> 16); } }
	public static double Rn(int x, int y, int s) { return (Hh(x, y, s) & 0xFFFFFF) / 16777215.0; }
	static double Fade(double t) { return t * t * t * (t * (t * 6 - 15) + 10); }
	static double Grad(int xi, int yi, int s, double dx, double dy) { double a = Rn(xi, yi, s) * 6.283185307; return Math.Cos(a) * dx + Math.Sin(a) * dy; }
	public static double N(double x, double y, int s) {
		int xi = (int)Math.Floor(x), yi = (int)Math.Floor(y);
		double xf = x - xi, yf = y - yi, u = Fade(xf), v = Fade(yf);
		double a = Mix(Grad(xi, yi, s, xf, yf), Grad(xi + 1, yi, s, xf - 1, yf), u);
		double b = Mix(Grad(xi, yi + 1, s, xf, yf - 1), Grad(xi + 1, yi + 1, s, xf - 1, yf - 1), u);
		return Cl(Mix(a, b, v) * 0.75 + 0.5);
	}
	public static double Fbm(double x, double y, int o, int s) {
		double sum = 0, amp = 0.5, norm = 0, f = 1;
		for (int i = 0; i < o; i++) { sum += amp * N(x * f + i * 17.3, y * f - i * 9.1, s + i * 101); norm += amp; amp *= 0.5; f *= 2.02; }
		return sum / norm;
	}
	public static double Ridge(double x, double y, int o, int s) {
		double sum = 0, amp = 0.5, norm = 0, f = 1;
		for (int i = 0; i < o; i++) { double n = 1 - Math.Abs(N(x * f, y * f, s + i * 101) * 2 - 1); sum += amp * n * n; norm += amp; amp *= 0.5; f *= 2.02; }
		return sum / norm;
	}
	public static void Wor(double x, double y, int s, double jit, out double f1, out double f2, out int id) {
		int xi = (int)Math.Floor(x), yi = (int)Math.Floor(y); f1 = 9; f2 = 9; id = 0;
		for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
			int cx = xi + i, cy = yi + j;
			double px = cx + 0.5 + (Rn(cx, cy, s) - 0.5) * jit, py = cy + 0.5 + (Rn(cx, cy, s + 7) - 0.5) * jit;
			double d = Len(px - x, py - y);
			if (d < f1) { f2 = f1; f1 = d; id = Hh(cx, cy, s + 3); } else if (d < f2) f2 = d;
		}
	}

	// ------------------------------------------------------------------ formes (distances signées)
	public static double Seg(double x, double y, double ax, double ay, double bx, double by) {
		double pax = x - ax, pay = y - ay, bax = bx - ax, bay = by - ay;
		double h = Cl((pax * bax + pay * bay) / (bax * bax + bay * bay + 1e-12));
		return Len(pax - bax * h, pay - bay * h);
	}
	public static double Poly(double px, double py, double[] v) {
		int n = v.Length / 2;
		double d = (px - v[0]) * (px - v[0]) + (py - v[1]) * (py - v[1]);
		double s = 1;
		for (int i = 0, j = n - 1; i < n; j = i, i++) {
			double ex = v[2 * j] - v[2 * i], ey = v[2 * j + 1] - v[2 * i + 1];
			double wx = px - v[2 * i], wy = py - v[2 * i + 1];
			double t = Cl((wx * ex + wy * ey) / (ex * ex + ey * ey));
			double bx = wx - ex * t, by = wy - ey * t;
			d = Math.Min(d, bx * bx + by * by);
			bool c1 = py >= v[2 * i + 1], c2 = py < v[2 * j + 1], c3 = ex * wy > ey * wx;
			if ((c1 && c2 && c3) || (!c1 && !c2 && !c3)) s = -s;
		}
		return s * Math.Sqrt(d);
	}
	/** Distance à une polyligne (points x,y à la suite) ; t = position relative (0..1) du point le plus proche. */
	public static double Line(double x, double y, double[] p, out double t) {
		double best = 1e9, total = 0, acc = 0; t = 0;
		for (int i = 0; i + 3 < p.Length; i += 2) total += Len(p[i + 2] - p[i], p[i + 3] - p[i + 1]);
		for (int i = 0; i + 3 < p.Length; i += 2) {
			double ax = p[i], ay = p[i + 1], bx = p[i + 2], by = p[i + 3];
			double l = Len(bx - ax, by - ay);
			double h = Cl(((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / (l * l + 1e-12));
			double d = Len(x - ax - (bx - ax) * h, y - ay - (by - ay) * h);
			if (d < best) { best = d; t = (acc + h * l) / (total + 1e-12); }
			acc += l;
		}
		return best;
	}
	public static double[] Bolt(int seed, double ax, double ay, double bx, double by, int levels, double rough) {
		var pts = new List<double>(); pts.Add(ax); pts.Add(ay); pts.Add(bx); pts.Add(by);
		double amp = rough;
		for (int l = 0; l < levels; l++) {
			var next = new List<double>();
			for (int i = 0; i + 3 < pts.Count; i += 2) {
				double x0 = pts[i], y0 = pts[i + 1], x1 = pts[i + 2], y1 = pts[i + 3];
				double mx = (x0 + x1) / 2, my = (y0 + y1) / 2, nx = -(y1 - y0), ny = x1 - x0;
				double off = (Rn(i, l, seed) - 0.5) * 2 * amp;
				next.Add(x0); next.Add(y0); next.Add(mx + nx * off); next.Add(my + ny * off);
			}
			next.Add(pts[pts.Count - 2]); next.Add(pts[pts.Count - 1]);
			pts = next; amp *= 0.55;
		}
		return pts.ToArray();
	}
	/** Glyphe : marche aléatoire de 4 à 5 traits sur une grille 3 × 3, plus un trait isolé (coordonnées 0..1). */
	public static double[] Glyph(int seed) {
		var seg = new List<double>();
		int gx = (int)(Rn(seed, 1, 3) * 3), gy = (int)(Rn(seed, 2, 3) * 3);
		int n = 4 + (int)(Rn(seed, 3, 3) * 2);
		for (int k = 0; k < n; k++) {
			int nx = gx, ny = gy;
			for (int tries = 0; tries < 8 && nx == gx && ny == gy; tries++) {
				nx = Math.Max(0, Math.Min(2, gx + (int)Math.Floor(Rn(seed, 10 + k * 7 + tries, 5) * 3) - 1));
				ny = Math.Max(0, Math.Min(2, gy + (int)Math.Floor(Rn(seed, 50 + k * 7 + tries, 5) * 3) - 1));
			}
			seg.Add(gx / 2.0); seg.Add(gy / 2.0); seg.Add(nx / 2.0); seg.Add(ny / 2.0);
			gx = nx; gy = ny;
		}
		double sx = (int)(Rn(seed, 90, 3) * 3) / 2.0;
		seg.Add(sx); seg.Add(Rn(seed, 91, 3) > 0.5 ? 0.0 : 1.0); seg.Add(Math.Min(1, sx + 0.5)); seg.Add(Rn(seed, 91, 3) > 0.5 ? 0.0 : 1.0);
		return seg.ToArray();
	}
	/** Glyphe assez chargé pour être lisible seul (particule) : on ajoute des traits tant qu'il est trop court ou trop plat. */
	public static double[] RichGlyph(int seed) {
		var seg = new List<double>();
		for (int extra = 0; extra < 6; extra++) {
			var g = Glyph(seed + extra * 131);
			for (int i = 0; i + 3 < g.Length; i += 4) if (Len(g[i] - g[i + 2], g[i + 1] - g[i + 3]) > 1e-6) for (int j = 0; j < 4; j++) seg.Add(g[i + j]);
			double len = 0, minX = 9, maxX = -9, minY = 9, maxY = -9;
			for (int i = 0; i + 3 < seg.Count; i += 4) {
				len += Len(seg[i] - seg[i + 2], seg[i + 1] - seg[i + 3]);
				minX = Math.Min(minX, Math.Min(seg[i], seg[i + 2])); maxX = Math.Max(maxX, Math.Max(seg[i], seg[i + 2]));
				minY = Math.Min(minY, Math.Min(seg[i + 1], seg[i + 3])); maxY = Math.Max(maxY, Math.Max(seg[i + 1], seg[i + 3]));
			}
			if (len >= 2.6 && maxX - minX >= 0.99 && maxY - minY >= 0.99) break;
		}
		return seg.ToArray();
	}
	public static double GlyphDist(double u, double v, double[] g) {
		double d = 9;
		for (int i = 0; i + 3 < g.Length; i += 4) d = Math.Min(d, Seg(u, v, g[i], g[i + 1], g[i + 2], g[i + 3]));
		return d;
	}

	// ------------------------------------------------------------------ éclairage
	static readonly double[] L = Norm3(-0.5, -0.62, 0.6);
	static double[] Norm3(double x, double y, double z) { double l = Math.Sqrt(x * x + y * y + z * z); return new double[] { x / l, y / l, z / l }; }
	public static void Light(double nx, double ny, double nz, double shin, out double diff, out double spec) {
		double l = Math.Sqrt(nx * nx + ny * ny + nz * nz); nx /= l; ny /= l; nz /= l;
		diff = Math.Max(0, nx * L[0] + ny * L[1] + nz * L[2]);
		double hx = L[0], hy = L[1], hz = L[2] + 1, hl = Math.Sqrt(hx * hx + hy * hy + hz * hz);
		spec = Math.Pow(Math.Max(0, (nx * hx + ny * hy + nz * hz) / hl), shin);
	}
	public static double[] Blur(double[] src, int w, int h, int r) {
		double[] a = (double[])src.Clone(), b = new double[a.Length];
		for (int pass = 0; pass < 3; pass++) {
			for (int y = 0; y < h; y++) {
				double acc = 0;
				for (int k = -r; k <= r; k++) if (k >= 0 && k < w) acc += a[y * w + k];
				for (int x = 0; x < w; x++) {
					b[y * w + x] = acc / (2 * r + 1);
					int add = x + r + 1, rem = x - r;
					if (add < w) acc += a[y * w + add];
					if (rem >= 0) acc -= a[y * w + rem];
				}
			}
			for (int x = 0; x < w; x++) {
				double acc = 0;
				for (int k = -r; k <= r; k++) if (k >= 0 && k < h) acc += b[k * w + x];
				for (int y = 0; y < h; y++) {
					a[y * w + x] = acc / (2 * r + 1);
					int add = y + r + 1, rem = y - r;
					if (add < h) acc += b[add * w + x];
					if (rem >= 0) acc -= b[rem * w + x];
				}
			}
		}
		return a;
	}
	public static Img Finish(Buf b, double k, double shin) {
		int s = b.S; var im = new Img(s, s);
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			int i = y * s + x;
			int xl = Math.Max(0, x - 1), xr = Math.Min(s - 1, x + 1), yu = Math.Max(0, y - 1), yd = Math.Min(s - 1, y + 1);
			double dhx = (b.H[y * s + xr] - b.H[y * s + xl]) * 0.5, dhy = (b.H[yd * s + x] - b.H[yu * s + x]) * 0.5;
			double diff, spec; Light(-dhx * k, -dhy * k, 1, shin, out diff, out spec);
			double sh = 0.3 + 0.85 * diff;
			im.Set(x, y, b.R[i] * sh + b.Sp[i] * spec + b.ER[i], b.G[i] * sh + b.Sp[i] * spec + b.EG[i], b.B[i] * sh + b.Sp[i] * spec + b.EB[i], b.A[i]);
		}
		return im;
	}

	// ------------------------------------------------------------------ matériaux des modèles
	public static Img DragonSkin(int s) {
		var b = new Buf(s); double sw = s / 8.0, rh = s / 12.0;
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			int i = y * s + x, r0 = (int)Math.Floor(y / rh);
			double lx = 0, ly = 1, e = 1; int rowSel = r0, idSel = 0; bool found = false;
			for (int r = r0 - 3; r <= r0 && !found; r++) {
				double off = (((r % 2) + 2) % 2) * 0.5, cy = r * rh; int i0 = (int)Math.Floor(x / sw - off);
				for (int c = i0 - 1; c <= i0 + 1; c++) {
					double cx = (c + off + 0.5) * sw, dx = (x - cx) / (sw * 0.62), dy = (y - cy) / (rh * 2.3);
					if (dy < -0.05) continue;
					double ee = dx * dx + dy * dy;
					if (ee <= 1) { found = true; lx = dx; ly = dy; e = ee; rowSel = r; idSel = c; break; }
				}
			}
			double shadow = 1;
			{
				int r = rowSel - 1; double off = (((r % 2) + 2) % 2) * 0.5, cy = r * rh; int i0 = (int)Math.Floor(x / sw - off);
				for (int c = i0 - 1; c <= i0 + 1; c++) {
					double cx = (c + off + 0.5) * sw, dx = (x - cx) / (sw * 0.62), dy = (y - cy) / (rh * 2.3);
					if (dy < 0) continue;
					shadow = Math.Min(shadow, 0.3 + 0.7 * SS(1.0, 1.4, dx * dx + dy * dy));
				}
			}
			double dome = Math.Sqrt(Math.Max(0, 1 - e));
			double keel = 0.25 * Math.Max(0, 1 - Math.Abs(lx) * 2.2) * SS(0, 0.6, ly);
			double tint = 0.85 + 0.3 * Rn(idSel, rowSel, 5), micro = Fbm(x / 6.0, y / 6.0, 3, 11);
			b.H[i] = (dome * 0.8 + keel) * rh * 0.35 + micro * 1.2;
			double t = Cl(dome * 0.7 + 0.18 + keel * 0.4) * tint * shadow;
			b.Alb(i, Ramp(t * (0.85 + 0.3 * micro), 0x2A1504, 0x6B420A, 0xB57D12, 0xE8B52A, 0xFFE07A));
			b.Sp[i] = 0.55 * shadow;
			double vein = (1 - shadow) * SS(0.5, 0.8, Fbm(x / 18.0, y / 18.0, 4, 23));
			b.Em(i, C(0xFFF4B0), vein * 1.3);
		}
		return Finish(b, 1.0, 28);
	}

	public static Img DragonBelly(int s) {
		var b = new Buf(s); double band = s / 9.0;
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			int i = y * s + x; double t = (y % band) / band; int bi = (int)(y / band);
			double prof = Math.Pow(Math.Sin(Math.PI * Math.Min(1, t * 1.08)), 0.6);
			double curve = 1 - Math.Pow((x - s / 2.0) / (s * 0.6), 2) * 0.3;
			double wr = Fbm(x / 30.0, y / 4.0, 4, 31);
			b.H[i] = prof * band * 0.3 * curve + wr * 2;
			b.Alb(i, Ramp(Cl(prof * 0.8 + 0.1) * (0.85 + 0.2 * wr) * (0.92 + 0.16 * Rn(bi, 0, 4)), 0x4A3510, 0xA88A48, 0xE2CB8A, 0xFFF1C8));
			b.Sp[i] = 0.35;
		}
		return Finish(b, 1.0, 20);
	}

	public static Img MechaMetal(int s) {
		var b = new Buf(s);
		var scr = new List<double>();
		for (int k = 0; k < 32; k++) {
			double x0 = Rn(k, 0, 201) * s, y0 = Rn(k, 1, 201) * s, ang = -0.6 + (Rn(k, 2, 201) - 0.5) * 1.0, l = 8 + Rn(k, 3, 201) * 40;
			scr.Add(x0); scr.Add(y0); scr.Add(x0 + Math.Cos(ang) * l); scr.Add(y0 + Math.Sin(ang) * l);
		}
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			int i = y * s + x; double px = x % 128, py = y % 96;
			double dE = Math.Min(Math.Min(px, 128 - px), Math.Min(py, 96 - py));
			double h = SS(0, 5, dE) * 3;
			double dr = 99;
			foreach (double cxr in new double[] { 7, 121 }) for (int k = 0; k < 5; k++) dr = Math.Min(dr, Len(px - cxr, py - (7 + k * 20.5)));
			foreach (double cyr in new double[] { 7, 89 }) for (int k = 0; k < 7; k++) dr = Math.Min(dr, Len(px - (7 + k * 19), py - cyr));
			if (dr < 3.5) h += Math.Sqrt(1 - (dr / 3.5) * (dr / 3.5)) * 3;
			double rivetShadow = dr >= 3.5 && dr < 5 ? 0.75 : 1;
			var paint = C(0xB3201E); double var1 = 0.85 + 0.2 * Fbm(x / 50.0, y / 50.0, 4, 41);
			double grime = Fbm(x / 25.0, y / 25.0, 5, 43), ao = 0.55 + 0.45 * SS(0, 4, dE);
			double[] col = new double[] { paint[0] * var1, paint[1] * var1, paint[2] * var1 };
			col = MixC(col, C(0x3A1410), SS(0.55, 0.8, grime) * 0.5);
			double sp = 0.35;
			double chipN = Fbm(x / 9.0, y / 9.0, 4, 47);
			if (dE < 12 && chipN > 0.6 + dE * 0.012) { col = C(0x6D7276); h -= 0.6; sp = 0.7; }
			double sd = 9;
			for (int k = 0; k + 3 < scr.Count; k += 4) sd = Math.Min(sd, Seg(x, y, scr[k], scr[k + 1], scr[k + 2], scr[k + 3]));
			double sc = 1 - SS(0.2, 0.9, sd);
			col = MixC(col, C(0xC9CED3), sc * 0.85); h -= sc * 0.3; sp = Mix(sp, 0.9, sc);
			for (int c = 0; c < 3; c++) col[c] *= ao * rivetShadow;
			b.H[i] = h; b.Alb(i, col); b.Sp[i] = sp;
		}
		return Finish(b, 0.9, 35);
	}

	public static Img MechaDrill(int s) {
		var b = new Buf(s);
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			int i = y * s + x; double g = (x * 0.55 + y) / 22.0, ph = g - Math.Floor(g);
			double prof = Math.Pow(Math.Sin(Math.PI * ph), 0.7);
			double streak = N((x - 0.55 * y) / 80.0, (x * 0.55 + y) / 1.5, 211) * 0.6 + Fbm(x / 20.0, y / 20.0, 3, 213) * 0.4;
			b.H[i] = prof * 6 + streak;
			b.Alb(i, Ramp(Cl(0.25 + prof * 0.55 + (streak - 0.5) * 0.5), 0x2F353B, 0x6C757E, 0xAEB7C0, 0xEEF3F6));
			b.Sp[i] = 0.9;
			b.Em(i, C(0x3CFF7A), Math.Pow(1 - prof, 6) * 0.55);
		}
		return Finish(b, 0.8, 45);
	}

	public static Img IceCrystal(int s) {
		var b = new Buf(s);
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			int i = y * s + x; double f1, f2, g1, g2, h1, h2; int id, id2, id3;
			Wor(x / 48.0, y / 48.0, 61, 1, out f1, out f2, out id);
			Wor(x / 19.0, y / 19.0, 67, 1, out g1, out g2, out id2);
			Wor(x / 7.0, y / 7.0, 79, 1, out h1, out h2, out id3);
			double crack1 = 1 - SS(0, 0.035, f2 - f1), crack2 = (1 - SS(0, 0.05, g2 - g1)) * 0.5;
			double depth = Fbm(x / 70.0, y / 70.0, 5, 71), cloud = Fbm(x / 14.0, y / 14.0, 4, 73);
			var col = Ramp(Cl(depth * 0.9 + cloud * 0.25 - 0.1 + crack1 * 0.6 + crack2 * 0.4), 0x123E78, 0x2F78C0, 0x7CC4F0, 0xD8F3FF, 0xFFFFFF);
			if (h1 < 0.08 && Rn(id3, 2, 5) > 0.85) col = MixC(col, C(0xFFFFFF), 0.7);
			double facet = ((Rn(id, 0, 3) - 0.5) * x + (Rn(id, 1, 3) - 0.5) * y) * 0.12;
			b.H[i] = depth * 10 - crack1 * 2 - crack2 + facet;
			b.Alb(i, col); b.Sp[i] = 0.9;
			b.A[i] = Cl(0.62 + 0.25 * crack1 + 0.12 * cloud);
			b.Em(i, C(0x9FE7FF), 0.08);
		}
		return Finish(b, 0.6, 60);
	}

	public static Img SpectralFlame(int s, int[] ramp) {
		var b = new Buf(s);
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			int i = y * s + x; double u = x / (double)s * 3.2, v = y / (double)s * 3.2;
			double q1 = Fbm(u, v, 4, 81), q2 = Fbm(u + 5.2, v + 1.3, 4, 83);
			double r = Fbm(u + 3.5 * q1, v + 3.5 * q2, 5, 85);
			double inten = SS(0.38, 0.78, r), flick = Ridge(u * 2 + q1, v * 2, 4, 87);
			b.Alb(i, C(0)); b.Em(i, Ramp(Cl(inten * 0.85 + flick * 0.25), ramp), 1);
			b.A[i] = Cl(SS(0.3, 0.65, r) * 0.9 + flick * 0.1);
		}
		return Finish(b, 0, 1);
	}

	public static Img SpectralArmor(int s) {
		var b = new Buf(s);
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			int i = y * s + x; double pxm = x % 64, pym = y % 64;
			double dE = Math.Min(Math.Min(pxm, 64 - pxm), Math.Min(pym, 64 - pym));
			double h = SS(0, 6, dE) * 4;
			double brushed = N(x / 90.0, y / 1.2, 91) * 0.6 + Fbm(x / 40.0, y / 40.0, 3, 93) * 0.4;
			var col = Ramp(0.3 + brushed * 0.5, 0x120A20, 0x2B1A45, 0x4E3478, 0x8A6BB8);
			var g = Glyph((x / 64) * 7 + (y / 64) * 13 + 5);
			double d = GlyphDist((pxm - 16) / 32.0, (pym - 16) / 32.0, g) * 32;
			if (d < 2.2) h -= (2.2 - d) * 0.8;
			b.H[i] = h; b.Alb(i, col); b.Sp[i] = 0.6;
			b.Em(i, C(0xC08CFF), SS(2.6, 0.6, d) * 1.1);
		}
		return Finish(b, 1.0, 30);
	}

	public static Img KatanaBlade(int s) {
		var b = new Buf(s);
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			int i = y * s + x; double ty = y / (double)s;
			double hamon = 0.6 + 0.05 * Math.Sin(x / 14.0) + 0.04 * Math.Sin(x / 5.3 + 1) + 0.05 * (Fbm(x / 30.0, 0.5, 3, 101) - 0.5);
			double shinogi = 0.32;
			double grain = N(x / 70.0, y / 2.0, 103) * 0.6 + N(x / 25.0, y / 1.2, 105) * 0.4;
			double[] col;
			if (ty < shinogi) col = Ramp(0.2 + grain * 0.6, 0x2E343B, 0x4A525B, 0x737D87);
			else if (ty < hamon) col = Ramp(0.2 + grain * 0.6, 0x5E6770, 0x8A939C, 0xAAB3BB);
			else {
				double mist = SS(0, 0.06, ty - hamon);
				col = Ramp(0.4 + mist * 0.5 + grain * 0.1, 0xB4BCC3, 0xDDE3E8, 0xF6F8FA);
			}
			double nioi = Math.Abs(ty - hamon) < 0.025 && Rn(x, y, 107) > 0.9 ? 0.35 : 0;
			col = MixC(col, C(0xFFFFFF), nioi + (ty > 0.96 ? 0.35 : 0));
			double hgt = ty < shinogi ? 4 + 2 * ty / shinogi : 6 * (1 - (ty - shinogi) / (1 - shinogi));
			b.H[i] = hgt * 12 + grain * 0.5; b.Alb(i, col); b.Sp[i] = 0.9;
		}
		return Finish(b, 1.0, 60);
	}

	// Lune : relief des cratères (hauteur, bord brillant)
	static double MoonH(double dx, double dy, out double rim) {
		double hc = 0; rim = 0;
		double[] scales = { 5, 11, 23 }, amps = { 0.6, 0.35, 0.18 };
		for (int k = 0; k < 3; k++) {
			double f1, f2; int id;
			Wor(dx * scales[k] + 10, dy * scales[k] + 10, 300 + k, 0.9, out f1, out f2, out id);
			if (Rn(id, 2, 9) < 0.45) continue;
			double rad = 0.18 + 0.22 * Rn(id, 1, 9), t = f1 / rad;
			if (t < 1) hc -= amps[k] * (1 - t * t) * 0.8;
			double rr = Math.Exp(-Math.Pow((t - 1) / 0.18, 2));
			hc += amps[k] * rr * 0.5; rim = Math.Max(rim, rr * (1 - k * 0.25));
		}
		return hc;
	}
	public static Img MoonDisc(int s) { return MoonDisc(s, 0.88); }
	public static Img MoonDisc(int s, double frac) {
		var im = new Img(s, s); double cx = s / 2.0, R = s * 0.5 * frac;
		double[] L2 = Norm3(-0.62, -0.45, 0.65);
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			double dx = (x + 0.5 - cx) / R, dy = (y + 0.5 - cx) / R, r = Len(dx, dy);
			if (r > 1) {
				double a = 0.45 * Math.Exp(-(r - 1) * 9);
				var hc = C(0xBFD8FF); im.Set(x, y, hc[0], hc[1], hc[2], a); continue;
			}
			double nz = Math.Sqrt(Math.Max(0, 1 - r * r)), rim, rimx, rimy, e = 0.004;
			double h0 = MoonH(dx, dy, out rim), hx = MoonH(dx + e, dy, out rimx) - MoonH(dx - e, dy, out rimx), hy = MoonH(dx, dy + e, out rimy) - MoonH(dx, dy - e, out rimy);
			double ghx = hx / (2 * e) * 0.012, ghy = hy / (2 * e) * 0.012;
			double nx = dx - ghx, ny = dy - ghy, nn = Math.Sqrt(nx * nx + ny * ny + nz * nz);
			double diff = Math.Max(0, (nx * L2[0] + ny * L2[1] + nz * L2[2]) / nn);
			double maria = SS(0.45, 0.62, Fbm(dx * 1.6 + 3, dy * 1.6 + 1, 5, 111));
			double fine = Fbm(dx * 9, dy * 9, 4, 113);
			var alb = Ramp(Cl(0.62 - maria * 0.35 + fine * 0.2 + rim * 0.15 + h0 * 0.05), 0x4A4F58, 0x8C929C, 0xC8CDD4, 0xF0F2F5);
			var earth = C(0x203048);
			double sh = 0.06 + 1.05 * diff;
			im.Set(x, y, alb[0] * sh + earth[0] * 0.12, alb[1] * sh + earth[1] * 0.12, alb[2] * sh + earth[2] * 0.12, SS(1.0, 0.985, r));
		}
		return im;
	}

	public static Img SunDisc(int s) { return SunDisc(s, 0.76); }
	public static Img SunDisc(int s, double frac) {
		var im = new Img(s, s); double cx = s / 2.0, R = s * 0.5 * frac;
		double[][] spots = { new double[] { 0.3, -0.2, 0.09 }, new double[] { -0.25, 0.35, 0.06 }, new double[] { 0.05, 0.12, 0.04 } };
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			double dx = (x + 0.5 - cx) / R, dy = (y + 0.5 - cx) / R, r = Len(dx, dy), ang = Math.Atan2(dy, dx);
			if (r > 1) {
				double streamer = Ridge(ang * 2.5 + 7, r * 1.5, 4, 121);
				double a = Math.Exp(-(r - 1) * 4.5) * (0.55 + 0.45 * streamer);
				var cc = Ramp(Cl(a * 1.4), 0xFF4A00, 0xFF8A00, 0xFFD060, 0xFFF6D0);
				im.Set(x, y, cc[0], cc[1], cc[2], Cl(a * 1.1)); continue;
			}
			double mu = Math.Sqrt(Math.Max(0, 1 - r * r)), limb = 0.42 + 0.58 * Math.Pow(mu, 0.55);
			double f1, f2; int id; Wor(dx * 22 + 5, dy * 22 + 5, 123, 1, out f1, out f2, out id);
			double gran = 0.74 + 0.26 * SS(0, 0.25, f2 - f1);
			double spot = 1;
			foreach (var sp in spots) {
				double d = Len(dx - sp[0], dy - sp[1]) / sp[2];
				if (d < 0.5) spot = Math.Min(spot, 0.12);
				else if (d < 1) spot = Math.Min(spot, 0.5 + 0.15 * Math.Sin(Math.Atan2(dy - sp[1], dx - sp[0]) * 23) + 0.35 * SS(0.5, 1, d));
			}
			double fac = (1 - mu) * SS(0.6, 0.8, Fbm(dx * 6, dy * 6, 4, 125)) * 0.25;
			double I = Cl(limb * gran * spot + fac);
			var c = Ramp(I, 0x7A1800, 0xD84A00, 0xFF8A00, 0xFFC23A, 0xFFF4C0, 0xFFFFFF);
			im.Set(x, y, c[0], c[1], c[2], SS(1.0, 0.99, r));
		}
		return im;
	}

	public static Img BlackHole(int s, int[] ramp, double tilt) {
		var im = new Img(s, s); double cx = s / 2.0;
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			double dx = (x + 0.5 - cx) / cx, dy = (y + 0.5 - cx) / cx, r = Len(dx, dy);
			double ex = dx, ey = dy / tilt, rd = Len(ex, ey), ang = Math.Atan2(ey, ex);
			double swirl = ang + 3.0 / Math.Max(0.15, rd);
			double disk = SS(0.24, 0.32, rd) * SS(0.98, 0.5, rd) * (0.35 + 0.65 * Fbm(Math.Cos(swirl) * 2 + rd * 5, Math.Sin(swirl) * 2 + rd * 3, 5, 131));
			disk *= 1 - 0.55 * Math.Cos(ang);
			double hole = r < 0.2 ? 1 : SS(0.205, 0.2, r);
			double photon = Math.Exp(-Math.Pow((r - 0.215) / 0.012, 2));
			double lens = dy < 0 ? SS(0.2, 0.26, r) * SS(0.42, 0.28, r) * 0.6 * (0.5 + 0.5 * Fbm(ang * 3, r * 9, 3, 133)) : 0;
			double front = dy > 0 ? disk : 0, back = dy <= 0 ? disk : 0;
			double I = Cl(back * (1 - hole) + lens * (1 - hole) + photon * 0.9);
			I = Math.Max(I, front);
			var c = Ramp(I, ramp);
			double a = Cl(Math.Max(Math.Max(I * 1.2, hole), 0));
			double k = hole * (1 - Cl(front * 1.5));
			im.Set(x, y, c[0] * (1 - k), c[1] * (1 - k), c[2] * (1 - k), a);
		}
		return im;
	}

	// ------------------------------------------------------------------ cercles magiques (3 couches, comme en jeu)
	public static Img[] Circle(int s, int c1, int c2, int seed, int star, int stepK, int glyphs, int inner) {
		return Circle(s, c1, c2, seed, star, stepK, glyphs, inner, null);
	}

	// Motifs du cœur, propres à chaque sort (lot 2) : polylignes et cercles, en coordonnées -1..1 (dans r < 0,5).
	static void Chev(List<double[]> L, double cx, double cy, double ang, double sz) {
		double dx = Math.Cos(ang), dy = Math.Sin(ang), px = -dy, py = dx;
		L.Add(new double[] { cx - dx * sz * 0.5 + px * sz * 0.6, cy - dy * sz * 0.5 + py * sz * 0.6, cx + dx * sz * 0.5, cy + dy * sz * 0.5,
			cx - dx * sz * 0.5 - px * sz * 0.6, cy - dy * sz * 0.5 - py * sz * 0.6 });
	}
	/** Hexagone fermé (7 points), centre (cx, cy), rayon r, tourné de rot. */
	static double[] HexPath(double cx, double cy, double r, double rot) {
		var p = new double[14];
		for (int k = 0; k <= 6; k++) { double a = rot + Math.PI / 3 * k; p[2 * k] = cx + r * Math.Cos(a); p[2 * k + 1] = cy + r * Math.Sin(a); }
		return p;
	}
	static void StarPoly(List<double[]> L, int n, int step, double r, double rot) {
		for (int k = 0; k < n; k++) {
			double a = rot + 2 * Math.PI * k / n, b = rot + 2 * Math.PI * ((k + step) % n) / n;
			L.Add(new double[] { r * Math.Cos(a), r * Math.Sin(a), r * Math.Cos(b), r * Math.Sin(b) });
		}
	}
	static double[] Closed(Func<double, double[]> f, int n) {
		var p = new double[(n + 1) * 2];
		for (int i = 0; i <= n; i++) { var q = f(i / (double)n); p[2 * i] = q[0]; p[2 * i + 1] = q[1]; }
		return p;
	}
	static double[] Turned(double[] p, double a, double ox, double oy) {
		var q = new double[p.Length]; double c = Math.Cos(a), s = Math.Sin(a);
		for (int i = 0; i < p.Length; i += 2) { q[i] = ox + p[i] * c - p[i + 1] * s; q[i + 1] = oy + p[i] * s + p[i + 1] * c; }
		return q;
	}
	public static void MotifShapes(string m, List<double[]> L, List<double[]> R) {
		switch (m) {
			case "arrows":
				for (int d = 0; d < 4; d++) { double a = d * Math.PI / 2; foreach (double rr in new double[] { 0.2, 0.3, 0.4 }) Chev(L, Math.Cos(a) * rr, Math.Sin(a) * rr, a, 0.09); }
				R.Add(new double[] { 0, 0, 0.07 }); R.Add(new double[] { 0, 0, 0.025 }); break;
			case "septagram": StarPoly(L, 5, 2, 0.24, -Math.PI / 2); R.Add(new double[] { 0, 0, 0.27 }); R.Add(new double[] { 0, 0, 0.06 }); break;
			case "hexdots":
				foreach (double rr in new double[] { 0.07, 0.15, 0.23 }) R.Add(new double[] { 0, 0, rr });
				for (int k = 0; k < 12; k++) { double a = 2 * Math.PI * k / 12; R.Add(new double[] { 0.36 * Math.Cos(a), 0.36 * Math.Sin(a), 0.025 }); }
				break;
			case "twelve": StarPoly(L, 12, 5, 0.42, -Math.PI / 2); R.Add(new double[] { 0, 0, 0.12 }); R.Add(new double[] { 0, 0, 0.05 }); break;
			case "rosette":
				for (int k = 0; k < 6; k++) { double a = 2 * Math.PI * k / 6; R.Add(new double[] { 0.13 * Math.Cos(a), 0.13 * Math.Sin(a), 0.13 }); }
				R.Add(new double[] { 0, 0, 0.27 }); R.Add(new double[] { 0, 0, 0.02 });
				for (int k = 0; k < 8; k++) L.Add(Turned(new double[] { 0.3, 0, 0.33, -0.025, 0.48, 0, 0.33, 0.025, 0.3, 0 }, 2 * Math.PI * k / 8 + Math.PI / 8, 0, 0));
				break;
			case "petals":
				for (int k = 0; k < 5; k++) L.Add(Turned(Closed(t => { double u = t < 0.5 ? t * 2 : 2 - t * 2, side = t < 0.5 ? 1 : -1; return new double[] { 0.06 + u * 0.36, side * 0.09 * Math.Sin(Math.PI * u) }; }, 40), -Math.PI / 2 + 2 * Math.PI * k / 5, 0, 0));
				R.Add(new double[] { 0, 0, 0.07 }); break;
			case "cracks":
				for (int k = 0; k < 9; k++) { double a = 2 * Math.PI * k / 9; L.Add(Bolt(900 + k, 0.08 * Math.Cos(a), 0.08 * Math.Sin(a), 0.48 * Math.Cos(a), 0.48 * Math.Sin(a), 4, 0.12)); }
				R.Add(new double[] { 0, 0, 0.08 }); R.Add(new double[] { 0, 0, 0.03 }); break;
			case "orbits":
				for (int k = 0; k < 3; k++) L.Add(Turned(Closed(t => new double[] { 0.42 * Math.Cos(t * 2 * Math.PI), 0.14 * Math.Sin(t * 2 * Math.PI) }, 72), k * Math.PI / 3, 0, 0));
				R.Add(new double[] { 0, 0, 0.04 }); break;
			case "flames":
				for (int k = 0; k < 3; k++) L.Add(Turned(Closed(t => { double a = t * 2 * Math.PI; return new double[] { -Math.Cos(a) * 0.15, Math.Sin(a) * Math.Pow(Math.Sin(a / 2), 1.6) * 0.09 }; }, 60), -Math.PI / 2 + 2 * Math.PI * k / 3, 0.2 * Math.Cos(-Math.PI / 2 + 2 * Math.PI * k / 3), 0.2 * Math.Sin(-Math.PI / 2 + 2 * Math.PI * k / 3)));
				R.Add(new double[] { 0, 0, 0.06 }); break;
			case "waves":
				L.Add(Closed(t => { double a = t * 2 * Math.PI; return new double[] { Math.Sin(a) * Math.Pow(Math.Sin(a / 2), 1.4) * 0.11, -0.05 + Math.Cos(a) * 0.17 }; }, 60));
				foreach (double rr in new double[] { 0.24, 0.32, 0.4 }) L.Add(Closed(t => { double a = 0.35 + t * (Math.PI - 0.7); return new double[] { Math.Cos(a) * rr, 0.06 + Math.Sin(a) * rr * 0.6 }; }, 30));
				break;
			case "spiral3":
				for (int k = 0; k < 3; k++) L.Add(Closed(t => { double a = 2 * Math.PI * k / 3 + t * 3.6, rr = 0.05 + t * 0.4; return new double[] { Math.Cos(a) * rr, Math.Sin(a) * rr }; }, 50));
				R.Add(new double[] { 0, 0, 0.04 }); break;
			case "chevrons_down":
				foreach (double cy in new double[] { -0.24, -0.04, 0.16 }) Chev(L, 0, cy, Math.PI / 2, 0.2);
				L.Add(new double[] { 0, -0.44, 0, 0.42 }); R.Add(new double[] { 0, 0.42, 0.03 }); break;
			case "crosshair":
				R.Add(new double[] { 0, 0, 0.22 }); R.Add(new double[] { 0, 0, 0.04 });
				for (int k = 0; k < 4; k++) { double a = k * Math.PI / 2; L.Add(new double[] { 0.1 * Math.Cos(a), 0.1 * Math.Sin(a), 0.46 * Math.Cos(a), 0.46 * Math.Sin(a) }); double b = a + Math.PI / 4; L.Add(new double[] { 0.18 * Math.Cos(b), 0.18 * Math.Sin(b), 0.27 * Math.Cos(b), 0.27 * Math.Sin(b) }); }
				break;
			case "sigils":
				StarPoly(L, 5, 2, 0.2, -Math.PI / 2);
				for (int k = 0; k < 4; k++) { double a = Math.PI / 4 + k * Math.PI / 2, cx = 0.36 * Math.Cos(a), cy = 0.36 * Math.Sin(a); R.Add(new double[] { cx, cy, 0.07 }); L.Add(new double[] { cx - 0.045, cy, cx + 0.045, cy }); L.Add(new double[] { cx, cy - 0.045, cx, cy + 0.045 }); }
				break;
			case "star8": StarPoly(L, 8, 3, 0.32, -Math.PI / 2); R.Add(new double[] { 0, 0, 0.09 }); R.Add(new double[] { 0, 0, 0.03 }); break;
			case "clock":
				for (int k = 0; k < 12; k++) { double a = 2 * Math.PI * k / 12, r0 = k % 3 == 0 ? 0.34 : 0.39; L.Add(new double[] { r0 * Math.Cos(a), r0 * Math.Sin(a), 0.46 * Math.Cos(a), 0.46 * Math.Sin(a) }); }
				L.Add(new double[] { 0, 0, 0, -0.3 }); L.Add(new double[] { 0, 0, 0.2, 0.08 }); R.Add(new double[] { 0, 0, 0.035 }); break;
			case "bolt":
				L.Add(new double[] { 0.06, -0.45, -0.16, 0.04, -0.01, 0.04, -0.1, 0.45, 0.17, -0.08, 0.02, -0.08, 0.14, -0.45, 0.06, -0.45 }); break;
			case "vortex":
				L.Add(Closed(t => { double a = t * 2.3 * 2 * Math.PI, rr = 0.03 * Math.Pow(0.45 / 0.03, t); return new double[] { Math.Cos(a) * rr, Math.Sin(a) * rr }; }, 120));
				R.Add(new double[] { 0, 0, 0.03 }); break;
			case "bulwark": // vague 15 : Rempart de mana (double hexagone, rayons, gouttes de mana)
				L.Add(HexPath(0, 0, 0.33, 0)); L.Add(HexPath(0, 0, 0.33, Math.PI / 6));
				for (int k = 0; k < 8; k++) {
					double a = Math.PI / 4 * k;
					L.Add(new double[] { 0.12 * Math.Cos(a), 0.12 * Math.Sin(a), 0.29 * Math.Cos(a), 0.29 * Math.Sin(a) });
					R.Add(new double[] { 0.42 * Math.Cos(a + Math.PI / 8), 0.42 * Math.Sin(a + Math.PI / 8), 0.035 });
				}
				R.Add(new double[] { 0, 0, 0.12 }); R.Add(new double[] { 0, 0, 0.05 });
				break;
			case "aegis": // vague 10 : Égide (hexagones imbriqués, rayons, petites alvéoles)
				L.Add(HexPath(0, 0, 0.34, 0)); L.Add(HexPath(0, 0, 0.2, Math.PI / 6));
				for (int k = 0; k < 6; k++) {
					double a = Math.PI / 3 * k;
					L.Add(new double[] { 0.07 * Math.Cos(a), 0.07 * Math.Sin(a), 0.2 * Math.Cos(a), 0.2 * Math.Sin(a) });
					L.Add(HexPath(0.41 * Math.Cos(a + Math.PI / 6), 0.41 * Math.Sin(a + Math.PI / 6), 0.045, 0));
				}
				R.Add(new double[] { 0, 0, 0.07 }); R.Add(new double[] { 0, 0, 0.025 });
				break;
			case "eye":
				L.Add(Closed(t => { double x = -0.4 + 0.8 * t; return new double[] { x, 0.42 - Math.Sqrt(0.3364 - x * x) }; }, 40));
				L.Add(Closed(t => { double x = -0.4 + 0.8 * t; return new double[] { x, -0.42 + Math.Sqrt(0.3364 - x * x) }; }, 40));
				R.Add(new double[] { 0, 0, 0.12 });
				L.Add(Closed(t => new double[] { 0.03 * Math.Cos(t * 2 * Math.PI), 0.1 * Math.Sin(t * 2 * Math.PI) }, 40));
				break;
		}
	}

	public static Img[] Circle(int s, int c1, int c2, int seed, int star, int stepK, int glyphs, int inner, string motif) {
		var mL = new List<double[]>(); var mR = new List<double[]>();
		if (motif != null) MotifShapes(motif, mL, mR);
		var lines = new double[3][];
		for (int l = 0; l < 3; l++) lines[l] = new double[s * s];
		double px2 = 2.0 / s;
		var starPts = new double[star * 2];
		for (int k = 0; k < star; k++) { double th = -Math.PI / 2 + 2 * Math.PI * k / star; starPts[2 * k] = 0.77 * Math.Cos(th); starPts[2 * k + 1] = 0.77 * Math.Sin(th); }
		var inPts = new double[inner * 2];
		for (int k = 0; k < inner; k++) { double th = Math.PI / 2 + 2 * Math.PI * k / inner; inPts[2 * k] = 0.52 * Math.Cos(th); inPts[2 * k + 1] = 0.52 * Math.Sin(th); }
		var center = Glyph(seed * 31 + 7);
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			int i = y * s + x;
			double dx = (x + 0.5) * px2 - 1, dy = (y + 0.5) * px2 - 1, r = Len(dx, dy), a = Math.Atan2(dy, dx);
			if (r > 1) continue;
			// couche 0 : anneau extérieur, graduations, bande de glyphes
			double d0 = 9;
			d0 = Math.Min(d0, Math.Abs(r - 0.965) - 0.006);
			d0 = Math.Min(d0, Math.Abs(r - 0.935) - 0.0025);
			d0 = Math.Min(d0, Math.Abs(r - 0.80) - 0.004);
			double tick = 2 * Math.PI / 96, al = (a + Math.PI) % tick - tick / 2;
			if (r > 0.935 && r < 0.965) d0 = Math.Min(d0, Math.Abs(al) * r - 0.0018);
			if (r > 0.81 && r < 0.925) {
				double u = (a + Math.PI) / (2 * Math.PI) * glyphs; int sector = (int)Math.Floor(u); u -= sector;
				double arcW = 2 * Math.PI * 0.8675 / glyphs, gh = 0.08;
				double gu = (u - 0.5) * arcW / gh + 0.5, gv = (0.905 - r) / gh;
				var g = Glyph(seed * 100 + sector);
				d0 = Math.Min(d0, GlyphDist((gu - 0.15) / 0.7, (gv - 0.12) / 0.76, g) * gh * 0.72 - 0.0035);
				// petits points entre les glyphes
				d0 = Math.Min(d0, Len((u - 0.0) * arcW, r - 0.8675) - 0.006);
			}
			// couche 1 : étoile et polygone intérieur
			double d1 = 9;
			for (int k = 0; k < star; k++) {
				int j = (k + stepK) % star;
				d1 = Math.Min(d1, Seg(dx, dy, starPts[2 * k], starPts[2 * k + 1], starPts[2 * j], starPts[2 * j + 1]) - 0.003);
			}
			d1 = Math.Min(d1, Math.Abs(r - 0.77) - 0.003);
			for (int k = 0; k < star; k++) d1 = Math.Min(d1, Math.Abs(Len(dx - starPts[2 * k], dy - starPts[2 * k + 1]) - 0.035) - 0.0025);
			// couche 2 : cœur
			double d2 = 9;
			for (int k = 0; k < inner; k++) {
				int j = (k + 1) % inner;
				d2 = Math.Min(d2, Seg(dx, dy, inPts[2 * k], inPts[2 * k + 1], inPts[2 * j], inPts[2 * j + 1]) - 0.0035);
			}
			d2 = Math.Min(d2, Math.Abs(r - 0.52) - 0.003);
			if (motif == null) {
				d2 = Math.Min(d2, Math.Abs(r - 0.30) - 0.006);
				d2 = Math.Min(d2, Math.Abs(r - 0.27) - 0.002);
				for (int k = 0; k < 8; k++) {
					double th = 2 * Math.PI * k / 8 + Math.PI / 8;
					d2 = Math.Min(d2, Math.Abs(Len(dx - 0.41 * Math.Cos(th), dy - 0.41 * Math.Sin(th)) - 0.045) - 0.0025);
				}
				if (r < 0.25) d2 = Math.Min(d2, GlyphDist((dx + 0.16) / 0.32, (dy + 0.16) / 0.32, center) * 0.32 - 0.006);
			} else if (r < 0.52) {
				double tt;
				foreach (var pl in mL) d2 = Math.Min(d2, Line(dx, dy, pl, out tt) - 0.0045);
				foreach (var rc in mR) d2 = Math.Min(d2, Math.Abs(Len(dx - rc[0], dy - rc[1]) - rc[2]) - 0.004);
			}
			lines[0][i] = Cl(0.5 - d0 / px2);
			lines[1][i] = Cl(0.5 - d1 / px2);
			lines[2][i] = Cl(0.5 - d2 / px2);
		}
		var core = MixC(C(0xFFFFFF), C(c1), 0.3); var glowC = C(c2);
		var res = new Img[3];
		for (int l = 0; l < 3; l++) {
			var g1 = Blur(lines[l], s, s, Math.Max(1, s / 110)); var g2 = Blur(lines[l], s, s, Math.Max(2, s / 32));
			var im = new Img(s, s);
			for (int i = 0; i < s * s; i++) {
				double ln = lines[l][i], gl = Cl(g1[i] * 1.8 + g2[i] * 1.2);
				double rr = core[0] * ln + glowC[0] * gl, gg = core[1] * ln + glowC[1] * gl, bb = core[2] * ln + glowC[2] * gl;
				double a = Cl(Math.Max(ln, gl * 0.9));
				double k = a > 0 ? 1 / Math.Max(1e-6, a) : 0;
				im.R[i] = Cl(rr * k); im.G[i] = Cl(gg * k); im.B[i] = Cl(bb * k); im.A[i] = a;
			}
			res[l] = im;
		}
		return res;
	}

	// ------------------------------------------------------------------ couches autour des disques du ciel
	/** Soleil volé, couche « ring » : couronne blanche (teintée en jeu), filaments, derrière le disque. */
	public static Img SunCorona(int s) {
		var im = new Img(s, s); double c = s / 2.0;
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			double dx = (x + 0.5 - c) / c, dy = (y + 0.5 - c) / c, r = Len(dx, dy), ang = Math.Atan2(dy, dx);
			double fil = Ridge(Math.Cos(ang) * 3 + 11, Math.Sin(ang) * 3 + r * 1.5, 4, 801);
			double a = r < 0.62 ? 0.6 : Math.Exp(-(r - 0.62) * 6) * (0.45 + 0.55 * fil) * 0.75;
			im.Set(x, y, 1, 1, 1, Cl(a * SS(1.0, 0.9, r)));
		}
		return im;
	}
	/** Soleil volé, couche « runes » : rayons fins de longueurs variées (teintés en jeu). */
	public static Img SunRays(int s) {
		var im = new Img(s, s); double c = s / 2.0; int n = 28;
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			double dx = (x + 0.5 - c) / c, dy = (y + 0.5 - c) / c, r = Len(dx, dy), ang = Math.Atan2(dy, dx) + Math.PI;
			double seg = 2 * Math.PI / n; int k = (int)Math.Floor(ang / seg); double la = ang - (k + 0.5) * seg;
			double len = 0.74 + 0.22 * Rn(k, 0, 811), wid = 0.004 + 0.004 * Rn(k, 1, 811);
			double ray = Math.Exp(-Math.Pow(la * r / wid, 2)) * SS(0.6, 0.68, r) * SS(len, len - 0.2, r);
			double ring = Math.Exp(-Math.Pow((r - 0.67) / 0.006, 2)) * 0.5;
			im.Set(x, y, 1, 1, 1, Cl(ray + ring));
		}
		return im;
	}
	/** Lune volée, couche « ring » : halo froid et anneau de halo (comme le halo de 22° autour de la vraie lune). */
	public static Img MoonHalo(int s) {
		var im = new Img(s, s); double c = s / 2.0; var cold = C(0xBFD8FF); var warm = C(0xFFE6D6);
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			double dx = (x + 0.5 - c) / c, dy = (y + 0.5 - c) / c, r = Len(dx, dy);
			double glow = 0.42 * SS(1.0, 0.55, r), ring = Math.Exp(-Math.Pow((r - 0.965) / 0.014, 2)) * 0.55;
			double inner = Math.Exp(-Math.Pow((r - 0.952) / 0.008, 2)) * 0.25;
			double a = Cl(glow + ring + inner);
			var col = MixC(cold, warm, Cl(inner / Math.Max(1e-3, a)));
			im.Set(x, y, col[0], col[1], col[2], a);
		}
		return im;
	}
	/** Lune volée, couche « runes » : paillettes de givre en couronne. */
	public static Img MoonSparkles(int s) {
		var im = new Img(s, s); double c = s / 2.0; var col = C(0xE8F4FF);
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			double dx = (x + 0.5 - c) / c, dy = (y + 0.5 - c) / c, r = Len(dx, dy);
			double f1, f2; int id; Wor(dx * 16 + 40, dy * 16 + 40, 821, 1, out f1, out f2, out id);
			double a = 0;
			if (r > 0.7 && r < 0.99 && Rn(id, 1, 823) > 0.72) {
				double px = dx * 16 + 40, py = dy * 16 + 40; double cx = Math.Floor(px), cy = Math.Floor(py);
				double ox = px - (cx + 0.5 + (Rn((int)cx, (int)cy, 821) - 0.5)), oy = py - (cy + 0.5 + (Rn((int)cx, (int)cy, 828) - 0.5));
				double size = 0.5 + Rn(id, 2, 823);
				a = Math.Exp(-(ox * ox + oy * oy) / (0.004 * size)) + (Math.Exp(-Math.Abs(oy) / 0.02) * Math.Exp(-Math.Abs(ox) * 6 / size) + Math.Exp(-Math.Abs(ox) / 0.02) * Math.Exp(-Math.Abs(oy) * 6 / size)) * 0.6;
				a *= SS(0.7, 0.76, r) * SS(0.99, 0.94, r);
			}
			im.Set(x, y, col[0], col[1], col[2], Cl(a));
		}
		return im;
	}

	// ------------------------------------------------------------------ particules (fond transparent, lumière additive)
	public static Img Particle(string kind, int s, int tint) { return Particle(kind, s, tint, 0); }
	/** Particule ; {@code frame} : variante (étincelle qui scintille, flamme qui ondule, éclair différent…). */
	public static Img Particle(string kind, int s, int tint, int frame) {
		var im = new Img(s, s); var tc = C(tint);
		int fs = frame * 13;
		double[] bolt = kind == "lightning" ? Bolt(7 + fs, 0.52, 0.02, 0.46, 0.98, 6, 0.22) : null;
		double[] br1 = kind == "lightning" ? Bolt(9 + fs, 0.49, 0.35 + frame * 0.05, 0.82 - frame * 0.06, 0.62, 4, 0.25) : null;
		double[] br2 = kind == "lightning" ? Bolt(11 + fs, 0.47, 0.6 - frame * 0.04, 0.2 + frame * 0.05, 0.85, 4, 0.25) : null;
		double rot = kind == "spark" && frame == 1 ? Math.PI / 4 : kind == "petal" && frame == 1 ? 0.45 : 0;
		double spikeK = kind == "spark" ? (frame == 0 ? 1 : frame == 1 ? 0.75 : 0.45) : 1;
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			double u0 = (x + 0.5) / s - 0.5, v0 = (y + 0.5) / s - 0.5;
			double u = Math.Cos(rot) * u0 - Math.Sin(rot) * v0 + 0.5, v = Math.Sin(rot) * u0 + Math.Cos(rot) * v0 + 0.5;
			double dx = u - 0.5, dy = v - 0.5, r = Len(dx, dy), ang = Math.Atan2(dy, dx);
			if (kind == "spiral") ang += frame * (2 * Math.PI / 3) / 4;
			double I = 0, white = 0, a;
			double[] col = tc;
			switch (kind) {
				case "spark": {
					double core = Math.Exp(-r * r / 0.0035);
					double spikes = (Math.Exp(-Math.Abs(dy) / 0.012) * Math.Exp(-Math.Abs(dx) * 5 / spikeK) + Math.Exp(-Math.Abs(dx) / 0.012) * Math.Exp(-Math.Abs(dy) * 5 / spikeK)) * Math.Sqrt(spikeK);
					double diag = (Math.Exp(-Math.Abs(dx - dy) / 0.01) + Math.Exp(-Math.Abs(dx + dy) / 0.01)) * Math.Exp(-r * 9) * 0.5;
					I = Cl(spikes + diag + Math.Exp(-r * r / 0.03) * 0.35); white = core; break;
				}
				case "flame": case "spectral_flame": {
					double w = 0.7 * (1 - 0.06 * (frame % 3)) * Math.Sqrt(Math.Max(0, v - 0.06)) * (1.12 - v);
					double wob = (Fbm(u * 5, v * 4 - 3 + frame * 0.35, 4, 141) - 0.5) * 0.16 * (1 - v);
					double f = SS(w, w * 0.25, Math.Abs(dx + wob)) * SS(0.04, 0.32, v) * SS(1.0, 0.8, v);
					double turb = Fbm(u * 7, v * 5 + frame * 0.3, 4, 143);
					I = Cl(f * (0.6 + 0.6 * turb));
					col = kind == "flame" ? Ramp(I * (0.5 + 0.5 * v), 0x6A0A00, 0xE03A00, 0xFF8A1A, 0xFFD060, 0xFFFBE0)
						: Ramp(I * (0.5 + 0.5 * v), 0x22063F, 0x5A1AA8, 0x9B4DFF, 0xD8B8FF, 0xFFFFFF);
					break;
				}
				case "ice": {
					double[] pts = frame == 0 ? new double[] { 0.5, 0.04, 0.68, 0.26, 0.66, 0.78, 0.5, 0.96, 0.34, 0.78, 0.32, 0.26 }
						: new double[] { 0.56, 0.1, 0.74, 0.34, 0.64, 0.82, 0.46, 0.92, 0.28, 0.7, 0.34, 0.3 };
					double d = Poly(u, v, pts);
					double cov = Cl(0.5 - d * s);
					double side = u < 0.5 + (v - 0.5) * 0.04 ? 0.55 : 0.95;
					double edge = Math.Exp(-Math.Abs(d) * s * 0.6) * cov;
					double ridge = Math.Exp(-Math.Abs(u - 0.5) * s * 0.5);
					double cl = Fbm(u * 8, v * 8, 3, 151);
					col = Ramp(Cl(side * 0.6 + ridge * 0.3 + edge * 0.4 + cl * 0.2), 0x1B4F8F, 0x5FA8E0, 0xBFE8FF, 0xFFFFFF);
					I = cov * (0.75 + 0.25 * edge); white = 0; break;
				}
				case "lightning": {
					double t, d = Math.Min(Line(u, v, bolt, out t), Math.Min(Line(u, v, br1, out t) * 1.4, Line(u, v, br2, out t) * 1.4));
					white = Math.Exp(-Math.Pow(d / 0.008, 2));
					I = Cl(Math.Exp(-d / 0.035) * 0.8 + white); break;
				}
				case "petal": {
					double t = Cl((0.92 - v) / 0.84);
					double w = (frame == 1 ? 0.23 : 0.27) * Math.Pow(Math.Sin(Math.PI * Math.Min(1, t * 0.95 + 0.05)), 0.75) * (1 - 0.15 * Math.Exp(-Math.Pow((t - 1) / 0.08, 2)));
					double d = Math.Abs(dx) - w;
					double cov = Cl(0.5 - d * s) * (v > 0.06 && v < 0.93 ? 1 : 0);
					double vein = Math.Exp(-Math.Abs(dx) * s * 0.35) * 0.25;
					col = Ramp(Cl(0.3 + t * 0.6 - vein + Fbm(u * 10, v * 10, 3, 161) * 0.15), 0xC2185B, 0xF06292, 0xFFB7D5, 0xFFF0F6);
					double dome = w > 0 ? Math.Sqrt(Cl(1 - Math.Pow(dx / w, 2))) : 0;
					col = MixC(col, C(0xFFFFFF), Cl((-dx - dy) * dome * 0.6));
					I = cov; break;
				}
				case "spiral": {
					double arm = Math.Cos(3 * (ang - 2.4 * Math.Log(Math.Max(1e-3, r * 2))));
					I = Cl(Math.Pow(Math.Max(0, arm), 5) * SS(0.48, 0.18, r) * SS(0.02, 0.1, r) * 1.3 + Math.Exp(-r * r / 0.004) * 0.8);
					white = Math.Pow(Math.Max(0, arm), 18) * SS(0.4, 0.15, r); break;
				}
				case "arc": {
					double t, fil = 9;
					for (int k = 0; k < 3; k++) {
						double ak0 = k * 2.1 + frame;
						fil = Math.Min(fil, Line(u, v, Bolt(300 + k + fs, 0.5, 0.5, 0.5 + Math.Cos(ak0) * 0.4, 0.5 + Math.Sin(ak0) * 0.4, 3, 0.25), out t));
					}
					white = Math.Exp(-r * r / 0.004);
					I = Cl(Math.Exp(-r * r / 0.03) * 0.7 + Math.Exp(-fil / 0.012) * 0.6 * SS(0.45, 0.1, r));
					break;
				}
				case "slash": {
					double outer = Len(dx, v - 0.66) - 0.44, inner = Len(dx, v - 0.84) - 0.43;
					double band = Cl(0.5 - outer * s) * Cl(0.5 + inner * s) * SS(0.62, 0.5, v);
					double lead = Math.Exp(-Math.Abs(outer) * s * 0.35);
					double streak = 0.75 + 0.25 * Math.Sin(Len(dx, v - 0.72) * 160);
					I = Cl(band * (0.8 + 0.6 * lead) * streak * SS(0.48, 0.3, Math.Abs(dx)) * 2.4);
					white = band * lead * 0.9 * SS(0.4, 0.1, Math.Abs(dx)); break;
				}
				case "scale": {
					double hw = frame == 0 ? 0.4 : 0.32;
					double d = Poly(u, v, new double[] { 0.5, 0.06, 0.5 + hw, 0.5, 0.5, 0.94, 0.5 - hw, 0.5 });
					double cov = Cl(0.5 - d * s);
					double keel = Math.Exp(-Math.Abs(dx) * s * 0.25) * 0.35;
					double light = Cl(0.55 - dx * 0.8 - dy * 0.9) + Math.Exp(-Len(dx + 0.12, dy + 0.18) * 9) * 0.6;
					double rim = Math.Exp(-Math.Abs(d) * s * 0.4) * 0.5;
					col = Ramp(Cl(light * 0.7 + keel + rim + Fbm(u * 12, v * 12, 3, 331) * 0.15), 0x3A3A3A, 0x9A9A9A, 0xE0E0E0, 0xFFFFFF);
					I = cov; break;
				}
				case "drill": {
					double t; double d = Line(u, v, new double[] { 0.14, 0.86, 0.86, 0.14 }, out t);
					double w = 0.012 + 0.05 * Math.Pow(t, 2);
					double f = Math.Exp(-Math.Pow(d / w, 2)) * SS(0.0, 0.3, t);
					col = Ramp(t, 0x5A0A00, 0xD83A00, 0xFF9A2A, 0xFFE8A0);
					I = Cl(f * 1.2); white = f * SS(0.75, 0.95, t); break;
				}
				case "hex": { // vague 10 : alvéole de l'Égide (contour hexagonal lumineux, intérieur à peine voilé)
					double qx = Math.Abs(dx), qy = Math.Abs(dy);
					double hd = Math.Max(qx * 0.866025 + qy * 0.5, qy);
					double d = hd - 0.34, inner = hd - 0.2;
					white = Math.Exp(-Math.Pow(d / 0.022, 2)) * 0.9;
					I = Cl(Math.Exp(-Math.Abs(d) / 0.05) * 0.55 + white + (d < 0 ? 0.14 : 0) + Math.Exp(-Math.Pow(inner / 0.02, 2)) * 0.25 * (1 - frame * 0.5));
					break;
				}
				case "rune": {
					var g = RichGlyph(frame * 17 + 3);
					double d = GlyphDist((u - 0.15) / 0.7, (v - 0.15) / 0.7, g) * 0.7;
					white = Math.Exp(-Math.Pow(d / 0.02, 2));
					I = Cl(Math.Exp(-d / 0.05) * 0.55 + white); break;
				}
				case "rock": {
					var pts = new double[14];
					for (int k = 0; k < 7; k++) { double ak = 2 * Math.PI * k / 7 + frame, rr = 0.3 + 0.12 * Rn(k, frame, 341); pts[2 * k] = 0.5 + Math.Cos(ak) * rr; pts[2 * k + 1] = 0.5 + Math.Sin(ak) * rr; }
					double d = Poly(u, v, pts);
					double cov = Cl(0.5 - d * s);
					double facet = Rn((int)Math.Floor((ang + Math.PI) / (2 * Math.PI) * 5 + frame), frame, 343);
					double tex = Fbm(u * 10 + frame, v * 10, 4, 345);
					double crack = Math.Exp(-Math.Abs(Fbm(u * 4 + frame, v * 4, 3, 347) - 0.5) * 60) * 0.5;
					col = Ramp(Cl(0.25 + facet * 0.35 + tex * 0.35 - crack + Cl(-dx - dy) * 0.4), 0x202020, 0x707070, 0xB8B8B8, 0xF0F0F0);
					I = cov; break;
				}
				case "wisp": {
					double ten = Fbm(Math.Cos(ang) * 2 + 5, Math.Sin(ang) * 2 + r * 4, 4, 351);
					double rim = Math.Exp(-Math.Pow((r - 0.2) / 0.035, 2));
					double halo = Math.Exp(-(r - 0.2) / (0.04 + 0.2 * ten * ten)) * SS(0.18, 0.22, r) * (0.5 + ten);
					double coreA = SS(0.2, 0.17, r);
					I = Cl(rim + halo * 0.7); white = rim * 0.6;
					a = Cl(Math.Max(Math.Max(I, white), coreA));
					double kk2 = a > 0 ? 1 / a : 0;
					im.Set(x, y, Cl((col[0] * I + white) * kk2), Cl((col[1] * I + white) * kk2), Cl((col[2] * I + white) * kk2), a);
					continue;
				}
				case "wind": {
					double cy2 = 0.5 + 0.06 * Math.Sin(Math.PI * u) - 0.03;
					double w = 0.055 * Math.Sin(Math.PI * Cl(u * 1.05 - 0.02));
					double f = Math.Exp(-Math.Pow((v - cy2) / Math.Max(0.004, w), 2)) * (0.55 + 0.45 * Fbm(u * 6 + frame, 1, 3, 361));
					I = Cl(f * 1.4 * SS(0.0, 0.25, u) * SS(1.0, 0.7, u)); white = I * 0.5; break;
				}
				// ---------- vague 11 : remplaçantes lisses des particules de Minecraft ----------
				case "glow": { // lueur ronde : cœur blanc, halo qui s'éteint en douceur jusqu'au bord
					double edge = SS(0.5, 0.3, r);
					I = Cl((Math.Exp(-r * r / 0.012) + Math.Exp(-r * r / 0.05) * 0.45) * edge);
					white = Math.Exp(-r * r / 0.0025) * 0.9; break;
				}
				case "glint": { // éclat : point brillant, quatre rayons fins et courts, halo doux
					double rr = frame == 1 ? 0.7 : 1.0;
					double qx = frame == 1 ? (dx - dy) * 0.7071 : dx, qy = frame == 1 ? (dx + dy) * 0.7071 : dy;
					double spikes = (Math.Exp(-Math.Abs(qy) / 0.01) * Math.Exp(-Math.Abs(qx) * 7 / rr) + Math.Exp(-Math.Abs(qx) / 0.01) * Math.Exp(-Math.Abs(qy) * 7 / rr)) * 0.8;
					I = Cl((spikes + Math.Exp(-r * r / 0.006) + Math.Exp(-r * r / 0.035) * 0.35) * SS(0.5, 0.35, r));
					white = Math.Exp(-r * r / 0.0018); break;
				}
				case "puff": { // bouffée : boule cotonneuse aux bords effilochés, éclairée par le haut
					double sd = 601 + frame * 37;
					double warp = (Fbm(u * 2.2 + frame * 1.7, v * 2.2, 3, (int)sd) - 0.5) * 0.22;
					double lobes = (Fbm(Math.Cos(ang) * 1.3 + 4 + frame, Math.Sin(ang) * 1.3 + 4, 2, (int)sd + 5) - 0.5) * 0.2;
					double shape = SS(0.47, 0.16, r + warp + lobes);
					double billow = Fbm(u * 3 + frame, v * 3, 3, (int)sd + 13);
					double light = Cl(0.6 - dy * 1.0 - dx * 0.35 + (billow - 0.5) * 0.6);
					col = MixC(C(0xA8AEB8), C(0xFFFFFF), light);
					I = Cl(shape * (0.72 + 0.28 * billow)); break;
				}
				case "snow": { // flocon à six branches, ramifié, avec un halo doux
					double d = 9;
					for (int k = 0; k < 6; k++) {
						double ak = k * Math.PI / 3 + frame * 0.26, ca = Math.Cos(ak), sa = Math.Sin(ak);
						d = Math.Min(d, Seg(u, v, 0.5, 0.5, 0.5 + ca * 0.4, 0.5 + sa * 0.4));
						for (int j = 1; j <= 2; j++) {
							double bx = 0.5 + ca * 0.14 * j * (frame == 1 ? 1.2 : 1), by = 0.5 + sa * 0.14 * j * (frame == 1 ? 1.2 : 1), bl = 0.1 - j * 0.02;
							d = Math.Min(d, Seg(u, v, bx, by, bx + Math.Cos(ak + 0.8) * bl, by + Math.Sin(ak + 0.8) * bl));
							d = Math.Min(d, Seg(u, v, bx, by, bx + Math.Cos(ak - 0.8) * bl, by + Math.Sin(ak - 0.8) * bl));
						}
					}
					white = Math.Exp(-Math.Pow(d / 0.012, 2)) * 0.8;
					I = Cl(Math.Exp(-d / 0.022) * 0.75 + white + Math.Exp(-r * r / 0.01) * 0.35); break;
				}
				case "blast": { // boule de feu qui gonfle : cœur blanc-jaune, bords orange, puis fumée sombre (frames 0 à 3)
					double R = 0.2 + 0.065 * frame;
					double warp = (Fbm(u * 2.6 + frame * 0.6, v * 2.6, 3, 631) - 0.5) * 0.2;
					double shape = SS(R + 0.16, R - 0.08, r + warp);
					double billow = Fbm(u * 3.5, v * 3.5 + frame, 3, 637);
					double heat = Cl(SS(R + 0.06, 0.0, r + warp * 0.6) * (1.25 - frame * 0.25) + (billow - 0.5) * 0.4);
					col = Ramp(heat, 0x2A2422, 0x6A2C12, 0xE8561C, 0xFFB040, 0xFFF6D8);
					I = Cl(shape * (0.8 + 0.2 * billow)); break;
				}
				case "shockwave": {
					double ring = Math.Exp(-Math.Pow((r - 0.4) / 0.035, 2)) * (0.6 + 0.4 * Fbm(Math.Cos(ang) * 3, Math.Sin(ang) * 3, 4, 171));
					I = Cl(ring + Math.Exp(-Math.Pow((r - 0.36) / 0.08, 2)) * 0.25);
					white = Math.Exp(-Math.Pow((r - 0.405) / 0.01, 2)) * 0.8; break;
				}
			}
			a = Cl(Math.Max(I, white));
			double kk = a > 0 ? 1 / a : 0;
			im.Set(x, y, Cl((col[0] * I + white) * kk), Cl((col[1] * I + white) * kk), Cl((col[2] * I + white) * kk), a);
		}
		return im;
	}

	/**
	 * Vague 11 : bords adoucis et halo lumineux autour de la forme (aspect « lueur » des vidéos de référence). Le halo
	 * reprend la couleur de la forme ; {@code radius} en fraction de la taille, {@code strength} = opacité du halo.
	 */
	public static Img Soften(Img a, double radius, double strength) {
		int w = a.W, h = a.Ht, n = w * h, rad = Math.Max(1, (int)Math.Round(radius * w));
		double[] pr = new double[n], pg = new double[n], pb = new double[n];
		for (int i = 0; i < n; i++) { pr[i] = a.R[i] * a.A[i]; pg[i] = a.G[i] * a.A[i]; pb[i] = a.B[i] * a.A[i]; }
		double[] ba = Blur(a.A, w, h, rad), br = Blur(pr, w, h, rad), bg = Blur(pg, w, h, rad), bb = Blur(pb, w, h, rad);
		var o = new Img(w, h);
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
			int i = y * w + x;
			// le halo ne dépasse pas le bord de l'image : il s'éteint sur les 6 derniers pourcents
			double ex = Math.Min(Math.Min(x + 0.5, w - x - 0.5), Math.Min(y + 0.5, h - y - 0.5)) / w;
			double ha = Cl(ba[i] * strength) * SS(0.0, 0.06, ex);
			double hr = ba[i] > 1e-4 ? br[i] / ba[i] : 0, hg = ba[i] > 1e-4 ? bg[i] / ba[i] : 0, hb = ba[i] > 1e-4 ? bb[i] / ba[i] : 0;
			double A = a.A[i], oa = A + ha * (1 - A);
			if (oa <= 1e-5) { o.Set(x, y, 0, 0, 0, 0); continue; }
			o.Set(x, y, Cl((a.R[i] * A + hr * ha * (1 - A)) / oa), Cl((a.G[i] * A + hg * ha * (1 - A)) / oa), Cl((a.B[i] * A + hb * ha * (1 - A)) / oa), Cl(oa));
		}
		return o;
	}

	// ------------------------------------------------------------------ vague 11 : bâtons (un par sort, plus le bâton maître)
	/**
	 * Bâton en diagonale (bas-gauche vers haut-droite, comme les outils de Minecraft), lisse : manche cylindrique
	 * ombré, bague de métal, pommeau, et une tête dont la forme dit le sort. {@code head} : forme de la tête ;
	 * {@code wood} : matière du manche ; {@code gem} / {@code gem2} : couleurs de la tête ; {@code prongs} : griffes de
	 * métal autour de la tête (bâton maître) ; {@code hs} : taille de la tête. Sur-échantillonné 4 x 4.
	 */
	public static Img Staff(string head, string wood, int gem, int gem2, bool prongs, double hs, int s) {
		var im = new Img(s, s); int n = 4;
		double[] g1 = C(gem), g2 = C(gem2);
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			double r = 0, g = 0, b = 0, a = 0;
			for (int sy = 0; sy < n; sy++) for (int sx = 0; sx < n; sx++) {
				double[] c = StaffSample(head, wood, g1, g2, prongs, hs, (x + (sx + 0.5) / n) / s, (y + (sy + 0.5) / n) / s);
				r += c[0] * c[3]; g += c[1] * c[3]; b += c[2] * c[3]; a += c[3];
			}
			if (a <= 0) { im.Set(x, y, 0, 0, 0, 0); continue; }
			double k = 1.0 / a;
			// alpha net (l'objet est extrudé pixel par pixel) : le bord est lissé par la couleur, pas par la transparence
			im.Set(x, y, Cl(r * k), Cl(g * k), Cl(b * k), a / (n * n) > 0.35 ? 1 : 0);
		}
		return im;
	}

	const double StaffHead = 0.79;

	static double[] StaffSample(string head, string wood, double[] g1, double[] g2, bool prongs, double hs, double px, double py) {
		hs *= 1.5;
		double bx = 0.12, by = 0.88, ax = 0.70710678, ay = -0.70710678;
		double along = (px - bx) * ax + (py - by) * ay, perp = (px - bx) * 0.70710678 + (py - by) * 0.70710678;
		// tête (par-dessus le reste)
		double u = (along - StaffHead) / hs, v = perp / hs;
		int mat; double d = HeadD(head, u, v, out mat);
		if (prongs) {
			double cd = Math.Max(Math.Abs(Len(u + 0.02, v) - 0.125) - 0.015, u - 0.06);
			cd = Math.Max(cd, -(u + 0.12));
			if (cd < 0 && (d >= 0 || u < -0.02)) { d = cd; mat = 1; }
		}
		if (d < 0) {
			double e = 0.004;
			int m2;
			double hxp = HeadH(head, u + e, v, out m2), hxm = HeadH(head, u - e, v, out m2), hyp = HeadH(head, u, v + e, out m2), hym = HeadH(head, u, v - e, out m2);
			// gradient dans l'espace (u, v) -> image : u suit (ax, ay), v suit (0.707, 0.707)
			double gu = (hxp - hxm) / (2 * e), gv = (hyp - hym) / (2 * e);
			double gx = gu * ax + gv * 0.70710678, gy = gu * ay + gv * 0.70710678;
			double diff, spec; Light(-gx * 0.06, -gy * 0.06, 1, 30, out diff, out spec);
			double[] col = HeadColor(head, mat, g1, g2, u, v, -d);
			double sh = mat == 1 ? 0.35 + 0.85 * diff : 0.55 + 0.6 * diff;
			double sp = (mat == 1 ? 0.6 : 0.75) * spec;
			return new double[] { Cl(col[0] * sh + sp), Cl(col[1] * sh + sp), Cl(col[2] * sh + sp), 1 };
		}
		bool silver = wood == "metal" || wood == "bone" || wood == "pale";
		// bague de métal sous la tête
		double top = StaffHead - 0.11 * hs;
		double hw = 0.034 + 0.012 * Cl(along / StaffHead);
		bool collar = along > top - 0.06 && along < top + 0.01 && Math.Abs(perp) < hw * 1.35;
		bool band = along > top - 0.1 && along < top - 0.08 && Math.Abs(perp) < hw * 1.2;
		if (collar || band) {
			double nn = perp / (hw * 1.35);
			double lit = Cl(0.55 - nn * 0.5) + Math.Pow(Cl(1 - Math.Abs(nn + 0.35) * 2.2), 6) * 0.6;
			double[] mc = silver ? Ramp(Cl(lit), 0x40444C, 0x9098A6, 0xE4E8F0, 0xFFFFFF) : Ramp(Cl(lit), 0x4A3010, 0xA87A22, 0xF0C850, 0xFFF4C0);
			return new double[] { mc[0], mc[1], mc[2], 1 };
		}
		// pommeau
		double pd = Len(along + 0.005, perp) - 0.04;
		if (pd < 0) {
			double lit = Cl(0.5 + (-perp * 0.7 + (along + 0.005) * 0.7) * 9);
			double[] mc = silver ? Ramp(lit, 0x40444C, 0x9098A6, 0xE4E8F0) : Ramp(lit, 0x4A3010, 0xA87A22, 0xF0C850);
			return new double[] { mc[0], mc[1], mc[2], 1 };
		}
		// manche
		if (along > 0 && along < top && Math.Abs(perp) < hw) {
			double nn = perp / hw;
			double cyl = Math.Sqrt(Cl(1 - nn * nn));
			double lit = Cl(0.35 + 0.45 * (-nn * 0.75 + cyl * 0.65)), spec = Math.Pow(Cl(1 - Math.Abs(nn + 0.4) * 2.5), 8);
			double twist = 0.5 + 0.5 * Math.Sin(along * 62 + nn * 2.4);
			double grain = Fbm(along * 40, nn * 1.5, 3, 811);
			double t = Cl(lit * (0.78 + 0.22 * SS(0.1, 0.55, twist)) + (grain - 0.5) * 0.18);
			double[] wc;
			double gloss = 0.15;
			switch (wood) {
				case "pale": wc = Ramp(t, 0x5A4428, 0xA88A5C, 0xDCC69A, 0xF4E8C8); break;
				case "living": wc = Ramp(t, 0x22301A, 0x4A6A2A, 0x86A84A, 0xC8E08A); break;
				case "obsidian": wc = Ramp(t, 0x0C0912, 0x221A30, 0x4A3A66, 0x8A78B0); gloss = 0.55; break;
				case "metal": wc = Ramp(Cl(lit), 0x30343C, 0x707884, 0xC0C8D4, 0xF4F6FA); gloss = 0.7; break;
				case "gold": wc = Ramp(Cl(lit), 0x4A3010, 0x9A7020, 0xE8BC48, 0xFFF0B0); gloss = 0.7; break;
				case "bone": wc = Ramp(t, 0x6A604C, 0xB0A688, 0xE2DAC0, 0xFAF6EA); break;
				default: wc = Ramp(t, 0x2A160A, 0x5C3A1E, 0x8E6034, 0xC09060); break;
			}
			double sp = spec * gloss;
			return new double[] { Cl(wc[0] + sp), Cl(wc[1] + sp), Cl(wc[2] + sp), 1 };
		}
		return new double[] { 0, 0, 0, 0 };
	}

	/** Relief de la tête (pour l'éclairage) : bords arrondis. */
	static double HeadH(string head, double u, double v, out int mat) { double d = HeadD(head, u, v, out mat); return SS(0, 0.05, -d); }

	static double Crystal(double u, double v, double w, double hgt) {
		return Poly(v, u, new double[] { 0, hgt, w, hgt * 0.32, w * 0.85, -hgt * 0.42, 0, -hgt * 0.62, -w * 0.85, -hgt * 0.42, -w, hgt * 0.32 });
	}

	/** Forme de la tête en distance signée (négatif dedans). u : vers le bout du bâton ; v : en travers. mat : 0 gemme, 1 métal, 2 cœur sombre. */
	static double HeadD(string k, double u, double v, out int mat) {
		mat = 0; double r = Len(u, v), th = Math.Atan2(v, u);
		switch (k) {
			case "orb": case "void_orb": case "split_orb": return r - 0.12;
			case "crystal": return Crystal(u, v, 0.075, 0.2);
			case "crescent": return Math.Max(r - 0.135, -(Len(u - 0.035, v - 0.065) - 0.11));
			case "star": { double kk = Math.Cos(5 * th); double rr = 0.06 + 0.08 * Math.Pow(Cl((kk + 1) / 2), 2.4); return (r - rr) * 0.8; }
			case "ring": {
				double ring = Math.Abs(r - 0.105) - 0.022, core = r - 0.048;
				if (ring < core) { mat = 1; return ring; }
				return core;
			}
			case "flame": return Poly(v + 0.014 * Math.Sin(u * 38), u, new double[] { 0, 0.21, 0.05, 0.1, 0.088, 0.0, 0.065, -0.08, 0, -0.11, -0.065, -0.08, -0.088, 0.0, -0.05, 0.1 });
			case "cluster": case "ice": {
				double tall = k == "ice" ? 1.25 : 1.0, best = 9;
				double[] angs = { -0.5, 0, 0.5 }, sc = { 0.7, 1.0, 0.72 };
				for (int i = 0; i < 3; i++) {
					double ca = Math.Cos(angs[i]), sa = Math.Sin(angs[i]);
					double uu = (u + 0.05) * ca + v * sa, vv = -(u + 0.05) * sa + v * ca;
					best = Math.Min(best, Crystal(uu - 0.04 * sc[i], vv, (k == "ice" ? 0.045 : 0.055) * sc[i], 0.2 * tall * sc[i]));
				}
				return best;
			}
			case "eye": {
				double al = Math.Max(Len(u - 0.11, v) - 0.17, Len(u + 0.11, v) - 0.17);
				if (r < 0.038 && al < 0) mat = 2;
				return al;
			}
			case "hex": return Math.Max(Math.Abs(v) * 0.866 + Math.Abs(u) * 0.5, Math.Abs(u)) - 0.12;
			case "bolt": return Poly(v, u, new double[] { -0.02, 0.21, 0.075, 0.21, 0.02, 0.06, 0.085, 0.06, -0.06, -0.15, -0.015, -0.005, -0.08, -0.005 });
			case "blade": {
				double bl = Poly(v, u, new double[] { 0, 0.23, 0.048, 0.12, 0.042, -0.05, -0.042, -0.05, -0.048, 0.12 });
				double guard = Math.Max(Math.Abs(v) - 0.1, Math.Abs(u + 0.068) - 0.018);
				if (guard < bl) { mat = 1; return guard; }
				return bl;
			}
			case "drill": return Poly(v, u, new double[] { 0, 0.23, 0.078, -0.07, -0.078, -0.07 });
			case "sun": { double rr = 0.075 + 0.05 * Math.Pow(Math.Max(0, Math.Cos(12 * th)), 3); return (r - rr) * 0.85; }
			case "vortex": return r - 0.12;
			case "flower": {
				if (r < 0.034) mat = 1;
				double rr = 0.04 + 0.085 * Math.Pow(Math.Abs(Math.Cos(2.5 * th)), 0.7); return (r - rr) * 0.85;
			}
		}
		return r - 0.12;
	}

	/** Couleur de la tête avant éclairage : cœur plus clair qui « brille », détails selon la forme. */
	static double[] HeadColor(string k, int mat, double[] g1, double[] g2, double u, double v, double depth) {
		if (mat == 1) return Ramp(Cl(0.6 - v * 2.5 + u * 1.5), 0x4A3010, 0xA87A22, 0xF0C850, 0xFFF4C0);
		if (mat == 2) return C(0x120818);
		double r = Len(u, v), th = Math.Atan2(v, u);
		double glow = SS(0.0, 0.07, depth);
		double[] baseC = g1;
		switch (k) {
			case "split_orb": baseC = MixC(g1, g2, SS(-0.05, 0.05, v)); baseC = MixC(baseC, MixC(g1, g2, 0.5), Math.Exp(-v * v / 0.0008) * 0.6); break;
			case "void_orb": baseC = MixC(C(0x06040A), g1, SS(0.05, 0.115, r)); glow *= SS(0.04, 0.1, r); break;
			case "vortex": { double arm = Math.Cos(3 * (th + 14 * r)); baseC = MixC(MixC(g2, C(0x0A0A12), SS(0.06, 0.0, r)), g1, SS(-0.2, 0.6, arm)); break; }
			case "sun": baseC = MixC(g1, C(0xFFFBE0), SS(0.07, 0.0, r)); break;
			case "eye": baseC = r < 0.07 ? MixC(g1, C(0xFFFFFF), SS(0.07, 0.04, r) * 0.3) : MixC(C(0xF2ECF8), g1, 0.15); break;
			case "hex": { double hd = Math.Max(Math.Abs(v) * 0.866 + Math.Abs(u) * 0.5, Math.Abs(u)); double line = Math.Exp(-Math.Pow((hd - 0.075) / 0.008, 2)); baseC = MixC(g1, C(0xFFFFFF), line * 0.7); break; }
			case "drill": { double gr = 0.5 + 0.5 * Math.Sin(u * 70 + v * 50); baseC = MixC(MixC(g1, C(0x30343C), 0.35), g1, SS(0.2, 0.8, gr)); break; }
			case "crescent": baseC = MixC(g1, C(0xFFFFFF), 0.25); break;
			case "ice": baseC = MixC(g1, C(0xFFFFFF), 0.35); break;
		}
		double[] dark = MixC(baseC, C(0x000000), 0.3);
		double[] bright = MixC(baseC, C(0xFFFFFF), 0.45);
		return MixC(dark, bright, Cl(0.15 + 0.85 * glow));
	}

	/** Tourne l'image d'un quart de tour : la longueur de la lame suit y, le tranchant passe à gauche (x = 0). */
	public static Img Turn(Img a) {
		int s = a.W; var b = new Img(s, s);
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) { int i = (s - 1 - x) * s + y; b.Set(x, y, a.R[i], a.G[i], a.B[i], a.A[i]); }
		return b;
	}	/** Niveaux de gris (le jeu teinte ces particules avec la couleur du sort) : la plus claire devient blanche. */
	public static Img Gray(Img a) {
		double max = 0.05;
		for (int i = 0; i < a.R.Length; i++) if (a.A[i] > 0.05) max = Math.Max(max, 0.3 * a.R[i] + 0.59 * a.G[i] + 0.11 * a.B[i]);
		var b = new Img(a.W, a.Ht);
		for (int i = 0; i < a.R.Length; i++) { double l = Cl((0.3 * a.R[i] + 0.59 * a.G[i] + 0.11 * a.B[i]) / max); b.R[i] = l; b.G[i] = l; b.B[i] = l; b.A[i] = a.A[i]; }
		return b;
	}

	// ------------------------------------------------------------------ icônes des sorts (128 px)
	static M Mk(double d, double[] c, double e) { M m; m.D = d; m.R = c[0]; m.G = c[1]; m.B = c[2]; m.E = e; m.A = 1; m.H = 0; return m; }
	static M Mk(double d, int rgb, double e) { return Mk(d, C(rgb), e); }
	static M Over(M back, M front) { M r = front.D < 0.006 ? front : back; r.D = Math.Min(back.D, front.D); return r; }
	static M None() { return Mk(9, 0, 0); }

	static double Star(double x, double y, double r, int n, double inner) {
		double a = Math.Atan2(y, x), seg = 2 * Math.PI / n, la = ((a % seg) + seg) % seg - seg / 2;
		double rr = Len(x, y), k = Math.Cos(seg / 2) / Math.Cos(la);
		double edge = Mix(inner, 1, Math.Pow(Math.Abs(la) / (seg / 2), 1.0)) ;
		return rr - r * Mix(1, inner, Math.Abs(la) / (seg / 2)) * (k > 0 ? 1 : 1) + 0 * edge;
	}
	static M Sun(double x, double y, double cx, double cy, double r, bool rays) {
		double dx = (x - cx) / r, dy = (y - cy) / r, rr = Len(dx, dy);
		double f1, f2; int id; Wor(dx * 7 + 3, dy * 7 + 3, 401, 1, out f1, out f2, out id);
		double mu = Math.Sqrt(Cl(1 - rr * rr));
		var c = Ramp(Cl((0.35 + 0.5 * Math.Pow(mu, 0.6)) * (0.7 + 0.3 * SS(0, 0.3, f2 - f1))), 0x8A1A00, 0xD84A00, 0xFF8A00, 0xFFC23A, 0xFFF4C0);
		M m = Mk((rr - 1) * r, c, 0.75);
		if (rays) {
			double a = Math.Atan2(dy, dx);
			double ray = (rr - 1.05) * r - 0.06 * Math.Pow(Math.Max(0, Math.Cos(a * 6)), 6) * r * 3;
			M rm = Mk(ray, 0xFFB347, 1); rm.A = 0.9;
			m = Over(rm, m);
		}
		return m;
	}
	static M MoonIcon(double x, double y, double cx, double cy, double r) {
		double dx = (x - cx) / r, dy = (y - cy) / r, rim;
		double h = MoonH(dx * 0.6, dy * 0.6, out rim);
		double maria = SS(0.45, 0.62, Fbm(dx * 1.4 + 3, dy * 1.4 + 1, 4, 111));
		double mu = Math.Sqrt(Cl(1 - dx * dx - dy * dy));
		var c = Ramp(Cl((0.6 - maria * 0.3 + rim * 0.2 + h * 0.1) * (0.35 + 0.65 * mu) + Cl(-dx - dy) * 0.25), 0x2E3440, 0x7D8695, 0xC8CDD4, 0xF5F7FA);
		M m = Mk((Len(dx, dy) - 1) * r, c, 0.55); m.H = h * 0.5;
		return m;
	}

	public static M Motif(string id, double x, double y) {
		switch (id) {
			case "ember": {
				double ang = Math.Atan2(y, x);
				double tear = Len(x * (1 + Math.Max(0, -y) * 1.3), y - 0.12) - 0.5 + (Fbm(ang * 1.5 + 3, y * 3, 3, 501) - 0.5) * 0.18;
				double turb = Fbm(x * 3, y * 3 + 2, 5, 503);
				return Mk(tear, Ramp(Cl(0.9 - Len(x, y - 0.15) * 1.1 + turb * 0.4), 0x7A0A00, 0xE0300A, 0xFF7A1A, 0xFFD060, 0xFFFBE0), 1);
			}
			case "rime": {
				double a = Math.Atan2(y, x), rr = Len(x, y), seg = Math.PI / 3;
				double fa = ((a % seg) + seg) % seg - seg / 2, fx = rr * Math.Cos(fa), fy = Math.Abs(rr * Math.Sin(fa));
				double d = Seg(fx, fy, 0, 0, 0.8, 0) - 0.055;
				d = Math.Min(d, Seg(fx, fy, 0.34, 0, 0.52, 0.17) - 0.04);
				d = Math.Min(d, Seg(fx, fy, 0.56, 0, 0.7, 0.12) - 0.032);
				d = Math.Min(d, Seg(fx, fy, 0.18, 0, 0.27, 0.09) - 0.03);
				d = Math.Min(d, rr - 0.14);
				M m = Mk(d, Ramp(Cl(1 - rr * 0.8 + Fbm(x * 8, y * 8, 3, 511) * 0.2), 0x5FB4F0, 0x9FE7FF, 0xEAF8FF, 0xFFFFFF), 0.4);
				m.H = SS(0.06, 0, Math.Abs(fy)) * 0.6; return m;
			}
			case "gust": case "cyclone": {
				if (id == "cyclone") {
					double ty = Cl((y + 0.78) / 1.55), w = Mix(0.72, 0.07, Math.Pow(ty, 0.8)) + (Fbm(ty * 5, 1, 3, 521) - 0.5) * 0.12;
					double cxo = Math.Sin(ty * 3.2) * 0.12 * ty;
					double d = Math.Max(Math.Abs(x - cxo) - w, Math.Abs(y - 0.0) - 0.78);
					double band = Math.Sin(ty * 34 + (x - cxo) / Math.Max(0.05, w) * 2.4) * 0.5 + 0.5;
					M m = Mk(d, Ramp(Cl(0.35 + band * 0.45 + (x - cxo) / w * -0.15), 0x46565E, 0x8FA2AA, 0xD4E0E4, 0xF5FAFB), 0.15);
					m.H = band * 0.4;
					for (int k = 0; k < 5; k++) {
						double bx = Math.Cos(k * 2.1 + 0.5) * (0.62 + 0.05 * k), by = -0.55 + k * 0.28;
						M blk = Mk(Math.Max(Math.Abs(x - bx), Math.Abs(y - by)) - 0.045, k % 2 == 0 ? 0x6B4A2B : 0x5E8C3A, 0);
						m = Over(m, blk);
					}
					return m;
				}
				M g = None();
				for (int k = 0; k < 3; k++) {
					var pts = new List<double>();
					for (int j = 0; j <= 24; j++) {
						double t = j / 24.0, a = -2.6 + t * 4.2 + k * 0.4, rr2 = 0.75 - t * 0.48 - k * 0.07;
						pts.Add(Math.Cos(a) * rr2 + (k - 1) * 0.12); pts.Add(Math.Sin(a) * rr2 * 0.8 + (k - 1) * 0.25);
					}
					double tt, d = Line(x, y, pts.ToArray(), out tt);
					M s2 = Mk(d - 0.07 * Math.Sin(Math.PI * tt) - 0.01, Ramp(tt, 0x9CC9B4, 0xDDEFE6, 0xFFFFFF), 0.35);
					g = Over(g, s2);
				}
				return g;
			}
			case "bloom": {
				double a = Math.Atan2(y + 0.05, x), rr = Len(x, y + 0.05);
				M leaves = Mk(Math.Min(Len((x + 0.35) / 1.8, (y - 0.55) / 0.7) - 0.16, Len((x - 0.35) / 1.8, (y - 0.55) / 0.7) - 0.16), Ramp(Cl(0.4 + Fbm(x * 6, y * 6, 3, 531) * 0.5), 0x1F5E1F, 0x3E9C3E, 0x8BE08B), 0.05);
				double petal = rr - (0.62 * Math.Pow(Math.Abs(Math.Cos(3 * a)), 0.55) + 0.1);
				M p = Mk(petal, Ramp(Cl(rr * 1.3 - 0.1), 0xFFF0F6, 0xFFB7D5, 0xF06292, 0xC2185B), 0.15);
				p.H = Math.Abs(Math.Cos(3 * a)) * 0.5;
				M c = Mk(rr - 0.17, Ramp(Fbm(x * 14, y * 14, 3, 533), 0xC98A00, 0xFFD93D, 0xFFF3A0), 0.3);
				return Over(Over(leaves, p), c);
			}
			case "starfall": case "star_sigils": {
				if (id == "starfall") {
					double tt; double[] tr = { -0.82, -0.82, 0.18, 0.2 };
					double d = Line(x, y, tr, out tt);
					M trail = Mk(d - 0.12 * tt * tt, Ramp(tt, 0xFF9F1A, 0xFFD95A, 0xFFF6C8), 1); trail.A = Cl(tt * 1.2);
					M st = Mk(Star(x - 0.25, y - 0.28, 0.36, 5, 0.45), Ramp(Cl(1 - Len(x - 0.25, y - 0.28) * 2.2), 0xFFB000, 0xFFE27A, 0xFFFFFF), 1);
					return Over(trail, st);
				}
				M g = None();
				double[] cxs = { -0.42, 0.42, 0 }, cys = { -0.3, -0.3, 0.42 };
				for (int k = 0; k < 3; k++) {
					double lx = x - cxs[k], ly = y - cys[k];
					M ring = Mk(Math.Abs(Len(lx, ly) - 0.3) - 0.03, 0xAFC8FF, 0.8);
					M st = Mk(Star(lx, ly, 0.22, 4, 0.3), Ramp(Cl(1 - Len(lx, ly) * 4), 0xAFC8FF, 0xE6EEFF, 0xFFFFFF), 1);
					g = Over(Over(g, ring), st);
				}
				return g;
			}
			case "void_maw": case "singularity": {
				bool big = id == "singularity";
				double hr = big ? 0.3 : 0.36, rr = Len(x, y);
				double ex = x, ey = y / (big ? 0.3 : 0.38), rd = Len(ex, ey), ang = Math.Atan2(ey, ex);
				double swirl = ang + 2.5 / Math.Max(0.2, rd);
				double ringD = Math.Max(rd - (big ? 0.95 : 0.85), (big ? 0.42 : 0.46) - rd) * (big ? 0.3 : 0.38);
				double tex = 0.35 + 0.65 * Fbm(Math.Cos(swirl) * 2 + rd * 4, Math.Sin(swirl) * 2, 4, 541);
				int[] ramp = big ? new int[] { 0x3A1270, 0x8F5BFF, 0xE0CCFF, 0xFFFFFF } : new int[] { 0x1A0628, 0x5A1E8A, 0xB04DFF, 0xF0C8FF };
				M ring = Mk(ringD, Ramp(Cl(tex * (1.1 - 0.5 * Math.Cos(ang)) * SS(1.0, 0.5, rd)), ramp), 1);
				M hole = Mk(rr - hr, 0x000000, 0); hole.H = -0.3;
				M photon = Mk(Math.Abs(rr - hr - 0.02) - 0.012, ramp[ramp.Length - 1], 1);
				M back = y < 0 ? ring : None(), front = y >= 0 ? ring : None();
				return Over(Over(Over(back, photon), hole), front);
			}
			case "abyss_orb": {
				double rr = Len(x, y + 0.08), a = Math.Atan2(y + 0.08, x);
				double sw = Fbm(Math.Cos(a + rr * 4) * 1.5 + 2, Math.Sin(a + rr * 4) * 1.5, 5, 551);
				M orb = Mk(rr - 0.52, Ramp(Cl(SS(0.45, 0.75, sw) * (1 - rr) * 1.6 + Cl(-x - y) * 0.2), 0x020614, 0x0A1640, 0x2F6BFF, 0x9FD0FF), 0.7);
				orb.H = Math.Sqrt(Cl(1 - rr * rr / 0.27)) * 0.6;
				M g = orb;
				for (int k = 0; k < 6; k++) {
					double bx = -0.6 + k * 0.24 + Math.Sin(k * 3) * 0.05, by = 0.72 + Math.Cos(k * 2.3) * 0.08, sz = 0.06 + 0.02 * Math.Sin(k * 5);
					g = Over(g, Mk(Math.Max(Math.Abs(x - bx), Math.Abs(y - by)) - sz, k % 2 == 0 ? 0x5B4636 : 0x6B6B6B, 0));
				}
				return g;
			}
			case "mana_bulwark": { // vague 15 : écu bleu bordé d'argent, goutte de mana lumineuse au cœur
				double sy = y + 0.1;
				double rect = Math.Max(Math.Abs(x) - 0.5, Math.Max(-0.58 - sy, sy - 0.3));
				double low = Math.Max(Math.Max(Len(x + 0.35, sy - 0.05) - 0.85, Len(x - 0.35, sy - 0.05) - 0.85), -sy);
				double d = Math.Min(rect, low);
				M body = Mk(d, Ramp(Cl(0.35 - sy * 0.35 + Cl(-x) * 0.25), 0x081640, 0x1C46A8, 0x5C9BFF, 0xDDEBFF), 0.6);
				body.H = Cl(-d * 4) * 0.4;
				M rim = Mk(Math.Abs(d + 0.045) - 0.03, 0xEAF2FF, 0.9);
				double drop = Math.Min(Len(x, sy - 0.12) - 0.15, Math.Max(Math.Max(Math.Abs(x) - (sy + 0.22) * 0.5, -0.22 - sy), sy - 0.12));
				M glow = Mk(drop - 0.08, 0x7FD8FF, 0.6); glow.A = 0.45;
				M core = Mk(drop, Ramp(Cl(0.5 - sy * 0.8 - x * 0.6), 0x2A8CFF, 0x7FD8FF, 0xCFF6FF, 0xFFFFFF), 1);
				M hl = Mk(Len(x + 0.24, sy + 0.36) - 0.07, 0xFFFFFF, 1); hl.A = 0.8;
				return Over(Over(Over(Over(body, rim), glow), core), hl);
			}
			case "ward": { // vague 10 : Égide, bulle translucide en treillis géodésique, alvéole au cœur
				double cy = y + 0.04, rr = Len(x, cy);
				double lat = 9;
				for (int k = 0; k < 3; k++) {
					double ak = Math.PI / 3 * k + 0.2, sv = (x * Math.Cos(ak) + cy * Math.Sin(ak)) * 5.2;
					lat = Math.Min(lat, Math.Abs(sv - Math.Round(sv)) / 5.2);
				}
				double limb = SS(0.42, 0.7, rr);
				double bulge = Math.Sqrt(Cl(1 - rr * rr / 0.49));
				double net = Math.Exp(-lat / 0.012) * (0.4 + 0.6 * bulge);
				M orb = Mk(rr - 0.7, Ramp(Cl(0.2 + limb * 0.55 + net * 0.45 + Cl(-x - cy) * 0.2), 0x05303C, 0x0E7A8C, 0x4FDDEB, 0xEAFFFF), 0.45 + net * 0.5);
				orb.A = 0.5 + 0.5 * Math.Max(limb, net);
				orb.H = bulge * 0.35;
				double qx = Math.Abs(x), qy = Math.Abs(cy), hex = Math.Max(qx * 0.866025 + qy * 0.5, qy) - 0.2;
				M cell = Mk(Math.Abs(hex) - 0.035, 0xC8FFFF, 0.9);
				M glow = Mk(hex, 0x7FF0FF, 0.6); glow.A = 0.35;
				M hl = Mk(Len(x + 0.26, cy + 0.32) - 0.09, 0xFFFFFF, 1); hl.A = 0.85;
				return Over(Over(Over(orb, glow), cell), hl);
			}
			case "stasis": {
				double rr = Len(x, y), a = Math.Atan2(y, x);
				M face = Mk(rr - 0.66, Ramp(Cl(0.6 - rr * 0.5 + Fbm(x * 5, y * 5, 3, 561) * 0.2), 0x8C7A55, 0xE8E0C8, 0xFFFBEF), 0.25);
				face.H = SS(0.66, 0.58, rr) * 0.5;
				M rim = Mk(Math.Abs(rr - 0.66) - 0.05, Ramp(Cl(0.5 + Math.Cos(a + 2.3) * 0.4), 0x6A5532, 0xC9A957, 0xFFF0B0), 0.2);
				double seg = Math.PI / 6, la = ((a % seg) + seg) % seg - seg / 2;
				M ticks = Mk(rr > 0.46 && rr < 0.58 ? Math.Abs(la) * rr - 0.018 : 9, 0x3A3022, 0);
				M hands = Mk(Math.Min(Seg(x, y, 0, 0, 0, -0.45) - 0.035, Seg(x, y, 0, 0, 0.3, 0.12) - 0.035), 0x2A2218, 0);
				M pin = Mk(rr - 0.06, 0xC9A957, 0.2);
				return Over(Over(Over(Over(face, rim), ticks), hands), pin);
			}
			case "rift": case "scarlet_shot": {
				M g = None();
				int n = 3;
				for (int k = 0; k < n; k++) {
					var pts = new List<double>();
					for (int j = 0; j <= 16; j++) {
						double t = j / 16.0;
						if (id == "rift") { double a = -2.4 + t * 1.6; pts.Add(Math.Cos(a) * 1.2 + 0.55 + (k - 1) * 0.28); pts.Add(Math.Sin(a) * 1.2 + 0.85 + (k - 1) * 0.12); }
						else { pts.Add(-0.75 + t * 1.25 + (k - 1) * 0.08); pts.Add(0.55 - t * 1.0 + (k - 1) * 0.42); }
					}
					double tt, d = Line(x, y, pts.ToArray(), out tt);
					double w = id == "rift" ? 0.075 * Math.Pow(Math.Sin(Math.PI * tt), 0.8) : 0.02 + 0.09 * Math.Pow(tt, 3);
					M s2 = Mk(d - w, Ramp(Cl(id == "rift" ? 1 - d / 0.08 : tt), 0x5A0008, 0xD0101C, 0xFF5060, 0xFFE0E4), 1);
					if (id == "scarlet_shot") s2.A = Cl(tt * 1.4);
					g = Over(g, s2);
				}
				return g;
			}
			case "blade_dome": {
				double rr = Len(x, y - 0.45);
				M dome = Mk(Math.Max(Math.Abs(rr - 0.78) - 0.05, y - 0.45), Ramp(Cl(0.5 - y * 0.3), 0x3A0610, 0x7A0F1E, 0xD02040), 0.6);
				M g = dome;
				for (int k = 0; k < 3; k++) {
					double ang = -0.9 + k * 0.9, ca = Math.Cos(ang), sa = Math.Sin(ang);
					double lx = (x - 0) * ca + (y - 0.05) * sa, ly = -(x - 0) * sa + (y - 0.05) * ca;
					double blade = Poly(lx, ly, new double[] { -0.075, -0.16, 0, -0.95, 0.075, -0.16 });
					M bl = Mk(blade, Ramp(Cl(0.5 + lx * 6), 0x8A939C, 0xD8DEE4, 0xFFFFFF), 0.2); bl.H = SS(0.045, 0, Math.Abs(lx)) * 0.5;
					M guard = Mk(Math.Max(Math.Abs(lx) - 0.2, Math.Abs(ly + 0.13) - 0.04), 0xB01830, 0.4);
					M grip = Mk(Math.Max(Math.Abs(lx) - 0.045, Math.Abs(ly - 0.03) - 0.14), 0x3A1A1A, 0);
					g = Over(Over(Over(g, grip), bl), guard);
				}
				return g;
			}
			case "watchers": {
				double almond = Math.Max(Len(x, y - 0.75) - 1.05, Len(x, y + 0.75) - 1.05);
				M sclera = Mk(almond, Ramp(Cl(0.8 - Len(x, y) * 0.6), 0x8E7FA8, 0xE8E0F5, 0xFFFFFF), 0.1);
				double rr = Len(x, y), a = Math.Atan2(y, x);
				M iris = Mk(Math.Max(rr - 0.34, almond), Ramp(Cl(0.3 + rr * 1.5 + (Fbm(a * 4, rr * 6, 3, 571) - 0.5) * 0.5), 0x3A1A6B, 0x8A5CE0, 0xC9A6FF, 0xF2E8FF), 0.7);
				M pupil = Mk(Math.Max(Len(x / 0.3, y) - 0.27, almond), 0x05020A, 0);
				M glint = Mk(Len(x + 0.12, y + 0.12) - 0.05, 0xFFFFFF, 1);
				return Over(Over(Over(sclera, iris), pupil), glint);
			}
			case "thunder_lance": {
				double ca = Math.Cos(-0.785), sa = Math.Sin(-0.785);
				double lx = x * ca - y * sa, ly = x * sa + y * ca;
				M spear = Mk(Math.Min(Poly(lx, ly, new double[] { 0.3, -0.14, 0.92, 0, 0.3, 0.14, 0.38, 0 }), Math.Max(Math.Abs(ly) - 0.035, Math.Abs(lx + 0.3) - 0.62)), Ramp(Cl(0.6 - Math.Abs(ly) * 6 + lx * 0.3), 0xC9B400, 0xF4F07A, 0xFFFFFF), 1);
				double t; double d = Line(x, y, Bolt(13, -0.75, 0.75, 0.75, -0.75, 5, 0.18), out t);
				M bolt = Mk(d - 0.025, 0xFFFDE0, 1);
				return Over(bolt, spear);
			}
			case "sunpiercer": { // Perce-soleil : viseur d'or, et le rayon blanc-orange-rouge qui le traverse
				double rr = Len(x, y), a = Math.Atan2(y, x);
				M ring = Mk(Math.Abs(rr - 0.62) - 0.045, Ramp(Cl(0.5 + Math.Cos(a + 2.3) * 0.45), 0x7A4A18, 0xE0A040, 0xFFF0B8), 0.6);
				double cross = Math.Min(Math.Max(Math.Abs(x) - 0.018, Math.Max(0.2 - Math.Abs(y), Math.Abs(y) - 0.84)), Math.Max(Math.Abs(y) - 0.018, Math.Max(0.2 - Math.Abs(x), Math.Abs(x) - 0.84)));
				M hair = Mk(cross, 0xFFC27A, 0.7);
				double along = (x - y) * 0.7071, off = Math.Abs(x + y) * 0.7071;
				double w = 0.13 * SS(-1.02, -0.5, along) * SS(1.12, 0.75, along);
				M beam = Mk(w < 0.004 ? 9 : off - w, Ramp(Cl(1 - off / Math.Max(0.02, w)), 0xC81408, 0xFF6A1E, 0xFFB45A, 0xFFFFFF, 0xFFFFFF), 1);
				M flare = Mk(rr - 0.1, 0xFFFFFF, 1);
				return Over(Over(Over(ring, hair), beam), flare);
			}
			case "apogee": {
				M sun = Sun(x, y, 0, 0.42, 0.34, true);
				M g = sun;
				for (int k = 0; k < 2; k++) {
					double cy = -0.2 - k * 0.32;
					double d = Math.Min(Seg(x, y, -0.3, cy + 0.2, 0, cy), Seg(x, y, 0, cy, 0.3, cy + 0.2)) - 0.055;
					g = Over(g, Mk(d, Ramp(0.5 + k * 0.4, 0xFF8A1A, 0xFFB347, 0xFFE8B0), 0.8));
				}
				return g;
			}
			case "plunge": {
				double t; double d = Line(x, y, new double[] { -0.65, -0.75, 0.25, 0.35 }, out t);
				M shaft = Mk(d - 0.045, Ramp(t, 0xDFF5E6, 0x8CD3A0), 0.6);
				M head = Mk(Poly(x, y, new double[] { 0.52, 0.68, 0.06, 0.48, 0.42, 0.1 }), Ramp(Cl(0.6 - x * 0.3), 0x2F7A4A, 0x8CD3A0, 0xE6FFEE), 0.6);
				M g = Over(shaft, head);
				for (int k = 0; k < 4; k++) {
					double lx = x - (-0.55 + k * 0.32), ly = y - (0.1 + Math.Sin(k * 2.1) * 0.35), ang = k * 1.3;
					double rx = lx * Math.Cos(ang) - ly * Math.Sin(ang), ry = lx * Math.Sin(ang) + ly * Math.Cos(ang);
					g = Over(g, Mk(Len(rx / 0.13, ry / 0.06) - 1, Ramp(Fbm(x * 9, y * 9, 2, 581), 0x2E6B2E, 0x5FB85F), 0.1));
				}
				return g;
			}
			case "amass": {
				double rr = Len(x, y + 0.05);
				double rock = Fbm(x * 4, y * 4, 5, 591), grass = SS(-0.1, -0.35, y + 0.05 + (rock - 0.5) * 0.3);
				var c = MixC(Ramp(rock, 0x3A2A1C, 0x6B4E35, 0x9C7A55), Ramp(rock, 0x2F6B24, 0x5FA040), grass);
				M ball = Mk(rr - 0.58 + (rock - 0.5) * 0.12, c, 0); ball.H = Math.Sqrt(Cl(1 - rr * rr / 0.34)) + rock * 0.4;
				M g = ball;
				for (int k = 0; k < 5; k++) {
					double a = k * 1.25 + 0.4, bx = Math.Cos(a) * 0.82, by = Math.Sin(a) * 0.82 * 0.6;
					g = Over(g, Mk(Len(x - bx, y - by) - 0.07 + Fbm(x * 20, y * 20, 2, 593) * 0.03, 0x5E4A38, 0));
				}
				return g;
			}
			case "cataclysm": {
				double rr = Len(x, y), a = Math.Atan2(y, x);
				double sp = Math.Cos(2 * (a - 2.2 * Math.Log(Math.Max(1e-3, rr))) + Fbm(x * 3, y * 3, 3, 601) * 2);
				M v = Mk(rr - 0.8, Ramp(Cl(SS(0.2, 1, sp) * rr * 1.2 + SS(0.75, 0.8, rr) * 0.5), 0x000000, 0x1A0008, 0x8B0000, 0xFF3A2A), 0.8);
				M eye = Mk(rr - 0.16, 0x000000, 0);
				return Over(v, eye);
			}
			case "stolen_sun": {
				M sun = Sun(x, y, 0, 0, 0.6, true);
				return sun;
			}
			case "stolen_moon": {
				M moon = MoonIcon(x, y, 0, 0, 0.55);
				double rr = Len(x, y), a = Math.Atan2(y, x);
				M frost = Mk(Math.Abs(rr - 0.72) - 0.02 - 0.03 * Math.Pow(Math.Max(0, Math.Cos(a * 6)), 8), 0xCFEAFF, 0.9);
				return Over(frost, moon);
			}
			case "annihilation": {
				double dr = Len(x + 0.28, y), db = Len(x - 0.28, y), k = 0.25;
				double h = Cl(0.5 + 0.5 * (db - dr) / k), d = Mix(db, dr, h) - k * h * (1 - h) - 0.4;
				double t = Cl((x + 0.6) / 1.2), swirl = Fbm(x * 4 + Math.Sin(y * 3), y * 4, 4, 611);
				var c = t < 0.5 ? MixC(C(0xFF2A3A), C(0x9B30FF), t * 2) : MixC(C(0x9B30FF), C(0x2A6BFF), (t - 0.5) * 2);
				c = MixC(c, C(0xFFFFFF), Cl((0.45 - Len(x, y)) * 1.5) * 0.7 + swirl * 0.15);
				return Mk(d, c, 1);
			}
			case "golden_stream": {
				var pts = new List<double>();
				for (int j = 0; j <= 20; j++) { double t2 = j / 20.0; pts.Add(-0.8 + t2 * 1.55); pts.Add(0.75 - Math.Sin(t2 * Math.PI) * 1.15 + t2 * 0.35); }
				double t; double d = Line(x, y, pts.ToArray(), out t);
				M s2 = Mk(d - (0.1 - t * 0.05), Ramp(Cl(0.55 + (1 - d / 0.1) * 0.4 + Fbm(t * 20, d * 30, 2, 621) * 0.2), 0x9C7A00, 0xF5DC3C, 0xFFF8C0), 0.5);
				s2.H = SS(0.1, 0, d) * 0.6;
				M g = s2;
				for (int k = 0; k < 5; k++) g = Over(g, Mk(Len(x - (0.62 + Math.Sin(k * 2.7) * 0.12), y - (0.55 + k * 0.08)) - 0.035, 0xF5DC3C, 0.5));
				return g;
			}
			case "thunder_dragon": {
				var pts = new List<double>();
				for (int j = 0; j <= 30; j++) { double t2 = j / 30.0; pts.Add(-0.82 + t2 * 1.45); pts.Add(Math.Sin(t2 * 6.0) * 0.32 * (1 - t2 * 0.3) + 0.1); }
				double[] body = pts.ToArray();
				double t; double d = Line(x, y, body, out t);
				double jag = (N(t * 40, 0.5, 631) - 0.5) * 0.05;
				M bodyM = Mk(d - (0.025 + 0.085 * Math.Pow(t, 0.7)) + jag, Ramp(Cl(t * 0.6 + 0.4 - d * 3), 0xB38600, 0xFFD700, 0xFFF6B0, 0xFFFFFF), 1);
				double hx = body[body.Length - 2], hy = body[body.Length - 1];
				M head = Mk(Poly(x - hx, y - hy, new double[] { -0.1, -0.16, 0.3, -0.02, -0.1, 0.14 }), 0xFFE680, 1);
				M horn = Mk(Math.Min(Seg(x, y, hx - 0.05, hy - 0.12, hx - 0.25, hy - 0.32), Seg(x, y, hx - 0.05, hy + 0.12, hx - 0.25, hy + 0.3)) - 0.022, 0xFFF6B0, 1);
				M eye = Mk(Len(x - hx - 0.06, y - hy + 0.03) - 0.025, 0xFFFFFF, 1);
				return Over(Over(Over(bodyM, horn), head), eye);
			}
			case "spectral_colossus": {
				double fl = Fbm(x * 3, y * 3 - 1, 4, 641);
				M aura = Mk(Len(x / 0.82, (y + 0.02) / 0.9) - 1 + (fl - 0.5) * 0.5, Ramp(fl, 0x3A0E6B, 0x8F45F2, 0xD2A8FF), 1); aura.A = 0.55;
				M head = Mk(Math.Max(Math.Abs(x) - 0.42, Math.Abs(y - 0.08) - 0.42) - 0.04, Ramp(Cl(0.45 + Fbm(x * 6, y * 6, 3, 643) * 0.4 - y * 0.2), 0x1E0F33, 0x4E3478, 0x8A6BB8), 0.1);
				head.H = 0.4;
				M horns = Mk(Math.Min(Seg(x, y, -0.32, -0.32, -0.6, -0.78), Seg(x, y, 0.32, -0.32, 0.6, -0.78)) - 0.05, Ramp(Cl(-y), 0x6A4AA8, 0xD9C2FF), 0.3);
				M eyes = Mk(Math.Min(Math.Max(Math.Abs(x + 0.2) - 0.11, Math.Abs(y - 0.02) - 0.045), Math.Max(Math.Abs(x - 0.2) - 0.11, Math.Abs(y - 0.02) - 0.045)), 0xFFE680, 1);
				M mouth = Mk(Math.Max(Math.Abs(x) - 0.18, Math.Abs(y - 0.28) - 0.03), 0x150A24, 0);
				return Over(Over(Over(Over(aura, horns), head), eyes), mouth);
			}
			case "titan_drill": {
				double ca = Math.Cos(0.785), sa = Math.Sin(0.785);
				double lx = x * ca + y * sa, ly = -x * sa + y * ca;
				double cone = Poly(lx, ly, new double[] { -0.5, -0.34, 0.82, 0, -0.5, 0.34 });
				double tt = Cl((lx + 0.5) / 1.32), groove = Math.Sin((lx * 9 + ly / Math.Max(0.05, 0.34 * (1 - tt)) * 2.2)) * 0.5 + 0.5;
				M dr = Mk(cone, Ramp(Cl(0.3 + groove * 0.5 - ly * 0.5), 0x3A4148, 0x8A939C, 0xDDE3E8), 0.05); dr.H = groove * 0.5;
				M baseM = Mk(Math.Max(Math.Abs(lx + 0.68) - 0.18, Math.Abs(ly) - 0.4) - 0.03, Ramp(Cl(0.5 - ly), 0x6A0E0E, 0xB3201E, 0xE0503A), 0.05); baseM.H = 0.3;
				M glow = Mk(Math.Abs(ly) < 0.3 ? Math.Abs(lx + 0.5) - 0.02 : 9, 0x3CFF7A, 1);
				return Over(Over(baseM, dr), glow);
			}
		}
		return None();
	}

	public static Img Icon(string id, int s, int glow) {
		var im = new Img(s, s); var em = new double[s * s]; var cov = new double[s * s];
		var mr = new double[s * s]; var mg = new double[s * s]; var mb = new double[s * s];
		double px = 2.0 / s, e = px;
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			int i = y * s + x; double u = (x + 0.5) * px - 1, v = (y + 0.5) * px - 1;
			// le motif est un peu plus petit que le cadre
			double mu = u / 0.86, mv = v / 0.86;
			M m = Motif(id, mu, mv);
			double c = Cl(0.5 - m.D / px * 0.86) * m.A;
			if (c <= 0) continue;
			M ax = Motif(id, mu + e, mv), bx = Motif(id, mu - e, mv), ay = Motif(id, mu, mv + e), by = Motif(id, mu, mv - e);
			Func<M, double> hgt = delegate (M q) { return SS(0, 0.08, -q.D) * 0.9 + q.H * 0.5; };
			double dhx = (hgt(ax) - hgt(bx)) / (2 * e), dhy = (hgt(ay) - hgt(by)) / (2 * e);
			double diff, spec; Light(-dhx * 0.06, -dhy * 0.06, 1, 24, out diff, out spec);
			double sh = 0.35 + 0.8 * diff, sp = 0.45 * spec * (1 - m.E);
			mr[i] = Mix(m.R * sh + sp, m.R * 1.15, m.E); mg[i] = Mix(m.G * sh + sp, m.G * 1.15, m.E); mb[i] = Mix(m.B * sh + sp, m.B * 1.15, m.E);
			cov[i] = c; em[i] = c * (0.25 + m.E);
		}
		var gl = Blur(em, s, s, Math.Max(2, s / 18));
		var gc = C(glow);
		for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
			int i = y * s + x; double u = (x + 0.5) * px - 1, v = (y + 0.5) * px - 1;
			double qx = Math.Max(Math.Abs(u) - 0.94 + 0.2, 0), qy = Math.Max(Math.Abs(v) - 0.94 + 0.2, 0);
			double box = Len(qx, qy) + Math.Min(Math.Max(Math.Abs(u) - 0.94 + 0.2, Math.Abs(v) - 0.94 + 0.2), 0) - 0.2;
			double inside = Cl(0.5 - box / px);
			if (inside <= 0) continue;
			double rr = Len(u, v), tex = 0.9 + 0.12 * Fbm(u * 6, v * 6, 4, 701);
			var bg = MixC(C(0x0B0B12), MixC(C(0x15151E), gc, 0.22), Cl(1 - rr * 0.9));
			double r = bg[0] * tex + gc[0] * gl[i] * 1.3, g = bg[1] * tex + gc[1] * gl[i] * 1.3, b = bg[2] * tex + gc[2] * gl[i] * 1.3;
			r = Mix(r, mr[i], cov[i]); g = Mix(g, mg[i], cov[i]); b = Mix(b, mb[i], cov[i]);
			// cadre métallique biseauté
			double rim = Cl(0.5 - (Math.Abs(box + 0.035) - 0.03) / px);
			if (rim > 0) {
				double lit = Cl(0.5 + (-u - v) * 0.45 * (box + 0.035 < 0 ? 1 : -1));
				var fc = Ramp(lit * (0.85 + 0.2 * Fbm(u * 20, v * 20, 2, 703)), 0x3A3020, 0x8C7A55, 0xD9C38C, 0xFFF0C8);
				r = Mix(r, fc[0], rim); g = Mix(g, fc[1], rim); b = Mix(b, fc[2], rim);
			}
			im.Set(x, y, Cl(r), Cl(g), Cl(b), inside);
		}
		return im;
	}
}
