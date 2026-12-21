# Optimisation du Royaume médiéval (21 décembre 2026, demande de Tsukanix) : de gros îlots de maisons et beaucoup moins
# de villageois. À lancer UNE fois juste après tools/medieval/generer_cite.py (qui réécrit les gabarits d'origine).
# Usage : powershell -File tools/medieval/optimiser_cite.ps1
$ErrorActionPreference = 'Stop'
$java = Join-Path $env:JAVA_HOME 'bin\java.exe'
$tool = Join-Path $PSScriptRoot 'NbtTool.java'
$s = Join-Path (Split-Path (Split-Path $PSScriptRoot)) 'src\main\resources\resourcepacks\medieval_realm\data\arcanum\structure\medieval'
function T { & $java $tool @args; if ($LASTEXITCODE -ne 0) { throw "NbtTool $args" } }
$h = Join-Path $s 'houses'
# 1) Îlots : maisons accolées (façade commune), une seule entrée au milieu, au plus un villageois.
T compose "$h\ilot_rangee.nbt" "$h\maison_etroite_a.nbt" "$h\maison_a.nbt" "$h\maison_etroite_b.nbt"
T compose "$h\ilot_bourgeois.nbt" "$h\maison_b.nbt" "$h\echoppe_pain.nbt" "$h\maison_c.nbt"
T compose "$h\ilot_marchand.nbt" "$h\forge.nbt" "$h\librairie.nbt" "$h\armurerie.nbt"
T compose "$h\ilot_artisans.nbt" "$h\tanneur.nbt" "$h\macon.nbt" "$h\fleches.nbt" "$h\pecheur.nbt"
T compose "$h\ilot_grand_hotel.nbt" "$h\grande_maison.nbt" "$h\taverne.nbt" "$h\grande_maison.nbt"
T compose "$h\ilot_savants.nbt" "$h\apothicaire.nbt" "$h\cartographe.nbt" "$h\armes.nbt" "$h\fermier.nbt"
# Un seul villageois par îlot (la maison du milieu peut en avoir deux).
Get-ChildItem $h -Filter ilot_*.nbt | ForEach-Object { T thin $_.FullName '/villagers' -1 }
# 2) Villageois : aucun dans les maisons seules ni les rues, sauf grandes maisons et tavernes (1 sur 2).
Get-ChildItem $h -Filter *.nbt | Where-Object { $_.Name -notlike 'ilot_*' } | ForEach-Object {
	$keep = if ($_.BaseName -in 'grande_maison', 'taverne') { 2 } else { 0 }
	T thin $_.FullName '/villagers' $keep
}
Get-ChildItem (Join-Path $s 'streets') -Filter *.nbt | ForEach-Object { T thin $_.FullName '/villagers' 0; T thin $_.FullName '/cats' 0 }
# Places : un villageois sur 4, un chat sur 2, un golem par place ; plus de golem aux portes.
Get-ChildItem (Join-Path $s 'centers') -Filter *.nbt | ForEach-Object {
	T thin $_.FullName '/villagers' 4; T thin $_.FullName '/cats' 2; T thin $_.FullName '/iron_golem' 2
}
Get-ChildItem (Join-Path $s 'terminators') -Filter *.nbt | ForEach-Object { T thin $_.FullName '/iron_golem' 0 }