# Vague 8 (docs/PROMPT-VAGUE8.md) : les modèles 3D en cubes des trois sorts (style Blockbench), écrits en JSON.
#   models/fx/<nom>.json  : éléments (cubes) avec rotations libres (26.4 : angle quelconque, x/y/z), textures de vague8.ps1
#   items/fx/<nom>.json   : définition d'objet (teinte par custom_model_data, blanc = couleurs de la texture)
# Repère : 1 bloc = 16 px à l'échelle 1, centre (8, 8, 8) = origine de l'entité d'affichage, avant = +Z, haut = +Y.
# Coordonnées permises : -16 à 32. Les sorts placent, tournent et agrandissent ces modèles (FxModel).
# Usage : powershell -ExecutionPolicy Bypass -File tools\textures\modeles_vague8.ps1

$ErrorActionPreference = 'Stop'
$assets = (Resolve-Path (Join-Path $PSScriptRoot '..\..\src\main\resources\assets\arcanum')).Path
$u8 = New-Object System.Text.UTF8Encoding $false
$inv = [Globalization.CultureInfo]::InvariantCulture

function F([double]$v) { ([Math]::Round($v, 3)).ToString($inv) }
function V($a) { '[' + (($a | ForEach-Object { F $_ }) -join ', ') + ']' }

$script:els = New-Object System.Collections.Generic.List[string]

