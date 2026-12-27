# 04 Réseau et entrées

[← Guide](README.md) · précédent : [03 Moteur de sorts](03-moteur-de-sorts.md) · suivant : [05 Combat](05-combat.md)

## De la touche au paquet

[`StaffInput`](../../src/client/java/com/tsukanix/arcanum/client/input/StaffInput.java) regarde les touches à chaque tick du client et n'envoie un paquet **que quand quelque chose change**.

```mermaid
flowchart TD
    a(["Tick du client"]) --> b{"Bâton en main, pas d'écran ouvert ?"}
    b -->|"non"| c{"Le clic droit était tenu ?"}
    c -->|"oui, écran des sorts ouvert"| cs["SWITCH : le sort continue si c'est permis"]
    c -->|"oui, autre raison"| cc["CANCEL"]
    c -->|"non"| z(["Rien"])
    b -->|"oui"| d{"Qu'est-ce qui a changé ?"}
    d -->|"clic droit enfoncé"| e["PRESS"]
    d -->|"clic droit relâché"| f["RELEASE"]
    d -->|"clic gauche pendant un sort"| g["SECONDARY, puis SECONDARY_RELEASE"]
    d -->|"touche Q, si le sort s'en sert"| h["ABILITY"]
    d -->|"accroupi et molette"| i["SelectSpellPayload"]
```

| Touche | Classe client | Paquet |
|---|---|---|
| clic droit, clic gauche, **Q** | [`StaffInput`](../../src/client/java/com/tsukanix/arcanum/client/input/StaffInput.java) | [`CastInputPayload`](../../src/main/java/com/tsukanix/arcanum/network/CastInputPayload.java) |
| accroupi + molette, **R** | [`StaffInput`](../../src/client/java/com/tsukanix/arcanum/client/input/StaffInput.java), [`SpellSelectScreen`](../../src/client/java/com/tsukanix/arcanum/client/screen/SpellSelectScreen.java) | [`SelectSpellPayload`](../../src/main/java/com/tsukanix/arcanum/network/SelectSpellPayload.java) |
| **V**, **C** | [`CombatInput`](../../src/client/java/com/tsukanix/arcanum/client/combat/CombatInput.java) | [`CombatInputPayload`](../../src/main/java/com/tsukanix/arcanum/combat/CombatInputPayload.java) |
| **N** | [`PvpClient`](../../src/client/java/com/tsukanix/arcanum/client/pvp/PvpClient.java), [`ArcanumMenuScreen`](../../src/client/java/com/tsukanix/arcanum/client/pvp/ArcanumMenuScreen.java) | [`MenuActionPayload`](../../src/main/java/com/tsukanix/arcanum/arena/MenuActionPayload.java) |
| **X**, **K**, **M**, **J** | [page 14](14-armes-metiers-et-carte.md) | `ArmsInputPayload`, `SkillPayload`, `MapActionPayload` |
| double appui avec l'armure d'archimage | [`ArchmageInput`](../../src/client/java/com/tsukanix/arcanum/client/input/ArchmageInput.java) | [`ArmorMovePayload`](../../src/main/java/com/tsukanix/arcanum/gear/ArmorMovePayload.java) |

> Dans `CastInputPayload.Action`, une nouvelle action s'ajoute **à la fin** : le numéro de la ligne est ce qui voyage sur le réseau.

## Un appui reçu par le serveur

Source : [`ArcanumNetwork`](../../src/main/java/com/tsukanix/arcanum/network/ArcanumNetwork.java). Le serveur ne croit jamais le client : il revérifie le bâton, les lancements et la recharge.

```mermaid
flowchart TD
    a(["PRESS reçu"]) --> b{"Sort actif qui ne se laisse pas remplacer ?"}
    b -->|"oui"| b2["Compte comme un clic pour ce sort (onUse)"]
    b -->|"non"| c{"Un bâton en main ?"}
    c -->|"non"| no(["Ignoré"])
    c -->|"oui"| d{"Bâton PVP pas encore prêt ?"}
    d -->|"oui"| no
    d -->|"non"| e["Sort : celui du bâton, ou le sort choisi"]
    e --> f{"Bâton de sort vide ?"}
    f -->|"oui"| m1(["Message : plus de lancements"])
    f -->|"non"| g{"En recharge ?"}
    g -->|"oui"| m2(["Message : en recharge"])
    g -->|"non"| h{"SpellCaster.press accepte ?"}
    h -->|"non"| no
    h -->|"oui"| i["Un lancement en moins, recharge posée"]
    i --> j(["Rendu plus tard si le sort n'est jamais parti"])
```

Changer de bâton pendant qu'on tient un sort n'envoie rien de spécial : c'est le serveur qui le remarque, à chaque tick ([03](03-moteur-de-sorts.md#chaque-tick--tickone)).

## Les paquets

```mermaid
flowchart LR
    subgraph up["Client vers serveur"]
        u1["CastInput, SelectSpell"]
        u2["CombatInput : garde, esquive"]
        u3["ArmorMove"]
        u4["MenuAction, ChooseSpells, ChooseBlankSpell"]
    end
    srv(("Serveur"))
    subgraph down["Serveur vers client"]
        d1["Cooldown, SpellControls"]
        d2["ScreenFx, Blast, Scope, Sunbeam"]
        d3["CombatHit, CombatState, Danger"]
        d4["Menu, PvpState, OpenSpellChoice, OpenBlankStaff"]
        d5["Tick : particules et entités groupées"]
    end
    u1 --> srv
    u2 --> srv
    u3 --> srv
    u4 --> srv
    srv --> d1
    srv --> d2
    srv --> d3
    srv --> d4
    srv --> d5
```

La mana, les sorts choisis et les effets d'état n'ont pas de paquet à eux : ce sont des *attachements* Fabric ou des données de Minecraft, synchronisés tout seuls.

## La vérification de version

Pendant la connexion, le serveur envoie sa version ([`VersionPayload`](../../src/main/java/com/tsukanix/arcanum/network/VersionPayload.java)). Le client la compare à la sienne et se déconnecte avec un message clair si elles diffèrent : deux versions ne parlent pas le même langage, et planteraient plus tard.

## Le regroupement des particules

Un ultime peut envoyer des milliers de petits paquets par tick. [`TickPayload`](../../src/main/java/com/tsukanix/arcanum/network/TickPayload.java) les retient et les envoie en un seul.

```mermaid
flowchart LR
    a["sendParticles, données d'entités"] --> b{"Ce client sait-il lire le paquet groupé ?"}
    b -->|"non"| c(["Paquet normal"])
    b -->|"oui"| d["Gardé pour ce joueur"]
    d --> e["Fin du tick"]
    e --> f["Un paquet, 3000 particules au plus"]
    f --> g(["Le client les rejoue"])
```
