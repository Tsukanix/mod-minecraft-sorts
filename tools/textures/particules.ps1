# NB (HD lot 2) : les textures écrites ici sont remplacées en HD par tools/textures/hd/appliquer_hd_lot2.ps1 (et appliquer_hd.ps1) : relancer ceux-ci après.
# Textures des particules maison d'Arcanum (vague 5) : blanches sur fond transparent, teintées en jeu par la couleur du sort.
# Dessins originaux, procéduraux et reproductibles (graine fixe). Écrit aussi les définitions assets/arcanum/particles/*.json.
# Usage : powershell -ExecutionPolicy Bypass -File tools\textures\particules.ps1

Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$assets = Join-Path $PSScriptRoot '..\..\src\main\resources\assets\arcanum'
$tex = Join-Path $assets 'textures\particle'
$defs = Join-Path $assets 'particles'
New-Item -ItemType Directory -Force $tex, $defs | Out-Null
$utf8 = New-Object System.Text.UTF8Encoding $false
$rand = New-Object System.Random 1717

function New-Canvas([int]$size) {
	$bmp = New-Object System.Drawing.Bitmap $size, $size, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
	$g = [System.Drawing.Graphics]::FromImage($bmp)
	$g.SmoothingMode = 'AntiAlias'
	$g.Clear([System.Drawing.Color]::Transparent)
	return @($bmp, $g)
}

function Save($bmp, $g, $name) {
	$g.Dispose()
	$bmp.Save((Join-Path $tex "$name.png"), [System.Drawing.Imaging.ImageFormat]::Png)
	$bmp.Dispose()
}

function Pen([int]$alpha, [float]$width) {
	$p = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb($alpha, 255, 255, 255)), $width
	$p.StartCap = 'Round'; $p.EndCap = 'Round'
	return $p
}

# Halo radial doux (centre plein, bord transparent).
function Glow($g, [float]$cx, [float]$cy, [float]$r, [int]$alpha) {
	$path = New-Object System.Drawing.Drawing2D.GraphicsPath
	$path.AddEllipse($cx - $r, $cy - $r, 2 * $r, 2 * $r)
	$brush = New-Object System.Drawing.Drawing2D.PathGradientBrush $path
	$brush.CenterColor = [System.Drawing.Color]::FromArgb($alpha, 255, 255, 255)
	$brush.SurroundColors = @([System.Drawing.Color]::FromArgb(0, 255, 255, 255))
	$g.FillPath($brush, $path)
	$brush.Dispose(); $path.Dispose()
}

function Def($name, [string[]]$textures) {
	$list = ($textures | ForEach-Object { '"arcanum:' + $_ + '"' }) -join ', '
	[IO.File]::WriteAllText((Join-Path $defs "$name.json"), "{`n`t""textures"": [$list]`n}`n", $utf8)
}

# --- Runes : alphabet inventé (traits sur une grille 3 x 3), 8 symboles ---
$runes = @()
for ($k = 0; $k -lt 8; $k++) {
	$bmp, $g = New-Canvas 16
	$n = 2 + $rand.Next(3)
	$strokes = for ($s = 0; $s -lt $n; $s++) { $a = $rand.Next(9); do { $b = $rand.Next(9) } while ($b -eq $a); , @($a, $b) }
	foreach ($pass in @(@(70, 3.2), @(255, 1.4))) {
		$p = Pen $pass[0] $pass[1]
		foreach ($st in $strokes) {
			$x1 = 3 + ($st[0] % 3) * 5; $y1 = 3 + [Math]::Floor($st[0] / 3) * 5
			$x2 = 3 + ($st[1] % 3) * 5; $y2 = 3 + [Math]::Floor($st[1] / 3) * 5
			$g.DrawLine($p, [float]$x1, [float]$y1, [float]$x2, [float]$y2)
		}
		$p.Dispose()
	}
	Save $bmp $g "rune_$k"; $runes += "rune_$k"
}
Def 'rune' $runes

# --- Étincelle d'étoile : 4 branches, 3 tailles (animation de scintillement) ---
$stars = @()
foreach ($i in 0..2) {
	$bmp, $g = New-Canvas 16
	$len = 3.5 + $i * 2
	Glow $g 8 8 (2.5 + $i) 200
	$p = Pen 255 1.2
	$g.DrawLine($p, [float](8 - $len), 8, [float](8 + $len), 8)
	$g.DrawLine($p, 8, [float](8 - $len), 8, [float](8 + $len))
	$p.Dispose()
	Save $bmp $g "star_spark_$i"; $stars += "star_spark_$i"
}
Def 'star_spark' ($stars + @($stars[1]))

