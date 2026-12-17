# NB (vague 8b) : certaines textures écrites ici sont remplacées en HD par tools/textures/hd/appliquer_hd.ps1 : relancer celui-ci après.
# Vague 8b : textures de la Lune volée (nos dessins, générés ici).
#   cercle « stolen_moon » (3 couches blanches 256, teintées en jeu) : anneau à croissants, couronne de flocons, flocon
#   disque « moon_disc » (3 couches en couleur, non teintées) : halo bleuté, rayons de givre, surface de la lune à cratères
#   item/fx/ice_crystal (64) : glace translucide à fissures (pilier de glace) ; item/fx/ice_core (16) : cœur lumineux
#   mob_effect/moon_stride (18) : icône de l'effet Pas lunaire
#   spell/stolen_moon (32) : icône du sort
# Usage : powershell -ExecutionPolicy Bypass -File tools\textures\lune_vague8b.ps1

Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..\src\main\resources\assets\arcanum')).Path
$out = Join-Path $root 'textures\item\fx\circle'
$S = 256; $C = $S / 2
$u8 = New-Object System.Text.UTF8Encoding $false

Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System;
using System.Drawing;
using System.Drawing.Imaging;

public static class Moon {
	static double Hash(int x, int y, int s) {
		unchecked {
			int h = x * 374761393 + y * 668265263 + s * 1442695041;
			h = (h ^ (h >> 13)) * 1274126177;
			return ((h ^ (h >> 16)) & 0x7fffffff) / (double)0x7fffffff;
		}
	}
	static double Smooth(double x, double y, int s) {
		int xi = (int)Math.Floor(x), yi = (int)Math.Floor(y);
		double fx = x - xi, fy = y - yi;
		fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy);
		double a = Hash(xi, yi, s), b = Hash(xi + 1, yi, s), c = Hash(xi, yi + 1, s), d = Hash(xi + 1, yi + 1, s);
		return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
	}
	public static double Fbm(double x, double y, int s, int oct) {
		double v = 0, amp = 0.5, tot = 0;
		for (int i = 0; i < oct; i++) { v += Smooth(x, y, s + i * 31) * amp; tot += amp; x *= 2.03; y *= 2.03; amp *= 0.5; }
		return v / tot;
	}
	static int Mix(int a, int b, double t) {
		t = Math.Max(0, Math.Min(1, t));
		int r = (int)(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
		int g = (int)(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
		int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
		return (r << 16) | (g << 8) | bl;
	}
	static void Put(Bitmap b, int x, int y, int rgb, double a) {
		int al = (int)Math.Round(Math.Max(0, Math.Min(1, a)) * 255);
		b.SetPixel(x, y, Color.FromArgb(al, (rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255));
	}

	/** Surface de la lune : mers sombres, cratères à rebord clair, bord adouci, éclairage venu d'en haut à gauche. */
	public static Bitmap Surface(int n) {
		Bitmap b = new Bitmap(n, n, PixelFormat.Format32bppArgb);
		double c = n / 2.0, R = n * 0.46;
		// cratères : centre, rayon
		double[,] cr = new double[34, 3];
		for (int i = 0; i < 34; i++) {
			double a = Hash(i, 1, 7) * Math.PI * 2, d = Math.Sqrt(Hash(i, 2, 7)) * R * 0.9;
			cr[i, 0] = c + Math.Cos(a) * d; cr[i, 1] = c + Math.Sin(a) * d; cr[i, 2] = 3 + Math.Pow(Hash(i, 3, 7), 2.2) * R * 0.22;
		}
		for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
			double dx = x + 0.5 - c, dy = y + 0.5 - c, r = Math.Sqrt(dx * dx + dy * dy);
			if (r > R + 1.5) { Put(b, x, y, 0, 0); continue; }
			double maria = Fbm(x / (n / 5.0), y / (n / 5.0), 11, 5);
			double grain = Fbm(x / 3.0, y / 3.0, 13, 3);
			double v = 0.78 - Math.Max(0, maria - 0.52) * 1.4 + (grain - 0.5) * 0.12;
			for (int i = 0; i < 34; i++) {
				double ex = x - cr[i, 0], ey = y - cr[i, 1], er = Math.Sqrt(ex * ex + ey * ey) / cr[i, 2];
				if (er < 1.25) {
					if (er < 0.85) v -= 0.16 * (1 - er / 0.85) + (ex + ey) / cr[i, 2] * 0.05; // creux, ombre côté lumière
					else if (er < 1.05) v += 0.12;                                         // rebord
					else v += 0.05 * (1.25 - er) / 0.2;                                    // éjecta
				}
			}
			// relief sphérique : un peu plus sombre au bord, lumière en haut à gauche
			double z = Math.Sqrt(Math.Max(0, 1 - (r / R) * (r / R)));
			double light = 0.55 + 0.45 * (z * 0.7 + (-dx - dy) / R * 0.2);
			v *= light;
			int col = Mix(0x2A3348, 0xF1F4FF, v);
			col = Mix(col, 0xBFD8FF, 0.12);
			double alpha = r > R ? (R + 1.5 - r) / 1.5 : 1;
			Put(b, x, y, col, alpha);
		}
		return b;
	}

	/** Halo bleuté autour du disque (transparent au centre, sous la surface). */
	public static Bitmap Halo(int n) {
		Bitmap b = new Bitmap(n, n, PixelFormat.Format32bppArgb);
		double c = n / 2.0;
		for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
			double r = Math.Sqrt((x + 0.5 - c) * (x + 0.5 - c) + (y + 0.5 - c) * (y + 0.5 - c)) / c;
			double a = r < 0.62 ? 0.75 : Math.Max(0, 1 - (r - 0.62) / 0.38);
			a = Math.Pow(a, 1.8) * 0.85;
			Put(b, x, y, Mix(0xDDEBFF, 0x7FA6FF, r), a);
		}
		return b;
	}

	/** Rayons de givre : fines aiguilles bleutées qui partent du disque. */
	public static Bitmap Rays(int n) {
		Bitmap b = new Bitmap(n, n, PixelFormat.Format32bppArgb);
		double c = n / 2.0;
		for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
			double dx = x + 0.5 - c, dy = y + 0.5 - c;
			double r = Math.Sqrt(dx * dx + dy * dy) / c, ang = Math.Atan2(dy, dx);
			double ray = Math.Pow(Math.Abs(Math.Cos(ang * 9)), 60) + 0.6 * Math.Pow(Math.Abs(Math.Cos(ang * 9 + Math.PI / 2)), 90);
			double a = r < 0.5 ? 0 : ray * Math.Max(0, 1 - (r - 0.5) / 0.5) * Math.Min(1, (r - 0.5) / 0.08);
			Put(b, x, y, 0xE8F3FF, a * 0.9);
		}
		return b;
	}

	/** Glace : bleu translucide, voiles plus clairs, fissures blanches, bord givré. */
	public static Bitmap Ice(int n) {
		Bitmap b = new Bitmap(n, n, PixelFormat.Format32bppArgb);
		for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
			double v = Fbm(x / 9.0, y / 14.0, 5, 4);
			double crack = Math.Abs(Fbm(x / 7.0, y / 7.0, 9, 3) - 0.5);
			int col = Mix(0x5E9CE8, 0xE4F4FF, v * 1.2 - 0.1);
			double a = 0.58 + v * 0.3;
			if (crack < 0.018) { col = 0xFFFFFF; a = 0.95; }
			else if (crack < 0.035) { col = Mix(col, 0xFFFFFF, 0.5); a = 0.8; }
			int e = Math.Min(Math.Min(x, y), Math.Min(n - 1 - x, n - 1 - y));
			if (e == 0) { col = 0xF4FBFF; a = 0.95; } else if (e == 1) { col = Mix(col, 0xF4FBFF, 0.5); a = 0.85; }
			Put(b, x, y, col, a);
		}
		return b;
	}

	/** Cœur du pilier : bleu très clair, presque blanc, opaque (il brille). */
	public static Bitmap Core(int n) {
		Bitmap b = new Bitmap(n, n, PixelFormat.Format32bppArgb);
		for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
			double v = Fbm(x / 3.0, y / 3.0, 21, 2);
			Put(b, x, y, Mix(0xBFE6FF, 0xFFFFFF, v), 1);
		}
		return b;
	}
}
'@

