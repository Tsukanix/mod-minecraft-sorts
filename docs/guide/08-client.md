# 08 Client

[← Guide](README.md) · précédent : [07 Raids](07-raids.md) · suivant : [09 Colisée et cartes](09-colisee-et-cartes.md)

Tout ce dossier (`src/client`) ne fait que **montrer** et **lire les touches**. Il ne décide de rien.

## Vue d'ensemble

```mermaid
flowchart TB
    net(["Paquets et données synchronisées"])
    net --> hud["ManaHud : barre de mana"]
    net --> chud["CombatHud : compteur, réactions, coups reçus"]
    net --> pvp["PvpClient, écrans de menu et de choix"]
    net --> scr["ScreenFxClient : secousse, éclat, voile"]
    net --> dang["DangerRenderer : zones au sol"]
    net --> blast["BlastRenderer : champignon du Soleil volé"]
    net --> scope["Scope et SunbeamRenderer : lunette, rayon"]
    net --> part["ArcanumParticle : toutes les particules"]
    net --> raid["RaidCreatureRenderer : boss et créatures"]
    net --> summ["SummonRenderer : invocations"]
    keys(["Touches"]) --> inp["StaffInput, CombatInput, ArchmageInput"]
    inp --> srv(["Serveur"])
```

## Un effet d'écran

Le joueur peut les réduire ou les couper : ces effets gênent certaines personnes.

```mermaid
flowchart LR
    a["ScreenFx (serveur)"] --> b["ScreenFxPayload"]
    b --> c{"screenEffects activé ?"}
    c -->|"non"| z(["Ignoré"])
    c -->|"oui"| d["ScreenFxClient garde la force et la durée"]
    d --> e["CameraMixin : secousse"]
    d --> f["Affichage : éclat, bords assombris, lignes de vitesse, voile"]
```

## Une particule d'Arcanum

```mermaid
flowchart TD
    a(["Paquet reçu"]) --> b["Type, couleur, échelle"]
    b --> c{"Type émetteur ? (tornade, dragon, hélice, bulle...)"}
    c -->|"oui"| d["Crée plusieurs petites particules"]
    d --> e["Chacune suit les réglages de son type"]
    c -->|"non"| e
    e --> f["À chaque tick : mouvement, taille, transparence"]
    f --> g(["Disparaît en fondu"])
```

Un type émetteur évite d'envoyer des centaines de positions : le serveur envoie « une tornade ici » et le client en dessine les morceaux.

## Une créature de raid à l'écran

```mermaid
flowchart LR
    a["tools/raid/modeles.py"] -->|"fabrique"| b["Modèle JSON et texture"]
    b --> c["RaidModel : les pièces"]
    d["RaidPose envoyée par le cerveau"] --> e["RaidAnimator : angles de chaque pièce"]
    c --> f["RaidCreatureRenderer"]
    e --> f
    f --> g(["Image"])
```

Les invocations suivent le même chemin avec `tools/invocations/modeles.py`, [`SummonModel`](../../src/client/java/com/tsukanix/arcanum/client/summon/SummonModel.java), [`SummonAnimator`](../../src/client/java/com/tsukanix/arcanum/client/summon/SummonAnimator.java) et [`SummonRenderer`](../../src/client/java/com/tsukanix/arcanum/client/summon/SummonRenderer.java).

## L'arrêt sur image des coups

[`HitStop`](../../src/client/java/com/tsukanix/arcanum/client/combat/HitStop.java) fige la cible de 40 à 140 ms **à l'écran seulement**. Le serveur continue : la position réelle ne change pas.

## Le nuage du Soleil volé

La chaîne complète est dans [06](06-effets-et-monde.md#le-soleil-volé-du-serveur-au-client). La fumée est calculée dans un fil à part (`arcanum-smoke`) : si le calcul est en retard, l'image d'avant est gardée au lieu de ralentir le jeu.
