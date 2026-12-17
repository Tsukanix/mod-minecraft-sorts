# NB (HD lot 2) : les textures écrites ici sont remplacées en HD par tools/textures/hd/appliquer_hd_lot2.ps1 (et appliquer_hd.ps1) : relancer ceux-ci après.
# Vague 8 : cercles magiques des trois nouveaux sorts (3 couches blanches 256 x 256, teintées en jeu par la couleur du sort).
#   thunder_dragon    : anneau à éclairs, couronne en zigzag, étoile de foudre
#   spectral_colossus : anneau de croissants, couronne de flammes, grand croissant et anneau d'œil
#   titan_drill       : engrenage, double spirale à chevrons, écrou hexagonal
# Usage : powershell -ExecutionPolicy Bypass -File tools\textures\cercles_vague8.ps1

Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..\src\main\resources\assets\arcanum')).Path
$out = Join-Path $root 'textures\item\fx\circle'
$S = 256; $C = $S / 2
$u8 = New-Object System.Text.UTF8Encoding $false

function New-Canvas {
	$bmp = New-Object System.Drawing.Bitmap $S, $S, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
	$g = [System.Drawing.Graphics]::FromImage($bmp)
	$g.SmoothingMode = 'AntiAlias'
	$g.Clear([System.Drawing.Color]::Transparent)
	return @($bmp, $g)
}
# Trait net + halo doux (passes plus larges et transparentes).
function Glow($g, [scriptblock]$draw, [float]$width) {
	foreach ($pass in @(@(5.0, 26), @(2.6, 70), @(1.0, 255))) {
		$pen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb($pass[1], 255, 255, 255)), ($width * $pass[0])
		$pen.StartCap = 'Round'; $pen.EndCap = 'Round'; $pen.LineJoin = 'Round'
		& $draw $pen
		$pen.Dispose()
	}
}
function Circle($g, $pen, [float]$r) { $g.DrawEllipse($pen, $C - $r, $C - $r, 2 * $r, 2 * $r) }
function P([double]$r, [double]$a) { New-Object System.Drawing.PointF ([float]($C + [Math]::Cos($a) * $r)), ([float]($C + [Math]::Sin($a) * $r)) }
function Poly($g, $pen, $pts) { $g.DrawLines($pen, [System.Drawing.PointF[]]$pts) }
function Save($bmp, $g, $style, $layer) {
	$g.Dispose()
	$bmp.Save((Join-Path $out "${style}_$layer.png"), [System.Drawing.Imaging.ImageFormat]::Png)
	$bmp.Dispose()
	$model = "{`n`t""parent"": ""arcanum:fx/plane"",`n`t""textures"": {`n`t`t""layer"": ""arcanum:item/fx/circle/${style}_$layer""`n`t}`n}`n"
	[IO.File]::WriteAllText((Join-Path $root "models\fx\circle_${style}_$layer.json"), $model, $u8)
	$item = "{`n`t""model"": {`n`t`t""type"": ""minecraft:model"",`n`t`t""model"": ""arcanum:fx/circle_${style}_$layer"",`n`t`t""tints"": [`n`t`t`t{`n`t`t`t`t""type"": ""minecraft:custom_model_data"",`n`t`t`t`t""index"": 0,`n`t`t`t`t""default"": 16777215`n`t`t`t}`n`t`t]`n`t}`n}`n"
	[IO.File]::WriteAllText((Join-Path $root "items\circle\${style}_$layer.json"), $item, $u8)
}
function Zigzag([double]$r, [double]$amp, [int]$teeth) {
	$pts = for ($i = 0; $i -le $teeth * 2; $i++) { P ($r + (($i % 2) * 2 - 1) * $amp) ($i * [Math]::PI / $teeth) }
	return $pts
}
function Bolt($g, $pen, [double]$r0, [double]$r1, [double]$a, [double]$w) {
	$pts = @((P $r0 $a), (P ($r0 + ($r1 - $r0) * 0.45) ($a + $w)), (P ($r0 + ($r1 - $r0) * 0.55) ($a - $w)), (P $r1 $a))
	Poly $g $pen $pts
}
function Crescent($g, [double]$cx, [double]$cy, [double]$r, [double]$ang, [int]$alpha) {
	$path = New-Object System.Drawing.Drawing2D.GraphicsPath
	$path.AddEllipse([float]($cx - $r), [float]($cy - $r), [float](2 * $r), [float](2 * $r))
	$cut = New-Object System.Drawing.Drawing2D.GraphicsPath
	$ox = [Math]::Cos($ang) * $r * 0.45; $oy = [Math]::Sin($ang) * $r * 0.45
	$cut.AddEllipse([float]($cx + $ox - $r * 0.9), [float]($cy + $oy - $r * 0.9), [float](1.8 * $r), [float](1.8 * $r))
	$reg = New-Object System.Drawing.Region $path
	$reg.Exclude($cut)
	$g.FillRegion((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb($alpha, 255, 255, 255))), $reg)
}

