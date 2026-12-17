# Plan : mod de sorts pour Minecraft Java 26.4

Légende des étapes :
- 🤖 = je m'en occupe seul.
- 🤝 = je le fais, mais j'ai besoin de toi tout de suite (une action, un test ou une validation).
- 🧑 = c'est toi qui dois le faire.

## Phase 0 : Préparation
1. ✅ **Loader choisi : Fabric** (vérifié le 16/12/2026). Fabric prend en charge Minecraft 26.4 en version stable.
   - Fabric Loader : 0.20.1.
   - Fabric API : 0.169.4+26.4.
   - Pas de mappings Yarn pour la 26.4, donc on code avec les noms officiels de Mojang.
   - Version de Loom : à confirmer à la création du projet.
   - État du PC : Java 8 seulement, pas de Git, pas d'IntelliJ. winget est disponible pour les installations.
2. ✅ **Outils installés** (16/12/2026) :
   - Java : Temurin JDK 25.0.5.1 (`JAVA_HOME` configuré).
   - Git : 2.56.1.
   - Éditeur : **VS Code** 1.115, avec l'Extension Pack for Java (Red Hat Java, débogueur, Gradle).
   - IntelliJ a été installé puis désinstallé : tu préfères VS Code.
3. 🤝 **Créer le dossier du projet** : je génère le projet (Gradle, mappings, mod id). Tu choisis où le ranger sur ton PC.
4. 🤖 **Premier build** : je lance Gradle pour compiler un mod vide et je corrige les erreurs.
5. 🧑 **Premier lancement du jeu** avec le mod vide (`runClient`). Je peux lancer la commande, mais c'est toi qui dois regarder le jeu, te connecter avec ton compte et me dire ce que tu vois.

## Phase 1 : Le cœur du système de magie
6. 🤖 **Conception** : document de design (liste de nos sorts, avec nos propres noms, la mana, les cooldowns, la progression).
7. 🤖 **Système de mana** : données attachées au joueur, régénération et synchronisation serveur ↔ client.
8. 🤖 **Objet bâton / baguette** pour lancer les sorts.
9. 🤖 **Système de lancement** : appui bref, maintien pour charger, relâchement pour lancer, comme dans Small Magic. Avec les touches configurables et les paquets réseau.
10. 🤖 **HUD** : barre de mana, sort sélectionné, jauge de charge.
11. 🤝 **Premier test en jeu** : tu joues et tu me dis ce qui marche ou pas. Je corrige.

## Phase 2 : Les sorts (par vagues)
12. 🤖 **Vague 1 – élémentaires** (inspirés de Fire, Frost, Wind, Growth) : projectile, gel de l'eau, poussée, repousse de l'herbe.
13. 🤖 **Vague 2 – zone et gravité** (inspirés d'Explosion, Singularity, Tornado, Blue) : cratères, aspiration d'entités et de blocs.
14. 🤖 **Vague 3 – avancés** (inspirés de Time, Cleave, Shrine, Gaze, Zenith, Nadir) : figer les entités, découpe, domaines, mobilité.
15. 🤝 **Tests d'équilibrage** après chaque vague : tu joues, tu me donnes ton ressenti (trop fort, pas assez, ça lag…).

## Phase 3 : Visuel et son
16. 🤖 **Particules et effets** faits en code (traînées, anneaux, dômes).
17. 🤖 **Textures simples** : je peux générer des textures pixel art de base (16×16) par script.
18. 🧑 **Textures et sons de qualité** : il faut les dessiner ou les enregistrer toi-même (Blockbench, Aseprite, Audacity), ou utiliser des ressources libres de droits. Je m'occupe ensuite de les intégrer.
19. 🤖 **Traductions** (fr_ca / fr_fr / en_us) et livre ou guide des sorts en jeu.

## Phase 4 : Finition et publication
20. 🤖 **Fichiers de configuration**, recettes, progression (advancements).
21. 🤝 **Test multijoueur** sur un serveur local. Je prépare le serveur ; il faut un deuxième compte ou un ami pour tester.
22. 🤖 **Compilation du .jar final** et rédaction du README / de la page du mod.
23. 🧑 **Publication sur Modrinth / CurseForge** : création du compte, envoi du fichier et acceptation des conditions. C'est à toi de le faire.

---

## Ce que je peux faire seul 🤖
- Écrire tout le code Java (sorts, mana, réseau, HUD, entités, particules).
- Créer et configurer le projet Gradle, compiler et corriger les erreurs de build.
- Écrire les fichiers JSON (modèles, recettes, langues, tags, advancements).
- Générer des textures simples par script.
- Rédiger les documents : design, README, guide des sorts.
- Faire des recherches dans la documentation (Fabric, NeoForge, changements de la 26.4).

## Ce que je ne peux pas faire ❌
- **Voir le jeu ou y jouer** : je ne peux pas juger du rendu visuel, de la sensation des contrôles ni du lag. Ton retour est indispensable.
- **Me connecter avec ton compte Microsoft/Minecraft** ou entrer tes mots de passe.
- **Créer des comptes ou publier à ta place** (Modrinth, CurseForge, GitHub).
- **Produire de l'art ou des sons de haute qualité** : seulement des textures simples.
- **Copier les noms, visuels ou sons de Small Magic** : on s'inspire des mécaniques, sans reproduction.

## Ce que je peux faire avec ton aide immédiate 🤝
- **Installer les logiciels** : je lance les commandes, tu acceptes les fenêtres Windows (UAC).
- **Lancer le jeu** (`runClient`) : je démarre le jeu, tu testes et tu me décris ce que tu vois. Une capture d'écran m'aide beaucoup.
- **Déboguer un crash** : tu reproduis le problème, je lis les logs et je corrige.
- **Choisir le loader, les noms et l'équilibrage** : je propose, tu décides.
- **Tester en multijoueur** : je monte le serveur, tu te connectes.
