# Applique le lot 2 HD (approuvé) : 19 cercles de sorts, halos des disques soleil/lune, particules secondaires.
# Mêmes paramètres que propositions_hd_lot2.ps1 : les fichiers écrits sont identiques aux images approuvées.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -Path (Join-Path $PSScriptRoot 'HdGen.cs') -ReferencedAssemblies System.Drawing
$A = Join-Path $PSScriptRoot '..\..\..\src\main\resources\assets\arcanum\textures'
$A = (Resolve-Path $A).Path
$circle = "$A\item\fx\circle"; $part = "$A\particle"
$n = 0

# Cercles : style, lignes, halo, étoile n/pas, glyphes, polygone, motif (index = graine, comme dans les propositions)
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
$layers = 'ring', 'runes', 'core'
for ($k = 0; $k -lt $cercles.Count; $k++) {
	$c = $cercles[$k]
	$imgs = [Hd]::Circle(512, $c[1], $c[2], ($k + 11) * 23, $c[3], $c[4], $c[5], $c[6], $c[7])
	for ($l = 0; $l -lt 3; $l++) { $imgs[$l].Save("$circle\$($c[0])_$($layers[$l]).png"); $n++ }
}
# Disques du ciel : le cœur HD reste, on remplace l'anneau et les runes (teintés en jeu par la couleur du disque)
[Hd]::SunCorona(512).Save("$circle\sun_disc_ring.png"); [Hd]::SunRays(512).Save("$circle\sun_disc_runes.png")
[Hd]::MoonHalo(512).Save("$circle\moon_disc_ring.png"); [Hd]::MoonSparkles(512).Save("$circle\moon_disc_runes.png")
$n += 4

# Particules : fichier, sorte, nombre de frames, teinte de génération, en gris (teintée en jeu) ou couleur intégrée
$parts = @(
	@('arc', 'arc', 1, 0xFFE680, $true), @('blade_slash', 'slash', 1, 0xD02040, $true),
	@('dragon_scale', 'scale', 2, 0xFFD700, $true), @('drill_spark', 'drill', 1, 0xFFFFFF, $false),
	@('rune', 'rune', 8, 0xA070FF, $true), @('twister', 'rock', 4, 0x9C7A55, $true),
	@('void_wisp', 'wisp', 1, 0x8A3DFF, $true), @('wind_streak', 'wind', 1, 0xDDEFE6, $true)
)
foreach ($p in $parts) {
	for ($fr = 0; $fr -lt $p[2]; $fr++) {
		$img = [Hd]::Particle($p[1], 64, $p[3], $fr)
		if ($p[4]) { $img = [Hd]::Gray($img) }
		$name = if ($p[2] -gt 1) { "$($p[0])_$fr" } else { $p[0] }
		$img.Save("$part\$name.png"); $n++
	}
}
"$n textures écrites"
