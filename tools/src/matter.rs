//! Estimates how each vanilla block lets heat and electricity through, for data_maps/block/matter.json.
//!
//! Heat resistance is 40 over the conductivity of the real thing, in W/(m.K), and heat capacity is that of a cubic metre, in MJ/K.
//! Electric resistance is on a scale where a block of water is 1 ohm: lightning gets through 12 of them, see Current.

use crate::common::{number, Out, DATA};
use crate::minecraft::Minecraft;
use fancy_regex::Regex;
use serde_json::{json, Map, Value};
use std::collections::{BTreeSet, HashMap};

const K: f64 = 1e3;
const M: f64 = 1e6;
const G: f64 = 1e9;
const T: f64 = 1e12;

/// Conductivity, capacity, ohms
type Matter = [f64; 3];

const STONE: Matter = [2.5, 2.2, 100.0 * K];
const WOOD: Matter = [0.15, 1.2, M];
const DIRT: Matter = [1.0, 2.0, 50.0];
const LEAVES: Matter = [0.1, 0.8, 500.0];
const PLANT: Matter = [0.3, 1.5, 200.0];
const WOOL: Matter = [0.04, 0.2, G];
const GLASS: Matter = [1.0, 2.1, T];
/// For blocks of other mods too
const TAGS: [(&str, Matter); 12] = [
    ("minecraft:mineable/pickaxe", STONE),
    ("minecraft:mineable/axe", WOOD),
    ("minecraft:mineable/shovel", DIRT),
    ("minecraft:mineable/hoe", LEAVES),
    ("minecraft:leaves", LEAVES),
    ("minecraft:saplings", PLANT),
    ("minecraft:flowers", PLANT),
    ("minecraft:crops", PLANT),
    ("minecraft:wool", WOOL),
    ("minecraft:wool_carpets", WOOL),
    ("c:glass_blocks", GLASS),
    ("c:glass_panes", GLASS),
];
/// These do as metals, see METALS
const METAL: &str = r"(?!raw_).*copper(?!.*(ore|torch|raw)).*|.*lightning_rod|(gold|iron|diamond)_block|.*anvil|.*cauldron|iron_(bars|chain|door|trapdoor)|hopper|(heavy|light)_weighted_pressure_plate";
/// Neither matter nor anything to look at, or known as a fluid
const NOTHING: &str = r"(cave_|void_)?air|barrier|light|structure_void|moving_piston|water|lava|bubble_column|(soul_)?fire|end_portal|end_gateway|nether_portal|(glow_)?item_frame";
/// The first that fits
const RULES: [(&str, Matter); 37] = [
    (r".*_ore|raw_.*_block|ancient_debris", [4.0, 2.8, K]),
    (r"coal_block", [0.3, 1.2, 100.0]),
    (r"redstone_block", [3.0, 2.0, 20.0]),
    (r"emerald_block", [4.0, 2.2, G]),
    (r"lapis_block", [1.5, 2.3, 10.0 * M]),
    (r".*quartz.*|.*amethyst.*", [6.5, 2.0, T]),
    (r".*obsidian.*|respawn_anchor", [1.3, 2.2, 100.0 * M]),
    (r".*(deepslate|basalt|blackstone).*", [2.0, 2.5, 200.0 * K]),
    (r".*(granite|diorite|andesite).*", [2.8, 2.2, 500.0 * K]),
    (r".*(tuff|calcite|dripstone|sulfur|cinnabar|soulshale).*", [1.2, 1.8, 50.0 * K]),
    (r".*sandstone.*", [2.0, 1.9, 20.0 * K]),
    (r"magma_block", [1.5, 2.8, 500.0]),
    (r"netherrack|.*nylium", [0.8, 1.6, 50.0 * K]),
    (r".*snow_brick.*|snow|snow_block|powder_snow", [0.2, 0.6, M]),
    (r"(blue_|packed_|frosted_|brittle_)?ice|chiseled_packed_ice|ice_crystal|icicle", [2.2, 1.9, M]),
    (r"packed_mud|mud_brick.*", [0.7, 1.6, 5.0 * K]),
    (r".*concrete_powder|.*sand|soul_soil", [0.3, 1.3, K]),
    (r".*concrete", [1.7, 2.1, 10.0 * K]),
    (r"(?!.*(stone|prismarine)).*(brick|terracotta).*|decorated_pot|flower_pot", [0.8, 1.6, M]),
    (r".*prismarine.*|sea_lantern", [2.0, 2.2, 10.0 * K]),
    (r"clay|mud|muddy_mangrove_roots", [1.3, 2.9, 15.0]),
    (r".*gravel", [0.7, 1.6, 5.0 * K]),
    (r".*coral.*", [1.0, 2.0, 500.0]),
    (r"bone_block|.*(_head|_skull)", [0.5, 1.6, 100.0 * K]),
    (r"(powered_|detector_|activator_)?rail", [5.0, 2.0, 100.0]),
    // Taken for an alloy of gold and platinum, which conducts far worse than either
    (r"netherite_block", [25.0, 2.7, 1.5]),
    (r"(soul_)?lantern|bell|spawner|trial_spawner|vault|heavy_core", [15.0, 3.5, 2.0]),
    (r".*(glass|glass_pane)|beacon|glowstone|redstone_lamp|.*froglight|end_rod", GLASS),
    (r"wet_sponge", [0.6, 3.5, 15.0]),
    (r"sponge|cobweb|.*wool(_slab|_stairs)?|.*carpet|.*bed|scaffolding|hay_block|dried_ghast|target", WOOL),
    (r"(honey|slime|honeycomb|resin)_(block|clump)", [0.3, 2.2, 10.0 * K]),
    (r".*candle.*|cake", [0.25, 1.8, 100.0 * M]),
    (r"tnt|.*torch|lever|tripwire.*", WOOD),
    (r"repeater|comparator|redstone_wire", [2.0, 2.0, 50.0]),
    (r"bedrock|end_portal_frame|.*command_block|jigsaw|structure_block|test_.*|dragon_egg", STONE),
    (r"shulker_box|.*_shulker_box", [0.2, 1.5, M]),
    (r".*(_egg|spawn)|.*sculk.*|.*moss.*|.*wart_block|shroomlight|dried_kelp_block", PLANT),
];
/// Of this mod, for those that no tag tells about
const OWN: [(&str, Matter); 2] = [("atelier_lattice_glass", GLASS), ("spell_detector", STONE)];
const OWN_PLANTS: [&str; 18] = [
    "azuremoon_flower", "blaze_bean", "carapace_yam", "climbing_dewberry", "diadem_herb", "dried_herb_bundle",
    "guard_briar", "honeytree_bulb", "horncaps", "millflower", "mountain_apple", "seabriar",
    "silverwood_branch_mature", "silverwood_branch_young", "sleeping_willow", "thornbark", "tranquileaf", "willowgrape",
];
/// Heat resistance, capacity, ohms, as the game wants them: not quite real, for the spells to go as far as they should
const COPPER: Matter = [0.1, 3.4, 0.25];
const GOLD: Matter = [0.15, 2.5, 0.25];
const IRON: Matter = [0.5, 3.5, 0.5];
const METALS: [(&str, Matter); 6] = [("#c:storage_blocks/copper", COPPER), ("#c:storage_blocks/gold", GOLD), ("#c:storage_blocks/iron", IRON),
    ("#c:storage_blocks/diamond", [0.05, 1.8, 10.0 * T]), ("#minecraft:anvil", IRON), ("#minecraft:cauldrons", IRON)];
