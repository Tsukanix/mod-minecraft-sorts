# Colosse spectral (vague 9) : copies translucides des matériaux du géant, pour voir à travers lui.
# À relancer après appliquer_hd.ps1 (qui régénère spectral_armor, giant_aura...). Lit les textures en place et écrit
# textures/item/fx/giant_ghost_*.png, utilisées seulement par models/fx/giant_{head,body,arm,leg}.json.
# En 26.4, un modèle dont la texture a des pixels semi-transparents est dessiné en translucide (FaceBakery).
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$T = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\src\main\resources\assets\arcanum\textures\item\fx')).Path

# source, cible, opacité visée (multiplie l'alpha existant ; 255 au départ pour l'armure)
$jobs = @(
	@('spectral_armor', 'giant_ghost_armor', 0.42),
	@('spectral_flesh', 'giant_ghost_flesh', 0.55),
	@('spectral_horn', 'giant_ghost_horn', 0.6),
	@('giant_aura', 'giant_ghost_aura', 0.45)
)
foreach ($j in $jobs) {
	$src = [Drawing.Bitmap]::FromFile("$T\$($j[0]).png")
	$dst = New-Object Drawing.Bitmap $src.Width, $src.Height, ([Drawing.Imaging.PixelFormat]::Format32bppArgb)
	for ($y = 0; $y -lt $src.Height; $y++) {
		for ($x = 0; $x -lt $src.Width; $x++) {
			$c = $src.GetPixel($x, $y)
			# au moins 1, au plus 254 : la texture doit rester « translucide » pour le jeu
			$a = [Math]::Max(1, [Math]::Min(254, [int][Math]::Round($c.A * $j[2])))
			$dst.SetPixel($x, $y, [Drawing.Color]::FromArgb($a, $c.R, $c.G, $c.B))
		}
	}
	$src.Dispose()
	$dst.Save("$T\$($j[1]).png", [Drawing.Imaging.ImageFormat]::Png); $dst.Dispose()
	"$($j[1]).png"
}
