# Roadmap — Witch Atelier (Rework & Create: Aeronautics Support)

Reference document gathering the vision, the rules of magic adapted to Minecraft, the inventory of the inspiration base (`inspiration/`), and the roadmap by milestone.

Status on 1 January 2027: version **0.2.71**. A checked box means the code is in place; what still has to be looked at in game is listed under "To check in game".

---

## 1. Vision & Pillars of the Mod

* **Technical target**: Minecraft **26.4.1** / **NeoForge** (**Java 25**, Vulkan by default with an OpenGL fallback — no raw OpenGL call), structured in **2 layers** (`core`, pure Java without any Minecraft dependency + a thin NeoForge `mc` adapter) and designed from the start for **Create** and **Create: Aeronautics** as the Final Milestone.
* **Philosophy**: a magic that is **100% geometric, literal and material** (no mana, no hidden magical intent), faithful to *Witch Hat Atelier* but natively adapted to Minecraft's voxel grid.
* **The 4 gameplay pillars**:
  1. **Round or square rings**: a closed ring, from 12 pixels to 8 blocks wide, on a floor, a wall, a ceiling or the hull of a ship.
  2. **Parallel ink layer (a "paradimension" within the block's surface)**: you draw *on the face* of any solid block (`32×32` pixels per face) without replacing the block or occupying the air next to it (unlike Occultism's chalk or Redstone).
  3. **Precision of the continuous gesture**: the mouse *drag* is evaluated in floating-point `(u, v)` coordinates even though the rendering is on a grid, which gives a true calligraphic precision score (`0–100`).
  4. **Progressive mastery**:
     * **Tiers per symbol**: a precise enough drawing passes a tier (`50% → 75% → 87.5% → 93.75% → 96.875%`).
     * **Automatic drawing**: each good drawing made by hand makes automatic drawing faster and more complete, following `A · (1 − exp(−n/τ))`, a limit that is approached but never reached. It always stays visible, never instantaneous.

---

## 2. Rules of the Magic System (Engine Specification)

### 2.1 Anatomy of a glyph
1. **Closed frame (round or square ring)**: ON/OFF switch. As long as a stroke/block is missing, the spell is inactive. An **empty closed frame** triggers a raw discharge/explosion.
2. **Sigil (Core)**: defines the element or phenomenon.
   * **Primary tetrad**: Fire, Water, Earth, Wind.
   * **Additional elements / phenomena**: Light, Sound, Time, *Windowway* (portal), *Billow* (cloud), etc.
   * The **Sigil / Frame size ratio** controls the base intensity.
3. **Signs (Modifiers — 4 families)**:
   * **Directional** *(bilateral symmetry)*: dictate vector/axis, angle, range/length, and can be reversed (*Column*, *Attraction/Repulsion*, *Line of sight*, *Levitation*...).
   * **Semi-Directional** *(reversible)*: reversing them produces the opposite effect; size sets the intensity (*Crushing ↔ Reassembly*, *Strengthening*, *Enlargement*, *Convergence ↔ Dispersion*, *Rain*...).
   * **Non-Directional** *(radial symmetry)*: identical whatever the rotation (*Stability*, *Level planes*, *Floating*...).
   * **Functional / Structural & Asymmetric**: *Solidification*, *Envelopment*, *Partition*, *Binding*, *Repetition*, *Dancing Puppets*...

### 2.2 Advanced assembly laws
* **Bilateral symmetry = Stability** (an unbalanced seal drifts, a sloppy seal is weaker: from 40 to 100% of its power, full from 95% precision).
* **Cancellation by inversion**: two identical spells, one of which has its signs reversed, cancel each other out.
* **Nested Seals**: the inner frame only activates if the outer frame is closed as well (an `AND` logic gate).
* **Linked Spells**: ink strokes linking several small frames add up their power or share a trigger.
* **Mechanical toggling (*Spell Toggling / Split Frame*)**: splitting a frame between two moving parts (piston, Create *gantry*, *bearing*) physically turns the spell on/off.
* **Silver ink**: drawing consumes real ink, in proportion to the surface. A spell lasts as long as its ring is whole (wear through use was removed in 0.2.11).

