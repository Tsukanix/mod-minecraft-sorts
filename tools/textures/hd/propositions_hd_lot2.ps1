# Propositions HD, lot 2 : les 21 cercles restants et les particules secondaires (rien n'est écrit dans le mod).
param([string]$Out = 'E:\claude code\propositions-hd\lot2')
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -Path (Join-Path $PSScriptRoot 'HdGen.cs') -ReferencedAssemblies System.Drawing
$T = 'E:\Projet\src\main\resources\assets\arcanum\textures'
New-Item -ItemType Directory -Force $Out, "$Out\textures" | Out-Null

function New-Sheet($w, $h, $title) {
	$bmp = New-Object Drawing.Bitmap $w, $h
	$g = [Drawing.Graphics]::FromImage($bmp)
	$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAliasGridFit'
	$g.Clear([Drawing.Color]::FromArgb(255, 24, 25, 32))
	$g.DrawString($title, (New-Object Drawing.Font 'Segoe UI', 17, ([Drawing.FontStyle]::Bold)), [Drawing.Brushes]::White, 16, 10)
	return @($bmp, $g)
}
function Label($g, $text, $x, $y, $size = 10, $color = 'LightGray') {
	$g.DrawString($text, (New-Object Drawing.Font 'Segoe UI', $size), (New-Object Drawing.SolidBrush ([Drawing.Color]::FromName($color))), $x, $y)
}
function Draw-Tinted($g, $img, $rgb, $rect) {
	$c = [Drawing.Color]::FromArgb([int]($rgb -bor 0xFF000000))
	$cm = New-Object Drawing.Imaging.ColorMatrix
	$cm.Matrix00 = $c.R / 255; $cm.Matrix11 = $c.G / 255; $cm.Matrix22 = $c.B / 255; $cm.Matrix33 = 1; $cm.Matrix44 = 1
	$ia = New-Object Drawing.Imaging.ImageAttributes; $ia.SetColorMatrix($cm)
	$g.DrawImage($img, $rect, 0, 0, $img.Width, $img.Height, 'Pixel', $ia)
}

# ---------------------------------------------------------------- cercles : style, couleur des lignes, halo, étoile n/pas, glyphes, polygone, motif
$cercles = @(
	@('arcane', 0xA070FF, 0x7A3DFF, 7, 3, 28, 7, 'septagram'), @('abyss_orb', 0x2F6BFF, 0x1A4AD8, 6, 2, 24, 6, 'hexdots'),
	@('amass', 0xC9A27A, 0x9C7A55, 12, 5, 32, 12, 'twelve'), @('apogee', 0xFFB347, 0xFF8A1A, 5, 1, 24, 4, 'arrows'),
	@('blade_dome', 0xD02040, 0x9A0F28, 8, 3, 32, 8, 'rosette'), @('bloom', 0x6BD66B, 0x2FA84F, 5, 2, 24, 5, 'petals'),
	@('cataclysm', 0xFF3A2A, 0xB00A0A, 9, 4, 36, 9, 'cracks'), @('cyclone', 0xC8D6DC, 0x8FA2AA, 4, 1, 24, 4, 'orbits'),
	@('ember', 0xFF7A1A, 0xE03A00, 3, 1, 24, 3, 'flames'), @('gust', 0xDDEFE6, 0x9CC9B4, 4, 1, 24, 4, 'spiral3'),
	@('plunge', 0x8CD3A0, 0x3FA060, 3, 1, 24, 3, 'chevrons_down'), @('scarlet_shot', 0xE0203A, 0xB00A20, 3, 1, 24, 3, 'crosshair'),
	@('starfall', 0xFFD95A, 0xFFB000, 8, 3, 32, 8, 'star8'), @('star_sigils', 0xAFC8FF, 0x6F8FE0, 4, 1, 28, 4, 'sigils'),
	@('stasis', 0xE8E0C8, 0xC9A957, 12, 5, 36, 12, 'clock'), @('thunder_lance', 0xF4F07A, 0xE0C800, 3, 1, 24, 3, 'bolt'),
	@('void_maw', 0x8A3DFF, 0x5A1E8A, 5, 1, 24, 5, 'vortex'), @('watchers', 0xC9A6FF, 0x8A5CE0, 6, 2, 28, 6, 'eye'),
	@('golden_stream', 0xF5DC3C, 0xC9A800, 4, 1, 24, 4, 'waves')
)
$current = @{ arcane = 0xA070FF; sun_disc = 0xFFF0C8; moon_disc = 0xFFFFFF }
$cw = 250; $ch = 290; $cols = 6; $total = $cercles.Count + 2
$rows = [Math]::Ceiling($total / $cols)
$s = New-Sheet ($cols * $cw + 20) ($rows * $ch + 60) 'Cercles magiques (lot 2) : proposé (512 px) — actuel en bas à droite'
$bmp = $s[0]; $g = $s[1]; $k = 0
$names = 'ring', 'runes', 'core'
function Cell($k) { return @((16 + ($k % $cols) * $cw), (52 + [Math]::Floor($k / $cols) * $ch)) }
foreach ($c in $cercles) {
	$id = $c[0]; $layers = [Hd]::Circle(512, $c[1], $c[2], ($k + 11) * 23, $c[3], $c[4], $c[5], $c[6], $c[7])
	$xy = Cell $k; $x = $xy[0]; $y = $xy[1]
	$g.FillRectangle((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 10, 10, 16))), $x, $y, 230, 230)
	$g.InterpolationMode = 'HighQualityBicubic'
	for ($l = 0; $l -lt 3; $l++) {
		$layers[$l].Save("$Out\textures\cercle_${id}_$($names[$l]).png")
		$lb = $layers[$l].Bmp(); $g.DrawImage($lb, $x + 3, $y + 3, 224, 224); $lb.Dispose()
	}
	$tint = if ($current.ContainsKey($id)) { $current[$id] } else { $c[1] }
	$g.InterpolationMode = 'NearestNeighbor'
	foreach ($l in $names) {
		$p = "$T\item\fx\circle\${id}_$l.png"
		if (Test-Path $p) { $im = [Drawing.Image]::FromFile($p); Draw-Tinted $g $im $tint (New-Object Drawing.Rectangle ($x + 170), ($y + 234), 52, 52); $im.Dispose() }
	}
	Label $g $id $x ($y + 234) 11; Label $g $c[7] $x ($y + 254) 8 'Gray'
	$k++
}
# Disques du ciel : nouveaux halos autour des disques HD déjà en place
$sky = @(
	@('sun_disc', 0xFFF0C8, [Hd]::SunCorona(512), [Hd]::SunRays(512)),
	@('moon_disc', 0xFFFFFF, [Hd]::MoonHalo(512), [Hd]::MoonSparkles(512))
)
foreach ($d in $sky) {
	$id = $d[0]; $xy = Cell $k; $x = $xy[0]; $y = $xy[1]
	$g.FillRectangle((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 6, 8, 18))), $x, $y, 230, 230)
	$d[2].Save("$Out\textures\cercle_${id}_ring.png"); $d[3].Save("$Out\textures\cercle_${id}_runes.png")
	$g.InterpolationMode = 'HighQualityBicubic'
	foreach ($im in $d[2], $d[3]) { $b = $im.Bmp(); Draw-Tinted $g $b $d[1] (New-Object Drawing.Rectangle ($x + 3), ($y + 3), 224, 224); $b.Dispose() }
	$core = [Drawing.Image]::FromFile("$T\item\fx\circle\${id}_core.png"); Draw-Tinted $g $core $d[1] (New-Object Drawing.Rectangle ($x + 3), ($y + 3), 224, 224); $core.Dispose()
	$g.InterpolationMode = 'NearestNeighbor'
	foreach ($l in $names) { $im = [Drawing.Image]::FromFile("$T\item\fx\circle\${id}_$l.png"); Draw-Tinted $g $im $d[1] (New-Object Drawing.Rectangle ($x + 170), ($y + 234), 52, 52); $im.Dispose() }
	Label $g $id $x ($y + 234) 11; Label $g 'couronne + rayons / halo + givre' $x ($y + 254) 8 'Gray'
	$k++
}
$bmp.Save("$Out\5_cercles_lot2.png"); $g.Dispose(); $bmp.Dispose()