# Un cube. $rot : @{o=@(x,y,z); x=..; y=..; z=..} (degrés). $uv : 'full' (la texture entière sur chaque face, pour les
# plaques), 'prop' (proportionnel à la taille de la face : les motifs gardent leur taille). $faces : faces à garder.
function Box($from, $to, [string]$tex, $rot = $null, [string]$uv = 'full', [string[]]$faces = @('north', 'south', 'east', 'west', 'up', 'down')) {
	foreach ($c in @($from + $to)) {
		# Le jeu refuse tout le modèle (texture manquante) si un coin sort de -16..32.
		if ($c -lt -16 -or $c -gt 32) { throw "cube hors limites (-16..32) : from $(V $from) to $(V $to)" }
	}
	$dx = $to[0] - $from[0]; $dy = $to[1] - $from[1]; $dz = $to[2] - $from[2]
	$fs = foreach ($f in $faces) {
		switch ($f) {
			{ $_ -in 'north', 'south' } { $w = $dx; $h = $dy }
			{ $_ -in 'east', 'west' } { $w = $dz; $h = $dy }
			default { $w = $dx; $h = $dz }
		}
		if ($uv -eq 'prop') {
			$uw = [Math]::Min(16, [Math]::Max(1, $w)); $vh = [Math]::Min(16, [Math]::Max(1, $h))
			$ou = [Math]::Abs(($from[0] * 3 + $from[2] * 5 + $from[1])) % (16 - $uw + 0.001)
			$ov = [Math]::Abs(($from[1] * 7 + $from[2] * 3)) % (16 - $vh + 0.001)
			# Jamais au-delà de 16 (16,001 suffit pour que le jeu refuse de cuire le modèle)
			$ou = [Math]::Floor([Math]::Min($ou, 16 - $uw) * 8) / 8; $ov = [Math]::Floor([Math]::Min($ov, 16 - $vh) * 8) / 8
			$uvs = V @($ou, $ov, ($ou + $uw), ($ov + $vh))
		} else {
			$uvs = '[0, 0, 16, 16]'
		}
		"""$f"": {""uv"": $uvs, ""texture"": ""#$tex"", ""tintindex"": 0}"
	}
	$r = ''
	if ($rot) {
		$parts = @("""origin"": $(V $rot.o)")
		foreach ($k in 'x', 'y', 'z') { if ($rot.ContainsKey($k)) { $parts += """$k"": $(F $rot[$k])" } }
		$r = ', "rotation": {' + ($parts -join ', ') + '}'
	}
	$script:els.Add("{""from"": $(V $from), ""to"": $(V $to)$r, ""faces"": {" + ($fs -join ', ') + '}}')
}

# Le même cube et son symétrique par rapport au plan x = 8 (gauche / droite).
function Pair($from, $to, [string]$tex, $rot = $null, [string]$uv = 'full', [string[]]$faces = @('north', 'south', 'east', 'west', 'up', 'down')) {
	Box $from $to $tex $rot $uv $faces
	$mf = @((16 - $to[0]), $from[1], $from[2]); $mt = @((16 - $from[0]), $to[1], $to[2])
	$mr = $null
	if ($rot) {
		$mr = @{ o = @((16 - $rot.o[0]), $rot.o[1], $rot.o[2]) }
		if ($rot.ContainsKey('x')) { $mr.x = $rot.x }
		if ($rot.ContainsKey('y')) { $mr.y = - $rot.y }
		if ($rot.ContainsKey('z')) { $mr.z = - $rot.z }
	}
	Box $mf $mt $tex $mr $uv $faces
}

function Model([string]$name, [hashtable]$textures) {
	$first = $null
	$tx = foreach ($k in ($textures.Keys | Sort-Object)) {
		if (-not $first) { $first = $textures[$k] }
		"`t`t""$k"": ""arcanum:item/fx/$($textures[$k])"""
	}
	$tx = @("`t`t""particle"": ""arcanum:item/fx/$first""") + $tx
	$json = "{`n`t""textures"": {`n" + ($tx -join ",`n") + "`n`t},`n`t""elements"": [`n`t`t" + ($script:els -join ",`n`t`t") + "`n`t]`n}`n"
	[IO.File]::WriteAllText((Join-Path $assets "models\fx\$name.json"), $json, $u8)
	$item = "{`n`t""model"": {`n`t`t""type"": ""minecraft:model"",`n`t`t""model"": ""arcanum:fx/$name"",`n`t`t""tints"": [`n`t`t`t{`n`t`t`t`t""type"": ""minecraft:custom_model_data"",`n`t`t`t`t""index"": 0,`n`t`t`t`t""default"": 16777215`n`t`t`t}`n`t`t]`n`t}`n}`n"
	[IO.File]::WriteAllText((Join-Path $assets "items\fx\$name.json"), $item, $u8)
	Write-Output ("{0,-22} {1,3} cubes" -f $name, $script:els.Count)
	$script:els.Clear()
}

# =====================================================================================================================
# Dragon-Tonnerre
# =====================================================================================================================

# Tête de dragon (avant = +Z) : cou effilé, crâne large à bajoues, arcades qui surplombent de grands yeux blancs,
# museau en deux étages avec arête cornée, gueule ouverte qui brille (foudre en fusion entre les mâchoires), crocs,
# ventre clair sous la mâchoire et le cou, grandes cornes en arrière, collerette de piquants, crinière, barbillons.
Box @(4.5, 6, -16) @(11.5, 13, -6) 'skin' $null 'prop'                               # cou (arrière, plus fin)
Box @(4, 5.5, -7) @(12, 14, 1) 'skin' $null 'prop'                                   # cou (avant)
Box @(5, 5.2, -16) @(11, 5.5, 1) 'belly' $null 'prop'                                # ventre du cou
Box @(3, 6, 0) @(13, 16, 10) 'skin' $null 'prop'                                     # crâne
Box @(2, 5, 3) @(14, 10, 10) 'skin' $null 'prop'                                     # bajoues
Pair @(1.5, 14, 6) @(6, 16.5, 12.5) 'skin' @{ o = @(4, 15, 9); y = -14 } 'prop'      # arcades
Pair @(1.7, 11.4, 8) @(3.2, 14, 11.8) 'eye'                                          # yeux
Pair @(1.4, 11, 7.6) @(1.9, 14.4, 12.2) 'mouth'                                      # lueur des yeux
Box @(4, 8, 10) @(12, 13.5, 19) 'skin' $null 'prop'                                  # museau (base)
Box @(5, 8.5, 18.5) @(11, 13, 26) 'skin' $null 'prop'                                # museau (avant)
Box @(5.5, 9, 25.5) @(10.5, 12.6, 29) 'skin' @{ o = @(8, 11, 25.5); x = 6 } 'prop'    # truffe
Pair @(5.8, 12.2, 27.8) @(6.9, 12.9, 28.8) 'mouth' @{ o = @(8, 11, 25.5); x = 6 }     # naseaux
Box @(7, 13.5, 11) @(9, 15, 23) 'horn'                                               # arête du museau
Box @(5, 7, 10) @(11, 8.5, 25) 'mouth'                                               # palais qui brille
Pair @(4.6, 6, 12) @(5.6, 7, 26) 'tooth' $null 'prop'                                # dents du haut
Pair @(4.8, 3.8, 22) @(6, 7, 23.6) 'tooth'                                           # crocs du haut
Pair @(4.8, 4.6, 15) @(5.8, 7, 16.2) 'tooth'
$jaw = @{ o = @(8, 6.5, 5); x = 24 }                                                 # mâchoire ouverte
Box @(4.6, 2.5, 5) @(11.4, 6, 23) 'skin' $jaw 'prop'
Box @(5.5, 2.5, 22.5) @(10.5, 5.5, 26) 'skin' $jaw 'prop'
Box @(5, 2.2, 6) @(11, 2.5, 25.5) 'belly' $jaw 'prop'                                # ventre de la mâchoire
Box @(5.2, 6, 6) @(10.8, 6.6, 22.5) 'mouth' $jaw                                     # langue de foudre
Pair @(5, 6, 12) @(5.9, 7, 22) 'tooth' $jaw 'prop'                                   # dents du bas
Pair @(5.1, 6, 19.5) @(6.2, 8.2, 20.7) 'tooth' $jaw                                  # crocs du bas
Box @(6.5, 0, 14) @(9.5, 2.5, 22) 'horn' $jaw                                        # barbe cornée
Box @(6, 5, 8) @(10, 9, 20) 'mouth' @{ o = @(8, 6.5, 5); x = 12 }                    # foudre entre les mâchoires
Pair @(4, 14.5, -16) @(6.5, 17, 3) 'horn' @{ o = @(5.25, 15.75, 2); x = 22; y = -8 } # grandes cornes
Pair @(2, 12, -10) @(3.6, 13.6, 2) 'horn' @{ o = @(2.8, 12.8, 1.5); x = 10; y = -25 } # cornes secondaires
Pair @(0, 7, 2) @(2, 8.6, 9) 'horn' @{ o = @(2, 7.8, 8); y = -35 }                    # collerette
Pair @(0.5, 9.5, 1) @(2.2, 11, 8) 'horn' @{ o = @(2.2, 10.2, 7); y = -28; z = 15 }
foreach ($zz in 0, -4.5, -9, -13.5) {                                                   # crinière
	Box @(7, 13.5, ($zz - 1.5)) @(9, 19.5, ($zz + 1)) 'horn' @{ o = @(8, 14, $zz); x = -28 }
}
Pair @(1.5, 9, 22) @(2.3, 9.8, 32) 'horn' @{ o = @(2, 9.4, 22); y = -28; x = 10 }     # barbillons
Model 'dragon_head' @{ skin = 'dragon_skin'; belly = 'dragon_belly'; mouth = 'dragon_mouth'; tooth = 'dragon_tooth'; eye = 'dragon_eye'; horn = 'dragon_horn' }

# Silhouette du lanceur en pleine course (avant = +Z, pieds à y = -8, tête à y = 24).
Box @(4, 16, 4) @(12, 24, 12) 'a' @{ o = @(8, 16, 8); x = 8 }                          # tête
Box @(4, 4, 6) @(12, 16, 10) 'a' @{ o = @(8, 4, 8); x = 12 }                           # torse penché
Box @(12, 4, 6) @(16, 16, 10) 'a' @{ o = @(14, 15, 8); x = 48 }                        # bras droit en arrière
Box @(0, 4, 6) @(4, 16, 10) 'a' @{ o = @(2, 15, 8); x = -55 }                          # bras gauche en avant
Box @(8, -8, 6) @(12, 4, 10) 'a' @{ o = @(10, 4, 8); x = -38 }                         # jambe droite en avant
Box @(4, -8, 6) @(8, 4, 10) 'a' @{ o = @(6, 4, 8); x = 34 }                            # jambe gauche en arrière
Model 'afterimage' @{ a = 'afterimage' }

# Katana (lame vers +Y, origine au milieu de la poignée) : poignée tressée, tsuba, lame légèrement courbe.
Box @(6.8, -7.2, 6.8) @(9.2, -6, 9.2) 'tsuba'                                          # pommeau
Box @(7, -6, 7) @(9, 4, 9) 'grip' $null 'prop'
Box @(5.4, 4, 5.4) @(10.6, 5, 10.6) 'tsuba'
Box @(7, 5, 7.1) @(9, 6.6, 8.9) 'tsuba'                                                # habaki
Box @(7.25, 5, 7.6) @(8.75, 19, 8.4) 'blade'
Box @(7.25, 18.6, 7.6) @(8.75, 31, 8.4) 'blade' @{ o = @(8, 18.6, 8); x = -5 }
Box @(7.45, 30.4, 7.6) @(8.55, 32, 8.4) 'blade' @{ o = @(8, 18.6, 8); x = -5 }        # pointe
Model 'katana' @{ blade = 'katana_blade'; grip = 'katana_grip'; tsuba = 'katana_tsuba' }

# Fourreau, dans le même repère que le katana : rengainé, la tsuba touche l'embouchure (y = 5).
Box @(6.6, 5, 6.8) @(9.4, 6.6, 9.2) 'tsuba'                                            # embouchure
Box @(6.9, 6.6, 7.1) @(9.1, 30, 8.9) 'sheath'
Box @(6.7, 30, 6.9) @(9.3, 32, 9.1) 'tsuba'                                            # bout
Box @(6.75, 12, 6.95) @(9.25, 13, 9.05) 'tsuba'                                        # virole
Model 'katana_sheath' @{ sheath = 'katana_sheath'; tsuba = 'katana_tsuba' }

# Brûlure au sol : un disque plat de 2 blocs (texture transparente au bord), juste au-dessus du sol.
Box @(-8, 0, -8) @(24, 0.02, 24) 'b' $null 'full' @('up', 'down')
Model 'burn_mark' @{ b = 'burn_mark' }

# =====================================================================================================================
# Colosse spectral (avant = +Z, le lanceur au centre : x = 8, z = 8)
# =====================================================================================================================

# Niveau 1 : ossature autour du lanceur (pieds à y = -8) : colonne, côtes sur les flancs (ouvertes devant : rien devant
# les yeux du lanceur en vue à la première personne), omoplates, clavicules, un bras.
Box @(7, -6, -3) @(9, 26, -1) 'bone' $null 'prop'                                      # colonne
foreach ($yy in -4, 2, 6, 10, 14, 18) { Box @(6.4, $yy, -3.6) @(9.6, ($yy + 1.6), -0.4) 'bone' }   # vertèbres
foreach ($yy in 4, 8.5, 13, 17.5) {
	$s = 1 - ($yy - 4) / 40
	Pair @(1, $yy, -2.5) @(7, ($yy + 1.6), -1) 'bone' @{ o = @(7, $yy, -1.7); y = 18 }        # côte : départ
	Pair @(-1.6, $yy, -0.5) @(0, ($yy + 1.6), (11 * $s + 1)) 'bone' @{ o = @(-0.8, $yy, 5); y = -6 } # côte : flanc
}
Pair @(0.5, 17, -3.5) @(6.5, 24, -2) 'bone' @{ o = @(3.5, 20, -2.7); z = -12 }         # omoplates
Pair @(0, 21.5, -1) @(8, 23, 1) 'bone' @{ o = @(8, 22, 0); y = -18 }                   # clavicules
Box @(1.5, -7, -2) @(14.5, -3.5, 4) 'bone'                                             # bassin
Box @(17, 8, 1) @(19.4, 22, 3.4) 'bone' @{ o = @(18.2, 22, 2.2); z = 14 }              # bras : humérus
Box @(20, -3, 1) @(22, 9.5, 3) 'bone' @{ o = @(21, 9, 2); x = -28 }                    # avant-bras
Box @(19.2, -7, 0.5) @(22.8, -3, 5) 'bone' @{ o = @(21, -3, 2.7); x = -28 }            # main osseuse
Model 'colossus_bones' @{ bone = 'spectral_bone' }

# Niveau 2 : buste de flammes (pieds du lanceur à y = -16), tête casquée à cornes en croissant, yeux jaunes.
Box @(1, -16, 1) @(15, -2, 13) 'flesh' $null 'prop'                                    # ventre
Box @(-1, -2, 0) @(17, 14, 14) 'flesh' $null 'prop'                                    # poitrine
Pair @(0, 4, 13) @(7.6, 12, 15.4) 'flesh' $null 'prop'                                 # pectoraux
foreach ($yy in -12, -8, -4) { Pair @(4.4, $yy, 12.2) @(7.6, ($yy + 3), 13.6) 'flesh' $null 'prop' }  # abdominaux
Pair @(-5, 8, 1) @(1, 15, 13) 'flesh' $null 'prop'                                     # épaules
Box @(7, -14, -1.2) @(9, 14, 0.2) 'bone' $null 'prop'                                  # arête du dos
Box @(4, 14, 4) @(12, 18, 11) 'flesh' $null 'prop'                                     # cou
Box @(3, 18, 2) @(13, 28, 13) 'flesh' $null 'prop'                                     # tête
Box @(3.6, 18, 12.4) @(12.4, 23, 14) 'bone'                                            # mâchoire
Box @(3, 24.5, 12) @(13, 26.2, 14.2) 'flesh' $null 'prop'                              # front
Pair @(4.4, 22.6, 13.4) @(7.2, 24.4, 14.1) 'eye'                                       # yeux
Pair @(-3, 24, 6) @(3, 26, 8.5) 'horn' @{ o = @(3, 25, 7); z = -32 }                   # cornes : base (montent vers l'extérieur)
Pair @(-3.2, 27.6, 6.2) @(-1, 32, 8.3) 'horn' @{ o = @(-2.1, 28, 7); z = -20 }         # cornes : pointe (se recourbe)
Box @(7.2, 28, 4) @(8.8, 31, 12) 'horn'                                                # crête
Model 'colossus_torso' @{ flesh = 'spectral_flesh'; bone = 'spectral_bone'; eye = 'spectral_eye'; horn = 'spectral_horn' }

# Bras du buste (l'épaule à l'origine, le bras pend vers -Y) : biceps, coude, avant-bras, brassard d'os, poing.
Box @(5, -5, 5) @(11, 9, 11) 'flesh' $null 'prop'
Box @(4.6, -8, 4.6) @(11.4, -5, 11.4) 'flesh' $null 'prop'
Box @(5.4, -12, 5.4) @(10.6, -8, 10.6) 'flesh' $null 'prop'
Box @(4.8, -10.6, 4.8) @(11.2, -9, 11.2) 'bone'                                        # brassard
Box @(4, -16, 4) @(12, -11.5, 12) 'flesh' $null 'prop'                                 # poing
Box @(4, -14.5, 11.4) @(12, -11.8, 12.6) 'bone'                                        # jointures
Model 'colossus_arm' @{ flesh = 'spectral_flesh'; bone = 'spectral_bone' }

# Niveau 3 : guerrier en armure (pieds du lanceur à y = -16, ~7 blocs à l'échelle 2,3).
Pair @(1.5, -16, 3.5) @(7.5, -8, 11.5) 'armor'                                         # jambières
Pair @(2, -8, 4) @(7, -3, 11) 'flesh' $null 'prop'                                     # cuisses
Box @(1, -9, 10.5) @(15, -1, 12) 'armor' @{ o = @(8, -1, 11); x = -9 }                 # tassettes : avant
Box @(1, -9, 1.5) @(15, -1, 3) 'armor' @{ o = @(8, -1, 2); x = 9 }                     # tassettes : arrière
Pair @(-0.5, -9, 2.5) @(1, -1, 11.5) 'armor' @{ o = @(0.5, -1, 7); z = -9 }            # tassettes : côtés
Box @(1, -3, 2) @(15, 0, 12) 'armor'                                                   # ceinture
Box @(0, 0, 1) @(16, 15, 13) 'armor'                                                   # torse
Box @(1, 3, 12.6) @(15, 14, 14.4) 'armor'                                              # plastron gravé
Box @(1, -10, -1.6) @(15, 14, 0.4) 'flesh' $null 'prop'                                # cape de flammes
Pair @(-6, 10, 0) @(2, 17, 14) 'armor' @{ o = @(2, 14, 7); z = 14 }                    # spalières
Pair @(-5, 6.5, 1) @(1, 10.5, 13) 'armor' @{ o = @(1, 9, 7); z = 22 }
Pair @(-4, 0, 4) @(0, 9, 10) 'flesh' $null 'prop'                                      # bras
Pair @(-4.6, -6, 3.4) @(0.6, 1, 10.6) 'armor'                                          # canons d'avant-bras
Box @(3, 15, 3) @(13, 18, 11) 'armor'                                                  # gorgerin
Box @(3.5, 18, 2.5) @(12.5, 27, 12.5) 'armor'                                          # casque
Box @(4, 18.6, 12.3) @(12, 23.6, 13.4) 'flesh' $null 'prop'                            # masque
Pair @(5, 22, 13.3) @(7.4, 23, 13.9) 'eye'                                             # fentes des yeux
Box @(7.3, 26, 3) @(8.7, 29.5, 12) 'horn'                                              # crête
Pair @(1, 24, 10.2) @(7.6, 25.4, 11.6) 'horn' @{ o = @(7.6, 24.7, 11); z = -34 }       # croissant frontal
Pair @(-1.6, 28.4, 10.3) @(1.6, 29.6, 11.5) 'horn' @{ o = @(1.6, 29, 11); z = -62 }    # pointes du croissant
Model 'colossus_armor' @{ armor = 'spectral_armor'; flesh = 'spectral_flesh'; eye = 'spectral_eye'; horn = 'spectral_horn' }

# Épée de flamme liquide (lame vers +Y, origine dans la poignée).
Box @(7, -9, 7) @(9, 0, 9) 'bone' $null 'prop'                                         # poignée
Box @(6.4, -10.5, 6.4) @(9.6, -9, 9.6) 'armor'                                         # pommeau
Box @(2.5, 0, 6.3) @(13.5, 2, 9.7) 'armor'                                             # garde
Pair @(1, 0.5, 6.8) @(3, 4, 9.2) 'horn' @{ o = @(3, 1, 8); z = 25 }                    # quillons relevés
Box @(5.8, 2, 7.3) @(10.2, 26, 8.7) 'sword'                                            # lame
Box @(6.6, 26, 7.4) @(9.4, 30, 8.6) 'sword'
Box @(7.4, 30, 7.5) @(8.6, 32, 8.5) 'sword'                                            # pointe
Model 'colossus_sword' @{ sword = 'spectral_sword'; armor = 'spectral_armor'; bone = 'spectral_bone'; horn = 'spectral_horn' }

# Bouclier rond (face vers +Z) : le disque vient de la transparence de la texture.
Box @(-8, -8, 7.2) @(24, 24, 8.8) 'shield' $null 'full' @('north', 'south')
Box @(4, 4, 6.2) @(12, 12, 7.2) 'armor'                                                # poignée (dos)
Model 'colossus_shield' @{ shield = 'spectral_shield'; armor = 'spectral_armor' }


# =====================================================================================================================
# Colosse spectral, vague 8b : un géant aux proportions d'un personnage de Minecraft (×6 dans le sort : 12 blocs).
# Chaque morceau tourne autour de son point d'attache, au centre (8, 8, 8) : haut du buste, bas de la tête, haut des
# bras et des jambes. Le lanceur flotte dans la poitrine : le buste n'a que des coques qui contiennent son œil (vues de
# l'intérieur, leurs faces ne sont pas dessinées), rien devant lui.
# =====================================================================================================================
$giant = @{ flesh = 'spectral_flesh'; aura = 'giant_aura'; armor = 'spectral_armor'; horn = 'spectral_horn'; eye = 'spectral_eye' }

Box @(4, 8, 4) @(12, 16, 12) 'flesh'                                                    # crâne
Box @(3.5, 7.5, 3.5) @(12.5, 16.5, 12.5) 'aura'                                         # coque de flammes
Pair @(4.7, 11.2, 12) @(7.3, 12.9, 12.85) 'eye'                                         # yeux (devant la coque)
Box @(4.2, 12.9, 12) @(11.8, 14.1, 12.95) 'armor'                                         # arcade
Box @(5, 8.4, 12) @(11, 10.6, 12.7) 'armor'                                              # mâchoire
Box @(6, 9.1, 12.6) @(10, 9.9, 12.85) 'eye'                                             # gueule qui brûle
Pair @(3.0, 8.6, 7.5) @(3.6, 12.4, 12.4) 'armor'                                        # joues
Pair @(2.4, 12.6, 7) @(4, 14.6, 9) 'horn'                                               # cornes : base
Pair @(1.6, 14.2, 7.3) @(2.9, 19.5, 8.7) 'horn' @{ o = @(2.25, 14.6, 8); z = 18 }       # cornes : pointe
Box @(7.3, 16, 4.5) @(8.7, 18.4, 11.5) 'armor'                                          # crête
Model 'giant_head' $giant

Box @(4, -4, 6) @(12, 8, 10) 'flesh'                                                    # buste
Box @(3.5, -4.5, 5.5) @(12.5, 8.5, 10.5) 'aura'                                         # coque de flammes
Box @(4.5, -2.5, 4.7) @(11.5, 7, 5.5) 'armor'                                           # dossière
foreach ($yy in -1.5, 1.5, 4.5) { Box @(7.2, $yy, 4.1) @(8.8, ($yy + 1.8), 4.7) 'horn' } # épine dorsale
Box @(3, 7, 5) @(13, 9.2, 11) 'armor'                                                   # col
Model 'giant_body' $giant

Box @(6, -4, 6) @(10, 8, 10) 'flesh'                                                    # bras
Box @(5.6, -4.4, 5.6) @(10.4, 8.4, 10.4) 'aura'                                         # coque de flammes
Box @(5, 4.5, 5) @(11, 9.2, 11) 'armor'                                                 # épaulière
Box @(7.2, 9.2, 7.2) @(8.8, 11.4, 8.8) 'horn'                                           # pointe d'épaule
Box @(5.4, -4.6, 5.4) @(10.6, -0.4, 10.6) 'armor'                                       # gantelet
Box @(6.2, -5.2, 6.2) @(9.8, -4.6, 9.8) 'flesh'                                         # poing
Model 'giant_arm' $giant

Box @(6, -4, 6) @(10, 8, 10) 'flesh'                                                    # jambe
Box @(5.6, -4.4, 5.6) @(10.4, 8.4, 10.4) 'aura'                                         # coque de flammes
Box @(5.8, 0, 10.2) @(10.2, 3.2, 11) 'armor'                                            # genouillère
Box @(5.4, -4.6, 5.4) @(10.6, -1, 11.4) 'armor'                                         # botte
Box @(7.2, 1, 10.9) @(8.8, 2.2, 11.6) 'horn'                                            # pointe du genou
Model 'giant_leg' $giant

# Épée du géant (lame vers +Y, poignée au centre, lame de 18 px).
Box @(7, 3, 7) @(9, 12, 9) 'bone' $null 'prop'                                          # poignée
Box @(6.3, 1.5, 6.3) @(9.7, 3, 9.7) 'armor'                                             # pommeau
Box @(2, 12, 6.2) @(14, 14, 9.8) 'armor'                                                # garde
Pair @(0.6, 12.4, 6.7) @(2.4, 16, 9.3) 'horn' @{ o = @(2.4, 13, 8); z = 25 }            # quillons
Box @(7, 12.3, 9.8) @(9, 13.7, 10.3) 'eye'                                              # gemme
Box @(5.6, 14, 7.25) @(10.4, 28, 8.75) 'sword'                                          # lame
Box @(6.4, 28, 7.35) @(9.6, 30.5, 8.65) 'sword'
Box @(7.3, 30.5, 7.45) @(8.7, 32, 8.55) 'sword'                                         # pointe
Box @(7.6, 15, 8.75) @(8.4, 27, 8.9) 'eye'                                              # gorge lumineuse
Box @(7.6, 15, 7.1) @(8.4, 27, 7.25) 'eye'
Model 'giant_sword' @{ sword = 'spectral_sword'; armor = 'spectral_armor'; bone = 'spectral_bone'; horn = 'spectral_horn'; eye = 'spectral_eye' }


# =====================================================================================================================
# Lune volée (vague 8b) : pilier de glace qui tombe, pointe en bas (centre au milieu, ×4,5 dans le sort : ~12 blocs).
# Glace translucide (ice_crystal) autour d'un cœur lumineux (ice_core) ; deux prismes croisés font un octogone.
# =====================================================================================================================
Box @(6.6, -12, 6.6) @(9.4, 28, 9.4) 'core'                                             # cœur
Box @(3, -10, 3) @(13, 26, 13) 'ice'                                                    # prisme
Box @(3.4, -10, 3.4) @(12.6, 26, 12.6) 'ice' @{ o = @(8, 8, 8); y = 45 }                # prisme tourné (octogone)
Box @(4.5, -14, 4.5) @(11.5, -10, 11.5) 'ice' @{ o = @(8, 8, 8); y = 22 }               # pointe
Box @(6.3, -16, 6.3) @(9.7, -14, 9.7) 'ice'
Box @(4, 26, 4) @(9, 31, 9) 'ice' @{ o = @(6.5, 26, 6.5); y = 20; x = -8 }              # couronne d'éclats
Box @(8, 26, 6) @(12.5, 29.5, 11) 'ice' @{ o = @(10, 26, 8.5); y = -15; z = -10 }
Box @(6, 26, 9) @(10, 32, 12.5) 'ice' @{ o = @(8, 26, 10.5); x = 9 }
Pair @(0.6, 3, 6) @(3.4, 14, 10) 'ice' @{ o = @(3.4, 8.5, 8); z = -14 }                 # éclats sur les flancs
Box @(6, 12, 0.4) @(10, 22, 3.2) 'ice' @{ o = @(8, 17, 3.2); x = 12 }
Box @(6, 0, 12.8) @(10, 9, 15.6) 'ice' @{ o = @(8, 4.5, 12.8); x = -12 }
Model 'ice_pillar' @{ ice = 'ice_crystal'; core = 'ice_core' }

# =====================================================================================================================
# Foreuse titan : notre mecha (avant = +Z, pieds à y = -16, ~4 blocs à l'échelle 1,35). +X = sa gauche (poing) ;
# le bras droit (perceuse) est un modèle à part, accroché à l'épaule x < 8.
# =====================================================================================================================
Pair @(1, -16, 2) @(7, -13, 14) 'metal'                                                # pieds
Pair @(1.5, -13, 3.5) @(6.5, -4, 11) 'plate'                                           # tibias
Pair @(1, -6.5, 9.5) @(7, -2, 12.5) 'metal'                                            # genouillères
Pair @(2.2, -4, 4.5) @(6.2, 2, 10) 'metal'                                             # cuisses
Box @(0, 1, 2) @(16, 6, 13) 'plate'                                                    # hanches
Box @(3, 6, 4) @(13, 9, 11) 'metal'                                                    # taille
Box @(-1, 9, 1) @(17, 24, 14) 'plate'                                                  # torse
Box @(5, 13, 13.5) @(11, 19, 14.6) 'metal'                                             # cadre du noyau
Box @(6, 14, 14.4) @(10, 18, 15.2) 'core'                                              # noyau vert
Box @(1, 20, 13.6) @(15, 23, 14.4) 'metal'                                             # grilles de poitrine
Pair @(1, 10, 13.6) @(4, 18, 14.6) 'energy'                                            # flancs lumineux
Pair @(-7, 18, 2) @(0, 26, 13) 'plate'                                                 # épaulières
Box @(17, 8, 4) @(22, 18, 10) 'metal'                                                   # bras gauche (côté +X) : haut
Box @(16, -2, 3) @(23, 8, 11) 'plate'                                                   # avant-bras
Box @(22.8, -1, 5.5) @(23.4, 7, 8.5) 'energy'                                          # ligne d'énergie
Box @(16, -7, 3.5) @(23, -2, 10.5) 'metal'                                              # poing
Box @(2, 11, -4) @(14, 24, 1) 'metal'                                                  # réacteur dorsal
Pair @(3, 8, -4.5) @(6.5, 11, -1) 'metal'                                              # tuyères
Pair @(3.6, 7.4, -4) @(5.9, 8, -1.5) 'energy'                                          # flamme des tuyères
Box @(5, 24, 5) @(11, 26, 10) 'metal'                                                  # cou
Box @(3, 26, 3) @(13, 32, 13) 'plate'                                                  # tête
Box @(3.5, 27.4, 12.6) @(12.5, 30, 13.6) 'visor'                                       # visière d'une pièce
Pair @(1, 27, 4) @(3, 32, 10) 'plate' @{ o = @(3, 27, 7); z = 22 }                     # ailerons
Model 'mecha_body' @{ plate = 'mecha_plate'; metal = 'mecha_metal'; core = 'mecha_core'; energy = 'mecha_energy'; visor = 'mecha_visor' }

# Bras droit du mecha (épaule à l'origine, il pend vers -Y ; la perceuse se fixe au poignet, y = -16).
Box @(5, -2, 5) @(11, 9, 11) 'metal'
Pair @(4.6, -1, 7) @(5.1, 8, 9) 'energy'                                               # lignes d'énergie
Box @(4.5, -12, 4.5) @(11.5, -2, 11.5) 'plate'
Box @(5, -16, 5) @(11, -12, 11) 'metal'                                                # poignet
Model 'mecha_arm' @{ plate = 'mecha_plate'; metal = 'mecha_metal'; energy = 'mecha_energy' }

# Perceuse (axe +Y, base à y = -16, pointe à y = 32) : mandrin, 12 étages tournés de 15° (spirale), pointe.
Box @(0.5, -16, 0.5) @(15.5, -12, 15.5) 'metal'                                        # mandrin
Box @(0.2, -13.4, 0.2) @(15.8, -12.6, 15.8) 'energy'                                   # bague d'énergie
for ($k = 0; $k -lt 12; $k++) {
	$y0 = -12 + $k * 3.55; $hw = 7.4 * (1 - $k / 12.6)
	Box @((8 - $hw), $y0, (8 - $hw)) @((8 + $hw), ($y0 + 4), (8 + $hw)) 'drill' @{ o = @(8, $y0, 8); y = ($k * 15) }
}
Box @(7.3, 29, 7.3) @(8.7, 32, 8.7) 'drill' @{ o = @(8, 29, 8); y = 45 }               # pointe
Model 'mecha_drill' @{ drill = 'mecha_drill'; metal = 'mecha_metal'; energy = 'mecha_energy' }

Write-Output 'vague 8 : modèles écrits'
