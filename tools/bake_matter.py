#!/usr/bin/env python3
"""Estimates how each vanilla block lets heat and electricity through, for data_maps/block/matter.json.

Heat resistance is 40 over the conductivity of the real thing, in W/(m.K), and heat capacity is that of a cubic metre, in MJ/K.
Electric resistance is on a scale where a block of water is 1 ohm: lightning gets through 12 of them, see Current.

Usage: bake_matter.py <minecraft client jar>
"""
import json
import re
import sys
import zipfile
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/data/witch_atelier/data_maps/block/matter.json"
K, M, G, T = 1e3, 1e6, 1e9, 1e12

# conductivity, capacity, ohms
STONE = (2.5, 2.2, 100 * K)
WOOD = (0.15, 1.2, 1 * M)
DIRT = (1.0, 2.0, 50)
LEAVES = (0.1, 0.8, 500)
PLANT = (0.3, 1.5, 200)
WOOL = (0.04, 0.2, 1 * G)
GLASS = (1.0, 2.1, 1 * T)
# For blocks of other mods too
TAGS = [("minecraft:mineable/pickaxe", STONE), ("minecraft:mineable/axe", WOOD), ("minecraft:mineable/shovel", DIRT), ("minecraft:mineable/hoe", LEAVES),
        ("minecraft:leaves", LEAVES), ("minecraft:saplings", PLANT), ("minecraft:flowers", PLANT), ("minecraft:crops", PLANT),
        ("minecraft:wool", WOOL), ("minecraft:wool_carpets", WOOL), ("c:glass_blocks", GLASS), ("c:glass_panes", GLASS)]

# These do as metals, see METALS
METAL = r"(?!raw_).*copper(?!.*(ore|torch|raw)).*|.*lightning_rod|(gold|iron|diamond)_block|.*anvil|.*cauldron|iron_(bars|chain|door|trapdoor)|hopper|(heavy|light)_weighted_pressure_plate"
# Neither matter nor anything to look at, or known as a fluid
NOTHING = r"(cave_|void_)?air|barrier|light|structure_void|moving_piston|water|lava|bubble_column|(soul_)?fire|end_portal|end_gateway|nether_portal|(glow_)?item_frame"
# The first that fits
RULES = [
    (r".*_ore|raw_.*_block|ancient_debris", (4.0, 2.8, 1 * K)),
    (r"coal_block", (0.3, 1.2, 100)),
    (r"redstone_block", (3.0, 2.0, 20)),
    (r"emerald_block", (4.0, 2.2, 1 * G)),
    (r"lapis_block", (1.5, 2.3, 10 * M)),
    (r".*quartz.*|.*amethyst.*", (6.5, 2.0, 1 * T)),
    (r".*obsidian.*|respawn_anchor", (1.3, 2.2, 100 * M)),
    (r".*(deepslate|basalt|blackstone).*", (2.0, 2.5, 200 * K)),
    (r".*(granite|diorite|andesite).*", (2.8, 2.2, 500 * K)),
    (r".*(tuff|calcite|dripstone|sulfur|cinnabar|soulshale).*", (1.2, 1.8, 50 * K)),
    (r".*sandstone.*", (2.0, 1.9, 20 * K)),
    (r"magma_block", (1.5, 2.8, 500)),
    (r"netherrack|.*nylium", (0.8, 1.6, 50 * K)),
    (r".*snow_brick.*|snow|snow_block|powder_snow", (0.2, 0.6, 1 * M)),
    (r"(blue_|packed_|frosted_|brittle_)?ice|chiseled_packed_ice|ice_crystal|icicle", (2.2, 1.9, 1 * M)),
    (r"packed_mud|mud_brick.*", (0.7, 1.6, 5 * K)),
    (r".*concrete_powder|.*sand|soul_soil", (0.3, 1.3, 1 * K)),
    (r".*concrete", (1.7, 2.1, 10 * K)),
    (r"(?!.*(stone|prismarine)).*(brick|terracotta).*|decorated_pot|flower_pot", (0.8, 1.6, 1 * M)),
    (r".*prismarine.*|sea_lantern", (2.0, 2.2, 10 * K)),
    (r"clay|mud|muddy_mangrove_roots", (1.3, 2.9, 15)),
    (r".*gravel", (0.7, 1.6, 5 * K)),
    (r".*coral.*", (1.0, 2.0, 500)),
    (r"bone_block|.*(_head|_skull)", (0.5, 1.6, 100 * K)),
    (r"(powered_|detector_|activator_)?rail", (5.0, 2.0, 100)),
    # Taken for an alloy of gold and platinum, which conducts far worse than either
    (r"netherite_block", (25.0, 2.7, 1.5)),
    (r"(soul_)?lantern|bell|spawner|trial_spawner|vault|heavy_core", (15.0, 3.5, 2)),
    (r".*(glass|glass_pane)|beacon|glowstone|redstone_lamp|.*froglight|end_rod", GLASS),
    (r"wet_sponge", (0.6, 3.5, 15)),
    (r"sponge|cobweb|.*wool(_slab|_stairs)?|.*carpet|.*bed|scaffolding|hay_block|dried_ghast|target", WOOL),
    (r"(honey|slime|honeycomb|resin)_(block|clump)", (0.3, 2.2, 10 * K)),
    (r".*candle.*|cake", (0.25, 1.8, 100 * M)),
    (r"tnt|.*torch|lever|tripwire.*", WOOD),
    (r"repeater|comparator|redstone_wire", (2.0, 2.0, 50)),
    (r"bedrock|end_portal_frame|.*command_block|jigsaw|structure_block|test_.*|dragon_egg", STONE),
    (r"shulker_box|.*_shulker_box", (0.2, 1.5, 1 * M)),
    (r".*(_egg|spawn)|.*sculk.*|.*moss.*|.*wart_block|shroomlight|dried_kelp_block", PLANT),
]
# Of this mod, for those that no tag tells about
OWN = {"atelier_lattice_glass": GLASS, "spell_detector": STONE} | dict.fromkeys((
    "azuremoon_flower blaze_bean carapace_yam climbing_dewberry diadem_herb dried_herb_bundle guard_briar honeytree_bulb horncaps millflower mountain_apple "
    "seabriar silverwood_branch_mature silverwood_branch_young sleeping_willow thornbark tranquileaf willowgrape").split(), PLANT)
