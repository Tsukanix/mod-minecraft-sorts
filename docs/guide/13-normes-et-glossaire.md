# 13 Normes et glossaire

[← Guide](README.md) · précédent : [12 Tests et outils](12-tests-et-outils.md)

## Les règles d'écriture

| Sujet | Règle |
|---|---|
| Langue | commentaires, Javadoc, documents et commits en **français** ; noms du code en **anglais** |
| Mise en forme | tabulations, UTF-8, une ligne vide à la fin : appliquée par `.editorconfig` |
| Noms | `PascalCase` pour les classes, `camelCase` pour les méthodes, `MAJUSCULES` pour les constantes, `snake_case` pour les identifiants du jeu |
| Imports | une classe s'importe en haut ; pas de nom complet au milieu du code |
| Nombres | une constante nommée, avec son unité (« ticks », « blocs ») |
| Classe | une phrase de Javadoc qui dit à quoi elle sert, et `final` si rien n'en hérite |
| Méthode publique | une phrase de Javadoc : ce qu'elle fait, ses unités, ce qu'elle rend dans un cas particulier |
| Commentaire | il dit **pourquoi**. Le code dit déjà quoi |
| `null` | `@Nullable` sur tout ce qui peut l'être, et on le teste |
| Paquet | un `package-info.java` |

## Les règles du jeu

1. Le serveur décide, le client affiche.
2. Tout sort passe par `canAffect`, `ctx.damage` et `ctx.edits()`.
3. Aucun travail sans limite par tick.
4. Tout ce qui est pris est rendu : blocs, vitesse, créatures, affaires d'un joueur.
5. Une attaque de boss est toujours annoncée.
6. Un chiffre, un nom ou un mode de sort ne change qu'à la demande de Tsukanix, avec une ligne au journal.
7. Les fichiers partagés entre équipes suivent [`COORDINATION.md`](../../COORDINATION.md).

## Glossaire

| Mot | Sens |
|---|---|
| **Tick** | un pas du serveur, 1/20 de seconde |
| **Tronçon** (*chunk*) | colonne de 16 × 16 blocs |
| **Attachement** | donnée du mod accrochée à un joueur, un monde ou un tronçon |
| **Composant** | donnée accrochée à un objet (lancements d'un bâton) |
| **Paquet**, *payload* | message entre client et serveur ; à ne pas confondre avec un paquet Java |
| **Mixin** | modification d'une classe de Minecraft |
| **Codec** | façon d'écrire et de relire une donnée |
| **Contexte** | un lancement en cours (`SpellContext`) |
| **Arrière-plan** | sort qui continue pendant qu'on en lance un autre |
| **Marque** | trace d'un élément sur une cible, qu'un autre élément consomme |
| **Suite** (*combo*) | coups de sorts différents enchaînés |
| **Ouverture** | instant où le lanceur d'un ultime prend plus de dégâts |
| **Plan** | fonction qui décrit une carte |
| **Cerveau** (*brain*) | comportement d'une créature de raid |
| **Test fumée** | test qui vérifie seulement que le sort se lance et se termine sans erreur |

## Points relevés pendant la relecture

Rien ici n'a été changé : ce sont des comportements, ou des fichiers réservés. À décider par l'équipe.

| Où | Constat |
|---|---|
| [`ArcanumConfig`](../../src/main/java/com/tsukanix/arcanum/ArcanumConfig.java) | `NaN` ou `Infinity` est accepté comme nombre ; un fichier au texte mal formé (`\u` incorrect) lève une exception qui n'est pas attrapée |
| [`BulkEdits`](../../src/main/java/com/tsukanix/arcanum/spell/BulkEdits.java) | un travail qui en ajoute un autre pendant son propre tick pourrait lever une erreur de liste modifiée |
| [`ArenaMatch`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaMatch.java) | une carte sans point d'apparition ferait échouer l'entrée (aucune carte de combat n'est dans ce cas) |
| [`ArenaDamage`](../../src/main/java/com/tsukanix/arcanum/arena/ArenaDamage.java) | des sorts de tier 3 sont rangés sous le commentaire « Tier 2 » (les chiffres ne sont pas en cause) |
| [`LivingEntityMixin`](../../src/main/java/com/tsukanix/arcanum/mixin/LivingEntityMixin.java) | un commentaire annonce 60 % absorbés par le Rempart de mana ; le code en absorbe 80 % |
| [`ArcanumCommands`](../../src/main/java/com/tsukanix/arcanum/ArcanumCommands.java), [`SpellContext`](../../src/main/java/com/tsukanix/arcanum/spell/SpellContext.java), `arena/` | noms complets de classes au lieu d'imports, Javadoc à compléter : fichiers réservés à l'équipe J |
| [`SpellColors`](../../src/main/java/com/tsukanix/arcanum/particle/SpellColors.java), bâtons | il reste une couleur et un objet `cataclysm`, d'un sort retiré |
| Quatre sorts à rafale | question déjà ouverte sur `setInvulnerableTime` : voir [`GRAND-CHANTIER.md`](../GRAND-CHANTIER.md) |
