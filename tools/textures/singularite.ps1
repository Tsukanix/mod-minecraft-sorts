# NB (vague 8b) : certaines textures écrites ici sont remplacées en HD par tools/textures/hd/appliquer_hd.ps1 : relancer celui-ci après.
# Singularité d'Arcanum (vague 7) : textures du grand trou noir, dessin original et procédural.
#   textures/item/fx/singularity_core.png  64 x 64   disque noir (l'horizon)
#   textures/item/fx/singularity_ring.png  128 x 128 anneaux lumineux ondulés + traînées en spirale (blanc lavande ;
#                                                    le jeu le teinte, custom_model_data)
#   textures/spell/singularity.png         16 x 16   icône de l'écran des sorts
# Les deux premières vont sur le modèle plat arcanum:fx/plane (un seul quad) : la demi-transparence est permise.
# Usage : powershell -ExecutionPolicy Bypass -File tools\textures\singularite.ps1

Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$assets = Join-Path $PSScriptRoot '..\..\src\main\resources\assets\arcanum\textures'

function Clamp01([double]$v) { [Math]::Max(0.0, [Math]::Min(1.0, $v)) }
function Band([double]$r, [double]$center, [double]$width) { [Math]::Exp(-[Math]::Pow(($r - $center) / $width, 2)) }

function Save-Bitmap($bmp, [string]$rel) {
	$path = Join-Path $assets $rel
	New-Item -ItemType Directory -Force (Split-Path $path) | Out-Null
	$bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
	$bmp.Dispose()
	Write-Output "écrit : $rel"
}

# ---------- Disque noir ----------
$size = 64
$bmp = New-Object System.Drawing.Bitmap $size, $size, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt $size; $y++) {
	for ($x = 0; $x -lt $size; $x++) {
		$dx = ($x + 0.5 - $size / 2) / ($size / 2); $dy = ($y + 0.5 - $size / 2) / ($size / 2)
		$r = [Math]::Sqrt($dx * $dx + $dy * $dy)
		$a = Clamp01 ((1.0 - $r) / 0.05)   # bord adouci sur 5 %
		if ($a -gt 0) { $bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb([int](255 * $a), 0, 0, 0)) }
	}
}
Save-Bitmap $bmp 'item\fx\singularity_core.png'

# ---------- Anneaux ----------
# Rayon normalisé r (1 = bord de l'image). Le disque noir couvre r < 0,44 (voir BlackHoleDisc.CORE_FRACTION).
$size = 128
$bmp = New-Object System.Drawing.Bitmap $size, $size, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt $size; $y++) {
	for ($x = 0; $x -lt $size; $x++) {
		$dx = ($x + 0.5 - $size / 2) / ($size / 2); $dy = ($y + 0.5 - $size / 2) / ($size / 2)
		$r = [Math]::Sqrt($dx * $dx + $dy * $dy)
		if ($r -lt 0.42 -or $r -gt 1.0) { continue }
		$t = [Math]::Atan2($dy, $dx)
		# Anneau de lumière collé à l'horizon, et sa lueur vers l'extérieur.
		$photon = Band $r 0.47 0.028
		$glow = if ($r -gt 0.47) { 0.55 * [Math]::Exp(-($r - 0.47) / 0.10) } else { 0 }
		# Second anneau, ondulé (bords qui ondoient, comme une flamme froide).
		$rb = 0.66 + 0.035 * [Math]::Sin(3 * $t + 0.4) + 0.018 * [Math]::Sin(7 * $t + 1.3)
		$wave = 0.95 * (Band $r $rb 0.024)
		# Troisième anneau, fin et pâle.
		$rc = 0.82 + 0.025 * [Math]::Sin(5 * $t + 2.0)
		$thin = 0.45 * (Band $r $rc 0.014)
		# Traînées en spirale qui tombent vers l'horizon.
		$spiral = 0
		if ($r -gt 0.5 -and $r -lt 0.97) {
			$arm = [Math]::Cos(4 * ($t - 7.0 * ($r - 0.5)))
			if ($arm -gt 0.6) { $spiral = 0.42 * (($arm - 0.6) / 0.4) * (1 - ($r - 0.5) / 0.47) }
		}
		$a = Clamp01 ($photon + $glow + $wave + $thin + $spiral)
		if ($a -le 0.01) { continue }
		# Blanc au cœur des anneaux, lavande dans la lueur et les traînées.
		$white = Clamp01 ($photon + $wave * 0.8)
		$rr = [int](214 + 41 * $white); $gg = [int](196 + 59 * $white); $bb = 255
		$bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb([int](255 * $a), $rr, $gg, $bb))
	}
}
Save-Bitmap $bmp 'item\fx\singularity_ring.png'

# ---------- Icône 16 x 16 ----------
$size = 16
$bmp = New-Object System.Drawing.Bitmap $size, $size, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt $size; $y++) {
	for ($x = 0; $x -lt $size; $x++) {
		$dx = $x + 0.5 - 8; $dy = $y + 0.5 - 8
		$r = [Math]::Sqrt($dx * $dx + $dy * $dy)
		$t = [Math]::Atan2($dy, $dx)
		$c = $null
		if ($r -le 4.2) { $c = [System.Drawing.Color]::FromArgb(255, 8, 2, 14) }
		elseif ($r -le 5.3) { $c = [System.Drawing.Color]::FromArgb(255, 250, 244, 255) }
		elseif ($r -le 6.6 + 0.6 * [Math]::Sin(3 * $t)) { $c = [System.Drawing.Color]::FromArgb(255, 190, 150, 255) }
		elseif ($r -le 7.6 -and [Math]::Cos(4 * ($t - 1.2 * $r)) -gt 0.7) { $c = [System.Drawing.Color]::FromArgb(200, 140, 96, 220) }
		if ($c) { $bmp.SetPixel($x, $y, $c) }
	}
}
Save-Bitmap $bmp 'spell\singularity.png'
