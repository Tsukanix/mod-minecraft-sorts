# Vague 11 (demande de Tsukanix : « des textures plus lisses et moins cubiques, comme les vidéos générées par IA ») :
# toutes les particules du mod en plus haute définition (128 px, 256 px pour les grandes), avec des bords adoucis et un
# halo lumineux (Hd.Soften), plus les remplaçantes lisses des particules de Minecraft (particle/SoftParticles.java).
# Graphisme seulement : mêmes noms de fichiers, mêmes particules, mêmes sorts.
# À relancer APRÈS appliquer_hd.ps1, appliquer_hd_lot2.ps1 et egide.ps1 (il réécrit leurs particules en plus fin).
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -Path (Join-Path $PSScriptRoot 'HdGen.cs') -ReferencedAssemblies System.Drawing
$part = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\src\main\resources\assets\arcanum\textures\particle')).Path
$n = 0

# fichier, sorte, frames, taille, teinte de génération, en gris (teintée en jeu), halo (rayon, force ; 0 = aucun)
$parts = @(
	# Particules existantes, redessinées plus fin
	@('star_spark', 'spark', 3, 128, 0xFFE27A, $true, 0.03, 0.5),
	@('ember', 'flame', 1, 128, 0xFF7A1A, $true, 0.04, 0.55),
	@('spectral_flame', 'spectral_flame', 6, 128, 0xB57BFF, $false, 0.04, 0.55),
	@('ice_shard', 'ice', 2, 128, 0x9CC8FF, $true, 0.035, 0.45),
	@('lightning_spark', 'lightning', 4, 128, 0xFFE680, $false, 0.03, 0.5),
	@('petal', 'petal', 2, 128, 0xFFB7D5, $true, 0.03, 0.35),
	@('spiral_energy', 'spiral', 4, 128, 0x3CFF7A, $false, 0.035, 0.5),
	@('shockwave', 'shockwave', 1, 256, 0x9CC8FF, $true, 0.02, 0.5),
	@('arc', 'arc', 1, 128, 0xFFE680, $true, 0.03, 0.5),
	@('blade_slash', 'slash', 1, 256, 0xD02040, $true, 0.025, 0.55),
	@('dragon_scale', 'scale', 2, 128, 0xFFD700, $true, 0.03, 0.35),
	@('drill_spark', 'drill', 1, 128, 0xFFFFFF, $false, 0.035, 0.5),
	@('rune', 'rune', 8, 128, 0xA070FF, $true, 0.035, 0.5),
	@('twister', 'rock', 4, 128, 0x9C7A55, $true, 0, 0),
	@('void_wisp', 'wisp', 1, 128, 0x8A3DFF, $true, 0.035, 0.45),
	@('wind_streak', 'wind', 1, 128, 0xDDEFE6, $true, 0.03, 0.45),
	@('ward_cell', 'hex', 2, 128, 0x7FF0FF, $true, 0.03, 0.45),
	# Nouvelles : remplaçantes des particules de Minecraft
	@('glow', 'glow', 1, 128, 0xFFFFFF, $true, 0, 0),
	@('glint', 'glint', 2, 128, 0xFFFFFF, $true, 0.03, 0.4),
	@('puff', 'puff', 4, 256, 0xFFFFFF, $true, 0, 0),
	@('flare', 'flame', 4, 128, 0xFF7A1A, $false, 0.05, 0.6),
	@('snow', 'snow', 2, 128, 0xEAF6FF, $true, 0.03, 0.4),
	@('blast', 'blast', 4, 256, 0xFFFFFF, $false, 0.04, 0.45),
	@('swirl', 'spiral', 4, 256, 0xFFFFFF, $true, 0.03, 0.45)
)
foreach ($p in $parts) {
	for ($fr = 0; $fr -lt $p[2]; $fr++) {
		$img = [Hd]::Particle($p[1], $p[3], $p[4], $fr)
		if ($p[6] -gt 0) { $img = [Hd]::Soften($img, $p[6], $p[7]) }
		if ($p[5]) { $img = [Hd]::Gray($img) }
		$name = if ($p[2] -gt 1) { "$($p[0])_$fr" } else { $p[0] }
		$img.Save("$part\$name.png"); $n++
	}
}
"$n particules écrites"

# Petites textures des modèles d'effets (16 à 64 px : yeux, cornes, poignées…) : agrandies et lissées à 128 px.
# Les coordonnées de texture des modèles sont proportionnelles : rien d'autre ne change. Sans effet si déjà fait.
$fx = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\src\main\resources\assets\arcanum\textures\item\fx')).Path
foreach ($file in Get-ChildItem $fx -Filter *.png) {
	$src = [Drawing.Bitmap]::FromFile($file.FullName)
	$w = $src.Width; $h = $src.Height
	if ([Math]::Min($w, $h) -ge 128 -or $w -gt 1024) { $src.Dispose(); continue }
	$k = [Math]::Max(2, [int][Math]::Ceiling(128 / [Math]::Min($w, $h)))
	$dst = New-Object Drawing.Bitmap ($w * $k), ($h * $k), ([Drawing.Imaging.PixelFormat]::Format32bppArgb)
	$g = [Drawing.Graphics]::FromImage($dst)
	$g.InterpolationMode = 'HighQualityBicubic'; $g.PixelOffsetMode = 'HighQuality'; $g.CompositingMode = 'SourceCopy'
	$ia = New-Object Drawing.Imaging.ImageAttributes; $ia.SetWrapMode([Drawing.Drawing2D.WrapMode]::TileFlipXY)
	$g.DrawImage($src, (New-Object Drawing.Rectangle 0, 0, ($w * $k), ($h * $k)), 0, 0, $w, $h, [Drawing.GraphicsUnit]::Pixel, $ia)
	$g.Dispose(); $src.Dispose()
	$dst.Save($file.FullName, [Drawing.Imaging.ImageFormat]::Png); $dst.Dispose(); $n++
	"  $($file.Name) : $w x $h -> $($w * $k) x $($h * $k)"
}
"$n textures écrites au total"