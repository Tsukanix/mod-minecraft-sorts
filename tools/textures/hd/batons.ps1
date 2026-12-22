# Vague 11 (demande de Tsukanix) : un bâton par sort, chacun avec sa texture, plus le bâton maître (tous les sorts).
# Textures lisses de 64 px (Hd.Staff) : forme de la tête = le sort, matière du manche, couleur du sort.
# Écrit textures/item/staff.png (bâton maître) et textures/item/staff/<sort>.png.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -Path (Join-Path $PSScriptRoot 'HdGen.cs') -ReferencedAssemblies System.Drawing
$T = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\src\main\resources\assets\arcanum\textures\item')).Path
New-Item -ItemType Directory -Force "$T\staff" | Out-Null

# sort, forme de la tête, manche, couleur, deuxième couleur, taille de la tête
$batons = @(
	@('ember', 'flame', 'dark', 0xFF7A1A, 0, 1.0),
	@('rime', 'ice', 'pale', 0x9FE7FF, 0, 1.0),
	@('gust', 'vortex', 'pale', 0xDDEFE6, 0x6A9C88, 0.9),
	@('bloom', 'flower', 'living', 0xF06292, 0, 1.0),
	@('starfall', 'star', 'dark', 0xFFD95A, 0, 1.05),
	@('void_maw', 'ring', 'obsidian', 0x8A3DFF, 0, 1.0),
	@('singularity', 'void_orb', 'obsidian', 0xB58CFF, 0, 1.0),
	@('cyclone', 'vortex', 'pale', 0xB8C7CC, 0x4A5A62, 1.05),
	@('abyss_orb', 'orb', 'obsidian', 0x2F6BFF, 0, 1.0),
	@('stasis', 'ring', 'gold', 0xE8E0C8, 0, 1.0),
	@('rift', 'blade', 'obsidian', 0xD0101C, 0, 1.0),
	@('blade_dome', 'blade', 'metal', 0xE03050, 0, 1.0),
	@('watchers', 'eye', 'dark', 0xC9A6FF, 0, 1.0),
	@('thunder_lance', 'bolt', 'metal', 0xF4F07A, 0, 1.0),
	@('apogee', 'crystal', 'pale', 0xFFB347, 0, 1.0),
	@('plunge', 'crystal', 'living', 0x8CD3A0, 0, 1.0),
	@('star_sigils', 'star', 'metal', 0xAFC8FF, 0, 0.95),
	@('scarlet_shot', 'crystal', 'dark', 0xE0203A, 0, 0.95),
	@('amass', 'cluster', 'dark', 0xC9A27A, 0, 1.0),
	@('cataclysm', 'cluster', 'obsidian', 0xFF3A2A, 0, 1.05),
	@('stolen_sun', 'sun', 'gold', 0xFFB000, 0, 1.1),
	@('annihilation', 'split_orb', 'obsidian', 0xE02040, 0x2F6BFF, 1.0),
	@('golden_stream', 'flame', 'gold', 0xF5DC3C, 0, 0.95),
	@('thunder_dragon', 'bolt', 'gold', 0xFFD700, 0, 1.05),
	@('spectral_colossus', 'crystal', 'bone', 0xB57BFF, 0, 1.1),
	@('titan_drill', 'drill', 'metal', 0x3CFF7A, 0, 1.0),
	@('stolen_moon', 'crescent', 'metal', 0x9CC8FF, 0, 1.1),
	@('ward', 'hex', 'metal', 0x5CE6F0, 0, 1.0),
	@('mana_bulwark', 'orb', 'pale', 0x7AA8FF, 0x2F6BFF, 1.0),
	@('sunpiercer', 'drill', 'gold', 0xFF5A14, 0, 1.05)
)
foreach ($b in $batons) { [Hd]::Staff($b[1], $b[2], $b[3], $b[4], $false, $b[5], 64).Save("$T\staff\$($b[0]).png") }
# Bâton maître : bois torsadé, cristal violet tenu par des griffes d'or
[Hd]::Staff('crystal', 'dark', 0xB066FF, 0, $true, 1.15, 64).Save("$T\staff.png")
# Vague 13 : bâtons vierges du Colisée, un par tier (orbe lisse, bois clair, couleur du tier)
$vierges = @(@(1, 0x66E08A), @(2, 0x5CD6FF), @(3, 0xD27BFF), @(4, 0xFFC23D))
foreach ($v in $vierges) { [Hd]::Staff('orb', 'pale', $v[1], 0, $true, 0.95, 64).Save("$T\blank_staff_t$($v[0]).png") }
"$($batons.Count) bâtons de sort + bâton maître + 4 bâtons vierges"
