# Development

- [Building and running](#building-and-running)
- [What is where](#what-is-where)
- [Two layers](#two-layers)
- [From ink to spell](#from-ink-to-spell)
- [Generated files](#generated-files)
- [Tests](#tests)
- [Releasing](#releasing)

## Building and running

It takes Java 25, also to start Gradle, which fails with Java 26 (point `JAVA_HOME` to it), and the Diorama submodule (`git clone --recurse-submodules`).

| Command | What it does |
| :--- | :--- |
| `./gradlew build` | Builds the three mods, each in its own `build/libs` |
| `./gradlew runClient` | Starts the game with the mod and Diorama |
| `./gradlew :testmap:runClient` | The same with the test map |
| `./gradlew runServer` | Starts a server |
| `./gradlew :testmap:runGameTestServer` | Runs the game tests without a client |
| `./gradlew compileJava` | Enough for the recognition bench |

Versions are all in `gradle.properties`: Minecraft, NeoForge and the mod. The test map takes the version of the mod; Diorama has its own.

## What is where

| Folder | Content |
| :--- | :--- |
| `src/` | The mod, `witch_atelier` |
| `testmap/` | `witch_atelier_tests`: test map and game tests, for servers only |
| `diorama/` | Submodule: the 3D scenes, usable by other mods |
| `recognition-bench/` | Rust program that checks the recognition |
| `tools/` | Rust program that writes textures, models, data and tests |
| `reference/` | Symbols, rules of the magic, roadmap |
| `docs/` | These guides |
| `bin/`, `build/`, `run/` | Made by the tools and the game. Nothing to edit there |

## Two layers

`com.witchatelier.core` is plain Java and never imports Minecraft or NeoForge. This is what lets the bench run the real recognition outside of the game. `com.witchatelier.mc` adapts it to the game.

| Package | Role |
| :--- | :--- |
| `core.magic` | Ink grids, symbols, mastery |
| `core.magic.reading` | Recognition of symbols. Changes go through the [bench](../README.md#changing-the-recognition) |
| `core.magic.spell` | Seals, what they do, their shape, their grains, heat and current |
| `core.worldgen` | Plans of the mage island, of its houses and of the Zozah Peninsula |
| `mc.magic` | Ink in chunks, network, automatic drawing, boots, personal seals |
| `mc.magic.spell` | Running spells and everything they do to the world |
| `mc.client` | Focus Mode, codex, rendering of ink, spells and traces |
| `mc.block`, `mc.item`, `mc.effect`, `mc.registry` | Content and its registration |
| `mc.world` | Trees, structures, mages and theft |
| `mc.command` | [Commands](COMMANDS.md) |
| `mc.compat.diorama` | Scenes of the codex. Diorama is optional |
| `mc.mixin` | Changes to the game itself: pistons, falling blocks, rain, camera, campfires |

Each mixin says in its comment what it is for.

## From ink to spell

1. **Drawing.** The client sends strokes (`InkNetwork`). The server writes them in `ChunkInkData`, attached to the chunk: one `InkFaceGrid` of 32 x 32 pixels for each inked face. `FaceProjection` is the only place that turns world positions into pixels and back.
2. **Reading.** `SealManager` waits 8 ticks after the last stroke, gathers the ink around, up to 8 blocks away, and gives it to `SealReader`. This finds the closed rings, and `RingReader` the symbols in each.
3. **Meaning.** A `Seal` holds the ring, the sigil and the signs. `Influence` boils it down to a few quantities: temperature, humidity, force, charge, light, weight... `Climate` adds the place and the weather.
4. **Acting.** `ActiveSeal` runs the spell. `SpellGrains` throws grains that walls stop, and the spell only acts where they go. `SpellMatter`, `BlockReactions`, `HeatField` and `Mixture` then change blocks, items and creatures.
5. **Showing.** Clients get the shape of the spell once (`SpellVisual`) and work out the rest from the time. Where a grain goes depends on its number alone, so the server and the clients agree without telling each other.

What a spell creates is not really there: `ConjuredBlocks` remembers what it replaced, and puts it back even after a crash. `CrushedBlocks` remembers what powder was before.

To add an effect, first look whether a threshold on `Influence` gives it. Effects come from the signs, their place and their direction, not from combinations coded one by one.

## Generated files

Textures, models, data and game tests that nobody draws or types by hand are written by [`tools`](../tools), a Rust program. Never edit them: change the source below, then run its job.

```bash
cargo run --release --manifest-path tools/Cargo.toml -- carn
```

Give it several jobs, or `all`. It only writes the files whose content changes, lists them, and removes the game tests that no longer exist. With `--check` it writes nothing, and fails if a file is out of date:

```bash
cargo run --release --manifest-path tools/Cargo.toml -- all --check
```

| Job | Reads | Writes |
| :--- | :--- | :--- |
| `strokes` | `reference/symboles/strokes.json` | `symbols/strokes.txt`, the exact symbols |
| `symbols` | the original drawings, and `reference/symboles/pixels_x*.txt`, which can be edited. Delete a symbol from them to have it drawn again | `symbols/shapes.txt`, the symbols in pixels |
| `matter` | Minecraft, and the estimates of `matter.rs` | `data_maps/block/matter.json` |
| `zozah` | Minecraft | the data of the `witch_hat` world type |
| `attire` | `MageAttireModel.java` | clothes of the mages |
| `carn` | | furniture of Carn and of its workshops |
| `dust` | | soft clouds |
| `flask` | | evaporation flask |
| `goggles` | | observer goggles |
| `tests` | `SpellElement`, `SymbolShapes` and `ReferenceSpell` | structures and instances of the game tests |

`matter` and `zozah` read the Minecraft that Gradle leaves in `build/moddev`, for the version of `gradle.properties`: run `./gradlew build` first, or give another one with `--jar <file>`.

## Tests

| What | How | When |
| :--- | :--- | :--- |
| Game tests | `./gradlew :testmap:runGameTestServer`, or `/test run witch_atelier:*` in game | Any change to spells |
| Recognition bench | [steps in the README](../README.md#changing-the-recognition) | Any change to the recognition or to the symbols. Required before committing |
| Reference spells | `/atelier bench` | Any change to the rules |
| Test map | `/atelier testmap <pos>`, then [verdicts](COMMANDS.md#test-map) | What only eyes can judge |

Game tests are vanilla test blocks, command blocks and spell detectors, written by the `tests` job of `tools`: 66 that run by themselves, and 103 stands on the map. Add a test there, not in the game.

A **spell detector** lights up when a spell reaches it. Its screen sets what it waits for, as lines that must all hold, each with choices of which one is enough. In the block it is written `fire | water & !crushes`: fire or water, and no crushing.

## Releasing

Change `mod_version` in `gradle.properties`, add the version to the [roadmap](../reference/ROADMAP.md), and update the guides that it touches. GitHub then builds the [release](https://github.com/Futiax/WitchCraft/releases) with the jars of Witch Craft and Diorama. The test map is left out.
