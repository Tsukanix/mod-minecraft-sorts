# Vague 13 : textures de la table de rechargement (dessin maison, 64 px, style lisse).
#   textures/block/recharge_table_top.png  : cercle magique lumineux sur pierre sombre
#   textures/block/recharge_table_side.png : pierre sombre, liseré d'or, gemme et runes
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$dir = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\src\main\resources\assets\arcanum\textures')).Path + '\block'
New-Item -ItemType Directory -Force $dir | Out-Null
$Stone = [Drawing.Color]::FromArgb(255, 34, 24, 48)
$Stone2 = [Drawing.Color]::FromArgb(255, 20, 14, 30)
$Gold = [Drawing.Color]::FromArgb(255, 232, 195, 90)
$Glow = [Drawing.Color]::FromArgb(255, 190, 120, 255)

function Base($g) {
	$brush = New-Object Drawing.Drawing2D.LinearGradientBrush ((New-Object Drawing.Point 0, 0), (New-Object Drawing.Point 64, 64), $Stone, $Stone2)
	$g.FillRectangle($brush, 0, 0, 64, 64)
	$rnd = New-Object Random 13
	for ($i = 0; $i -lt 90; $i++) {   # grain doux de la pierre
		$a = $rnd.Next(10, 28); $x = $rnd.Next(0, 64); $y = $rnd.Next(0, 64); $r = $rnd.Next(2, 6)
		$g.FillEllipse((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb($a, 120, 90, 160))), $x, $y, $r, $r)
	}
}
function GlowEllipse($g, [float]$cx, [float]$cy, [float]$r, [int]$alpha) {
	$path = New-Object Drawing.Drawing2D.GraphicsPath; $path.AddEllipse($cx - $r, $cy - $r, $r * 2, $r * 2)
	$pb = New-Object Drawing.Drawing2D.PathGradientBrush $path
	$pb.CenterColor = [Drawing.Color]::FromArgb($alpha, $Glow); $pb.SurroundColors = @([Drawing.Color]::FromArgb(0, $Glow))
	$g.FillPath($pb, $path)
}

# Dessus
$bmp = New-Object Drawing.Bitmap 64, 64; $g = [Drawing.Graphics]::FromImage($bmp); $g.SmoothingMode = 'AntiAlias'
Base $g
GlowEllipse $g 32 32 30 120
$pen = New-Object Drawing.Pen $Glow, 1.6
$g.DrawEllipse($pen, 8, 8, 48, 48); $g.DrawEllipse($pen, 14, 14, 36, 36)
$pts = for ($k = 0; $k -lt 6; $k++) { $a = [Math]::PI / 3 * $k - [Math]::PI / 2; New-Object Drawing.PointF (32 + 18 * [Math]::Cos($a)), (32 + 18 * [Math]::Sin($a)) }
$g.DrawPolygon($pen, [Drawing.PointF[]]@($pts[0], $pts[2], $pts[4])); $g.DrawPolygon($pen, [Drawing.PointF[]]@($pts[1], $pts[3], $pts[5]))
for ($k = 0; $k -lt 12; $k++) { $a = [Math]::PI / 6 * $k; $g.FillEllipse((New-Object Drawing.SolidBrush $Gold), 32 + 27 * [Math]::Cos($a) - 1.2, 32 + 27 * [Math]::Sin($a) - 1.2, 2.4, 2.4) }
GlowEllipse $g 32 32 8 230
$g.FillEllipse((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 245, 230, 255))), 29, 29, 6, 6)
$g.DrawRectangle((New-Object Drawing.Pen $Gold, 2), 1, 1, 62, 62)
$bmp.Save("$dir\recharge_table_top.png", [Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose()

# Côtés
$bmp = New-Object Drawing.Bitmap 64, 64; $g = [Drawing.Graphics]::FromImage($bmp); $g.SmoothingMode = 'AntiAlias'
Base $g
$g.FillRectangle((New-Object Drawing.SolidBrush $Gold), 0, 4, 64, 3)
$g.FillRectangle((New-Object Drawing.SolidBrush $Gold), 0, 58, 64, 3)
GlowEllipse $g 32 32 16 170
$gem = @((New-Object Drawing.PointF 32, 20), (New-Object Drawing.PointF 40, 32), (New-Object Drawing.PointF 32, 44), (New-Object Drawing.PointF 24, 32))
$g.FillPolygon((New-Object Drawing.SolidBrush $Glow), $gem)
$g.DrawPolygon((New-Object Drawing.Pen $Gold, 1.5), $gem)
$g.FillEllipse((New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(230, 255, 245, 255))), 29.5, 25, 4, 4)
$rp = New-Object Drawing.Pen ([Drawing.Color]::FromArgb(200, $Glow)), 1.3
foreach ($x in 8, 50) { $g.DrawLine($rp, $x, 18, $x + 6, 26); $g.DrawLine($rp, $x + 6, 18, $x, 26); $g.DrawLine($rp, $x + 3, 34, $x + 3, 46); $g.DrawLine($rp, $x, 40, $x + 6, 40) }
$bmp.Save("$dir\recharge_table_side.png", [Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose()
"textures de la table : ok"