/// Those of METAL that METALS already tells about
const TAGGED_METAL: &str = r"(gold|iron|diamond)_block|.*anvil|.*cauldron";

fn whole(rule: &str) -> Regex {
    Regex::new(&format!("^(?:{rule})$")).unwrap()
}

fn entry([heat, capacity, ohms]: Matter) -> Value {
    json!({"heat_resistance": number(heat), "heat_capacity": number(capacity), "electric_resistance": number(ohms)})
}

fn estimate([conductivity, capacity, ohms]: Matter) -> Value {
    let heat = 40.0 / conductivity;
    assert_eq!(heat <= 5.0, ohms <= 12.0, "metals conduct both heat and lightning, and nothing else does");
    entry([format!("{heat:.1e}").parse().unwrap(), capacity, ohms])
}

/// Vanilla blocks of a tag, and of those inside it. Nothing for the tags of NeoForge.
fn members(minecraft: &mut Minecraft, tag: &str, found: &mut BTreeSet<String>) {
    let Some(name) = tag.strip_prefix("minecraft:") else { return };
    let Some(content) = minecraft.json(&format!("data/minecraft/tags/block/{name}.json")) else { return };
    for value in content["values"].as_array().unwrap() {
        let value = value.as_str().or(value["id"].as_str()).unwrap();
        match value.strip_prefix('#') {
            Some(inner) => members(minecraft, inner, found),
            None => { found.insert(value.split(':').nth(1).unwrap().to_string()); }
        }
    }
}

