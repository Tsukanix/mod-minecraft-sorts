# Propositions de textures HD (vague 8b) : génère les textures HD et des planches « actuel / proposé » à faire approuver.
# Rien n'est copié dans les assets du mod : ce script écrit seulement dans le dossier -Out.
param([string]$Out = 'E:\claude code\propositions-hd')
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -Path (Join-Path $PSScriptRoot 'HdGen.cs') -ReferencedAssemblies System.Drawing
$T = 'E:\Projet\src\main\resources\assets\arcanum\textures'
New-Item -ItemType Directory -Force $Out, "$Out\textures" | Out-Null

$sorts = [ordered]@{
	ember = 0xFF7A1A; rime = 0x9FE7FF; gust = 0xDDEFE6; bloom = 0x6BD66B; starfall = 0xFFD95A; void_maw = 0x8A3DFF
	singularity = 0xB58CFF; cyclone = 0xB8C7CC; abyss_orb = 0x2F6BFF; stasis = 0xE8E0C8; rift = 0xD0101C; blade_dome = 0xD02040
	watchers = 0xC9A6FF; thunder_lance = 0xF4F07A; apogee = 0xFFB347; plunge = 0x8CD3A0; star_sigils = 0xAFC8FF
	scarlet_shot = 0xE0203A; amass = 0x9C7A55; cataclysm = 0xFF3A2A; stolen_sun = 0xFFB000; annihilation = 0x9B30FF
	golden_stream = 0xF5DC3C; thunder_dragon = 0xFFD700; spectral_colossus = 0xB57BFF; titan_drill = 0x3CFF7A; stolen_moon = 0x9CC8FF
}

function New-Sheet($w, $h, $title) {
	$bmp = New-Object Drawing.Bitmap $w, $h
	$g = [Drawing.Graphics]::FromImage($bmp)
	$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAliasGridFit'
	$g.Clear([Drawing.Color]::FromArgb(255, 24, 25, 32))
	$f = New-Object Drawing.Font 'Segoe UI', 17, ([Drawing.FontStyle]::Bold)
	$g.DrawString($title, $f, [Drawing.Brushes]::White, 16, 10)
	return @($bmp, $g)
}
function Draw-Pixel($g, $img, $x, $y, $w, $h) {
	$g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'
	$g.DrawImage($img, (New-Object Drawing.Rectangle $x, $y, $w, $h))
}
function Draw-Smooth($g, $img, $x, $y, $w, $h) {
	$g.InterpolationMode = 'HighQualityBicubic'; $g.PixelOffsetMode = 'HighQuality'
	$g.DrawImage($img, (New-Object Drawing.Rectangle $x, $y, $w, $h))
}
function Label($g, $text, $x, $y, $size = 10, $color = 'LightGray') {
	$f = New-Object Drawing.Font 'Segoe UI', $size
	$g.DrawString($text, $f, (New-Object Drawing.SolidBrush ([Drawing.Color]::FromName($color))), $x, $y)
}
function Checker($g, $x, $y, $w, $h) {
	$b1 = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 14, 14, 20))
	$g.FillRectangle($b1, $x, $y, $w, $h)
}

# ---------------------------------------------------------------- 1. icônes
$cols = 5; $cw = 250; $ch = 178
$rows = [Math]::Ceiling($sorts.Count / $cols)
$s = New-Sheet ($cols * $cw + 20) ($rows * $ch + 60) 'Icônes des sorts : actuel (32 px) → proposé (128 px)'
$bmp = $s[0]; $g = $s[1]; $k = 0
foreach ($id in $sorts.Keys) {
	$hd = [Hd]::Icon($id, 128, $sorts[$id]); $hd.Save("$Out\textures\icone_$id.png")
	$x = 16 + ($k % $cols) * $cw; $y = 52 + [Math]::Floor($k / $cols) * $ch
	$cur = "$T\spell\$id.png"
	if (Test-Path $cur) { $ci = [Drawing.Image]::FromFile($cur); Draw-Pixel $g $ci $x ($y + 32) 64 64; $ci.Dispose() }
	Label $g 'actuel' ($x + 12) ($y + 98) 8 'Gray'
	$hb = $hd.Bmp(); $g.DrawImage($hb, $x + 84, $y + 4, 128, 128); $hb.Dispose()
	Label $g $id ($x + 84) ($y + 136) 10
	$k++
}
$bmp.Save("$Out\1_icones.png"); $g.Dispose(); $bmp.Dispose()

