# Vague 13 : textures de l'armure d'archimage (dessin maison, aucun asset copié).
#   - icônes 64 px : textures/item/archmage_{hood,robe,leggings,boots}.png
#   - armure portée (gabarit humanoïde standard 64 x 32, dessiné en 128 x 64) :
#       textures/entity/equipment/humanoid/archmage.png          (capuche, robe + manches, bottes)
#       textures/entity/equipment/humanoid_leggings/archmage.png (ceinture et bas de robe)
# Style : velours violet profond, liserés d'or, runes et gemmes violettes lumineuses, dégradés doux.
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$assets = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\src\main\resources\assets\arcanum\textures')).Path
New-Item -ItemType Directory -Force "$assets\item", "$assets\entity\equipment\humanoid", "$assets\entity\equipment\humanoid_leggings" | Out-Null

$Deep = [Drawing.Color]::FromArgb(255, 38, 18, 74)
$Robe = [Drawing.Color]::FromArgb(255, 74, 36, 140)
$Light = [Drawing.Color]::FromArgb(255, 120, 72, 200)
$Gold = [Drawing.Color]::FromArgb(255, 232, 195, 90)
$GoldDark = [Drawing.Color]::FromArgb(255, 150, 110, 40)
$Glow = [Drawing.Color]::FromArgb(255, 200, 140, 255)
$Leather = [Drawing.Color]::FromArgb(255, 46, 30, 40)

function New-Canvas([int]$w, [int]$h) {
	$bmp = New-Object Drawing.Bitmap $w, $h, ([Drawing.Imaging.PixelFormat]::Format32bppArgb)
	$g = [Drawing.Graphics]::FromImage($bmp)
	$g.Clear([Drawing.Color]::Transparent)
	return @($bmp, $g)
}

# Rectangle de tissu : dégradé vertical clair -> sombre, petit reflet en haut.
function Fill-Cloth($g, [float]$x, [float]$y, [float]$w, [float]$h, $top, $bottom) {
	$rect = New-Object Drawing.RectangleF $x, $y, $w, $h
	$brush = New-Object Drawing.Drawing2D.LinearGradientBrush ((New-Object Drawing.PointF $x, $y), (New-Object Drawing.PointF $x, ($y + $h + 0.01)), $top, $bottom)
	$g.FillRectangle($brush, $rect)
	$brush.Dispose()
}

function Line($g, $color, [float]$width, [float]$x1, [float]$y1, [float]$x2, [float]$y2) {
	$pen = New-Object Drawing.Pen $color, $width
	$g.DrawLine($pen, $x1, $y1, $x2, $y2)
	$pen.Dispose()
}

function Gem($g, [float]$cx, [float]$cy, [float]$r) {
	$halo = New-Object Drawing.Drawing2D.GraphicsPath
	$halo.AddEllipse($cx - $r * 2, $cy - $r * 2, $r * 4, $r * 4)
	$pb = New-Object Drawing.Drawing2D.PathGradientBrush $halo
	$pb.CenterColor = [Drawing.Color]::FromArgb(150, $Glow)
	$pb.SurroundColors = @([Drawing.Color]::FromArgb(0, $Glow))
	$g.FillPath($pb, $halo)
	$pts = @((New-Object Drawing.PointF $cx, ($cy - $r)), (New-Object Drawing.PointF ($cx + $r * 0.8), $cy), (New-Object Drawing.PointF $cx, ($cy + $r)), (New-Object Drawing.PointF ($cx - $r * 0.8), $cy))
	$g.FillPolygon((New-Object Drawing.SolidBrush $Glow), $pts)
	$g.FillEllipse((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(230, 255, 245, 255))), $cx - $r * 0.25, $cy - $r * 0.45, $r * 0.4, $r * 0.4)
}

# ---------------------------------------------------------------- armure portée (128 x 64 = gabarit 64 x 32 × 2)
$S = 2
function U([float]$v) { return $v * $S }

