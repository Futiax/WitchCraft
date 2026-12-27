# Recognition bench

Compares ways to recognize the 73 symbols of the mod. Every algorithm gets the same drawings: symbols turned at random, shaky, and inked pixel by pixel with the same line steps as the pen of the mod.

**Any change to the recognition engine of the mod must go through this bench before it is committed.** The steps are in the [README of the mod](../README.md#changing-the-recognition), with an explanation of how the recognition works.

It is a separate Rust program, where ideas are tried first. The mod uses the same algorithm as the last reader below, written in Java in `src/main/java/com/witchatelier/core/magic/reading`: `ratios.rs` is `InkPage`, `trace.rs` is `InkStrokes` and `reader.rs` is `RingReader`. When one changes, so must the other. The bench runs both on the same drawings, so a difference between them shows. The Java part needs Java and the compiled mod (`./gradlew compileJava`); without them, the bench runs without the mod.

## Run it

```bash
cargo run --release -- bench
```

```bash
cargo run --release -- show wind --size 32
```

```bash
cargo run --release -- seals --spell bed_of_sand --scales 1,2,8
```

```bash
cargo run --release -- seals --scales 2 --trap all --no-mod --sheet target/failures.html
```

`show` prints one drawing, the strokes found in it, and the answer of each algorithm.

| Option | Default | Meaning |
| :--- | ---: | :--- |
| `--sizes` | `12,16,24,32,48` | Sizes of the drawings in pixels (`--size` for `show`). A block is 32 pixels wide |
| `--copies` | 4 | Drawings of each symbol at each size |
| `--shake` | 1 | 1 bends the drawing by about 1.5% and makes the ends miss by about 0.7% |
| `--stretch` | 1 | 1.2 makes one direction 20% longer than the other |
| `--stray` | 0 | Length of a line that should not be there: 0.25 is a quarter of the symbol |
| `--angle` | random | Same angle for all, in degrees |
| `--only` | all | Only the algorithms whose name contains this |
| `--threads` | 6 | Drawings done at the same time |
| `--seed` | 0 | Other drawings. Use one that was never looked at to check a change of the algorithm |
| `--sheet` | | Writes a page with a table of the failures: perfect drawings of what was read, the drawing itself, and what it should have looked like |

## Whole seals

`seals` draws the reference spells of the mod (`ReferenceSpell`) by hand: ring, sigil, signs, and seals inside others. The hardest is `bed_of_sand`, the cloud of sand: 41 symbols in 6 rings. Each drawing is read by the mod's `SealReader` and by several readers built on *ratios, from turns*:

- **ratios**: finds the rings, then joins the closest pieces of ink as long as they make better symbols.
- **+ erase**: removes the ink of what it knows and reads the rest. The ring goes first, so a sign may touch it. When a group of ink is badly explained, it looks for one symbol inside, erases it and starts again. Two symbols touch in a place or two: one that touches the rest all around was cut out of a scribble, and is refused. A ring is closed when water poured outside does not get in.
- **+ erase, direction**: ink must also go the same way as the symbol.
- **+ erase, fingerprint**: only tries the 24 symbols whose ink is spread most like the drawing, by distance to the centre and by repetitions around it. Neither depends on the angle or the size.
- **+ erase, fingerprint, copies**: slides every sure sign around the ring and keeps each place where it fits. The number of copies is not guessed, so signs repeated 3 and 4 times on the same ring are both found.
- **+ erase, fingerprint, spacing**: relies on the spacing rule below, and tries a large sign around the sigil even when each of its pieces looks like a symbol alone. The best one, and the one that the mod uses.

All of them also know this:

- Exact strokes are not enough for the smallest symbols, whose pixels leave out details. The drawings of the codex are compared as well, but only at their own size: at any other, they are wrong.
- A symbol may not have more than 1.6 times the ink of a clean trace. Otherwise a filled area would be any symbol.
- When two symbols fit equally well, the one that is already there twice at the same distance from the centre wins.
- When a symbol fits nearly as well once turned, the angle that is upright, or a quarter turn from facing the centre, wins.

### Spacing rule

Two symbols must be strictly more than 1 u apart, between any two of their pixels, edge to edge and as the crow flies; 1 u is the side of a pixel. One empty pixel in a straight line is 1 u: too close. One empty pixel between two corners is √2 u: allowed. When a drawing breaks this rule, whoever drew it is wrong, not the reader, so the bench draws it again.

The reader gains from it: ink that is 1 u apart or less is in the same symbol for sure, so a scribble cannot be cut into small symbols.

| Option | Default | Meaning |
| :--- | ---: | :--- |
| `--scales` | `1,2,4,8` | Times larger than the mod draws them. At 8, `bed_of_sand` is about 1500 pixels wide: 49 blocks |
| `--spell` | all | Only the spells whose name contains this |
| `--copies` | 1 | Drawings of each spell at each scale |
| `--traced` | | The exact pixels that the mod asks to trace, instead of a drawing by hand |
| `--astray` | | Lists the signs of which the direction was read wrong |
| `--print` | | Prints the first drawing and what was read. Best with `--spell` |
| `--top` | 0 | How many spells get a line of their own |
| `--trap` | `none` | Something that goes wrong in each drawing: `open`, `scribble`, `close`, `missing`, several with commas, or `all` |
| `--readers` | all | Only these readers, by number: `0` is *ratios*, `5` the last one |
| `--no-mod` | | Leaves the mod out |
| `--scores` | | How sure right and wrong readings were |

`--shake`, `--stretch`, `--stray`, `--threads`, `--seed` and `--sheet` work as above. The sheet shows the failures of the last reader. A symbol counts as found when it is read as the right one, at the right place, in the right ring. Signs that point another way than they were drawn are counted apart, unless they look the same.

### Traps

- **open**: the largest ring has a hole of 3.5 pixels or more. Nothing in it may be read.
- **scribble**: ink that means nothing, in an empty place. It must not be read, nor disturb the rest.
- **close**: a symbol slipped as close to the ring or its neighbour as the spacing rule allows.
- **missing**: a symbol lost a stroke, up to a third of its length. Only symbols of four strokes or more are concerned.

### Results

Exact copies of the 42 reference spells, at the size at which the mod shows them (`--traced`): **all perfect**, in the mod as in Rust. 4 signs in 42 seals point the wrong way, all of them small Convergences that look nearly the same after a third of a turn.

Seals read perfectly, on drawings by hand that were not used to tune anything (`--seed 31000`; 80 drawings per line, 40 at x4 and x8). *Before* is the mod up to 0.2.25, which compared strokes one by one:

| Drawings | Before | mod | Last reader, in Rust |
| :--- | ---: | ---: | ---: |
| x1 | 9% | 49% | 49% |
| x2 | 32% | 96% | 98% |
| x4 | 65% | 100% | 100% |
| x8 | 78% | 100% | 98% |
| x2, open | 98% | 98% | 100% |
| x2, scribble | 24% | 78% | 78% |
| x2, close | 26% | 89% | 92% |
| x2, missing | 25% | 80% | 82% |
| Wrong symbols per seal at x2 | 0.46 | 0.07 | 0.04 |
| Time at x1 | 343 ms | 113 ms | 90 ms |
| Time at x2 | 768 ms | 173 ms | 138 ms |
| Time at x8 | 2972 ms | 275 ms | 208 ms |

With 80 drawings, a difference of less than about 10 points may be luck. Times of *Before* were measured on another run.

What was learned on the way, with the other readers:

- The fingerprint halves the time and costs nothing that shows on seals.
- Direction does harm at x1: on a sign 8 pixels wide it only sees the steps of the pixels. It does not clearly help elsewhere.
- Copies change next to nothing. A sign that is too damaged to be read alone is mostly too damaged to be recognized as a copy.
- At x1, a sign is 8 pixels wide and one pixel is a large mistake: only careful drawings are read.

## Single symbols: what is measured

- **Right first**: the right symbol has the best score.
- **Right accepted**: its score is also above the threshold.
- **Threshold**: the score that lets through 1 in 20 drawings that should be refused. Half of those are symbols removed from the list, half are scribbles. The mod cannot be told to forget a symbol, so its threshold only comes from scribbles. Scores of different algorithms cannot be compared, but results at this threshold can.
- **Pixels read**: how many different pixels were looked at.

## Algorithms

- **mod**: the reference. This is the compiled Java code of the mod, started by the bench, not a copy. The other algorithms show their difference with it.
- **ratios**: only angles and ratios between lengths matter. A symbol is placed on the ink by moving, turning and resizing it as a whole, then everything it predicts is compared with the ink. They differ by how the symbol is first placed:
  - *from strokes*: follows the ink, cuts it into lines, arcs and circles, and puts strokes of the symbol on them;
  - *blind*: same, but follows only the first piece of ink, and looks for the rest where symbols predict it;
  - *from turns*: gives the symbol the same centre and the same spread as the ink, then tries 36 angles;
  - *strokes and turns*: both;
  - *turns, direction* and *turns, direction, fingerprint*: from turns, with the skills described for whole seals.

To add one, implement `Recognizer` and list it in `algorithms` in `src/main.rs`.

## Limits

- Drawings and ratios both come from `reference/symboles/strokes.json`. Real players may be wrong in other ways than these drawings.
- *From turns* needs all the ink of the symbol and nothing else, since it relies on the centre of the ink.
- Times are for one thread, the mod included. In the game, it shares the work between several, so a player waits less than the time shown.
- Signs drawn with a longer stem are not tested: the mod shortens them before it reads them.
- The bench uses the classes in `build/`: compile the mod again after changing it.
