# Diorama

Bibliothèque autonome et légère de **tutoriels 3D interactifs** (inspirée de *Ponder*) conçue nativement pour **Minecraft 26.4.1 / NeoForge (Vulkan `PictureInPictureRenderer`, zéro OpenGL brut)**.

## Fonctionnalités
- **API fluide de timeline** (`DioramaScene.builder(id)`): placement/changement de blocs animé, items flottants, surbrillances 3D, bulles de texte projetées sur des coordonnées 3D et chapitres d'étapes.
- **Rendu 3D Vulkan natif** (`PictureInPictureRenderer` + `SubmitNodeCollector`): affiche de vrais `BlockState` (y compris modèles Blockbench personnalisés), items et contours 3D.
- **Lecteur interactif** (`DioramaScreen`): rotation orbitale à la souris, zoom molette, barre de timeline cliquable avec repères d'étapes, Lecture/Pause (`Espace`), Précédent/Suivant (`Flèches`), Rejouer (`R`).
- **Déclencheur d'inventaire**: survoler n'importe quel item enregistré et maintenir la touche configurable (`W` par défaut) pour ouvrir son tutoriel 3D.

## Exemple d'utilisation dans un mod NeoForge 26.4.1
```java
DioramaScene scene = DioramaScene.builder(Identifier.fromNamespaceAndPath("mon_mod", "demo"))
        .title(Component.literal("Mon Tutoriel"))
        .icon(Items.CAMPFIRE)
        .basePlate(5, 5)
        .step(Component.literal("Étape 1 : Source de chaleur"))
        .setBlock(2, 1, 2, Blocks.CAMPFIRE.defaultBlockState())
        .overlay(Component.literal("Placez un feu de camp"), 2.5, 1.8, 2.5, 60)
        .idle(70)
        .build();

DioramaRegistry.register(scene, Items.CAMPFIRE);
```