---

## 3. What Exists in `inspiration/` (Reference Inventory)

The draft retrieved in `inspiration/` (NeoForge 1.21.1) already contains useful leads to study or replace:
* **Silver Tree cycle**: `SilverwoodLog`, `SilverwoodLeaves`, `SilverwoodSapling`, young/mature branches, `SilverwoodSeed` (+ parasitic effect `SilverwoodParasiteMobEffect`), `SilverwoodKnife`, `SilverwoodFiber`, `SilverwoodTwig`, `EvaporationflaskBlock`, `MagicInkItem`, `CreativeInkItem`.
* **Writing & Notebook (draft)**: `MagicPenItem`, `DrawingDataItem`, `MagicPageItemItem`, `MagicGuideItem`, `CanvasGUIScreen`, `MagicGuideGUIScreen`, network packets to turn/tear out a page.
* **Spell engine (draft)**: `SpellEngine.java` on a fixed `17×17` grid with a central zone + 4 cardinal zones (to be entirely replaced by our topological engine + parallel ink layer).
* **Items & Portals**: `SylphShoesItem` (flying boots), frame blocks (`WoodFrameBlock`, `StoneFrameBlock`, circle/square/triangle/diamond symbols), `SilentCity` dimension and portal system (`PortalManager`, `PortalScanner`).

---

## 4. Roadmap (Development Milestones)

### Milestone 0 — Preparation, References & Material Prerequisites *(Done)*
- [x] Archive the inspiration mod in `inspiration/`.
- [x] Create `reference/` with this roadmap.
- [x] Retrieve the images of the Sigils and Signs from the wiki, vectorise them as SVG and sort them by category in [`reference/symboles/`](./symboles/INDEX.md) (83 vectorised symbols + 12 diagrams).
- [x] Initialise the new clean **NeoForge 26.4.1 (Java 25)** skeleton at the root of the repository (`core/` + `mc/`) and cleanly reimplement the material prerequisites of `inspiration/` (Silver Tree, parasitic seed, knife/fibres/twigs, evaporation flask, inkwell, inks and brush).
- [x] Create the standalone **`diorama/`** library (interactive Ponder-like 3D tutorials in native Vulkan 26.4.1) and register the first 3 Witch Atelier tutorial scenes in it (Silver Tree, Evaporation Flask, Inkwell).

### Milestone 1 — Parallel Ink Layer ("Paradimension") *(Done)*
- [x] `ChunkInkData` attached to the `LevelChunk`, saved and synchronised between client and server.
- [x] Data model per face `(BlockPos, Direction)`: `32×32` pixel grid and drawing precision (the "engraved" flag exists, but nothing uses it yet, see Milestone 4).
- [x] Rendering of the ink on the face, without a hitbox, across several blocks.
- [x] **Brush**, on the game's configurable keys:
  - **Primary action**: draws on the fly without breaking the block; proportional ink consumption, and an eraser.
  - **Secondary action**: **Focus Mode**, camera flat above the face, player crouching if the drawing is on the floor, zoom with the wheel.
- [x] The ink follows its block when a piston pushes or pulls it, and disappears with it.

### Milestone 2 — Gesture Recognition & Frame Compiler *(Done)*
- [x] Continuous evaluation of the gesture in floating-point `(u, v)` coordinates → score `0–100`.
- [x] Multi-block detector: round or square rings, nested frames, linked frames, empty frame (discharge).
- [x] Reaction to block changes (breaking, piston).
- [x] Recognition of sigils and signs (angle, size, inversion, balance).
- [x] Spell execution: tetrad, light and basic signs, then all the other symbols (see "Magic").

