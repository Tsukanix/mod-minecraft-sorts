# But cosmique : cercle HD (visée et point de chute), dans le style des autres sorts. Modèles et icône : ../but_cosmique.py
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -Path (Join-Path $PSScriptRoot 'HdGen.cs') -ReferencedAssemblies System.Drawing
$T = Join-Path (Split-Path (Split-Path (Split-Path $PSScriptRoot))) 'src\main\resources\assets\arcanum\textures'
# Lignes corail, halo violet, decagramme (10 / 3), 24 glyphes, pentagone au centre
$imgs = [Hd]::Circle(512, 0xFF7A8C, 0xA04BFF, 59 * 17, 10, 3, 24, 5)
$layers = 'ring', 'runes', 'core'
for ($l = 0; $l -lt 3; $l++) { $imgs[$l].Save("$T\item\fx\circle\cosmic_goal_$($layers[$l]).png") }
'But cosmique : 3 couches de cercle'
