# Witch Craft

A magic mod for **Minecraft 26.4.1 / NeoForge**, inspired by *Witch Hat Atelier*. There is no mana and no spell menu: you draw a seal with ink on any solid block, and what you drew is the spell. A closed ring turns it on, the sigil in the middle says what it is made of, and the signs around it say what it does.

The mod id, the packages and most texts still use its first name, Witch Atelier.

**All the documentation is listed in [docs](docs/README.md).** The main pages:

- [Playing](docs/PLAYING.md): from the first bottle of ink to flight
- [Commands, settings and data packs](docs/COMMANDS.md)
- [Development](docs/DEVELOPMENT.md): building, how the code is laid out, generated files, tests
- [Bible of spelling](reference/Bible_of_spelling.md): the rules of spells
- [Symbols](reference/symboles/INDEX.md): every one of them
- [Roadmap](reference/ROADMAP.md): what is done and what is next

Both mods to put in `mods` are on the [releases page](https://github.com/Futiax/WitchCraft/releases): Witch Craft itself, and [Diorama](https://github.com/Futiax/Diorama), which plays the animated scenes of the codex. A new release comes out with each version.

To build them, Diorama being a submodule:

```bash
git clone --recurse-submodules https://github.com/Futiax/WitchCraft.git
cd WitchCraft
./gradlew build
```

## Test map

[`testmap`](testmap) is a mod of its own, for test servers: a stand for each spell and symbol, and the game tests. Only the server needs it. It is built along with the rest, but left out of the releases.

- `/atelier testmap <pos>` lays the map out, for operators
- `/atelier next` goes to the next stand without a verdict
- `/atelier measure` runs every stand that gives its own verdict, for operators. Command blocks measure health, effects, speed, blocks and items; a lamp on the stand turns green or red. What only eyes can judge is left to players
- `/atelier right`, `/atelier wrong` and `/atelier improve`, followed by a comment, judge the stand where you are. They are kept in `witch_atelier_verdicts.tsv`, in the folder of the world
- `/atelier testers` lists who helped the most, also shown at the side of the screen: one point for each stand judged, three with a reason, once for each version. The points are kept in `witch_atelier_testers.tsv`: copy it to the next world to keep them

```bash
./gradlew :testmap:runGameTestServer
```

## How drawings are recognized

Ink is a grid of pixels, 32 on each side of a block. The mod has to find out which pixels make which symbol, at any size and any angle, when the hand that drew them was not steady.

The idea is that **the angles of a symbol and the ratios between its lengths never change**. A symbol may be moved, turned and resized, but only as a whole. So once it is placed on the ink, everything else about it is known, and only has to be compared with what is there.

### 1. The ring

[`SealReader`](src/main/java/com/witchatelier/core/magic/spell/SealReader.java) looks for closed lines, round or square: a ring is closed when water poured outside does not get in. It is then set aside, and what it holds is read. Seals inside others are read the same way.

### 2. Pieces of ink

Two symbols must be **strictly more than one pixel apart**, edge to edge and as the crow flies. One empty pixel in a straight line is too close; one empty pixel between two corners is √2 away, which is enough. Anything closer belongs to the same symbol for sure.

### 3. One symbol

[`InkPage`](src/main/java/com/witchatelier/core/magic/reading/InkPage.java) compares some ink with the 73 symbols:

1. **Fingerprint.** How the ink is spread around its middle depends neither on the size nor on the angle. Only the 24 symbols that are spread most alike are kept.
2. **Placing.** Each of them gets the same middle and the same spread as the ink, and is tried at 36 angles.
3. **Settling.** The best ones are moved, turned and resized a little until they lie as close to the ink as they can.
4. **Judging.** Two things count against a symbol: ink that it does not explain, and parts of it that have no ink. Below a limit, it is accepted, and the rest gives the precision of the drawing.

Symbols are known by their exact strokes ([`strokes.txt`](src/main/resources/data/witch_atelier/symbols/strokes.txt), made from `reference/symboles/strokes.json` by the `strokes` job of [`tools`](docs/DEVELOPMENT.md#generated-files)). On a very small symbol pixels cannot show every detail, so the drawings of the codex are compared as well, at their own size only.

### 4. All symbols of a ring

[`RingReader`](src/main/java/com/witchatelier/core/magic/reading/RingReader.java) joins the closest pieces first, and keeps them together when they are better explained as one symbol than apart. Then:

- when some ink is badly explained, it looks for one symbol inside, **erases it and reads the rest**;
- a sign may go around the sigil: the pieces are then split between what is inside and what is around;
- when two symbols fit equally well, the one that the ring already has several times at that distance wins;
- when a symbol looks nearly the same once turned, the one that stands upright or faces the middle of the ring wins.

What fits no symbol is left as ink that means nothing.

### Practice

The precision of a symbol drawn for practice comes from the same comparison, with the one symbol that was asked for. An exact copy is worth 100.

## Changing the recognition

> **Any change to the recognition engine must go through the [bench](recognition-bench/README.md) before it is committed.**

This covers everything in `core/magic/reading`, `SealReader`, `strokes.txt` and the drawings of the symbols. A change that looks harmless on one symbol often breaks another.

1. Try the idea in the Rust version, in `recognition-bench/src`, then write the same in Java. Both must stay alike.
2. Compile the mod, since the bench runs its real classes:

   ```bash
   ./gradlew compileJava
   ```

3. From `recognition-bench`, read exact copies of every reference spell. All must be perfect:

   ```bash
   cargo run --release -- seals --traced --readers 5
   ```

4. Read drawings made by hand, then those where something goes wrong, with a `--seed` that was never used to tune anything:

   ```bash
   cargo run --release -- seals --readers 5 --copies 2 --seed 40000
   ```

   ```bash
   cargo run --release -- seals --readers 5 --copies 2 --seed 40000 --scales 2 --trap all
   ```

5. Compare with the [results](recognition-bench/README.md#results) of the bench. If the change is worth it, update them in the same commit.

## Acknowledgements

The main sources of the mod, for its symbols and the rules of its magic:

- the [Witch Hat Atelier Discord](https://discord.gg/witchhatatelier)
- the [Independent Witch Hat Atelier Wiki](https://witchhatatelier.telepedia.net/wiki/)

Some materials were inspired by Witch Atelier, by HeyNumi and ludwici; code and textures were rewritten from scratch.