# ---------------------------------------------------------------- 2. matériaux des modèles
$mats = @(
	@('dragon_skin', 'Écailles du Dragon-Tonnerre', { [Hd]::DragonSkin(256) }),
	@('dragon_belly', 'Ventre du dragon', { [Hd]::DragonBelly(256) }),
	@('katana_blade', 'Lame du katana (hamon)', { [Hd]::KatanaBlade(256) }),
	@('mecha_metal', 'Mecha : peinture rouge usée, rivets', { [Hd]::MechaMetal(256) }),
	@('mecha_drill', 'Perceuse : acier, rainures', { [Hd]::MechaDrill(256) }),
	@('ice_crystal', 'Pilier de glace (Lune volée)', { [Hd]::IceCrystal(256) }),
	@('giant_aura', 'Aura du colosse (flammes)', { [Hd]::SpectralFlame(256, [int[]](0x1A0530, 0x4A148C, 0x8F45F2, 0xD2A8FF, 0xFFFFFF)) }),
	@('spectral_armor', 'Armure du colosse, runes', { [Hd]::SpectralArmor(256) }),
	@('singularity_core', 'Trou noir (Singularité)', { [Hd]::BlackHole(256, [int[]](0x14002A, 0x5B1A9E, 0xB58CFF, 0xFFD8F0, 0xFFFFFF), 0.32) }),
	@('circle/sun_disc_core', 'Disque du Soleil volé', { [Hd]::SunDisc(256) }),
	@('circle/moon_disc_core', 'Disque de la Lune volée', { [Hd]::MoonDisc(256) })
)
$pw = 470; $ph = 250; $cols = 2
$rows = [Math]::Ceiling($mats.Count / $cols)
$s = New-Sheet ($cols * $pw + 30) ($rows * $ph + 60) 'Matériaux des modèles 3D : actuel → proposé (256 px)'
$bmp = $s[0]; $g = $s[1]; $k = 0
foreach ($m in $mats) {
	$name = $m[0]; $hd = & $m[2]; $leaf = Split-Path $name -Leaf; $hd.Save("$Out\textures\$leaf.png")
	$x = 16 + ($k % $cols) * $pw; $y = 52 + [Math]::Floor($k / $cols) * $ph
	Checker $g $x $y 200 200; Checker $g ($x + 215) $y 200 200
	$cur = "$T\item\fx\$name.png"
	if (Test-Path $cur) { $ci = [Drawing.Image]::FromFile($cur); Draw-Pixel $g $ci $x $y 200 200; $ci.Dispose() } else { Label $g '(aucune)' ($x + 70) ($y + 90) }
	$hb = $hd.Bmp(); Draw-Smooth $g $hb ($x + 215) $y 200 200; $hb.Dispose()
	Label $g $m[1] $x ($y + 204) 10
	Label $g 'actuel' ($x + 2) ($y + 222) 8 'Gray'; Label $g 'proposé' ($x + 217) ($y + 222) 8 'Gray'
	$k++
}
$bmp.Save("$Out\2_materiaux.png"); $g.Dispose(); $bmp.Dispose()