function Save-Bmp($bmp, [string]$rel) {
	$p = Join-Path $root $rel
	New-Item -ItemType Directory -Force (Split-Path $p) | Out-Null
	$bmp.Save($p, [System.Drawing.Imaging.ImageFormat]::Png)
	$bmp.Dispose()
}
function Write-CircleModels([string]$style, [string]$layer) {
	$model = "{`n`t""parent"": ""arcanum:fx/plane"",`n`t""textures"": {`n`t`t""layer"": ""arcanum:item/fx/circle/${style}_$layer""`n`t}`n}`n"
	[IO.File]::WriteAllText((Join-Path $root "models\fx\circle_${style}_$layer.json"), $model, $u8)
	$item = "{`n`t""model"": {`n`t`t""type"": ""minecraft:model"",`n`t`t""model"": ""arcanum:fx/circle_${style}_$layer"",`n`t`t""tints"": [`n`t`t`t{`n`t`t`t`t""type"": ""minecraft:custom_model_data"",`n`t`t`t`t""index"": 0,`n`t`t`t`t""default"": 16777215`n`t`t`t}`n`t`t]`n`t}`n}`n"
	[IO.File]::WriteAllText((Join-Path $root "items\circle\${style}_$layer.json"), $item, $u8)
}

# ---------- disque de la lune ----------
Save-Bmp ([Moon]::Halo(256)) 'textures\item\fx\circle\moon_disc_ring.png'
Save-Bmp ([Moon]::Rays(256)) 'textures\item\fx\circle\moon_disc_runes.png'
Save-Bmp ([Moon]::Surface(256)) 'textures\item\fx\circle\moon_disc_core.png'
foreach ($l in 'ring', 'runes', 'core') { Write-CircleModels 'moon_disc' $l }

