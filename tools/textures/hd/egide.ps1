# Égide (vague 10, sort de protection) : cercle HD, icône et alvéole de la bulle, dans le style des lots HD approuvés.
# À relancer après appliquer_hd.ps1 et appliquer_hd_lot2.ps1 (ils ne touchent pas ces fichiers, mais HdGen.cs est commun).
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -Path (Join-Path $PSScriptRoot 'HdGen.cs') -ReferencedAssemblies System.Drawing
$T = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\src\main\resources\assets\arcanum\textures')).Path
$u8 = New-Object Text.UTF8Encoding $false

# Cercle : lignes cyan clair, halo turquoise, hexagramme (6 / 2), 24 glyphes, hexagone, motif « aegis »
$imgs = [Hd]::Circle(512, 0x7FF0FF, 0x1FB5C9, 41 * 23, 6, 2, 24, 6, 'aegis')
$layers = 'ring', 'runes', 'core'
for ($l = 0; $l -lt 3; $l++) { $imgs[$l].Save("$T\item\fx\circle\ward_$($layers[$l]).png") }

# Icône (128 px, filtrage lissé à l'écran)
[Hd]::Icon('ward', 128, 0x5CE6F0).Save("$T\spell\ward.png")
[IO.File]::WriteAllText("$T\spell\ward.png.mcmeta", "{`n`t`"texture`": {`n`t`t`"blur`": true`n`t}`n}`n", $u8)

# Alvéole de la bulle : en gris (teintée en jeu par la couleur du sort), 2 variantes
for ($fr = 0; $fr -lt 2; $fr++) { [Hd]::Gray([Hd]::Particle('hex', 64, 0x7FF0FF, $fr)).Save("$T\particle\ward_cell_$fr.png") }
"Égide : 3 couches de cercle, icône, 2 alvéoles"