### Milestone 3 — Codex, Mastery & Automatic Drawing
- [x] **Codex**: an item that gathers the known symbols and their mastery; symbols are discovered in the books of the islands.
- [x] **Drag and drop with preview** from the codex: wheel to zoom, Ctrl + wheel to rotate, Alt + wheel for the size, adjustable radius for the ring.
- [x] **Animated automatic drawing**, which stops if the player walks away, puts the brush away or runs out of ink.
- [x] Commands for full mastery, for drawing the wiki's spells and for comparison (`/atelier`).
- [x] **Complete spell pages** (0.2.13): "Keep this seal" copies the last closed ring into the Codex (twelve at most, chapter VII); it is dragged like a symbol and follows its own mastery curve. The ring is drawn last: an unfinished drawing does not go off.
- [x] **Pre-drawn scrolls** (0.2.13): a page can be copied (paper and ink) or torn out; the scroll is placed on a face, with its ring open at the bottom, or read to join another player's Codex.

### Magic — Content and rules (versions 0.2.x)
- [x] **Codex in chapters** (0.2.0): musings, lessons, then two pages per symbol with 3D scenes (`diorama`); the pages found on the islands are added to the book.
- [x] **Every symbol has an effect** (0.2.1): sword, swell, guide, calling, bridge, doors, the 14 decorative sigils and the last 19 signs. Only the Obliviation sigil remains without an effect, on purpose.
- [x] **Codex recipes** (0.2.2): twelve useful seals, with their drawing to copy, their symbols and their scene; a recipe opens once all its symbols are known.
- [x] **Advanced magic** (0.2.3): nested seals (the inner one waits for the outer ring to be closed), opposite spells that cancel out, and chapter VI of the codex with the ring cut in two.
- [x] **Review against the wiki** (0.2.4): seals linked by a stroke (stronger together), signs or a second spell between two rings, an unbalanced column that leans towards its heavier side.
- [x] **No more healing** (0.2.5): as in the wiki, magic does not heal the living. Purification cleans mossy or infested stone and poisonous potatoes, the flower only makes plants grow, and the "Infirmary" recipe is removed.
- [x] **Wiki references** (0.2.6): animal sigils removed, 36 spells from the wiki to draw (`/atelier spell`) and to compare with the model (`/atelier bench`), symbol rotation by thirds, quarters… up to twelfths of a turn.
- [x] **Earth and boots** (0.2.7): reversed columns (rising jet, wind wall, ice shards), earth spells taken from the block behind the seal, crushing in steps (stone, gravel, sand), a seal drawn under boots and a key to bring the feet together.
- [x] **Breath of the boots** (0.2.8, codex scene in 0.2.9): the spell under the soles blows opposite to the movement, and pushes what is below.
- [x] **Flight without wings** (0.2.11, replaces the tilted flight of 0.2.10): in the air with a seal under the feet, moving forward switches to elytra flight, without lift; the thrust follows the axis of the body, with or without real elytra.
- [x] **No more wear** (0.2.11): a spell lasts as long as its ring is whole and resumes when the world is reloaded; precision sets its power.
- [x] **Repetition** (0.2.11): around the seal, broken blocks come back without dropping anything and damaged items lying on the ground are repaired.
- [x] **Spells in front of glass, water and clouds** (0.2.12): the cubes of the spells are no longer covered by what is behind them.
- [x] **Four effects from the wiki** (0.2.13): earth ribbon (Earth and Stretch), raised ground (Earth, Columns and Stability), enlarge (Selection sigil and Expansion) and shrink (Repetition and Expansion).
- [x] **Rules deduced from known spells** (0.2.14): the effects come from the signs, their place and their direction, and no longer from separately coded combinations. Details in [SEALS_EN.md](SEALS_EN.md).
- [x] **Sign worn around the sigil** (0.2.14): Stretch, Expansion, Rain, Holding and Dancing Puppets are also read around the sigil. Expansion turned by half a turn is drawn with its corners towards the middle, and shrinks.
- [x] **Alignment with the [bible](Bible_of_spelling.md)** (0.2.15): the thrust goes where the signs point, Stretch and Coil only act on what is solid (and on light for Stretch), Convergence shrinks the ball, long Levitation signs carry it higher, reversed Rain shelters from the rain.
- [ ] **Colored inks**: find them a role, or correct their descriptions. They promise longer or stronger spells, waterproof ink and so on, but only the look changes: Luminous, Gilded and Amethyst glow, Phantom Veil hides. Azuremoon still claims to extend seals although wear no longer exists.
- [ ] **Remaining rendering**: spell halos covered by glass and clouds, ink drawn on stained glass.

