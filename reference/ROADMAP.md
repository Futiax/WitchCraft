# Roadmap — Witch Atelier (Refonte & Support Create: Aeronautics)

Document de référence regroupant la vision, les règles de magie adaptées à Minecraft, l'inventaire de la base d'inspiration (`inspiration/`), et la feuille de route par jalons.

État au 26 décembre 2026 : version **0.2.25**. Une case cochée veut dire que le code est en place ; ce qui reste à regarder en jeu est listé dans « À vérifier en jeu ».

---

## 1. Vision & Piliers du Mod

* **Cible technique** : Minecraft **26.4.1** / **NeoForge** (**Java 25**, Vulkan par défaut avec fallback OpenGL — zéro appel OpenGL brut), structuré en **2 couches** (`core` Java pur sans dépendance Minecraft + adaptateur `mc` NeoForge fin) et pensé dès le départ pour **Create** et **Create: Aeronautics** en Jalon Final.
* **Philosophie** : une magie **100 % géométrique, littérale et matérielle** (pas de mana, pas d'intention magique cachée), fidèle à *Witch Hat Atelier* mais adaptée nativement à la grille voxel de Minecraft.
* **Les 4 piliers de gameplay** :
  1. **Anneaux ronds ou carrés** : un anneau fermé, de 12 pixels à 8 blocs de large, sur un sol, un mur, un plafond ou une coque de vaisseau.
  2. **Couche parallèle d'encre (« paradimension » dans la surface du bloc)** : on dessine *sur la face* de n'importe quel bloc solide (`32×32` pixels par face) sans remplacer le bloc ni occuper l'air adjacent (contrairement à la craie d'Occultism ou à la Redstone).
  3. **Précision du geste continu** : le *drag* à la souris est évalué en coordonnées flottantes `(u, v)` même si le rendu est sur grille, donnant un vrai score de précision calligraphique (`0–100`).
  4. **Maîtrise progressive** :
     * **Paliers par symbole** : un tracé assez précis passe un palier (`50 % → 75 % → 87,5 % → 93,75 % → 96,875 %`).
     * **Tracé automatique** : chaque bon tracé à la main rend l'auto-tracé plus rapide et plus complet, selon `A · (1 − exp(−n/τ))`, une limite approchée sans jamais être atteinte. Il reste toujours visible, jamais instantané.

---

## 2. Règles du Système de Magie (Spécification Moteur)

### 2.1 Anatomie d'un glyphe
1. **Cadre fermé (anneau rond ou carré)** : interrupteur ON/OFF. Tant qu'il manque un trait/bloc, le sort est inactif. Un **cadre vide fermé** déclenche une décharge/explosion brute.
2. **Sigil (Cœur)** : définit l'élément ou le phénomène.
   * **Tétrade primaire** : Feu, Eau, Terre, Vent.
   * **Éléments / phénomènes additionnels** : Lumière, Son, Temps, *Windowway* (portail), *Billow* (nuage), etc.
   * Le **ratio de taille Sigil / Cadre** contrôle l'intensité de base.
3. **Signes (Modificateurs — 4 familles)** :
   * **Directionnels** *(symétrie bilatérale)* : dictent vecteur/axe, angle, portée/longueur et s'inversent (*Colonne*, *Attraction/Répulsion*, *Ligne de mire*, *Lévitation*...).
   * **Semi-Directionnels** *(inversables)* : l'inversion produit l'effet opposé ; la taille règle l'intensité (*Écrasement ↔ Réassemblage*, *Renforcement*, *Agrandissement*, *Convergence ↔ Dispersion*, *Pluie*...).
   * **Non-Directionnels** *(symétrie radiale)* : identiques quelle que soit la rotation (*Stabilité*, *Plans de niveau*, *Flottement*...).
   * **Fonctionnels / Structurels & Asymétriques** : *Solidification*, *Enveloppement*, *Partition*, *Entrave*, *Répétition*, *Marionnettes dansantes*...

### 2.2 Lois d'assemblage avancées
* **Symétrie bilatérale = Stabilité** (un sceau déséquilibré dévie, un sceau bâclé est plus faible : de 40 à 100 % de sa puissance, pleine à partir de 95 % de précision).
* **Annulation par inversion** : deux sorts identiques dont l'un a ses signes inversés s'annulent.
* **Cadres imbriqués (*Nested Seals*)** : le cadre interne ne s'active que si le cadre externe est aussi fermé (porte logique `ET`).
* **Sceaux reliés (*Linked Spells*)** : des traits d'encre reliant plusieurs petits cadres cumulent leur puissance ou partagent un déclencheur.
* **Bascule mécanique (*Spell Toggling / Split Frame*)** : couper un cadre entre deux pièces mobiles (piston, *gantry*, *bearing* Create) allume/éteint le sort physiquement.
* **Encre d'argent** : tracer consomme de la vraie encre, proportionnellement à la surface. Un sort dure tant que son anneau est entier (l'usure à l'usage a été retirée en 0.2.11).

