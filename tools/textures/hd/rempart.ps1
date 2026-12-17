# Rempart de mana (vague 15) : cercle HD et icône, dans le style de l'Égide.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -Path (Join-Path $PSScriptRoot 'HdGen.cs') -ReferencedAssemblies System.Drawing
$T = Join-Path (Split-Path (Split-Path (Split-Path $PSScriptRoot))) 'src\main\resources\assets\arcanum\textures'
$u8 = New-Object Text.UTF8Encoding $false
# Cercle : lignes bleu clair, halo bleu profond, octogramme (8 / 3), 20 glyphes, octogone, motif « bulwark »
$imgs = [Hd]::Circle(512, 0x9CC4FF, 0x2F6BFF, 53 * 17, 8, 3, 20, 8, 'bulwark')
$layers = 'ring', 'runes', 'core'
for ($l = 0; $l -lt 3; $l++) { $imgs[$l].Save("$T\item\fx\circle\mana_bulwark_$($layers[$l]).png") }
[Hd]::Icon('mana_bulwark', 128, 0x7AA8FF).Save("$T\spell\mana_bulwark.png")
[IO.File]::WriteAllText("$T\spell\mana_bulwark.png.mcmeta", "{`n`t`"texture`": {`n`t`t`"blur`": true`n`t}`n}`n", $u8)
"Rempart de mana : 3 couches de cercle, icône"