pub fn bake(out: &mut Out) {
    let mut minecraft = Minecraft::open(out);
    let blocks = minecraft.blocks();
    // The last tag that names a block wins
    let mut tagged: HashMap<String, Matter> = HashMap::new();
    for (tag, matter) in TAGS {
        let mut found = BTreeSet::new();
        members(&mut minecraft, tag, &mut found);
        tagged.extend(found.into_iter().map(|block| (block, matter)));
    }
    let (nothing, metal, tagged_metal) = (whole(NOTHING), whole(METAL), whole(TAGGED_METAL));
    let rules = RULES.map(|(rule, matter)| (whole(rule), matter));
    let fits = |rule: &Regex, block: &str| rule.is_match(block).unwrap();

    let mut values: Map<String, Value> = TAGS.iter().map(|(tag, matter)| (format!("#{tag}"), estimate(*matter))).collect();
    let mut unknown = Vec::new();
    for block in blocks.iter().filter(|block| !fits(&nothing, block) && !fits(&metal, block)) {
        let rule = rules.iter().find(|(rule, _)| fits(rule, block)).map(|(_, matter)| *matter);
        let known = tagged.get(block).copied();
        if rule.or(known).is_none() {
            unknown.push(block.as_str());
        }
        let matter = rule.or(known).unwrap_or(PLANT);
        if known != Some(matter) {
            values.insert(format!("minecraft:{block}"), estimate(matter));
        }
    }
    for (block, matter) in OWN.into_iter().chain(OWN_PLANTS.map(|plant| (plant, PLANT))) {
        values.insert(format!("witch_atelier:{block}"), estimate(matter));
    }
    values.extend(METALS.map(|(tag, matter)| (tag.to_string(), entry(matter))));
    for block in blocks.iter().filter(|block| fits(&metal, block) && !fits(&tagged_metal, block)) {
        let matter = if block == "light_weighted_pressure_plate" { GOLD } else if block.contains("copper") || block.contains("lightning") { COPPER } else { IRON };
        values.insert(format!("minecraft:{block}"), entry(matter));
    }

    // One block a line
    let lines: Vec<String> = values.iter().map(|(name, matter)| {
        let fields: Vec<String> = matter.as_object().unwrap().iter().map(|(field, value)| format!("\"{field}\": {value}")).collect();
        format!("    \"{name}\": {{{}}}", fields.join(", "))
    }).collect();
    let text = format!("{{\n  \"values\": {{\n{}\n  }}\n}}\n", lines.join(",\n"));
    out.json_as(&format!("{DATA}/witch_atelier/data_maps/block/matter.json"), &json!({"values": values}), &text);
    println!("Taken for plants, as no rule and no tag names them: {}", unknown.join(" "));
}