---

## 3. Ce qui existe dans `inspiration/` (Inventaire de référence)

L'ébauche récupérée dans `inspiration/` (NeoForge 1.21.1) contient déjà des pistes utiles à étudier ou remplacer :
* **Cycle Arbre d'Argent** : `SilverwoodLog`, `SilverwoodLeaves`, `SilverwoodSapling`, branches jeunes/matures, `SilverwoodSeed` (+ effet parasite `SilverwoodParasiteMobEffect`), `SilverwoodKnife`, `SilverwoodFiber`, `SilverwoodTwig`, `EvaporationflaskBlock`, `MagicInkItem`, `CreativeInkItem`.
* **Écriture & Carnet (ébauche)** : `MagicPenItem`, `DrawingDataItem`, `MagicPageItemItem`, `MagicGuideItem`, `CanvasGUIScreen`, `MagicGuideGUIScreen`, paquets réseau pour tourner/arracher une page.
* **Moteur de sorts (ébauche)** : `SpellEngine.java` sur une grille fixe `17×17` avec zone centrale + 4 zones cardinales (sera entièrement remplacé par notre moteur topologique + couche parallèle d'encre).
* **Objets & Portails** : `SylphShoesItem` (bottes volantes), blocs de cadres (`WoodFrameBlock`, `StoneFrameBlock`, symboles cercle/carré/triangle/losange), dimension `SilentCity` et système de portails (`PortalManager`, `PortalScanner`).

---

## 4. Feuille de Route (Jalons de Développement)

### Jalon 0 — Préparation, Références & Prérequis Matériels *(Terminé)*
- [x] Archiver le mod d'inspiration dans `inspiration/`.
- [x] Créer `reference/` avec cette roadmap.
- [x] Récupérer les images des Sigils et Signes du wiki, les vectoriser en SVG et les classer par catégorie dans [`reference/symboles/`](./symboles/INDEX.md) (83 symboles vectorisés + 12 diagrammes).
- [x] Initialiser le nouveau squelette **NeoForge 26.4.1 (Java 25)** propre à la racine du dépôt (`core/` + `mc/`) et réimplémenter proprement les prérequis matériels de `inspiration/` (Arbre d'Argent, graine parasite, couteau/fibres/rameaux, flacon d'évaporation, encrier, encres et pinceau).
- [x] Créer la bibliothèque autonome **`diorama/`** (tutoriels 3D interactifs type Ponder en Vulkan natif 26.4.1) et y enregistrer les 3 premières scènes de tutoriel Witch Atelier (Arbre d'Argent, Flacon d'évaporation, Encrier).

### Jalon 1 — Couche Parallèle d'Encre (« Paradimension ») *(Terminé)*
- [x] `ChunkInkData` attaché au `LevelChunk`, sauvegardé et synchronisé client/serveur.
- [x] Modèle de données par face `(BlockPos, Direction)` : grille `32×32` pixels et précision du tracé (la case « gravé » existe, mais rien ne l'utilise encore, voir Jalon 4).
- [x] Rendu de l'encre sur la face, sans hitbox, sur plusieurs blocs.
- [x] **Pinceau**, sur les touches configurables du jeu :
  - **Action principale** : trace à la volée sans casser le bloc ; consommation d'encre proportionnelle, et gomme.
  - **Action secondaire** : **Mode Focus**, caméra à plat sur la face, joueur accroupi si le dessin est au sol, zoom à la molette.
- [x] L'encre suit son bloc poussé ou tiré par un piston, et disparaît avec lui.

### Jalon 2 — Reconnaissance de Geste & Compilateur de Cadres *(Terminé)*
- [x] Évaluation continue du geste en coordonnées flottantes `(u, v)` → score `0–100`.
- [x] Détecteur multi-blocs : anneaux ronds ou carrés, cadres imbriqués, cadres reliés, cadre vide (décharge).
- [x] Réaction aux changements de blocs (cassage, piston).
- [x] Reconnaissance des sigils et des signes (angle, taille, inversion, équilibre).
- [x] Exécution des sorts : tétrade, lumière et signes de base, puis tous les autres symboles (voir « Magie »).

### Jalon 3 — Codex, Maîtrise & Tracé automatique
- [x] **Codex** : un objet qui réunit les symboles connus et leur maîtrise ; les symboles se découvrent dans les livres des îles.
- [x] **Glisser-déposer avec aperçu** depuis le codex : molette pour zoomer, Ctrl + molette pour tourner, Alt + molette pour la taille, rayon réglable pour l'anneau.
- [x] **Auto-tracé animé**, qui s'arrête si le joueur s'éloigne, range son pinceau ou manque d'encre.
- [x] Commandes de maîtrise complète, de tracé des sorts du wiki et de comparaison (`/atelier`).
- [x] **Pages de sorts complets** (0.2.13) : « Garder ce sceau » recopie dans le Codex le dernier anneau fermé (douze au plus, chapitre VII) ; il se glisse comme un symbole et suit sa propre courbe de maîtrise. L'anneau est tracé en dernier : un dessin inachevé ne part pas.
- [x] **Parchemins pré-dessinés** (0.2.13) : une page se copie (papier et encre) ou s'arrache ; le parchemin se pose sur une face, anneau ouvert en bas, ou se lit pour rejoindre le Codex d'un autre joueur.

### Magie — Contenu et règles (versions 0.2.x)
- [x] **Codex en chapitres** (0.2.0) : divagations, leçons, puis deux pages par symbole avec scènes 3D (`diorama`) ; les pages trouvées sur les îles s'ajoutent au livre.
- [x] **Tous les symboles ont un effet** (0.2.1) : épée, houle, guide, appel, pont, portes, les 14 sigils décoratifs et les 19 derniers signes. Seul le sigil de l'Oubli reste sans effet, volontairement.
- [x] **Recettes du codex** (0.2.2) : douze sceaux utiles, avec leur dessin à copier, leurs symboles et leur scène ; une recette s'ouvre quand tous ses symboles sont connus.
- [x] **Magie avancée** (0.2.3) : sceaux imbriqués (l'intérieur attend que l'anneau extérieur soit fermé), sorts contraires qui s'annulent, et chapitre VI du codex avec l'anneau coupé en deux.
- [x] **Relecture avec le wiki** (0.2.4) : sceaux reliés par un trait (plus forts ensemble), signes ou second sort entre deux anneaux, colonne déséquilibrée qui penche du côté le plus chargé.
- [x] **Plus de soins** (0.2.5) : comme dans le wiki, la magie ne soigne pas les vivants. La purification nettoie la pierre moussue ou infestée et les patates empoisonnées, la fleur fait seulement pousser les plantes, la recette « Infirmerie » est retirée.
- [x] **Références du wiki** (0.2.6) : sigils d'animaux retirés, 36 sorts du wiki à tracer (`/atelier spell`) et à comparer au modèle (`/atelier bench`), rotation des symboles par tiers, quarts… jusqu'aux douzièmes de tour.
- [x] **Terre et bottes** (0.2.7) : colonnes inversées (jet montant, mur de vent, éclats de glace), sorts de terre tirés du bloc derrière le sceau, broyage par étapes (pierre, gravier, sable), sceau dessiné sous des bottes et touche pour joindre les pieds.
- [x] **Souffle des bottes** (0.2.8, scène du codex en 0.2.9) : le sort sous les semelles souffle à l'opposé du mouvement, et pousse ce qui se trouve dessous.
- [x] **Vol sans ailes** (0.2.11, remplace le vol penché de la 0.2.10) : en l'air avec un sceau sous les pieds, avancer passe au vol des élytres, sans portance ; la poussée suit l'axe du corps, avec ou sans vraies élytres.
- [x] **Plus d'usure** (0.2.11) : un sort dure tant que son anneau est entier et reprend au rechargement du monde ; la précision règle sa puissance.
- [x] **Répétition** (0.2.11) : autour du sceau, les blocs cassés reviennent sans rien donner et les objets abîmés posés au sol se réparent.
- [x] **Sorts devant le verre, l'eau et les nuages** (0.2.12) : les cubes des sorts ne sont plus recouverts par ce qui est derrière eux.
- [x] **Quatre effets du wiki** (0.2.13) : ruban de terre (Terre et étirement), sol soulevé (Terre, colonnes et stabilité), agrandir (sigil Sélection et expansion) et rétrécir (Répétition et expansion).
- [x] **Règles déduites des sorts connus** (0.2.14) : les effets viennent des signes, de leur place et de leur sens, et non plus de combinaisons codées à part. Détail dans [SORTS.md](SORTS.md).
- [x] **Signe porté autour du sigil** (0.2.14) : Stretch, Expansion, Rain, Holding et Dancing Puppets se lisent aussi autour du sigil. Expansion tournée d'un demi-tour se trace coins vers le milieu, et rétrécit.
- [x] **Alignement sur la [bible](Bible_of_spelling.md)** (0.2.15) : la poussée part là où pointent les signes, Stretch et Coil n'agissent que sur ce qui est solide (et la lumière pour Stretch), Convergence rapetisse la boule, des signes Levitation longs la portent plus haut, Rain retourné abrite de la pluie.
- [ ] **Écart restant de `/atelier bench`** (86 effets sur 87) : *borrowshade*, dont le sigil Concealment n'est pas encore un élément.
- [ ] **Règles non appliquées** : sceaux sans sigil, sigils qui donnent leur silhouette à la matière.
- [ ] **Encre de Lune Azurée** : lui trouver un rôle, elle annonce encore qu'elle prolonge les sceaux alors que l'usure n'existe plus.
- [ ] **Rendu restant** : halos des sorts recouverts par le verre et les nuages, encre dessinée sur du verre teinté.

### À vérifier en jeu
Rien de ceci n'a pu être regardé par les tests automatiques, qui tournent côté serveur.
- [ ] Vol en 0.2.11 : décollage, tenue de l'altitude, direction avec de vraies élytres.
- [ ] Écrans en 0.2.13 : chapitre VII (nom, copie, page arrachée), bouton « Garder ce sceau », sceau complet que l'on fait glisser, scènes agrandir et rétrécir.
- [ ] Rendu en 0.2.14 : ruban de glace ou de lumière, traits de Piercing, jet en pointe ; bottes à un seul Levitation, qui poussent là où le signe pointe (0.2.15).
- [ ] Rendu en 0.2.20 : boule inclinée avec une seule Levitation, tige courte de Holding + Columns, sens des tourbillons, démonstration « Face à face » du codex.
- [ ] Rendu en 0.2.15 : abri de pluie (pluie coupée, gouttes sur le dôme), petite boule avec Convergence.
- [ ] Rendu en 0.2.12 : sort devant une vitre teintée, de l'eau et des nuages.

### Jalon 4 — Extensions Encre d'Argent, Gravure & Artéfacts
- [ ] Étendre la chaîne de l'**Arbre d'Argent** (*Silverwood*) avec la compatibilité fluides Create (bassins, mélangeurs, tuyaux) et la génération de structures/bosquets.
- [ ] **Gravure incrustée** (burin + encre + fixation thermique) pour rendre les glyphes résistants à l'eau sur les machines/vaisseaux.
- [ ] Artéfacts canoniques : **Bottes de Sylphe** (le cercle scindé marche sous toutes les bottes, reste l'objet dédié), **Anneaux de lien**, **Fenêtres-passages (*Windowways*)**, **Bâtons / baguettes**.

### Jalons Intermédiaires *(À compléter au fil du développement)*
- [x] **Habitants des îles** : tous sont des mages, sauf les marchands et les infirmiers ; ils poursuivent ceux qui volent chez eux.
- [x] **Relecture face à la bible** (0.2.20) : force, lumière, inclinaison, tourbillons, régions, Selection, Diamond, Strengthening et anneau tremblé suivent ses règles ; les blocs créés par un sort ne donnent plus rien et disparaissent même après un plantage.
- [x] **Crushing inversé** (0.2.21) : ce qu'un sort a broyé reprend sa forme d'origine, tant que le sort dure.
- [x] **Concealment et sceaux sans sigil** (0.2.22) : Concealment marche au centre (Borrowshade) ; sans sigil, les signes agissent sur ce qui porte le sceau.
- [x] **Silhouettes** (0.2.23) : une fleur dessinée avec un autre sigil donne sa forme à la matière (Rose d'eau, Fleurs de lumière).
- [x] **Décrafter** (0.2.24) : posé sur un Crushing inversé, un objet redevient ses matériaux, selon son usure ; ce qui est enchanté, nommé ou rempli n'est pas touché.
- [x] **Décrafter les blocs** (0.2.25) : même chose pour les blocs fabriqués, sur le sceau et derrière lui ; ceux du terrain (étiquette `witch_atelier:natural`) sont épargnés.
- [ ] **Écarts restants avec la bible** : limites de cible par silhouette (règle 13), qui demandent les sigils d'animaux retirés.
- [x] **Skins des mages** (0.2.16) : chaque mage porte le skin d'un joueur, tiré d'une liste de 221 identifiants (`mage_skins.txt`).
- [x] **Atelier en forêt** : une petite maison de sorcier isolée, avec son jardin d'Arbres d'Argent.
- [ ] **Capacités des mages** : leur donner de vrais sorts, pour l'instant ils frappent.
- [x] **Villes-Îles de Mages (*Mage Towns*), Boutique 3 étages & Métier Marchand d'Atelier** :
  - Structure `witch_atelier:mage_town` (type `witch_atelier:mage_island`, générée par le code) : une île dans les océans, avec sa tour centrale, ses maisons et une zone qui repousse les monstres.
  - Boutique de mages 3 étages (`starry_shop.nbt`, inspirée de *The Starry Sword*) organisée autour d'un grand Arbre d'Argent central sous verrière étoilée, avec encriers, flacons d'évaporation, coffres de loot et nouveau métier villageois **Marchand d'Atelier** (`atelier_merchant`, 5 niveaux de trocs data-driven).
- *(Autres fonctionnalités à ajouter avant les chantiers finaux : nouveaux sigils/signes, quêtes/progression, équilibrage, etc.)*

### Jalon 5 — Physique simplifiée plus réaliste *(à terminer avant Create: Aeronautics)*
Chaque sort est déjà résumé en quelques grandeurs (`core/magic/spell/Influence` : force, température, humidité, charge, lumière, poids, pureté), mais elles s'appliquent d'un coup, avec des durées réglées à part. Idée : une physique « d'avant Einstein », où tout suit une équation différentielle du premier ordre, `dX/dt = (X_sort − X) / τ`.
- [ ] Loi commune du premier ordre dans `core` (Java pur), avec un `τ` par matière (court pour un steak, long pour la pierre ou la netherite).
- [ ] **Température propre à chaque cible** (bloc, objet, créature, pièce d'armure) : elle tend vers celle du sort, puis revient à l'ambiante. Elle remplace les durées de cuisson et de fonte actuelles ; les seuils restent.
- [ ] **Humidité** : on se mouille, puis on sèche ; être mouillé accélère le refroidissement et conduit la foudre.
- [ ] **Poussée** : force contre frottement, donc une vitesse limite qui dépend de la puissance du sort et de la cible.
- [ ] **Sorts combinés** : plusieurs sorts sur une même cible s'additionnent (Feu + Gel → équilibre entre les deux).
- [ ] Ne suivre que ce qui a été touché, et l'oublier une fois revenu à l'ambiante (coût de calcul).
- [ ] Exprimer la force des sorts indépendamment de la cible, pour que `PhysicsForceBridge` puisse la transmettre telle quelle à un vaisseau.

### À faire plus tard (Jalon Final) — Create: Aeronautics & Magie Interdite
#### Intégration Create & Create: Aeronautics
*Prérequis : Jalon 5 (physique simplifiée).*
- [ ] Couche d'abstraction physique (`PhysicsForceBridge`) découplant les sorts du moteur physique (vanilla / Create contraptions / **Create: Aeronautics** *subworlds* Sable).
- [ ] Support des **blocs mobiles** : transfert des calques d'encre lors de l'assemblage d'un vaisseau ou du mouvement d'un *gantry* / *bearing* (déjà fait pour les pistons).
- [ ] **Sorts aéronautiques clés** :
  - *Flottement* → réduction/annulation de gravité locale sur le vaisseau.
  - *Lévitation* → sustentation orientée.
  - *Stabilité / Plans de niveau* → gyroscope magique anti-roulis/tangage.
  - *Vent + Colonne* → propulseurs vectoriels (poussée proportionnelle à la taille du cadre, orientée dans le repère tourné du vaisseau).
  - *Eau/Air + Enveloppement* → bulle d'air sous-marine (*Bubble Carriage*) ou bouclier de coque.
- [ ] **Logistique Create** : ré-encrage automatique de glyphes via tuyaux/buses d'encre d'argent, interrupteurs mécaniques par *Split Frame* (un piston ferme ou ouvre un côté du carré).

#### Magie Interdite *(à définir ultérieurement)*
- [ ] Conception et implémentation reportées à plus tard afin de rester fidèle à l'œuvre sans spoiler la suite de l'histoire.
