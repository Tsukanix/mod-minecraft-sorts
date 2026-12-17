# Épée lumineuse d'Arcanum (vague 6) : textures/item/fx/blade.png, 32 x 32, en diagonale (pointe en haut à droite).
# Dessin original, procédural. Tons de blanc et de gris : le jeu la teinte à la couleur du sort (custom_model_data).
# Pixels pleins ou vides (pas de demi-transparence) : le modèle « item/generated » en fait une épée en relief.
# Usage : powershell -ExecutionPolicy Bypass -File tools\textures\epee_spectrale.ps1

Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$out = Join-Path $PSScriptRoot '..\..\src\main\resources\assets\arcanum\textures\item\fx\blade.png'
$size = 32
$bmp = New-Object System.Drawing.Bitmap $size, $size, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)

# Axe de l'épée : de la garde B vers la pointe T (coordonnées image, y vers le bas).
$bx = 8.0; $by = 24.0
$tx = 29.5; $ty = 2.5
$len = [Math]::Sqrt(($tx - $bx) * ($tx - $bx) + ($ty - $by) * ($ty - $by))
$dx = ($tx - $bx) / $len; $dy = ($ty - $by) / $len   # direction de la lame
$nx = -$dy; $ny = $dx                                # perpendiculaire

function Gray([int]$v) { [System.Drawing.Color]::FromArgb(255, $v, $v, [Math]::Min(255, $v + 12)) }

for ($y = 0; $y -lt $size; $y++) {
	for ($x = 0; $x -lt $size; $x++) {
		$px = $x + 0.5 - $bx; $py = $y + 0.5 - $by
		$t = $px * $dx + $py * $dy      # le long de l'axe (0 = garde, $len = pointe)
		$s = [Math]::Abs($px * $nx + $py * $ny)  # distance à l'axe
		$c = $null
		if ($t -ge 0 -and $t -le $len) {
			# Lame : large à la base, effilée vers la pointe.
			$w = 2.3 * [Math]::Pow(1 - $t / $len, 0.55) + 0.35
			if ($s -le $w) {
				if ($s -le 0.55) { $c = Gray 255 }            # arête centrale, la plus claire
				elseif ($s -le $w - 0.8) { $c = Gray 228 }    # plat de la lame
				else { $c = Gray 196 }                        # tranchant
			}
		}
		elseif ($t -lt 0 -and $t -ge -1.6 -and $s -le 5.2) {
			# Garde : barre en travers, extrémités en pointe.
			$c = if ($s -le 1.2) { Gray 240 } elseif ($s -ge 4.2) { Gray 210 } else { Gray 168 }
		}
		elseif ($t -lt -1.6 -and $t -ge -7.2 -and $s -le 1.05) {
			# Poignée : bandes alternées.
			$c = if ([int][Math]::Floor(-$t) % 2 -eq 0) { Gray 132 } else { Gray 104 }
		}
		elseif ($t -lt -7.2 -and $t -ge -9.6 -and $s -le 1.9) {
			# Pommeau, avec un cœur clair.
			$c = if ($s -le 0.8) { Gray 250 } else { Gray 176 }
		}
		if ($c) { $bmp.SetPixel($x, $y, $c) }
	}
}
New-Item -ItemType Directory -Force (Split-Path $out) | Out-Null
$bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Output "Épée écrite : $out"