# --- Braise : point incandescent ---
$bmp, $g = New-Canvas 16
Glow $g 8 8 7 160
Glow $g 8 8 3.5 255
Save $bmp $g 'ember'
Def 'ember' @('ember')

# --- Éclat de glace : 2 cristaux ---
$shards = @()
foreach ($i in 0..1) {
	$bmp, $g = New-Canvas 16
	$pts = if ($i -eq 0) { @(@(8, 1), @(11, 8), @(8, 15), @(5, 8)) } else { @(@(4, 2), @(12, 5), @(11, 14), @(5, 11)) }
	$poly = [System.Drawing.PointF[]]($pts | ForEach-Object { New-Object System.Drawing.PointF ([float]$_[0]), ([float]$_[1]) })
	$g.FillPolygon((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(110, 255, 255, 255))), $poly)
	$p = Pen 255 1.0; $g.DrawPolygon($p, $poly); $g.DrawLine($p, $poly[0], $poly[2]); $p.Dispose()
	Save $bmp $g "ice_shard_$i"; $shards += "ice_shard_$i"
}
Def 'ice_shard' $shards

# --- Volute du vide : cœur noir opaque, bord lumineux (le noir reste noir après la teinte) ---
$bmp, $g = New-Canvas 16
Glow $g 8 8 7.5 220
$g.FillEllipse((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 0, 0, 0))), 4.5, 4.5, 7, 7)
Save $bmp $g 'void_wisp'
Def 'void_wisp' @('void_wisp')

# --- Trait de lame : croissant ---
$bmp, $g = New-Canvas 32
foreach ($pass in @(@(60, 5.0), @(255, 2.0))) {
	$p = Pen $pass[0] $pass[1]
	$g.DrawArc($p, 4, 4, 24, 24, 200, 140)
	$p.Dispose()
}
Save $bmp $g 'blade_slash'
Def 'blade_slash' @('blade_slash')

# --- Traînée de vent : ligne fine horizontale, plus épaisse au centre ---
$bmp, $g = New-Canvas 32
$p = Pen 80 3.0; $g.DrawLine($p, 3, 16, 29, 16); $p.Dispose()
$p = Pen 255 1.0; $g.DrawLine($p, 2, 16, 30, 16); $p.Dispose()
Save $bmp $g 'wind_streak'
Def 'wind_streak' @('wind_streak')

# --- Pétale : 2 formes ---
$petals = @()
foreach ($i in 0..1) {
	$bmp, $g = New-Canvas 16
	$path = New-Object System.Drawing.Drawing2D.GraphicsPath
	if ($i -eq 0) { $path.AddBezier(8, 2, 14, 6, 12, 13, 8, 14); $path.AddBezier(8, 14, 4, 13, 2, 6, 8, 2) }
	else { $path.AddBezier(3, 8, 7, 2, 13, 4, 13, 8); $path.AddBezier(13, 8, 13, 12, 7, 14, 3, 8) }
	$g.FillPath((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(200, 255, 255, 255))), $path)
	$p = Pen 255 0.8; $g.DrawPath($p, $path); $p.Dispose(); $path.Dispose()
	Save $bmp $g "petal_$i"; $petals += "petal_$i"
}
Def 'petal' $petals

# --- Onde de choc : anneau ---
$bmp, $g = New-Canvas 64
foreach ($pass in @(@(50, 7.0), @(120, 3.5), @(255, 1.5))) {
	$p = Pen $pass[0] $pass[1]
	$g.DrawEllipse($p, 6, 6, 52, 52)
	$p.Dispose()
}
Save $bmp $g 'shockwave'
Def 'shockwave' @('shockwave')

# --- Arc électrique (vague 6) : point très lumineux, bord doux ---
$bmp, $g = New-Canvas 8
Glow $g 4 4 4 170
Glow $g 4 4 2 255
Save $bmp $g 'arc'
Def 'arc' @('arc')

Write-Output "Particules écrites dans $tex et $defs"
