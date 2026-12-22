# Perce-soleil (idée de Tommy-Jean) : cercle HD, icône et bâton. La lunette et les balles : tools/textures/PerceSoleilLunette.java.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -Path (Join-Path $PSScriptRoot 'HdGen.cs') -ReferencedAssemblies System.Drawing
$T = Join-Path (Split-Path (Split-Path (Split-Path $PSScriptRoot))) 'src\main\resources\assets\arcanum\textures'
$u8 = New-Object Text.UTF8Encoding $false
$imgs = [Hd]::Circle(512, 0xFFB060, 0xFF3A10, 61 * 17, 12, 5, 24, 12, 'crosshair')
$layers = 'ring', 'runes', 'core'
for ($l = 0; $l -lt 3; $l++) { $imgs[$l].Save("$T\item\fx\circle\sunpiercer_$($layers[$l]).png") }
[Hd]::Icon('sunpiercer', 128, 0xFF6A1E).Save("$T\spell\sunpiercer.png")
[IO.File]::WriteAllText("$T\spell\sunpiercer.png.mcmeta", "{`n`t`"texture`": {`n`t`t`"blur`": true`n`t}`n}`n", $u8)
[Hd]::Staff('drill', 'gold', 0xFF5A14, 0, $false, 1.05, 64).Save("$T\item\staff\sunpiercer.png")
"Perce-soleil : 3 couches de cercle, icône, bâton"
