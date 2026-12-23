# Les 60 sorts

[← Guide](../README.md)

Un logigramme par sort. Chaque fiche donne le fichier Java, le mode, les chiffres du code et le déroulement.

- [Tier 1, de base](tier-1.md) : 16 sorts
- [Tier 2, avancé](tier-2.md) : 12 sorts
- [Tier 3, majeur](tier-3.md) : 18 sorts
- [Tier 4, ultime](tier-4.md) : 14 sorts

## Comment lire ces logigrammes

- Ils montrent **ce que le sort ajoute** au moteur. L'appui, la mana, l'annulation et le nettoyage sont les mêmes pour tous : [03 Moteur de sorts](../03-moteur-de-sorts.md).
- Le premier rond est l'appui ; le dernier est la fin, où le moteur ferme les effets.
- `onPress`, `onTick`, `onRelease`, `onSecondary` (clic gauche), `onUse` (clic droit pendant un sort) et `onAbility` (touche **Q**) sont les méthodes du fichier Java.
- « Tick » vaut 1/20 de seconde. 20 ticks font une seconde.
- Les dégâts sont ceux de base, avant `damageMultiplier` (2,5). Le Colisée a ses propres chiffres ([09](../09-colisee-et-cartes.md#les-dégâts-au-colisée)).
- Pour l'intention, les parades et l'équilibrage : [`FICHES-SORTS.md`](../../FICHES-SORTS.md) et [`PROMPT-SORTS.md`](../../PROMPT-SORTS.md).

## Index

| Tier | Sort | Identifiant | Mode | Continue en combo |
|---|---|---|---|---|
| 1 | [Braise](tier-1.md#ember) | `ember` | `CHARGE` | oui |
| 1 | [Frimas](tier-1.md#rime) | `rime` | `CHANNEL` | oui |
| 1 | [Bourrasque](tier-1.md#gust) | `gust` | `CHARGE` | oui |
| 1 | [Floraison](tier-1.md#bloom) | `bloom` | `CHANNEL` | oui |
| 1 | [Tir écarlate](tier-1.md#scarlet-shot) | `scarlet_shot` | `TAP` | oui |
| 1 | [Apogée](tier-1.md#apogee) | `apogee` | `CHARGE` | oui |
| 1 | [Piqué](tier-1.md#plunge) | `plunge` | `CHARGE` | oui |
| 1 | [Rempart de mana](tier-1.md#mana-bulwark) | `mana_bulwark` | `CHANNEL` | oui |
| 1 | [Grappin runique](tier-1.md#runic-grapple) | `runic_grapple` | `CHANNEL` | oui |
| 1 | [Éventail d'acier](tier-1.md#steel-fan) | `steel_fan` | `TAP` | oui |
| 1 | [Fouet d'eau](tier-1.md#water-lash) | `water_lash` | `TAP` | oui |
| 1 | [Croissant de vent](tier-1.md#wind-crescent) | `wind_crescent` | `CHARGE` | oui |
| 1 | [Rune-piège](tier-1.md#snare-rune) | `snare_rune` | `TAP` | oui |
| 1 | [Rémanence](tier-1.md#afterimage) | `afterimage` | `TAP` | oui |
| 1 | [Paume-miroir](tier-1.md#mirror-palm) | `mirror_palm` | `TAP` | oui |
| 1 | [Fil de vie](tier-1.md#life-thread) | `life_thread` | `CHANNEL` | oui |
| 2 | [Chute d'étoile](tier-2.md#starfall) | `starfall` | `PRIMED` | non |
| 2 | [Lance-tonnerre](tier-2.md#thunder-lance) | `thunder_lance` | `CHARGE` | non |
| 2 | [Veilleurs](tier-2.md#watchers) | `watchers` | `CHANNEL` | oui |
| 2 | [Amas](tier-2.md#amass) | `amass` | `CHARGE` | non |
| 2 | [Orbe abyssal](tier-2.md#abyss-orb) | `abyss_orb` | `STEER` | non |
| 2 | [Égide](tier-2.md#ward) | `ward` | `TAP` | non |
| 2 | [Mur levé](tier-2.md#raised-rampart) | `raised_rampart` | `SEQUENCE` | oui |
| 2 | [Mines de givre](tier-2.md#frost-mines) | `frost_mines` | `CHARGE` | non |
| 2 | [Moulin à runes](tier-2.md#rune-mill) | `rune_mill` | `CHANNEL` | non |
| 2 | [Doubles d'encre](tier-2.md#ink-doubles) | `ink_doubles` | `SEQUENCE` | oui |
| 2 | [Pluie claire](tier-2.md#clear-rain) | `clear_rain` | `PRIMED` | oui |
| 2 | [Deux-Portes](tier-2.md#twin-gates) | `twin_gates` | `SEQUENCE` | oui |
| 3 | [Dôme des lames](tier-3.md#blade-dome) | `blade_dome` | `SEQUENCE` | non |
| 3 | [Faille](tier-3.md#rift) | `rift` | `SEQUENCE` | oui |
| 3 | [Stase](tier-3.md#stasis) | `stasis` | `SEQUENCE` | non |
| 3 | [Cyclone](tier-3.md#cyclone) | `cyclone` | `STEER` | non |
| 3 | [Gueule du vide](tier-3.md#void-maw) | `void_maw` | `CHANNEL` | non |
| 3 | [La piss à Mick](tier-3.md#golden-stream) | `golden_stream` | `CHARGE` | oui |
| 3 | [Dragon-Tonnerre](tier-3.md#thunder-dragon) | `thunder_dragon` | `TAP` | non |
| 3 | [Sceaux stellaires](tier-3.md#star-sigils) | `star_sigils` | `CHARGE` | non |
| 3 | [Perce-soleil](tier-3.md#sunpiercer) | `sunpiercer` | `SEQUENCE` | non |
| 3 | [Mascaret](tier-3.md#tidal-bore) | `tidal_bore` | `CHARGE` | non |
| 3 | [Chaînes du silence](tier-3.md#silence-chains) | `silence_chains` | `PRIMED` | oui |
| 3 | [Obus-faucon](tier-3.md#falcon-shell) | `falcon_shell` | `STEER` | non |
| 3 | [Essaim de cuivre](tier-3.md#copper-swarm) | `copper_swarm` | `SEQUENCE` | oui |
| 3 | [Heure lente](tier-3.md#slow-hour) | `slow_hour` | `PRIMED` | oui |
| 3 | [Parure d'orage](tier-3.md#storm-regalia) | `storm_regalia` | `SEQUENCE` | oui |
| 3 | [Route des vents](tier-3.md#wind-road) | `wind_road` | `STEER` | oui |
| 3 | [Cloche du serment](tier-3.md#oath-bell) | `oath_bell` | `PRIMED` | oui |
| 3 | [Bosquet-cœur](tier-3.md#heartwood-grove) | `heartwood_grove` | `PRIMED` | oui |
| 4 | [Singularité](tier-4.md#singularity) | `singularity` | `CHANNEL` | non |
| 4 | [Soleil volé](tier-4.md#stolen-sun) | `stolen_sun` | `CHARGE` | oui |
| 4 | [Lune volée](tier-4.md#stolen-moon) | `stolen_moon` | `CHARGE` | oui |
| 4 | [Annihilation](tier-4.md#annihilation) | `annihilation` | `CHARGE` | non |
| 4 | [Colosse spectral](tier-4.md#spectral-colossus) | `spectral_colossus` | `TAP` | non |
| 4 | [Foreuse titan](tier-4.md#titan-drill) | `titan_drill` | `TAP` | non |
| 4 | [But cosmique](tier-4.md#cosmic-goal) | `cosmic_goal` | `CHARGE` | oui |
| 4 | [Orgue des tempêtes](tier-4.md#tempest-organ) | `tempest_organ` | `SEQUENCE` | non |
| 4 | [Cohorte de pierre](tier-4.md#stone-cohort) | `stone_cohort` | `PRIMED` | oui |
| 4 | [Aube première](tier-4.md#first-dawn) | `first_dawn` | `PRIMED` | non |
| 4 | [Baleine céleste](tier-4.md#sky-whale) | `sky_whale` | `STEER` | non |
| 4 | [Colonne du zénith](tier-4.md#zenith-column) | `zenith_column` | `PRIMED` | non |
| 4 | [Tranche-horizon](tier-4.md#horizon-cut) | `horizon_cut` | `SEQUENCE` | non |
| 4 | [Domaine du verdict](tier-4.md#sealed-court) | `sealed_court` | `PRIMED` | oui |

## Modifier un sort

1. Ouvrir sa fiche, puis le fichier Java indiqué.
2. Les chiffres sont des constantes en haut du fichier. Un nombre de l'info-bulle est aussi dans les trois fichiers de langue.
3. Au Colisée, le chiffre est dans `ArenaDamage.TABLE`.
4. Mettre à jour la fiche, et ajouter une ligne au journal de [`DESIGN-SORTS.md`](../../DESIGN-SORTS.md).
5. Lancer `gradlew build`.