# ---------------------------------------------------------------- 3. cercles magiques (3 couches, comme en jeu)
$cercles = @(
	@('stolen_sun', 0xFFB000, 0xFF7A00, 8, 3, 28, 4), @('stolen_moon', 0x9CC8FF, 0x6FA8FF, 6, 2, 24, 6),
	@('thunder_dragon', 0xFFD700, 0xFFB000, 5, 2, 20, 3), @('spectral_colossus', 0xB57BFF, 0x8F45F2, 7, 3, 28, 4),
	@('titan_drill', 0x3CFF7A, 0x1FBF5A, 8, 3, 32, 8), @('annihilation', 0x9B30FF, 0xC040FF, 9, 4, 30, 3),
	@('rime', 0x9FE7FF, 0x5FB4F0, 6, 2, 24, 6), @('rift', 0xD0101C, 0xFF3040, 5, 2, 20, 4)
)
$cw = 330; $ch = 380; $cols = 4
$s = New-Sheet ($cols * $cw + 20) (2 * $ch + 60) 'Cercles magiques : actuel (petit) → proposé (512 px, 3 couches qui tournent séparément)'
$bmp = $s[0]; $g = $s[1]; $k = 0
foreach ($c in $cercles) {
	$id = $c[0]; $layers = [Hd]::Circle(512, $c[1], $c[2], ($k + 3) * 17, $c[3], $c[4], $c[5], $c[6])
	$x = 16 + ($k % $cols) * $cw; $y = 52 + [Math]::Floor($k / $cols) * $ch
	$g.FillRectangle((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 10, 10, 16))), $x, $y, 310, 310)
	$names = 'ring', 'runes', 'core'
	for ($l = 0; $l -lt 3; $l++) {
		$layers[$l].Save("$Out\textures\cercle_${id}_$($names[$l]).png")
		$lb = $layers[$l].Bmp(); Draw-Smooth $g $lb ($x + 5) ($y + 5) 300 300; $lb.Dispose()
		$cur = "$T\item\fx\circle\${id}_$($names[$l]).png"
		if (Test-Path $cur) {
			$ci = [Drawing.Image]::FromFile($cur)
			$col = [Drawing.Color]::FromArgb($c[1] -bor 0xFF000000)
			$cm = New-Object Drawing.Imaging.ColorMatrix
			$cm.Matrix00 = $col.R / 255; $cm.Matrix11 = $col.G / 255; $cm.Matrix22 = $col.B / 255; $cm.Matrix33 = 1; $cm.Matrix44 = 1
			$ia = New-Object Drawing.Imaging.ImageAttributes; $ia.SetColorMatrix($cm)
			$g.InterpolationMode = 'NearestNeighbor'
			$g.DrawImage($ci, (New-Object Drawing.Rectangle ($x + 230), ($y + 312), 60, 60), 0, 0, $ci.Width, $ci.Height, 'Pixel', $ia)
			$ci.Dispose()
		}
	}
	Label $g $id $x ($y + 316) 11
	Label $g 'actuel →' ($x + 168) ($y + 334) 8 'Gray'
	$k++
}
$bmp.Save("$Out\3_cercles.png"); $g.Dispose(); $bmp.Dispose()

# ---------------------------------------------------------------- 4. particules
$parts = @(
	@('star_spark_0', 'spark', 0xFFE27A, 'Étincelle'), @('ember', 'flame', 0xFF7A1A, 'Flamme'), @('spectral_flame_0', 'spectral_flame', 0xB57BFF, 'Flamme spectrale'),
	@('ice_shard_0', 'ice', 0x9CC8FF, 'Éclat de glace'), @('lightning_spark_0', 'lightning', 0xFFE680, 'Éclair'), @('petal_0', 'petal', 0xFFB7D5, 'Pétale'),
	@('spiral_energy_0', 'spiral', 0x3CFF7A, 'Énergie en spirale'), @('shockwave', 'shockwave', 0x9CC8FF, 'Onde de choc')
)
$cw = 300; $ch = 190; $cols = 4
$s = New-Sheet ($cols * $cw + 20) (2 * $ch + 60) 'Particules : actuel → proposé (64 px, affichées ×2)'
$bmp = $s[0]; $g = $s[1]; $k = 0
foreach ($p in $parts) {
	$hd = [Hd]::Particle($p[1], 64, $p[2]); $hd.Save("$Out\textures\particule_$($p[0]).png")
	$x = 16 + ($k % $cols) * $cw; $y = 52 + [Math]::Floor($k / $cols) * $ch
	$g.FillRectangle((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 10, 10, 16))), $x, $y, 280, 140)
	$cur = "$T\particle\$($p[0]).png"
	if (Test-Path $cur) { $ci = [Drawing.Image]::FromFile($cur); Draw-Pixel $g $ci ($x + 10) ($y + 22) 96 96; $ci.Dispose() }
	$hb = $hd.Bmp(); Draw-Smooth $g $hb ($x + 140) ($y + 6) 128 128; $hb.Dispose()
	Label $g $p[3] $x ($y + 146) 10
	$k++
}
$bmp.Save("$Out\4_particules.png"); $g.Dispose(); $bmp.Dispose()
"ok : $Out"
