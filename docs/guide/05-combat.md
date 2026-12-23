# 05 Combat

[← Guide](README.md) · précédent : [04 Réseau et entrées](04-reseau-et-entrees.md) · suivant : [06 Effets et monde](06-effets-et-monde.md)

Les règles et leurs chiffres sont dans [`COMBAT.md`](../COMBAT.md). Cette page montre **dans quel ordre le code les applique**.

## Vue d'ensemble

```mermaid
flowchart LR
    a["ctx.damage"] --> b["Protections de la cible"]
    b --> c["Combat.strike : réaction, suite, ouverture"]
    c --> d["hurtServer de Minecraft"]
    d --> e["Defense : parade, garde, esquive"]
    e --> f["Armures et boucliers magiques"]
    f --> g["Vie perdue"]
    g --> h["Marque, interruption, impact à l'écran"]
```

## 1. Le sort frappe : `SpellContext.damage`

```mermaid
flowchart TD
    a(["ctx.damage(cible, base)"]) --> b{"La Paume-miroir attrape le coup ?"}
    b -->|"oui"| no(["Rien pour la cible"])
    b -->|"non"| c{"Un soldat de la Cohorte s'interpose ?"}
    c -->|"oui"| no
    c -->|"non"| d{"Cloche du serment ou Essaim de cuivre ?"}
    d -->|"oui"| no
    d -->|"non"| e["Combat.strike calcule le multiplicateur"]
    e --> f{"Combat décidé par le Colisée ?"}
    f -->|"oui"| g["Colosseum.strike : pourcentage de vie et plafond"]
    f -->|"non"| h["hurtServer : base x multiplicateur x damageMultiplier"]
```

## 2. Le coup est pesé : `Combat.strike`

```mermaid
flowchart TD
    a(["strike(ctx, cible, coup)"]) --> b["Règles du lieu : monde, PVP ou raid"]
    b --> c["Réaction entre la marque et l'élément ?"]
    c --> d["Multiplicateur de la suite de coups"]
    d --> e["Échelle = suite x (1 + réaction) x (1 + ouverture) x relique"]
    e --> f["Le coup est porté"]
    f --> g{"A-t-il blessé ?"}
    g -->|"non"| h(["Faux : rien d'autre ne se passe"])
    g -->|"oui"| i["Suite de coups mise à jour"]
    i --> j["Effet de la réaction"]
    j --> k["Nouvelle marque, si le sort en pose"]
    k --> l["Secousse accumulée, double pour Éclat"]
    l --> m{"Assez pour couper le sort de la cible ?"}
    m -->|"oui"| n["Sort interrompu"]
    m -->|"non"| o["Impact, son, compteur"]
    n --> o
    o --> p(["Vrai"])
```

## 3. La cible se défend : `Defense.incoming`

```mermaid
flowchart TD
    a(["Coup reçu"]) --> b{"Un état de combat, et un coup concerné ?"}
    b -->|"non"| full(["Tout passe"])
    b -->|"oui"| c{"Fenêtre d'esquive ?"}
    c -->|"oui"| zero(["Zéro"])
    c -->|"non"| d{"Fenêtre de parade, ou même attaque déjà parée ?"}
    d -->|"oui"| e{"Tier 4 ?"}
    e -->|"non"| zero2(["Zéro, une part renvoyée"])
    e -->|"oui"| part(["40 à 50 % passent"])
    d -->|"non"| f{"En garde, coup de face ?"}
    f -->|"non"| full
    f -->|"oui"| g["Dégâts réduits, jauge de garde entamée"]
    g --> h{"Jauge vide ?"}
    h -->|"oui"| i(["Garde brisée : sans défense 3 à 4 s"])
    h -->|"non"| j(["La garde tient"])
```

## 4. Dans Minecraft : [`LivingEntityMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/LivingEntityMixin.java)

Tous les dégâts du jeu passent par `hurtServer`, pas seulement ceux des sorts. L'ordre est important : la défense du joueur d'abord, les boucliers ensuite.

```mermaid
flowchart TD
    a(["hurtServer"]) --> b["Defense.incoming"]
    b --> c["Pas lunaire de l'attaquant"]
    c --> d["Cloche du serment"]
    d --> e["Parure d'orage"]
    e --> f["Rune de l'armure de mage"]
    f --> g["Rempart de mana"]
    g --> h{"Coup annulé ? (défense, cloche, chute protégée, relique, Égide)"}
    h -->|"oui"| i(["Aucun dégât"])
    h -->|"non"| j["Minecraft applique le reste"]
    j --> k["Fil de vie : dégâts partagés avec l'allié"]
```

## Les réactions

```mermaid
flowchart LR
    fire(["Feu"]) --> burning["Brûlure"]
    burning -->|"vent"| blaze["Brasier"]
    frost(["Givre"]) --> chilled["Gelé"]
    chilled -->|"force ou acier"| shatter["Éclat"]
    water(["Eau, pluie"]) --> wet["Mouillé"]
    wet -->|"foudre"| overload["Surcharge"]
    wet -->|"givre"| ice["Pris dans la glace"]
    star(["Astre"]) --> marked["Marqué"]
    marked -->|"acier"| exec["Exécution"]
```

Pour ajouter une réaction : une ligne dans [`Reaction`](../../src/main/java/com/tsukanix/arcanum/combat/Reaction.java) (marque consommée, couleur, et le cas dans `of`), son effet dans [`Combat`](../../src/main/java/com/tsukanix/arcanum/combat/Combat.java), son nom dans les trois fichiers de langue, et un test dans `CombatGameTests`.

## Tenir une cible : [`Control`](../../src/main/java/com/tsukanix/arcanum/combat/Control.java)

```mermaid
flowchart TD
    a(["Control.hold(cible, source), à chaque tick"]) --> b{"Monstre ordinaire ?"}
    b -->|"oui"| ok(["Tenu, sans limite"])
    b -->|"non, joueur ou boss"| c{"Protégé, ou tenu par un autre sort ?"}
    c -->|"oui"| no(["Faux : laisser la cible"])
    c -->|"non"| ok2(["Tenu ; protégé 3 à 4 s ensuite"])
```

## Annoncer une attaque : [`Danger`](../../src/main/java/com/tsukanix/arcanum/combat/Danger.java)

`Danger.disc` et `Danger.lane` dessinent une zone au sol qui se remplit. Elle est rouge pour ceux qu'elle menace et bleue pour les autres. Elle **n'inflige rien** : c'est à l'attaque de frapper la même forme à la fin.