### To check in game
None of this could be looked at by the automatic tests, which run on the server side.
- [ ] Recognition in 0.2.26: small seals drawn by hand, sloppy ones, and the precision shown while practising.
- [ ] Light with two small Repetition signs in a one-block ring (radius 15) is no longer read since 0.2.26.
- [ ] 0.2.27 to 0.2.30: a calibrated sensor next to a seal, fire in the rain, water in the Nether, and the advancement tab.
- [ ] Flight in 0.2.11: take-off, holding altitude, steering with real elytra.
- [ ] Screens in 0.2.13: chapter VII (name, copy, torn page), "Keep this seal" button, dragging a complete seal, enlarge and shrink scenes.
- [ ] Rendering in 0.2.14: ribbon of ice or light, Piercing streaks, pointed jet; boots with a single Levitation, which push where the sign points (0.2.15).
- [ ] Rendering in 0.2.20: ball tilted with a single Levitation, short stem of Holding + Columns, direction of the whirlwinds, the codex's "Face to face" demonstration.
- [ ] Rendering in 0.2.15: rain shelter (rain cut off, drops on the dome), small ball with Convergence.
- [ ] Rendering in 0.2.12: a spell in front of stained glass, water and clouds.

### Milestone 4 — Silver Ink Extensions, Engraving & Artefacts
- [ ] Extend the **Silver Tree** chain (*Silverwood*) with Create fluid compatibility (basins, mixers, pipes) and structure/grove generation.
- [ ] **Inlaid engraving** (chisel + ink + thermal fixing) to make glyphs water-resistant on machines/ships.
- [ ] Canonical artefacts: **Sylph Shoes** (the split circle works under any boots, the dedicated item remains to be done), **Linking rings**, **Window passages (*Windowways*)**, **Staffs / wands**.