# ---------- cercle « stolen_moon » (blanc, teinté en jeu) ----------
function New-Canvas {
	$bmp = New-Object System.Drawing.Bitmap $S, $S, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
	$g = [System.Drawing.Graphics]::FromImage($bmp)
	$g.SmoothingMode = 'AntiAlias'
	$g.Clear([System.Drawing.Color]::Transparent)
	return @($bmp, $g)
}
function Glow($g, [scriptblock]$draw, [float]$width) {
	foreach ($pass in @(@(5.0, 26), @(2.6, 70), @(1.0, 255))) {
		$pen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb($pass[1], 255, 255, 255)), ($width * $pass[0])
		$pen.StartCap = 'Round'; $pen.EndCap = 'Round'; $pen.LineJoin = 'Round'
		& $draw $pen
		$pen.Dispose()
	}
}
function Circle($g, $pen, [float]$r) { $g.DrawEllipse($pen, $C - $r, $C - $r, 2 * $r, 2 * $r) }
function P([double]$r, [double]$a) { New-Object System.Drawing.PointF ([float]($C + [Math]::Cos($a) * $r)), ([float]($C + [Math]::Sin($a) * $r)) }
function Line($g, $pen, $a, $b) { $g.DrawLine($pen, $a, $b) }
function Crescent($g, [double]$cx, [double]$cy, [double]$r, [double]$ang, [int]$alpha) {
	$path = New-Object System.Drawing.Drawing2D.GraphicsPath
	$path.AddEllipse([float]($cx - $r), [float]($cy - $r), [float](2 * $r), [float](2 * $r))
	$cut = New-Object System.Drawing.Drawing2D.GraphicsPath
	$ox = [Math]::Cos($ang) * $r * 0.45; $oy = [Math]::Sin($ang) * $r * 0.45
	$cut.AddEllipse([float]($cx + $ox - $r * 0.9), [float]($cy + $oy - $r * 0.9), [float](1.8 * $r), [float](1.8 * $r))
	$reg = New-Object System.Drawing.Region $path
	$reg.Exclude($cut)
	$g.FillRegion((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb($alpha, 255, 255, 255))), $reg)
}
# petit flocon à 6 branches
function Flake($g, $pen, [double]$cx, [double]$cy, [double]$r) {
	for ($k = 0; $k -lt 6; $k++) {
		$a = $k * [Math]::PI / 3
		$tip = New-Object System.Drawing.PointF ([float]($cx + [Math]::Cos($a) * $r)), ([float]($cy + [Math]::Sin($a) * $r))
		$g.DrawLine($pen, [float]$cx, [float]$cy, $tip.X, $tip.Y)
		$mx = $cx + [Math]::Cos($a) * $r * 0.55; $my = $cy + [Math]::Sin($a) * $r * 0.55
		foreach ($s in -1, 1) {
			$b = $a + $s * 0.7
			$g.DrawLine($pen, [float]$mx, [float]$my, [float]($mx + [Math]::Cos($b) * $r * 0.35), [float]($my + [Math]::Sin($b) * $r * 0.35))
		}
	}
}
$style = 'stolen_moon'