# ---------------------------------------------------------------- particules secondaires (teinte de démonstration = couleur typique en jeu)
$parts = @(
	@('arc', 'arc', 1, 0xFFE680, 'Arc électrique', $true), @('blade_slash', 'slash', 1, 0xD02040, 'Coup de lame', $true),
	@('dragon_scale', 'scale', 2, 0xFFD700, 'Écaille de dragon', $true), @('drill_spark', 'drill', 1, 0xFFFFFF, 'Étincelle de perceuse', $false),
	@('rune', 'rune', 8, 0xA070FF, 'Runes', $true), @('twister', 'rock', 4, 0x9C7A55, 'Débris de tornade', $true),
	@('void_wisp', 'wisp', 1, 0x8A3DFF, 'Volute du vide', $true), @('wind_streak', 'wind', 1, 0xDDEFE6, 'Traînée de vent', $true)
)
$rowH = 175
$s = New-Sheet 1240 ($parts.Count * $rowH + 60) 'Particules secondaires (64 px) : actuel → proposé (toutes les frames, teintées comme en jeu)'
$bmp = $s[0]; $g = $s[1]; $row = 0
foreach ($p in $parts) {
	$y = 52 + $row * $rowH
	$g.FillRectangle((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 10, 10, 16))), 16, $y, 1205, 150)
	$cur = if ($p[2] -gt 1) { "$T\particle\$($p[0])_0.png" } else { "$T\particle\$($p[0]).png" }
	$g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'
	if (Test-Path $cur) { $im = [Drawing.Image]::FromFile($cur); Draw-Tinted $g $im $p[3] (New-Object Drawing.Rectangle 28, ($y + 20), 110, 110); $im.Dispose() }
	$g.InterpolationMode = 'HighQualityBicubic'; $g.PixelOffsetMode = 'HighQuality'
	$n = [Math]::Min(8, $p[2]); $size = if ($n -gt 4) { 118 } else { 130 }
	for ($fr = 0; $fr -lt $n; $fr++) {
		$img = [Hd]::Particle($p[1], 64, $p[3], $fr)
		if ($p[5]) { $img = [Hd]::Gray($img) }
		$img.Save("$Out\textures\particule_$($p[0])_$fr.png")
		$b = $img.Bmp(); Draw-Tinted $g $b ($(if ($p[5]) { $p[3] } else { 0xFFFFFF })) (New-Object Drawing.Rectangle (170 + $fr * ($size + 6)), ($y + 10), $size, $size); $b.Dispose()
	}
	Label $g $p[4] 28 ($y + 132) 10
	$row++
}
$bmp.Save("$Out\6_particules_lot2.png"); $g.Dispose(); $bmp.Dispose()
"ok : $Out"