### Intermediate Milestones *(To be completed as development goes on)*
- [x] **Inhabitants of the islands**: all of them are mages, except the merchants and the nurses; they chase those who steal from their homes.
- [x] **Review against the bible** (0.2.20): force, light, tilt, whirlwinds, regions, Selection, Diamond, Strengthening and shaky rings follow its rules; blocks created by a spell no longer drop anything and disappear even after a crash.
- [x] **Reversed Crushing** (0.2.21): what a spell has crushed takes back its original form, as long as the spell lasts.
- [x] **Concealment and seals without a sigil** (0.2.22): Concealment works at the centre (Borrowshade); without a sigil, the signs act on whatever carries the seal.
- [x] **Silhouettes** (0.2.23): a flower drawn with another sigil gives its shape to the matter (Water Rose, Flowers of Light).
- [x] **Uncrafting** (0.2.24): placed on a reversed Crushing, an item turns back into its materials, depending on its wear; anything enchanted, named or filled is left alone.
- [x] **Uncrafting blocks** (0.2.25): the same for crafted blocks, on the seal and behind it; those of the terrain (tag `witch_atelier:natural`) are spared.
- [x] **New recognition** (0.2.26): symbols are placed on the ink as a whole and judged by their angles and ratios, at any size and angle, for seals and practice alike. It replaces the comparison stroke by stroke. Explained in the [README](../README.md); any change goes through [recognition-bench](../recognition-bench/README.md) first.
- [x] **Sculk hears spells** (0.2.27): a spell that starts emits a vibration of frequency 14, like a teleportation, for sculk sensors, calibrated ones and the Warden.
- [x] **Climate** (0.2.28): biome, height, dimension and weather change the heat, humidity, charge and wind of spells. A mild place changes nothing, so the bench keeps its meaning.
- [x] **Advancements** (0.2.29): a tab of 22, from the first codex to a mastered symbol, by way of flight, doorways and a mage who catches a thief.
- [x] **Grains** (0.2.31): a spell throws grains of its element, which stop at walls or slide along them, and it only acts where they go. The server and the clients work out the same paths by themselves. A closed box protects what is inside.
- [x] **The world answers** (0.2.32): wind opens doors and trapdoors, rings bells, sweeps leaf litter and snow; smoke calms bees, smokes food and hides from monsters; water makes mud, fills sponges and brings a dried ghast back; frost lays snow and, under boots, a path of ice; sand wears stone; a lifted cloud can be walked and bounced on; light burns the undead; lightning draws iron and transforms creatures.
- [x] **Spell detector** (0.2.32): a block that lights up in the color of the element that reaches it and gives a redstone signal, to test spells; `/atelier seal` draws any seal from a command block.
- [x] **Spells that mix** (0.2.33): where the matters of two seals meet, fire and water make steam that hides and lifts, wind carries flames (and real fire) downwind, frost and water raise a wall of ice, and lightning runs through all the water it touches, ponds included.
- [x] **Traces on the ground** (0.2.34): spells leave scorched ground and ash, frost, cracks, puddles or flattened grass where they hit, dense near the seal and stopped by walls. They fade with the climate; chests are marked, ender chests and ink are not; bitter frost raises spikes of ice. Game rule `witch_atelier:spell_traces` turns them off.
- [x] **Tests and test map** (0.2.35): 40 automatic tests made of vanilla test blocks, command blocks and spell detectors (`/test run witch_atelier:*`, or `./gradlew runGameTestServer`), written by `tools`; `/atelier testmap <pos>` lays out a stand with buttons for each thing that only eyes can judge.
- [x] **Test map on vanilla test blocks** (0.2.36): every stand is a test of its own (`witch_atelier:stand/...`), run by its test instance block and judged by eye with a button on its accept block or its fail block. `/atelier testmap <pos>` lays them all out, with the 40 automatic tests beside them. NeoForge never moves tests forward in a normal game, so the mod does it (0.2.37).
- [x] **Detectors with conditions** (0.2.38): the screen of a spell detector sets what it waits for, as lines that must all hold, each with choices of which one is enough, or its contrary. It tells elements, what they do (burn, blow, crush...) and mixtures (steam, carried flames...) apart, now or within a minute.
- [x] **Verdicts at any time** (0.2.38): the buttons of a stand on the test map work after other stands were run and after the world was closed, and can change a verdict.
- [x] **To the next stand** (0.2.39): `/atelier next`, or the Next button of a stand, takes anyone to the next stand of the test map without a verdict.
- [x] **Along with Xaero's maps** (0.2.40): Xaero's Minimap and World Map no longer stop the world as soon as someone joins.
- [x] **Test stands that show their spell** (0.2.41): each one has what its spell acts on, hands out the tools it takes, and says what should happen; the spiral of a slanted jet winds around it
- [x] **Verdicts in one's own words** (0.2.42): `/atelier right`, `wrong` or `improve` followed by a comment, for every player; all of them are kept in a file of the world. The test map is now a mod of its own, that only the server needs
- [x] **Matter in grains** (0.2.43): a block holds 16 x 16 x 16 grains. Spells of Earth and Sand take the mix found in the half sphere behind the seal as their reference, without digging it. Each has a density: 1/64 for a cloud, full for a wall or a pillar. Four Gathering signs reach twice as far, and make a cloud eight times as dense: nobody walks out of it
- [x] **Gathering moisture** (0.2.44): with Water, Billow and Freezing, it takes the moisture of the air, of the rain and of the water around, up to eight times as much next to a lake and nothing in the Nether. Dense water soaks faster and slows, a dense cloud rains, frost turns it to deep snow
- [ ] **Remaining gaps with the bible**: target limits by silhouette (rule 13), which need the removed animal sigils.
- [x] **Mage skins** (0.2.16): each mage wears a player's skin, taken from a list of 221 identifiers (`mage_skins.txt`).
- [x] **Atelier in the forest**: a small, isolated witch's house, with its garden of Silver Trees.
- [ ] **Mage abilities**: give them real spells; for now they hit.
- [x] **Mage Island Towns (*Mage Towns*), 3-storey Shop & Atelier Merchant Profession**:
  - `witch_atelier:mage_town` structure (type `witch_atelier:mage_island`, generated by code): an island in the oceans, with its central tower, its houses and an area that repels monsters.
  - 3-storey mage shop (`starry_shop.nbt`, inspired by *The Starry Sword*) arranged around a large central Silver Tree under a starry glass roof, with inkwells, evaporation flasks, loot chests and a new villager profession, the **Atelier Merchant** (`atelier_merchant`, 5 levels of data-driven trades).
