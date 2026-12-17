# NB (HD lot 2) : les textures écrites ici sont remplacées en HD par tools/textures/hd/appliquer_hd_lot2.ps1 (et appliquer_hd.ps1) : relancer ceux-ci après.
# Tornade géante d'Arcanum (vague 7) : les petits morceaux qui forment l'entonnoir du Cyclone.
#   textures/particle/twister_0..3.png  8 x 8  petits cubes et éclats en tons de gris (le jeu les teinte : cœur sombre,
#                                              bords clairs, nuages blancs ; tornade de feu en orange)
#   particles/twister.json, particles/twister_bit.json
# Dessin original et procédural, d'après l'ambiance de docs/inspiration/tornade-geante.webp (rien n'en est copié).
# Usage : powershell -ExecutionPolicy Bypass -File tools\textures\tornade.ps1

Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$assets = Join-Path $PSScriptRoot '..\..\src\main\resources\assets\arcanum'
$utf8 = New-Object System.Text.UTF8Encoding $false

function Gray([int]$v) { [System.Drawing.Color]::FromArgb(255, $v, $v, $v) }

# Chaque variante : un « bloc » vu de 3/4 (dessus clair, côté gauche moyen, côté droit sombre), de taille et de forme différentes.
# Paramètres : x0, y0 (coin haut-gauche), largeur, hauteur, épaisseur du dessus.
$variants = @(
	@(1, 1, 6, 6, 2),   # cube plein
	@(2, 2, 5, 4, 1),   # petit pavé
	@(1, 2, 7, 3, 1),   # dalle
	@(2, 1, 4, 6, 2)    # éclat haut
)
for ($v = 0; $v -lt $variants.Count; $v++) {
	$p = $variants[$v]
	$x0 = $p[0]; $y0 = $p[1]; $w = $p[2]; $h = $p[3]; $top = $p[4]
	$bmp = New-Object System.Drawing.Bitmap 8, 8, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
	for ($y = $y0; $y -lt $y0 + $h; $y++) {
		for ($x = $x0; $x -lt $x0 + $w; $x++) {
			$c = if ($y -lt $y0 + $top) { Gray 250 }                       # dessus éclairé
				elseif ($x -lt $x0 + [Math]::Ceiling($w / 2)) { Gray 196 }  # côté gauche
				else { Gray 138 }                                            # côté droit, à l'ombre
			# Grain : quelques pixels plus sombres pour casser l'uniformité.
			if ((($x * 7 + $y * 13 + $v * 5) % 11) -eq 0) { $c = Gray ([Math]::Max(90, $c.R - 40)) }
			$bmp.SetPixel($x, $y, $c)
		}
	}
	# Coins arrondis pour les variantes 1 et 3 (moins « parfaites »).
	if ($v % 2 -eq 1) {
		$bmp.SetPixel($x0, $y0, [System.Drawing.Color]::Transparent)
		$bmp.SetPixel($x0 + $w - 1, $y0 + $h - 1, [System.Drawing.Color]::Transparent)
	}
	$out = Join-Path $assets "textures\particle\twister_$v.png"
	New-Item -ItemType Directory -Force (Split-Path $out) | Out-Null
	$bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
	$bmp.Dispose()
	Write-Output "écrit : textures/particle/twister_$v.png"
}

$list = (0..($variants.Count - 1) | ForEach-Object { """arcanum:twister_$_""" }) -join ', '
foreach ($name in 'twister', 'twister_bit') {
	[System.IO.File]::WriteAllText((Join-Path $assets "particles\$name.json"), "{`n`t""textures"": [$list]`n}`n", $utf8)
	Write-Output "écrit : particles/$name.json"
}