# ===================== Dragon-Tonnerre =====================
$bmp, $g = New-Canvas
Glow $g { param($p) Circle $g $p 122; Circle $g $p 112 } 2
Glow $g { param($p) for ($i = 0; $i -lt 12; $i++) { Bolt $g $p 98 126 ($i * [Math]::PI / 6) 0.05 } } 2.2
Glow $g { param($p) for ($i = 0; $i -lt 48; $i++) { $a = $i * [Math]::PI / 24; $g.DrawLine($p, (P 112 $a), (P 106 $a)) } } 1
Save $bmp $g 'thunder_dragon' 'ring'

$bmp, $g = New-Canvas
Glow $g { param($p) Poly $g $p (Zigzag 84 6 36) } 2
Glow $g { param($p) Circle $g $p 68 } 1.6
Glow $g { param($p) for ($i = 0; $i -lt 6; $i++) { $a = $i * [Math]::PI / 3 + 0.26; Bolt $g $p 70 94 $a 0.09 } } 2.6
Save $bmp $g 'thunder_dragon' 'runes'

$bmp, $g = New-Canvas
Glow $g { param($p) for ($i = 0; $i -lt 6; $i++) { $a = $i * [Math]::PI / 3; $b = $a + 2 * [Math]::PI / 3; Poly $g $p @((P 58 $a), (P 34 ($a + 0.6)), (P 30 ($a + 0.3)), (P 58 $b)) } } 1.8
Glow $g { param($p) Circle $g $p 22; Circle $g $p 10 } 1.8
$g.FillEllipse((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::White)), $C - 5, $C - 5, 10, 10)
Save $bmp $g 'thunder_dragon' 'core'

# ===================== Colosse spectral =====================
$bmp, $g = New-Canvas
Glow $g { param($p) Circle $g $p 123; Circle $g $p 100 } 2.2
for ($i = 0; $i -lt 8; $i++) { $a = $i * [Math]::PI / 4; $pt = P 111.5 $a; Crescent $g $pt.X $pt.Y 9 ($a + [Math]::PI) 255 }
Glow $g { param($p) for ($i = 0; $i -lt 8; $i++) { $a = $i * [Math]::PI / 4 + [Math]::PI / 8; $g.DrawLine($p, (P 104 $a), (P 119 $a)) } } 1.4
Save $bmp $g 'spectral_colossus' 'ring'

$bmp, $g = New-Canvas
Glow $g { param($p) Circle $g $p 90; Circle $g $p 72 } 1.4
for ($i = 0; $i -lt 16; $i++) {
	$a = $i * [Math]::PI / 8
	$flame = New-Object System.Drawing.Drawing2D.GraphicsPath
	$flame.AddBezier((P 74 ($a - 0.1)), (P 80 ($a - 0.14)), (P 86 ($a + 0.02)), (P 90 ($a + 0.05)))
	$flame.AddBezier((P 90 ($a + 0.05)), (P 84 ($a + 0.06)), (P 80 ($a + 0.12)), (P 74 ($a + 0.1)))
	$g.FillPath((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(230, 255, 255, 255))), $flame)
}
Save $bmp $g 'spectral_colossus' 'runes'

$bmp, $g = New-Canvas
Crescent $g $C $C 56 0.9 235
Glow $g { param($p) Circle $g $p 30 } 1.6
Glow $g { param($p) $g.DrawEllipse($p, $C - 14, $C - 8, 28, 16) } 1.6
$g.FillEllipse((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::White)), $C - 5, $C - 5, 10, 10)
Save $bmp $g 'spectral_colossus' 'core'

# ===================== Foreuse titan =====================
$bmp, $g = New-Canvas
$gear = for ($i = 0; $i -le 96; $i++) { $k = [Math]::Floor($i / 2) % 2; P (112 + $k * 12) ($i * [Math]::PI / 48) }
Glow $g { param($p) Poly $g $p $gear } 2
Glow $g { param($p) Circle $g $p 104 } 1.4
Glow $g { param($p) for ($i = 0; $i -lt 24; $i++) { $a = $i * [Math]::PI / 12; $g.DrawLine($p, (P 98 $a), (P 104 $a)) } } 1
Save $bmp $g 'titan_drill' 'ring'

$bmp, $g = New-Canvas
foreach ($arm in 0, 1) {
	$pts = for ($i = 0; $i -le 80; $i++) { $t = $i / 80; P (26 + $t * 64) ($arm * [Math]::PI + $t * [Math]::PI * 1.6) }
	Glow $g { param($p) Poly $g $p $pts } 2.2
}
Glow $g { param($p) for ($i = 0; $i -lt 12; $i++) { $a = $i * [Math]::PI / 6; Poly $g $p @((P 90 ($a - 0.08)), (P 97 $a), (P 90 ($a + 0.08))) } } 1.6
Save $bmp $g 'titan_drill' 'runes'

$bmp, $g = New-Canvas
$hex = for ($i = 0; $i -le 6; $i++) { P 34 ($i * [Math]::PI / 3) }
Glow $g { param($p) Poly $g $p $hex; Circle $g $p 18 } 2
Glow $g { param($p) for ($i = 0; $i -lt 3; $i++) { $a = $i * 2 * [Math]::PI / 3; $g.DrawLine($p, (P 18 $a), (P 50 ($a + 0.4))) } } 1.6
$g.FillEllipse((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::White)), $C - 6, $C - 6, 12, 12)
Save $bmp $g 'titan_drill' 'core'

Write-Output 'vague 8 : cercles écrits'