- *(Other features to add before the final projects: new sigils/signs, quests/progression, balancing, etc.)*

### Milestone 5 — Simplified but more realistic physics *(to be finished before Create: Aeronautics)*
Each spell is already summed up in a few quantities (`core/magic/spell/Influence`: force, temperature, humidity, charge, light, weight, purity), but they apply all at once, with durations set separately. Idea: a "pre-Einstein" physics, where everything follows a first-order differential equation, `dX/dt = (X_spell − X) / τ`.
- [ ] Common first-order law in `core` (pure Java), with one `τ` per material (short for a steak, long for stone or netherite).
- [ ] **A temperature of its own for each target** (block, item, creature, armour piece): it tends towards that of the spell, then returns to ambient. It replaces the current cooking and melting durations; the thresholds remain.
- [ ] **Humidity**: you get wet, then dry off; being wet speeds up cooling and conducts lightning.
- [ ] **Thrust**: force against friction, hence a terminal speed that depends on the power of the spell and on the target.
- [ ] **Combined spells**: several spells on the same target add up (Fire + Freezing → balance between the two).
- [ ] Only track what has been touched, and forget it once it is back to ambient (computing cost).
- [ ] Express the force of spells independently of the target, so that `PhysicsForceBridge` can pass it on to a ship as is.

### Spells that change the world

#### 1. Reacting with what Minecraft already has
Done in 0.2.32, see "The world answers" above. Left for later:
- [ ] **Sand** that piles up in layers and buries: this needs Rubble, below.

#### What you see is what acts
Done in 0.2.31, see "Grains" above. Left for later:
- [ ] **Creatures in the way**: grains go through them, so nobody can shelter behind someone else.
- [ ] **Share of power**: a place is either reached or not; standing at the edge should hurt less than in the thick of it.
- [ ] **Far from any player**, spells could throw fewer grains.

#### 2. Spells that mix
Done in 0.2.33, see "Spells that mix" above. Goes on with "Combined spells" in milestone 5.

#### 3. Traces left on the ground
Done in 0.2.34, see "Traces on the ground" above. They are laid over blocks, which stay what they are. Left open:
- [ ] To be decided: whether the strongest spells also break chests open, and whether what they hold then falls out or burns.
- [ ] A hand-drawn sheet (`textures/effect/traces.png`), in place of the one that is computed.

### Rubble: one loose matter for everything that is ground *(planned; the count of grains it needs is there since 0.2.43)*
Today Crushing turns any stone into vanilla gravel, then sand: what it was made of is lost, and dirt simply vanishes. Idea: a single loose block that keeps track of what is in it and flows like a real heap.
- [ ] **Layers**: 1 to 8 per block, like snow. What is ground keeps its volume.
- [ ] **Gravity**: it falls when nothing holds it, and settles on the layers already there.
- [ ] **Flow**: a heap compares its height with that of its neighbours. If one is low enough, a layer slides over to that side, and so on from block to block.
- [ ] **Slope of equilibrium**: below a minimum difference in height, the flow stops. It may depend on the matter (sand spreads more than gravel, gravel more than dirt).
- [ ] **Composition** (`Grains` keeps it for spells, not yet for blocks): shares of granite, dirt, sand and so on (in %). Layers that meet mix, and the total is always kept.
- [ ] **Look**: colour mixed from the composition, over one grey texture per grain size (coarse, fine), to be drawn.
- [ ] **Crushing**: Earth makes rubble instead of gravel and sand, in two grain sizes. Reversed, it rebuilds blocks from the composition.
- [ ] **Other spells**: heat melts it (sand to glass), wind carries layers away, water makes it hold better.
- [ ] **Cost**: only heaps that were disturbed are computed, with a limit per tick; a heap at rest costs nothing.

