# Diorama

A lightweight, standalone library of **interactive 3D tutorials** (inspired by *Ponder*), designed natively for **Minecraft 26.4.1 / NeoForge (Vulkan `PictureInPictureRenderer`, no raw OpenGL)**.

## Features
- **Fluent timeline API** (`DioramaScene.builder(id)`): animated block placement/changes, floating items, 3D highlights, text bubbles projected onto 3D coordinates, and step chapters.
- **Native Vulkan 3D rendering** (`PictureInPictureRenderer` + `SubmitNodeCollector`): displays real `BlockState`s (including custom Blockbench models), items and 3D outlines.
- **Interactive player** (`DioramaScreen`): orbital rotation with the mouse, wheel zoom, clickable timeline bar with step markers, Play/Pause (`Space`), Previous/Next (`Arrow keys`), Replay (`R`).
- **Inventory trigger**: hover over any registered item and hold the configurable key (`W` by default) to open its 3D tutorial.

## Usage example in a NeoForge 26.4.1 mod
```java
DioramaScene scene = DioramaScene.builder(Identifier.fromNamespaceAndPath("my_mod", "demo"))
        .title(Component.literal("My Tutorial"))
        .icon(Items.CAMPFIRE)
        .basePlate(5, 5)
        .step(Component.literal("Step 1: Heat source"))
        .setBlock(2, 1, 2, Blocks.CAMPFIRE.defaultBlockState())
        .overlay(Component.literal("Place a campfire"), 2.5, 1.8, 2.5, 60)
        .idle(70)
        .build();

DioramaRegistry.register(scene, Items.CAMPFIRE);
```
