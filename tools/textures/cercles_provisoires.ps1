# NB (HD lot 2) : les textures écrites ici sont remplacées en HD par tools/textures/hd/appliquer_hd_lot2.ps1 (et appliquer_hd.ps1) : relancer ceux-ci après.
# Cercles magiques PROVISOIRES (équipe T, #37) : style « arcane », 3 couches blanches 256 x 256 sur fond transparent.
# Blanc = couleur appliquée en jeu (teinte custom_model_data, couleur du sort).
# L'équipe J les remplacera par son générateur définitif (tools/textures/generer_cercles.py).
# Usage : powershell -ExecutionPolicy Bypass -File tools\textures\cercles_provisoires.ps1
# Reproductible : graine fixe.

Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$out = Join-Path $PSScriptRoot '..\..\src\main\resources\assets\arcanum\textures\item\fx\circle'
New-Item -ItemType Directory -Force $out | Out-Null
$S = 256; $C = $S / 2

function New-Canvas {
	$bmp = New-Object System.Drawing.Bitmap $S, $S, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
	$g = [System.Drawing.Graphics]::FromImage($bmp)
	$g.SmoothingMode = 'AntiAlias'
	$g.Clear([System.Drawing.Color]::Transparent)
	return @($bmp, $g)
}

# Trait net + halo doux (deux passes plus larges et transparentes).
function Draw-Glow($g, [scriptblock]$draw, [float]$width) {
	foreach ($pass in @(@(5.0, 28), @(2.6, 70), @(1.0, 255))) {
		$pen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb($pass[1], 255, 255, 255)), ($width * $pass[0])
		$pen.StartCap = 'Round'; $pen.EndCap = 'Round'
		& $draw $pen
		$pen.Dispose()
	}
}

function Circle($g, $pen, [float]$r) { $g.DrawEllipse($pen, $C - $r, $C - $r, 2 * $r, 2 * $r) }

function Save($bmp, $g, $name) {
	$g.Dispose()
	$bmp.Save((Join-Path $out "$name.png"), [System.Drawing.Imaging.ImageFormat]::Png)
	$bmp.Dispose()
}

# --- Couche 1 : anneau (double anneau extérieur + graduations) ---
$bmp, $g = New-Canvas
Draw-Glow $g { param($p) Circle $g $p 120; Circle $g $p 112 } 2.0
Draw-Glow $g {
	param($p)
	for ($i = 0; $i -lt 48; $i++) {
		$a = [Math]::PI * 2 * $i / 48
		$len = if ($i % 4 -eq 0) { 9 } else { 4 }
		$g.DrawLine($p, [float]($C + [Math]::Cos($a) * 112), [float]($C + [Math]::Sin($a) * 112),
			[float]($C + [Math]::Cos($a) * (112 - $len)), [float]($C + [Math]::Sin($a) * (112 - $len)))
	}
} 1.2
Save $bmp $g 'arcane_ring'

# --- Couche 2 : bande de runes (alphabet inventé, procédural) ---
$rand = New-Object System.Random 4242
$bmp, $g = New-Canvas
Draw-Glow $g { param($p) Circle $g $p 98; Circle $g $p 76 } 1.4
$cells = 18
for ($i = 0; $i -lt $cells; $i++) {
	# Une rune = 2 à 4 traits entre les points d'une grille 3 x 3.
	$strokes = @()
	$n = 2 + $rand.Next(3)
	for ($k = 0; $k -lt $n; $k++) {
		$a = $rand.Next(9); do { $b = $rand.Next(9) } while ($b -eq $a)
		$strokes += , @($a, $b)
	}
	$angle = 360.0 * $i / $cells
	$state = $g.Save()
	$g.TranslateTransform($C, $C); $g.RotateTransform($angle); $g.TranslateTransform(0, -87)
	Draw-Glow $g {
		param($p)
		foreach ($s in $strokes) {
			$x1 = ($s[0] % 3 - 1) * 6; $y1 = ([Math]::Floor($s[0] / 3) - 1) * 7
			$x2 = ($s[1] % 3 - 1) * 6; $y2 = ([Math]::Floor($s[1] / 3) - 1) * 7
			$g.DrawLine($p, [float]$x1, [float]$y1, [float]$x2, [float]$y2)
		}
	} 1.3
	$g.Restore($state)
}
Save $bmp $g 'arcane_runes'

# --- Couche 3 : cœur (deux triangles entrelacés + petit cercle) ---
$bmp, $g = New-Canvas
Draw-Glow $g {
	param($p)
	foreach ($off in @(-90, 90)) {
		$pts = for ($k = 0; $k -lt 3; $k++) {
			$a = ($off + 120 * $k) * [Math]::PI / 180
			New-Object System.Drawing.PointF ([float]($C + [Math]::Cos($a) * 70)), ([float]($C + [Math]::Sin($a) * 70))
		}
		$g.DrawPolygon($p, [System.Drawing.PointF[]]$pts)
	}
	Circle $g $p 30
	Circle $g $p 12
} 1.6
Save $bmp $g 'arcane_core'

Write-Output "Cercles provisoires écrits dans $out"