To be decided:
- whether vanilla sand and gravel stay as they are, or turn into rubble once a spell or a flow touches them;
- what digging it gives: layers that keep their composition, or plain gravel and sand;
- what a mixed heap turns back into: its main matter, or each matter in its share;
- how it lives with the memory of crushed blocks (0.2.21), which is tied to a place while rubble moves.

### Gathering: one rule for every sigil *(started in 0.2.43 with Earth and Sand)*
Rule: Gathering brings what the spell works with from further away, into the same space: the spell is denser. Where there is nothing to bring, it does nothing.
- [x] **Earth, Sand**: the half sphere of ground they draw from is wider, and their clouds are thicker.
- [ ] The density of a cloud should also show: more grains on screen.
- [x] **Water, Cloud, Ice** (0.2.44): moisture of the air and water around. Next to a lake it is plentiful, in the Nether there is none. The lake itself is not drained.
- [x] **First full tour of the test map** (0.2.45): 98 stands judged. Bridges follow the sigil, a full suit of metal is a Faraday cage, the Water Rose makes plants grow, wind blows the flames themselves, whirlwinds turn the way they carry, blindness hides spells, no water left in the Bubble Carriage
- [x] **Test stands that measure themselves** (0.2.46): command blocks read health, effects, speed, blocks and items on 71 of the 98 stands. 52 give their own verdict and also run with the automatic tests, the other 19 show a lamp and leave the looks to players. `/atelier measure` runs them all
- [x] **What the measured stands showed** (0.2.47): monsters of a stand no longer vanish when every player is far away, which is why the charged creeper was never seen. Once a stand is judged its spell stops, at once after a button or a command, and when nobody looks any more after a measure. Wind bends the fire's own flames instead of adding a jet of them. Floating Drops stands on its ring and leaves the middle empty. Light comes out between the slabs of the Glowstone Path. Rain also falls on its own seal.
- [x] **Leaderboard of the beta testers** (0.2.48): in the test mod only. A stand counts once for each player and version: one point for a verdict, three with a reason. Verdict buttons now know who pressed them. Animals of the stands that measure where they end up no longer walk by themselves: some got there without any spell. The analysis of the Serpent's Bed of Sand is in [BED_OF_SAND.md](BED_OF_SAND.md): its rules for nested and linked seals wait for a decision
- [x] **Seals that hand matter over** (0.2.49): seals in the same ring, or linked by strokes, share an inventory of grains. A crushing seal takes out only what its partners need, and Billow with Collection becomes a soft cloud of that ground. The Serpent's Bed of Sand works, on its drawing with two rings: see `BED_OF_SAND.md`.
- [x] **Look of the soft clouds** (0.2.50): smooth and translucent, in the shades of the cubes of Earth, drawn by `tools`. They are solid from the sides, so that auto-jump climbs on them.
- [x] **Size of the soft bed** (0.2.51): set by the scene of the anime. It gushes out in the middle and spreads into a dome, twice as wide as the ring, raised by Columns, out of a share of the ground: with too little of it the dome is smaller. Convergence packs the same grains into less room. Beds side by side make a larger one, and walls hold them in. `/atelier bed`, in the test mod, changes every figure while the game runs.
- [x] **Carn grows** (0.2.52): the mage island is about twice as large, with wide stepped avenues, ring boulevards, squares, quays and market stalls, and islands are further apart. `config/witch_atelier-local.toml` brings the compact one back, and lets the blocks of building mods in when they are installed. Six blocks furnish it, craftable too: vial rack, leaded glass, pen rack, pendant lamp, market crate and dried herbs, drawn by `tools`. Islands already explored stay as they are; one that was only partly explored may not join up.
- [x] **Mage's attire** (0.2.53): pointed hat, mantle, leggings and boots, craftable and dyeable, in shapes of their own (`MageAttireModel`) painted by `tools`. The mages of the island wear them, each in one of eight sets of colours. A spiral staircase with a twisted handrail climbs around the Silver Tree of the shop.
- [x] **Binding and Envelopment** (0.2.54): bound matter sticks to itself and stays where it lands, sand and gravel hold without falling, and falling blocks get caught; matter that wraps runs all over whoever stands in the ring, or over the block when nobody does. The test map keeps the manual stands on the ground and puts the 104 tests that run by themselves on the floors of a tower, 5 x 5 chunks each.
- [x] **Every test of the tower gives its answer** (0.2.55): the game only watches the last test that was started, so the test map takes the others' answers itself, and gives up after a while
- [x] **Each manual stand has its own chunks** (0.2.56): `/atelier right`, `wrong` and `improve` judge the stand on whose plot the player is, no longer the closest one
- [x] **What to look for follows the player** (0.2.57): the text of a stand is above the hotbar of whoever is on its plot
- [x] **Silverwood steps and railings apart** (0.2.58): steps are bare, and a railing goes on any side with a right click. Railings follow the steps around by themselves. Steps placed before lose theirs
- [x] **Vial racks hold real ink** (0.2.59): nine bottles that can be put in, swapped and taken out, and that hoppers and comparators know about. Racks placed before are empty
- [x] **Blocks carry heat and lightning** (0.2.71): each block has a heat resistance, a heat capacity and an electric resistance, in [data maps](../docs/COMMANDS.md#heat-and-electricity). Metal carries the heat or the cold of a spell to its far end, lightning runs through it and heats it, and a hot or frozen floor hurts, less so with boots. Observer goggles and `/atelier debug` show it all
- [x] **Zozah Peninsula** (after 0.2.71): a world type with the geography of the manga, one Carn and one Dadah Range. Also Beastward Spires, whose seal keeps monsters away once repaired, and three blocks: Beastward Tablet, Floatglow Lamp and Glowstone Path. Described in [Playing](../docs/PLAYING.md#the-zozah-peninsula)
- [ ] *Vapor Bubble* (Water, Gathering, Wind, Columns, Cooling) can now be added to the known spells.
- [ ] **Fire, Light, Lightning, Wind**: to be decided: heat, light, charge and air around, or nothing at all.
- [ ] **Collection**: how it differs is not known from the books. For now it sends items into the container under the seal.

### To do later (Final Milestone) — Create: Aeronautics & Forbidden Magic
#### Create & Create: Aeronautics integration
*Prerequisite: Milestone 5 (simplified physics).*
- [ ] Physics abstraction layer (`PhysicsForceBridge`) decoupling the spells from the physics engine (vanilla / Create contraptions / **Create: Aeronautics** Sable *subworlds*).
- [ ] Support for **moving blocks**: transfer of the ink layers when a ship is assembled or a *gantry* / *bearing* moves (already done for pistons).
- [ ] **Key aeronautical spells**:
  - *Floating* → local gravity reduction/cancellation on the ship.
  - *Levitation* → directed lift.
  - *Stability / Level planes* → magical anti-roll/pitch gyroscope.
  - *Wind + Column* → vectored thrusters (thrust proportional to the size of the frame, oriented in the rotated frame of reference of the ship).
  - *Water/Air + Envelopment* → underwater air bubble (*Bubble Carriage*) or hull shield.
- [ ] **Create logistics**: automatic re-inking of glyphs through silver ink pipes/nozzles, mechanical switches with a *Split Frame* (a piston closes or opens one side of the square).

#### Forbidden Magic *(to be defined later)*
- [ ] Design and implementation postponed, in order to stay faithful to the work without spoiling the rest of the story.
