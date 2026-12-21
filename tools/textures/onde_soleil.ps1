# Texture "pressure_ring" (Soleil volé, anneau de pression de l'onde de choc) : anneau blanc doux 256 x 256, transparent
# au centre et dehors, rayon 0,9 de la demi-largeur (RING_EDGE dans ArcanumParticle), bord extérieur net, intérieur qui
# s'estompe (traîne de l'onde). Teinté en jeu. Dessin à nous, aucune image reprise.
# Usage : powershell -File tools/textures/onde_soleil.ps1
Add-Type -AssemblyName System.Drawing
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$out = Join-Path $root "src/main/resources/assets/arcanum/textures/particle/pressure_ring.png"
$size = 256
$half = $size / 2.0
$edge = 0.9
$bmp = New-Object System.Drawing.Bitmap $size, $size
for ($y = 0; $y -lt $size; $y++) {
	for ($x = 0; $x -lt $size; $x++) {
		$dx = ($x + 0.5 - $half) / $half; $dy = ($y + 0.5 - $half) / $half
		$r = [math]::Sqrt($dx * $dx + $dy * $dy)
		$u = $r - $edge
		if ($u -gt 0) {
			$a = [math]::Exp(-($u * $u) / (2 * 0.012 * 0.012))
		} else {
			# traîne vers l'intérieur : plus longue et plus pâle
			$a = 0.85 * [math]::Exp(-($u * $u) / (2 * 0.05 * 0.05)) + 0.15 * [math]::Exp(-($u * $u) / (2 * 0.004 * 0.004))
		}
		$alpha = [int](255 * [math]::Min(1.0, $a))
		$bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($alpha, 255, 255, 255))
	}
}
New-Item -ItemType Directory -Force (Split-Path -Parent $out) | Out-Null
$bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Output "pressure_ring.png : $out"