# Heat resistance, capacity, ohms, as the game wants them: not quite real, for the spells to go as far as they should
COPPER = (0.1, 3.4, 0.25)
IRON = (0.5, 3.5, 0.5)
METALS = [("#c:storage_blocks/copper", COPPER), ("#c:storage_blocks/gold", (0.15, 2.5, 0.25)), ("#c:storage_blocks/iron", IRON),
          ("#c:storage_blocks/diamond", (0.05, 1.8, 10 * T)), ("#minecraft:anvil", IRON), ("#minecraft:cauldrons", IRON)]


def entry(heat, capacity, ohms):
    return {"heat_resistance": heat, "heat_capacity": capacity, "electric_resistance": ohms}


def estimate(conductivity, capacity, ohms):
    assert (40 / conductivity <= 5) == (ohms <= 12), "metals conduct both heat and lightning, and nothing else does"
    return entry(float("%.2g" % (40 / conductivity)), capacity, ohms)


def main():
    with zipfile.ZipFile(sys.argv[1]) as jar:
        names = [name for name in jar.namelist() if name.endswith(".json")]
        blocks = sorted(Path(name).stem for name in names if name.startswith("assets/minecraft/blockstates/"))

        def members(tag):
            path = "data/minecraft/tags/block/%s.json" % tag.split(":")[1]
            if not tag.startswith("minecraft:") or path not in names:
                return set()
            values = [value if isinstance(value, str) else value["id"] for value in json.loads(jar.read(path))["values"]]
            return set().union(*(members(value[1:]) if value[0] == "#" else {value.split(":")[1]} for value in values))

        tagged = {}
        for tag, matter in TAGS:
            tagged |= dict.fromkeys(members(tag), matter)
    # The last one that names a block wins
    values = {"#" + tag: estimate(*matter) for tag, matter in TAGS}
    for block in blocks:
        if re.fullmatch(NOTHING, block) or re.fullmatch(METAL, block):
            continue
        matter = next((matter for rule, matter in RULES if re.fullmatch(rule, block)), tagged.get(block, PLANT))
        if matter != tagged.get(block):
            values["minecraft:" + block] = estimate(*matter)
    values |= {"witch_atelier:" + block: estimate(*matter) for block, matter in OWN.items()}
    old = json.loads(OUT.read_text())["values"]
    values |= {name: entry(*matter) for name, matter in METALS}
    # What METAL leaves out is named here
    for block in blocks:
        name = "minecraft:" + block
        if re.fullmatch(METAL, block) and not re.fullmatch(r"(gold|iron|diamond)_block|.*anvil|.*cauldron", block):
            values.pop(name, None)
            values[name] = entry(0.15, 2.5, 0.25) if block == "light_weighted_pressure_plate" else entry(*(COPPER if "copper" in block or "lightning" in block else IRON))
    lines = ["    %s: %s" % (json.dumps(name), json.dumps(matter)) for name, matter in values.items()]
    OUT.write_text('{\n  "values": {\n' + ",\n".join(lines) + "\n  }\n}\n")
    lost = [name for name, matter in old.items() if matter.get("electric_resistance", 99) < 12 and {**matter} != values.get(name)]
    print(len(values), "entries; metals that changed:", lost)
    print("fallback:", " ".join(b for b in blocks if b not in tagged and not any(re.fullmatch(r, b) for r in (NOTHING, METAL, *(rule for rule, _ in RULES)))))


main()
