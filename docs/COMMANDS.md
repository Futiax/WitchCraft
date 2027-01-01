# Commands, settings and data packs

Written for 0.2.71. Unless told otherwise, commands are for operators (game masters) and command blocks.

- [Spells](#spells)
- [Mastery](#mastery)
- [Test map](#test-map)
- [Game rule](#game-rule)
- [Settings](#settings)
- [Data packs](#data-packs)

## Spells

| Command | What it does |
| :--- | :--- |
| `/atelier spell <spell>` | Draws one of the 42 reference spells on the face you look at, up to 20 blocks away |
| `/atelier spell <spell> boots` | Draws it under the boots you hold or wear |
| `/atelier bench [spell]` | Tells how far our magic is from what the wiki describes, for one spell or all |
| `/atelier seal <pos> <face> <drawing>` | Draws any seal, without a player. Ink already there is wiped off first |
| `/atelier debug <pos>` | Tells everything about a block: temperature, current, and the spells that reach it |
| `/atelier debug <pos> temperature\|current\|voltage\|power` | Gives one number as its result, for command blocks: °C, A, V or W |

### Writing a drawing

`<drawing>` is a sigil, the radius of the ring in pixels if needed, then signs:

| Written | Means |
| :--- | :--- |
| `fire` | the sigil alone, in the smallest ring that fits |
| `fire 40` | a ring of radius 40. A block is 32 pixels wide |
| `fire 40 columns` | four Columns around the sigil, facing it |
| `columns:<facing>` | turned another way: `inwards` (the default), `outwards`, `sideways`, `slanted`, `together`... |
| `columns*2` | two of them instead of four, up to 12 |
| `columns@0/4` | a single one, at place 0 out of 4, from the top and clockwise |
| `spell:<id>` | one of the reference spells, and nothing else |

```mcfunction
/atelier seal ~ ~-1 ~ up fire 40 columns:inwards*2
```

Identifiers are those of `/atelier mastery list`. `<face>` is `up`, `down`, `north`, `south`, `east` or `west`.

## Mastery

`/mastery` is short for `/atelier mastery`. `<symbol>` is an identifier, or `*` for all. Without `[targets]`, it is about yourself.

| Command | What it does |
| :--- | :--- |
| `/mastery list [category]` | Lists the symbols. **For everyone** |
| `/mastery get [symbol] [target]` | Shows a mastery. **For everyone** |
| `/mastery discover <symbol> [targets]` | Adds symbols to the codex |
| `/mastery forget <symbol> [targets]` | Takes them out. The five starting ones stay |
| `/mastery level <symbol> <0-5> [targets]` | Sets the stage |
| `/mastery set <symbol> <0-100> [targets]` | Sets the percentage |
| `/mastery add <symbol> <-100-100> [targets]` | Changes the percentage |
| `/mastery perfect [symbol] [targets]` | Full mastery, and automatic drawing at full speed |
| `/mastery reset <symbol> [targets]` | Back to nothing |

## Test map

These come with the separate [`testmap`](../testmap) mod, that only the server needs.

| Command | What it does |
| :--- | :--- |
| `/atelier testmap <pos>` | Lays the map out |
| `/atelier measure` | Runs every stand that gives its own verdict |
| `/atelier count <from> <to> <block>` | Counts the blocks of a kind, for command blocks |
| `/atelier bed [<variable> <value>\|reset]` | Shows or changes the [shape of the soft bed](../reference/BED_OF_SAND.md#size-of-the-bed) until the server stops |
| `/atelier next` | Goes to the next stand without a verdict. **For everyone** |
| `/atelier right [comment]` | Judges the stand you are at. **For everyone** |
| `/atelier wrong [comment]` | The same. **For everyone** |
| `/atelier improve <comment>` | The same, and the comment is required. **For everyone** |
| `/atelier testers` | Lists who helped the most. **For everyone** |

Verdicts are kept in `witch_atelier_verdicts.tsv` and points in `witch_atelier_testers.tsv`, both in the folder of the world. Copy the second one to the next world to keep the points.

## Game rule

`witch_atelier:spell_traces` (on by default): whether spells leave marks on what they hit.

```mcfunction
/gamerule witch_atelier:spell_traces false
```

## Settings

`config/witch_atelier-local.toml` is about the generation of mage islands. Islands that are already explored stay as they are, and one that is only partly explored may not join up.

| Setting | Default | What it does |
| :--- | :--- | :--- |
| `worldgen.mage_island.enlargedIsland` | `true` | The large Carn, about 200 blocks wide. `false` brings back the compact one, about 134 |
| `worldgen.mage_island.useModCompatBlocks` | `true` | Builds with the blocks of building mods, when they are installed |
| `worldgen.mage_island.mod_compat.*` | `true` | The same for one mod: `buildersDelight`, `supplementaries`, `quark`, `chipped`, `create`, `macaws`, `decorativeBlocks`, `handcrafted`, `anotherFurniture`, `farmersDelight` |

## Data packs

### Heat and electricity

How blocks, fluids and boots carry heat and lightning is in three data maps:

| File, in `data/witch_atelier/data_maps/` | Value |
| :--- | :--- |
| `block/matter.json`, `fluid/matter.json` | An object, with the fields below |
| `item/heat_transfer.json` | For boots: share of the heat of the ground that they let through, from 0 to 1 |

| Field of `matter` | Unit | If it is missing |
| :--- | :--- | :--- |
| `heat_resistance` | for one block. 5 or less is followed from block to block | lets no heat through |
| `heat_capacity` | MJ per degree, for one block | 2 |
| `electric_resistance` | ohms, for one block. Water is 1 | lets no lightning through |
| `cooling` | what the blocks around a fluid lose to it | 0 |
| `max_temperature` | °C that it does not go over, such as 100 for water | none |

```json
{
  "values": {
    "minecraft:copper_block": {"heat_resistance": 0.1, "heat_capacity": 3.4, "electric_resistance": 0.25}
  }
}
```

This is the value that the mod gives to copper. To see them all in game, turn on the advanced tooltips (F3 + H), or wear the *observer goggles*, which have no recipe:

```mcfunction
/give @s witch_atelier:observer_goggles
```

### Advancements

The trigger `witch_atelier:deed` takes the name of a `deed`:

```json
{"trigger": "witch_atelier:deed", "conditions": {"deed": "flight"}}
```

Those of the mod use `seal`, `burst`, `element/<sigil>`, `nested`, `linked`, `grind`, `take_apart`, `soles`, `flight`, `hidden`, `doorway`, `nether`, `storm`, `discovery`, `practice`, `mastery` and `caught`.

### Uncrafting

Blocks in the tag `witch_atelier:natural` are spared by seals that take crafted blocks apart.

### Sculk

A spell that starts emits a vibration of frequency 14, which a calibrated sculk sensor can pick out.
