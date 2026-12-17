# Textures HD (vague 8b, approuvées par Tsukanix) : écrit les textures dans les assets du mod.
# À relancer APRÈS les anciens générateurs (vague8.ps1, lune_vague8b.ps1, singularite.ps1, generer_cercles.py…),
# qui réécrivent les mêmes fichiers en basse définition.
# Vague 9 : relancer ensuite colosse_translucide.ps1 (copies translucides des matériaux du colosse, giant_ghost_*).
# Vague 10 : egide.ps1 écrit le cercle, l'icône et les alvéoles de l'Égide.
# Vague 11 : relancer ensuite lisse.ps1 (particules lisses en 128/256 px) et batons.ps1 (bâtons de sort et bâton maître).
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -Path (Join-Path $PSScriptRoot 'HdGen.cs') -ReferencedAssemblies System.Drawing
$T = 'E:\Projet\src\main\resources\assets\arcanum\textures'
$u8 = New-Object Text.UTF8Encoding $false
$n = 0
function Put($img, $rel) { $img.Save("$T\$rel"); $script:n++ }

# ---------------------------------------------------------------- icônes (128 px, filtrage lissé à l'écran)
$sorts = [ordered]@{
	ember = 0xFF7A1A; rime = 0x9FE7FF; gust = 0xDDEFE6; bloom = 0x6BD66B; starfall = 0xFFD95A; void_maw = 0x8A3DFF
	singularity = 0xB58CFF; cyclone = 0xB8C7CC; abyss_orb = 0x2F6BFF; stasis = 0xE8E0C8; rift = 0xD0101C; blade_dome = 0xD02040
	watchers = 0xC9A6FF; thunder_lance = 0xF4F07A; apogee = 0xFFB347; plunge = 0x8CD3A0; star_sigils = 0xAFC8FF
	scarlet_shot = 0xE0203A; amass = 0x9C7A55; cataclysm = 0xFF3A2A; stolen_sun = 0xFFB000; annihilation = 0x9B30FF
	golden_stream = 0xF5DC3C; thunder_dragon = 0xFFD700; spectral_colossus = 0xB57BFF; titan_drill = 0x3CFF7A; stolen_moon = 0x9CC8FF
}
foreach ($id in $sorts.Keys) {
	Put ([Hd]::Icon($id, 128, $sorts[$id])) "spell\$id.png"
	[IO.File]::WriteAllText("$T\spell\$id.png.mcmeta", "{`n`t`"texture`": {`n`t`t`"blur`": true`n`t}`n}`n", $u8)
}

# ---------------------------------------------------------------- matériaux des modèles 3D (256 px)
Put ([Hd]::DragonSkin(256)) 'item\fx\dragon_skin.png'
Put ([Hd]::DragonBelly(256)) 'item\fx\dragon_belly.png'
Put ([Hd]::Turn([Hd]::KatanaBlade(256))) 'item\fx\katana_blade.png'    # longueur de la lame selon y, tranchant à gauche
Put ([Hd]::MechaMetal(256)) 'item\fx\mecha_metal.png'
Put ([Hd]::MechaDrill(256)) 'item\fx\mecha_drill.png'
Put ([Hd]::IceCrystal(256)) 'item\fx\ice_crystal.png'
Put ([Hd]::SpectralFlame(256, [int[]](0x1A0530, 0x4A148C, 0x8F45F2, 0xD2A8FF, 0xFFFFFF))) 'item\fx\giant_aura.png'
Put ([Hd]::SpectralArmor(256)) 'item\fx\spectral_armor.png'
# Trou noir : l'horizon occupe 20 % du rayon de l'image (BlackHoleDisc.CORE_HOLE).
Put ([Hd]::BlackHole(512, [int[]](0x14002A, 0x5B1A9E, 0xB58CFF, 0xFFD8F0, 0xFFFFFF), 0.32)) 'item\fx\singularity_core.png'
# Disques du ciel : même taille que les anciens (soleil 65 % de l'image, lune 94 %).
Put ([Hd]::SunDisc(512, 0.65)) 'item\fx\circle\sun_disc_core.png'
Put ([Hd]::MoonDisc(512, 0.94)) 'item\fx\circle\moon_disc_core.png'

# ---------------------------------------------------------------- cercles magiques (512 px, couleurs intégrées : MagicCircle.HD)
$cercles = @(
	@('stolen_sun', 0xFFB000, 0xFF7A00, 8, 3, 28, 4), @('stolen_moon', 0x9CC8FF, 0x6FA8FF, 6, 2, 24, 6),
	@('thunder_dragon', 0xFFD700, 0xFFB000, 5, 2, 20, 3), @('spectral_colossus', 0xB57BFF, 0x8F45F2, 7, 3, 28, 4),
	@('titan_drill', 0x3CFF7A, 0x1FBF5A, 8, 3, 32, 8), @('annihilation', 0x9B30FF, 0xC040FF, 9, 4, 30, 3),
	@('rime', 0x9FE7FF, 0x5FB4F0, 6, 2, 24, 6), @('rift', 0xD0101C, 0xFF3040, 5, 2, 20, 4)
)
$k = 0
foreach ($c in $cercles) {
	$layers = [Hd]::Circle(512, $c[1], $c[2], ($k + 3) * 17, $c[3], $c[4], $c[5], $c[6])
	$names = 'ring', 'runes', 'core'
	for ($l = 0; $l -lt 3; $l++) { Put $layers[$l] "item\fx\circle\$($c[0])_$($names[$l]).png" }
	$k++
}

# ---------------------------------------------------------------- particules (64 px)
# Teintées en jeu par la couleur du sort -> niveaux de gris ; toujours lancées en blanc -> couleurs intégrées.
foreach ($f in 0..2) { Put ([Hd]::Gray([Hd]::Particle('spark', 64, 0xFFE27A, $f))) "particle\star_spark_$f.png" }
Put ([Hd]::Gray([Hd]::Particle('flame', 64, 0xFF7A1A, 0))) 'particle\ember.png'
foreach ($f in 0..5) { Put ([Hd]::Particle('spectral_flame', 64, 0xB57BFF, $f)) "particle\spectral_flame_$f.png" }
foreach ($f in 0..1) { Put ([Hd]::Gray([Hd]::Particle('ice', 64, 0x9CC8FF, $f))) "particle\ice_shard_$f.png" }
foreach ($f in 0..3) { Put ([Hd]::Particle('lightning', 64, 0xFFE680, $f)) "particle\lightning_spark_$f.png" }
foreach ($f in 0..1) { Put ([Hd]::Gray([Hd]::Particle('petal', 64, 0xFFB7D5, $f))) "particle\petal_$f.png" }
foreach ($f in 0..3) { Put ([Hd]::Particle('spiral', 64, 0x3CFF7A, $f)) "particle\spiral_energy_$f.png" }
Put ([Hd]::Gray([Hd]::Particle('shockwave', 64, 0x9CC8FF, 0))) 'particle\shockwave.png'
"$n textures HD écrites"