# anneau : double cercle, 8 croissants qui suivent les phases, graduations
$bmp, $g = New-Canvas
Glow $g { param($pen) Circle $g $pen 120; Circle $g $pen 104 } 1.6
Glow $g { param($pen) for ($i = 0; $i -lt 64; $i++) { $a = $i * [Math]::PI / 32; $l = if ($i % 8 -eq 0) { 10 } else { 4 }; Line $g $pen (P 104 $a) (P (104 + $l) $a) } } 1.0
for ($i = 0; $i -lt 8; $i++) {
	$a = $i * [Math]::PI / 4 + [Math]::PI / 8
	$pc = P 112 $a
	Crescent $g $pc.X $pc.Y 7.5 ($a + $i * 0.8) 255
}
$g.Dispose(); Save-Bmp $bmp "textures\item\fx\circle\${style}_ring.png"; Write-CircleModels $style 'ring'

# couronne : flocons et losanges en alternance entre deux cercles fins
$bmp, $g = New-Canvas
Glow $g { param($pen) Circle $g $pen 92; Circle $g $pen 66 } 1.0
Glow $g {
	param($pen)
	for ($i = 0; $i -lt 12; $i++) {
		$a = $i * [Math]::PI / 6
		$p = P 79 $a
		if ($i % 2 -eq 0) { Flake $g $pen $p.X $p.Y 9 }
		else { $g.DrawPolygon($pen, [System.Drawing.PointF[]]@((P 71 $a), (P 79 ($a + 0.09)), (P 87 $a), (P 79 ($a - 0.09)))) }
	}
} 1.1
$g.Dispose(); Save-Bmp $bmp "textures\item\fx\circle\${style}_runes.png"; Write-CircleModels $style 'runes'

# cœur : grand flocon, hexagone, croissant au centre
$bmp, $g = New-Canvas
Glow $g { param($pen) Flake $g $pen $C $C 54 } 1.8
Glow $g { param($pen) $g.DrawPolygon($pen, [System.Drawing.PointF[]](0..5 | ForEach-Object { P 30 ($_ * [Math]::PI / 3 + [Math]::PI / 6) })) } 1.2
Crescent $g $C $C 14 -0.6 255
$g.Dispose(); Save-Bmp $bmp "textures\item\fx\circle\${style}_core.png"; Write-CircleModels $style 'core'

# ---------- pilier de glace ----------
Save-Bmp ([Moon]::Ice(64)) 'textures\item\fx\ice_crystal.png'
Save-Bmp ([Moon]::Core(16)) 'textures\item\fx\ice_core.png'

# ---------- icônes ----------
function Icon([int]$n, [string]$rel, [bool]$withFlake) {
	$bmp = New-Object System.Drawing.Bitmap $n, $n, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
	$g = [System.Drawing.Graphics]::FromImage($bmp)
	$g.SmoothingMode = 'AntiAlias'
	$g.Clear([System.Drawing.Color]::Transparent)
	$k = $n / 18.0
	# croissant bleu pâle avec contour sombre
	$path = New-Object System.Drawing.Drawing2D.GraphicsPath
	$path.AddEllipse([float](2 * $k), [float](2 * $k), [float](13 * $k), [float](13 * $k))
	$cut = New-Object System.Drawing.Drawing2D.GraphicsPath
	$cut.AddEllipse([float](6.5 * $k), [float](0.5 * $k), [float](12 * $k), [float](12 * $k))
	$reg = New-Object System.Drawing.Region $path; $reg.Exclude($cut)
	$g.FillRegion((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 30, 44, 84))), $reg)
	$reg2 = $reg.Clone(); $mat = New-Object System.Drawing.Drawing2D.Matrix; $mat.Translate([float](0.6 * $k), [float](-0.6 * $k)); $mat.Scale(0.92, 0.92); $reg2.Transform($mat)
	$g.FillRegion((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 214, 234, 255))), $reg2)
	if ($withFlake) {
		$pen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 150, 210, 255)), ([float](1.1 * $k))
		Flake $g $pen (12.8 * $k) (12.6 * $k) (3.8 * $k)
	}
	$g.Dispose()
	Save-Bmp $bmp $rel
}
Icon 18 'textures\mob_effect\moon_stride.png' $true
Icon 32 'textures\spell\stolen_moon.png' $true

Write-Output 'vague 8b : textures de la Lune volée écrites'
