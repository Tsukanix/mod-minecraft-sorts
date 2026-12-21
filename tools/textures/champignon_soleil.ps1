# Texture "nuke_puff" (Soleil volé, champignon) : bouffée de fumée 32 x 32, blanche à grise, teintée en jeu
# (custom_model_data). Bruit de valeurs sur 3 octaves, graine fixe : même image à chaque lancement.
# Usage : powershell -File tools/textures/champignon_soleil.ps1
Add-Type -AssemblyName System.Drawing
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$out = Join-Path $root "src/main/resources/assets/arcanum/textures/item/fx/nuke_puff.png"
$size = 32
$rand = New-Object System.Random 4242

function New-Grid([int]$n) {
	$g = New-Object 'double[,]' ($n + 1), ($n + 1)
	for ($i = 0; $i -lt $n; $i++) { for ($j = 0; $j -lt $n; $j++) { $g[$i, $j] = $rand.NextDouble() } }
	# bords repris pour une texture qui se répète sans couture
	for ($i = 0; $i -le $n; $i++) { $g[$i, $n] = $g[($i % $n), 0]; $g[$n, $i] = $g[0, ($i % $n)] }
	return ,$g
}

function Sample($g, [int]$n, [double]$x, [double]$y) {
	$fx = $x * $n / $size; $fy = $y * $n / $size
	$x0 = [math]::Floor($fx); $y0 = [math]::Floor($fy)
	$tx = $fx - $x0; $ty = $fy - $y0
	$tx = $tx * $tx * (3 - 2 * $tx); $ty = $ty * $ty * (3 - 2 * $ty)
	$a = $g[$x0, $y0]; $b = $g[($x0 + 1), $y0]; $c = $g[$x0, ($y0 + 1)]; $d = $g[($x0 + 1), ($y0 + 1)]
	return ($a + ($b - $a) * $tx) * (1 - $ty) + ($c + ($d - $c) * $tx) * $ty
}

$g1 = New-Grid 4; $g2 = New-Grid 8; $g3 = New-Grid 16
$bmp = New-Object System.Drawing.Bitmap $size, $size
for ($y = 0; $y -lt $size; $y++) {
	for ($x = 0; $x -lt $size; $x++) {
		$v = 0.55 * (Sample $g1 4 $x $y) + 0.3 * (Sample $g2 8 $x $y) + 0.15 * (Sample $g3 16 $x $y)
		$l = [int](150 + 105 * [math]::Pow($v, 0.8))
		if ($l -gt 255) { $l = 255 }
		$bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, $l, $l, $l))
	}
}
New-Item -ItemType Directory -Force (Split-Path -Parent $out) | Out-Null
$bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Output "nuke_puff.png : $out"