# humanoid : capuche (tête), robe (corps), manches (bras), bottes (bas des jambes)
$c = New-Canvas 128 64; $bmp = $c[0]; $g = $c[1]
$g.SmoothingMode = 'AntiAlias'
# Tête : toutes les faces en tissu, la face avant ouverte (visage visible) avec un bord doré.
Fill-Cloth $g (U 0) (U 0) (U 32) (U 16) $Robe $Deep
Fill-Cloth $g (U 8) (U 0) (U 8) (U 8) $Light $Robe          # dessus : pointe de la capuche, plus claire
$g.SetClip((New-Object Drawing.RectangleF (U 9), (U 10), (U 6), (U 6)))
$g.Clear([Drawing.Color]::Transparent)                     # ouverture du visage
$g.ResetClip()
Line $g $Gold 1.6 (U 8.6) (U 9.6) (U 15.4) (U 9.6)
Line $g $Gold 1.2 (U 8.6) (U 9.6) (U 8.6) (U 16)
Line $g $Gold 1.2 (U 15.4) (U 9.6) (U 15.4) (U 16)
Gem $g (U 12) (U 8.8) 2.2
foreach ($fx in 0, 16, 24) { Line $g $Gold 1.2 (U $fx) (U 15.4) (U ($fx + 8)) (U 15.4) }   # liseré au bas de la capuche
# Corps (robe) : faces 16..40 x 20..32, dessus 20..36 x 16..20
Fill-Cloth $g (U 16) (U 20) (U 24) (U 12) $Robe $Deep
Fill-Cloth $g (U 20) (U 16) (U 16) (U 4) $Light $Robe
Line $g $Gold 2.4 (U 24) (U 20) (U 24) (U 32)               # fermeture dorée devant
Line $g $GoldDark 1.2 (U 20) (U 26) (U 28) (U 26)           # ceinture
Line $g $Gold 1.6 (U 20) (U 25.6) (U 28) (U 25.6)
Gem $g (U 24) (U 23) 3.0
foreach ($fx in 16, 20, 28, 32) { Line $g $Gold 1.2 (U $fx) (U 31.4) (U ($fx + 4 + [int]($fx -eq 32) * 4)) (U 31.4) }
# runes au dos
foreach ($i in 0..2) { $ry = 22 + $i * 3; Line $g $Glow 1.2 (U 34) (U $ry) (U 38) (U ($ry + 1.5)); Line $g $Glow 1.2 (U 38) (U $ry) (U 34) (U ($ry + 1.5)) }
# Bras (manches) : 40..56 x 16..32
Fill-Cloth $g (U 40) (U 20) (U 16) (U 12) $Robe $Deep
Fill-Cloth $g (U 44) (U 16) (U 8) (U 4) $Light $Robe
Line $g $Gold 1.6 (U 40) (U 30.6) (U 56) (U 30.6)           # revers doré des manches
Line $g $Glow 1.0 (U 40) (U 28.6) (U 56) (U 28.6)
# Jambes du calque humanoïde = bottes : seulement le bas (v 26..32)
Fill-Cloth $g (U 0) (U 26) (U 16) (U 6) $Leather ([Drawing.Color]::FromArgb(255, 24, 14, 22))
Fill-Cloth $g (U 4) (U 16) (U 8) (U 4) $Leather $Leather     # semelle (dessous de la jambe)
Line $g $Gold 1.6 (U 0) (U 26.6) (U 16) (U 26.6)
Gem $g (U 6) (U 28.5) 1.6
$bmp.Save("$assets\entity\equipment\humanoid\archmage.png", [Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose()

# humanoid_leggings : ceinture (corps) et bas de robe (jambes)
$c = New-Canvas 128 64; $bmp = $c[0]; $g = $c[1]
$g.SmoothingMode = 'AntiAlias'
Fill-Cloth $g (U 16) (U 20) (U 24) (U 12) $Robe $Deep
Line $g $Gold 1.6 (U 16) (U 21) (U 40) (U 21)
Fill-Cloth $g (U 0) (U 20) (U 16) (U 12) $Robe $Deep
Fill-Cloth $g (U 4) (U 16) (U 8) (U 4) $Robe $Robe
Line $g $Gold 1.6 (U 0) (U 30.8) (U 16) (U 30.8)
foreach ($lx in 2, 6, 10, 14) { Line $g $Glow 1.0 (U $lx) (U 23) (U $lx) (U 28) }
$bmp.Save("$assets\entity\equipment\humanoid_leggings\archmage.png", [Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose()

# ---------------------------------------------------------------- icônes 64 px
function Icon([string]$name, [scriptblock]$draw) {
	$c = New-Canvas 64 64; $bmp = $c[0]; $g = $c[1]
	$g.SmoothingMode = 'AntiAlias'
	& $draw $g
	$bmp.Save("$assets\item\$name.png", [Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose()
}
function Poly($g, $color, [float[]]$xy) {
	$pts = for ($i = 0; $i -lt $xy.Length; $i += 2) { New-Object Drawing.PointF $xy[$i], $xy[$i + 1] }
	$path = New-Object Drawing.Drawing2D.GraphicsPath; $path.AddPolygon([Drawing.PointF[]]$pts)
	$b = $path.GetBounds()
	$brush = New-Object Drawing.Drawing2D.LinearGradientBrush ((New-Object Drawing.PointF $b.X, $b.Y), (New-Object Drawing.PointF ($b.X + $b.Width), ($b.Y + $b.Height + 0.01)), $Light, $Deep)
	$g.FillPath($brush, $path)
	$g.DrawPath((New-Object Drawing.Pen ([Drawing.Color]::FromArgb(255, 20, 8, 40)), 2), $path)
}

Icon 'archmage_hood' {
	param($g)
	Poly $g $Robe @(32, 3, 44, 22, 54, 50, 46, 58, 18, 58, 10, 50, 20, 22)
	$g.FillEllipse((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 14, 6, 26))), 21, 30, 22, 24)   # ombre du visage
	Line $g $Gold 3 12 52 52 52
	Gem $g 32 26 4
	Gem $g 35 40 1.5
}
Icon 'archmage_robe' {
	param($g)
	Poly $g $Robe @(18, 6, 46, 6, 60, 18, 54, 30, 48, 26, 50, 60, 14, 60, 16, 26, 10, 30, 4, 18)
	Line $g $Gold 3 32 8 32 60
	Line $g $Gold 3 15 38 49 38
	Line $g $Gold 2 14 58 50 58
	Gem $g 32 22 5
}
Icon 'archmage_leggings' {
	param($g)
	Poly $g $Robe @(12, 6, 52, 6, 54, 60, 36, 60, 32, 26, 28, 60, 10, 60)
	Line $g $Gold 3 12 10 52 10
	Line $g $Gold 2 11 57 29 57
	Line $g $Gold 2 35 57 53 57
	Gem $g 32 16 3
}
Icon 'archmage_boots' {
	param($g)
	foreach ($ox in 0, 28) {
		$path = @((6 + $ox), 14, (22 + $ox), 14, (24 + $ox), 44, (32 + $ox), 50, (32 + $ox), 58, (4 + $ox), 58)
		Poly $g $Leather ([float[]]$path)
		Line $g $Gold 3 (5 + $ox) 18 (23 + $ox) 18
		Gem $g (14 + $ox) 30 2.5
	}
}
"textures d'armure : ok"
