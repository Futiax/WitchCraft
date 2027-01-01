//! Tests that check themselves.
//!
//! Coordinates are those of the arena: x 0 to 8, z 2 to 12, and y 0 is the ground. The console stands behind the wall at z 0:
//! START draws the seals and wakes the command blocks that watch, which set off ACCEPT or FAIL.

use super::nbt::map;
use super::structure::{plain, At, Block, Structure};
use super::{DETECTOR, STONE};
use fancy_regex::Regex;

pub struct Test {
    pub name: String,
    pub arena: Structure,
    pub ticks: i32,
}

/// What most tests do without.
struct More {
    /// A condition of /execute, as what is accepted
    fail: Option<String>,
    /// Why it failed
    message: &'static str,
    blocks: Vec<(At, Block)>,
    /// Commands to run first, after the seals
    setup: Vec<String>,
    ground: &'static str,
    /// Tenths of 8 ticks between what is awaited and success, for what must not happen
    wait: i32,
    ticks: i32,
    /// Where a signal means failure
    blocked: Vec<At>,
    /// Commands to repeat all along, two at most
    then: Vec<String>,
}

impl Default for More {
    fn default() -> Self {
        More { fail: None, message: "", blocks: Vec::new(), setup: Vec::new(), ground: STONE, wait: 0, ticks: 600, blocked: Vec::new(), then: Vec::new() }
    }
}

fn run(condition: &str, then: &str) -> String {
    // After `positioned`, places count from there: go back before the end
    let back = Regex::new("positioned <<([^>]+)>>").unwrap().captures(condition).unwrap().map_or(String::new(), |at| format!(" positioned <<back {}>>", &at[1]));
    format!("execute {condition}{back} run {then}")
}

fn empty(ground: &str) -> Structure {
    let mut a = Structure::new([9, 10, 13], -1);
    for x in 0..9 {
        for z in 0..13 {
            a.set((x, -1, z), plain(STONE));
            a.set((x, 0, z), plain(if z > 1 { ground } else { STONE }));
        }
        (1..6).for_each(|y| a.set((x, y, 1), plain(STONE)));
    }
    (1..9).for_each(|x| a.set((x, 2, 0), plain(STONE)));
    a
}

/// accept: conditions of /execute. Any of them will do, and then there is no room for a failure.
fn test(all: &mut Vec<Test>, name: &str, seals: &[(&str, &str)], accept: &[String], more: More) {
    const REPEATING: &str = "repeating_command_block";
    let mut a = empty(more.ground);
    more.blocks.into_iter().for_each(|(at, block)| a.set(at, block));
    more.blocked.into_iter().for_each(|at| a.test_block(at, "fail", more.message));
    a.test_block((0, 1, 0), "start", "");
    let mut start: Vec<String> = seals.iter().map(|(place, drawing)| format!("atelier seal {place} {drawing}")).collect();
    start.extend(more.setup);
    assert!(start.len() <= 5, "{name}");
    a.chain((0, 1, 1), "command_block", &start);
    a.command((0, 2, 0), "setblock <4,1,0> minecraft:redstone_block", "command_block", false);
    assert!(accept.len() == 1 || more.fail.is_none() && accept.len() <= 4, "{name}");
    for (at, condition) in [(3, 1, 0), (4, 2, 0), (4, 1, 1), (5, 1, 0)].into_iter().zip(accept) {
        a.command(at, &run(condition, "setblock <1,3,0> minecraft:redstone_block"), REPEATING, false);
    }
    assert!(accept.len() + more.then.len() <= 4 && more.then.len() <= 2 && (more.then.is_empty() || accept.len() < 3), "{name}");
    for (at, text) in [(4, 1, 1), (4, 2, 0)].into_iter().zip(&more.then) {
        a.command(at, text, REPEATING, false);
    }
    for i in 0..more.wait {
        a.set((2 + i, 3, 0), plain("minecraft:repeater[facing=west,delay=4,locked=false,powered=false]"));
    }
    a.test_block((2 + more.wait, 3, 0), "accept", "");
    if let Some(fail) = more.fail {
        a.command((5, 1, 0), &run(&fail, "setblock <7,1,0> minecraft:redstone_block"), REPEATING, false);
        a.test_block((8, 1, 0), "fail", more.message);
    }
    all.push(Test { name: name.into(), arena: a, ticks: more.ticks });
}

const MIDDLE: &str = "<4,0,7> up";

/// A detector with a condition: lines joined by &, choices by |, ! for the contrary. It remembers for that many ticks.
pub fn waiting(condition: &str, memory: i32, block: &str) -> Block {
    (block.into(), Some(map! {"id": DETECTOR, "condition": condition, "memory": memory}))
}

fn felt(at: &str) -> String {
    format!("if block <{at}> {DETECTOR}[powered=true]")
}

fn block(at: &str, what: &str) -> String {
    format!("if block <{at}> minecraft:{what}")
}

pub fn all() -> Vec<Test> {
    let mut tests = Vec::new();
    let t = &mut tests;
    collisions(t);
    answers(t);
    meetings(t);
    conduction(t);
    detectors(t);
    tests
}

/// The wall from which jets leave.
fn wall() -> Vec<(At, Block)> {
    (1..4).flat_map(|y| (6..9).map(move |z| ((0, y, z), plain(STONE)))).collect()
}

/// Over the seal, a room with a detector in it. Closed, nothing gets in. Without its floor, the spell does, which shows that it reaches that far.
fn collisions(t: &mut Vec<Test>) {
    let open = format!("{DETECTOR}[open=true]");
    for element in ["fire", "water", "wind", "whorling_wind", "freezing", "lightning", "light", "smoke", "billow", "sand"] {
        let drawing = format!("{element} 24 columns:inwards");
        let ground = if element == "sand" { "minecraft:sand" } else { STONE };
        let room = |floor: &[At]| -> Vec<(At, Block)> {
            let sides = [(3, 4, 7), (5, 4, 7), (4, 4, 6), (4, 4, 8), (4, 5, 7)];
            std::iter::once(((4, 4, 7), plain(DETECTOR))).chain(floor.iter().copied().chain(sides).map(|at| (at, plain(STONE)))).collect()
        };
        test(t, &format!("closed_room_{element}"), &[(MIDDLE, &drawing)], &[felt("4,1,7")], More { message: "The spell went through the wall", ground, wait: 5,
            blocks: [room(&[(4, 3, 7)]), vec![((4, 1, 7), plain(&open))]].concat(), blocked: vec![(4, 5, 7)], ..More::default() });
        test(t, &format!("open_room_{element}"), &[(MIDDLE, &drawing)], &[felt("4,4,7")], More { ground, blocks: room(&[]), ..More::default() });
    }
    let jet = [("<0,2,7> east", "wind 24 columns:inwards")];
    test(t, "jet_reaches", &jet, &[felt("7,2,7")], More { blocks: [wall(), vec![((7, 2, 7), plain(DETECTOR))]].concat(), ..More::default() });
    let stop: Vec<(At, Block)> = (1..9).flat_map(|y| (2..13).map(move |z| ((6, y, z), plain(STONE)))).collect();
    test(t, "jet_stops_at_wall", &jet, &[felt("3,2,7")], More { message: "The jet went through the wall", wait: 5, blocked: vec![(8, 2, 7)],
        blocks: [wall(), stop, vec![((3, 2, 7), plain(&open)), ((7, 2, 7), plain(DETECTOR))]].concat(), ..More::default() });
}

/// What the world answers.
fn answers(t: &mut Vec<Test>) {
    let door = |kind: &str| -> Vec<(At, Block)> {
        [(1, "lower"), (2, "upper")].map(|(y, half)| ((6, y, 7), plain(&format!("minecraft:{kind}[facing=east,half={half},hinge=left,open=false,powered=false]")))).into()
    };
    let one = |at: At, what: &str| vec![(at, plain(&format!("minecraft:{what}")))];
    test(t, "wind_opens_door", &[(MIDDLE, "wind 40")], &[block("6,1,7", "oak_door[open=true]")], More { blocks: door("oak_door"), ..More::default() });
    test(t, "wind_spares_iron_door", &[(MIDDLE, "wind 40")], &[felt("3,1,7")], More { fail: Some(block("6,1,7", "iron_door[open=true]")), message: "Wind opened an iron door", wait: 5,
        blocks: [door("iron_door"), vec![((3, 1, 7), plain(DETECTOR))]].concat(), ..More::default() });
    test(t, "wind_sweeps_leaves", &[(MIDDLE, "wind 40")], &[block("5,1,7", "air")], More { blocks: one((5, 1, 7), "leaf_litter[facing=north,segment_amount=2]"), ..More::default() });
    test(t, "water_makes_mud", &[(MIDDLE, "water rain:inwards")], &[block("6,0,7", "mud")], More { ground: "minecraft:dirt", ticks: 1600, ..More::default() });
    test(t, "water_fills_sponge", &[(MIDDLE, "water 40")], &[block("5,1,7", "wet_sponge")], More { blocks: one((5, 1, 7), "sponge"), ticks: 1200, ..More::default() });
    test(t, "water_puts_out_candle", &[(MIDDLE, "water 40")], &[block("5,1,7", "candle[lit=false]")], More { blocks: one((5, 1, 7), "candle[candles=1,lit=true,waterlogged=false]"), ..More::default() });
    test(t, "fire_lights_candle", &[(MIDDLE, "fire 40")], &[block("5,1,7", "candle[lit=true]")], More { blocks: one((5, 1, 7), "candle[candles=1,lit=false,waterlogged=false]"), ..More::default() });
    test(t, "frost_lays_snow", &[(MIDDLE, "freezing 24 rain:inwards")], &["6,1,7", "2,1,7", "4,1,9", "4,1,5"].map(|at| block(at, "snow")), More { ticks: 1600, ..More::default() });
    test(t, "frost_freezes_water", &[(MIDDLE, "freezing 40")], &["unless block <5,0,7> minecraft:water".into()], More { blocks: one((5, 0, 7), "water"), ..More::default() });
    test(t, "sand_wears_stone", &[(MIDDLE, "sand 40")], &[block("5,1,7", "cobblestone")], More { blocks: one((5, 1, 7), "stone"), ground: "minecraft:sand", ticks: 1600, ..More::default() });
    test(t, "light_shines", &[(MIDDLE, "light 24")], &[block("4,1,7", "light")], More::default());
    test(t, "cloud_carries", &[(MIDDLE, "billow levitation:inwards")], &["if block <5,3,8> witch_atelier:cloud".into()], More::default());
    test(t, "fire_cooks", &[(MIDDLE, "fire 40")], &["positioned <<4.5,1,7.5>> if items entity @e[type=item,distance=..4] contents minecraft:cooked_porkchop".into()],
        More { setup: vec![r#"summon item <<5.5,1.2,7.5>> {Item:{id:"minecraft:porkchop",count:1},Motion:[0d,0d,0d],NoGravity:1b}"#.into()], ticks: 1200, ..More::default() });
    test(t, "lightning_draws_iron", &[(MIDDLE, "lightning 60")], &["positioned <<4.5,1,7.5>> if entity @e[type=item,distance=..1.6]".into()],
        More { setup: vec![r#"summon item <<7.5,1.2,7.5>> {Item:{id:"minecraft:iron_ingot",count:1},Motion:[0d,0d,0d],Age:-32768s}"#.into()], ..More::default() });
    test(t, "lightning_turns_pig", &[(MIDDLE, "lightning 40")], &["positioned <<4.5,1,7.5>> if entity @e[type=zombified_piglin,distance=..5]".into()],
        More { setup: vec!["summon pig <<5.5,1,7.5>> {NoAI:1b}".into()], ..More::default() });
}

const LEFT: &str = "<2,0,7> up";
const RIGHT: &str = "<6,0,7> up";

fn cow(at: &str) -> String {
    format!("summon cow <<{at}>> {{NoAI:1b,NoGravity:1b}}")
}

fn hurt_cow(at: &str) -> String {
    format!("positioned <<{at}>> if entity @e[type=cow,distance=..2,nbt=!{{Health:10.0f}}]")
}

/// Spells that meet.
fn meetings(t: &mut Vec<Test>) {
    test(t, "steam_lifts", &[(LEFT, "fire 40"), (RIGHT, "water 40")],
        &[r#"positioned <<4.5,1,7.5>> if entity @e[type=cow,distance=..4,nbt={active_effects:[{id:"minecraft:levitation"}]}]"#.into()], More { setup: vec![cow("4.5,1,7.5")], ..More::default() });
    test(t, "ice_wall", &[(LEFT, "freezing 40"), (RIGHT, "water 40")], &[block("4,1,7", "packed_ice")], More::default());
    let pond = (0..9).flat_map(|x| (6..9).map(move |z| (x, 0, z))).filter(|at| *at != (6, 0, 7)).map(|at| (at, plain("minecraft:water"))).collect();
    test(t, "lightning_runs_through_pond", &[(RIGHT, "lightning 15")], &[hurt_cow("0.5,0,7.5")],
        More { fail: Some(hurt_cow("0.5,1,11.5")), message: "The cow on dry land was struck", blocks: pond, setup: vec![cow("0.5,0,7.5"), cow("0.5,1,11.5")], ..More::default() });
}

const COPPER: &str = "minecraft:copper_block";
const IRON: &str = "minecraft:iron_block";

/// Along z, from the hearth.
fn bar(x: i32, metal: &str, end: i32) -> Vec<(At, Block)> {
    (4..=end).map(|z| ((x, 1, z), plain(metal))).collect()
}

/// Two pieces of metal in the ground. The seal is in the first one.
fn strips(metal: &str) -> Vec<(At, Block)> {
    (0..9).flat_map(|x| [6, 7, 8, 11].map(|z| (x, 0, z))).filter(|at| *at != (6, 0, 7)).map(|at| (at, plain(metal))).collect()
}

/// Husks do not mind the sun.
fn husk(at: &str, tag: &str, boots: &str, more: &str) -> String {
    format!(r#"summon husk <<{at}>> {{NoAI:1b,Silent:1b,Tags:["{tag}"],equipment:{{feet:{{id:"minecraft:{boots}_boots",count:1{more}}}}}}}"#)
}

fn hurt_husk(tag: &str) -> String {
    format!("if entity @e[type=husk,tag={tag},distance=..16,nbt=!{{Health:20.0f}}]")
}

/// What /atelier debug tells, as a score.
fn reading(name: &str, at: &str, what: &str) -> String {
    format!("execute store result score ${name} witch_atelier_debug run atelier debug <{at}> {what}")
}

fn told(name: &str, wanted: &str) -> String {
    format!("if score ${name} witch_atelier_debug matches {wanted}")
}

/// Through what conducts, see data_maps/block/matter.json.
fn conduction(t: &mut Vec<Test>) {
    let hearth = [("<4,0,4> up", "fire 40")];
    let storm = [(RIGHT, "lightning 15")];
    let water = |at: At| (at, plain("minecraft:water"));
    test(t, "lightning_runs_through_copper", &storm, &[hurt_cow("0.5,1,7.5")], More { fail: Some(hurt_cow("0.5,1,11.5")), message: "The cow on the other piece of copper was struck", wait: 5,
        blocks: strips(COPPER), setup: vec![cow("0.5,1,7.5"), cow("0.5,1,11.5")], ..More::default() });
    test(t, "copper_carries_frost", &[("<4,0,4> up", "freezing 40")], &[block("5,0,11", "ice")], More { fail: Some(block("3,0,11", "ice")), message: "Water froze without copper", wait: 5, ticks: 1200,
        blocks: [bar(5, COPPER, 11), bar(3, STONE, 11), vec![water((5, 0, 11)), water((3, 0, 11))]].concat(), ..More::default() });

    // Same copper, as hot, under both
    test(t, "leather_boots_keep_heat_out", &hearth, &[hurt_husk("iron")], More { fail: Some(hurt_husk("leather")), message: "Hot copper burnt through leather boots", wait: 5, ticks: 1200,
        blocks: [bar(5, COPPER, 11), bar(3, COPPER, 11)].concat(), setup: vec![husk("3.5,2,11.5", "iron", "iron", ""), husk("5.5,2,11.5", "leather", "leather", "")], ..More::default() });
    let protected = r#",components:{"minecraft:enchantments":{"minecraft:fire_protection":4}}"#;
    test(t, "fire_protection_insulates", &hearth, &[hurt_husk("plain")], More { fail: Some(hurt_husk("protected")), message: "Hot copper burnt through Fire Protection", wait: 5, ticks: 1200,
        blocks: [bar(5, COPPER, 10), bar(3, COPPER, 10)].concat(), setup: vec![husk("3.5,2,8.5", "plain", "leather", ""), husk("5.5,2,8.5", "protected", "leather", protected)], ..More::default() });

    let scores = || vec!["scoreboard objectives add witch_atelier_debug dummy".to_string()];
    // Both strips get hot enough to light a candle, one sooner: what they reach tells them apart, not who is first.
    // Run again, a test starts hot: its last spell still burns
    let stream = (6..11).map(|z| water((3, 0, z))).collect();
    for (name, other, most, message, under) in [("copper_carries_heat", IRON, "590..", "Iron carried as much heat as copper", vec![]), ("water_cools_copper", COPPER, "400..", "Water did not cool the copper", stream)] {
        let second = format!("{name}_other");
        let reset = [name, &second].map(|score| format!("scoreboard players set ${score} witch_atelier_debug 0"));
        test(t, name, &hearth, &[told(name, "610..")], More { fail: Some(told(&second, most)), message, wait: 5, ticks: 1200, blocks: [bar(5, COPPER, 10), bar(3, other, 10), under].concat(),
            setup: [scores(), reset.into()].concat(), then: vec![reading(name, "5,1,10", "temperature"), reading(&second, "3,1,10", "temperature")], ..More::default() });
    }
    test(t, "debug_tells_heat", &hearth, &[told("heat", "200..900")], More { blocks: bar(5, COPPER, 10), setup: scores(), then: vec![reading("heat", "5,1,10", "temperature")], ticks: 1200, ..More::default() });
    test(t, "debug_tells_cold", &[("<4,0,4> up", "freezing 40")], &[told("cold", "..10")],
        More { blocks: bar(5, COPPER, 10), setup: scores(), then: vec![reading("cold", "5,1,10", "temperature")], ticks: 1200, ..More::default() });
    test(t, "debug_tells_no_heat", &hearth, &[told("no_heat", "20")], More { fail: Some(told("no_heat", "21..")), message: "Stone carried heat", wait: 5, blocks: bar(5, STONE, 10), setup: scores(),
        then: vec![reading("no_heat", "5,1,10", "temperature")], ..More::default() });
    test(t, "debug_tells_heat_of_stone_in_flames", &hearth, &[told("flames", "200..")],
        More { blocks: bar(5, STONE, 10), setup: scores(), then: vec![reading("flames", "5,1,4", "temperature")], ..More::default() });
    // What it resists gives off heat. The other strip is not touched
    test(t, "lightning_heats_iron", &storm, &[told("joule", "60..")], More { blocks: strips(IRON), setup: scores(), then: vec![reading("joule", "0,0,7", "temperature")], ticks: 1200, ..More::default() });
    test(t, "lightning_heats_nothing_else", &storm, &[told("no_joule", "20")], More { fail: Some(told("no_joule", "21..")), message: "The other piece of iron got warm", wait: 5, blocks: strips(IRON),
        setup: scores(), then: vec![reading("no_joule", "0,0,11", "temperature")], ..More::default() });
    for quantity in ["current", "voltage", "power"] {
        test(t, &format!("debug_tells_{quantity}"), &storm, &[told(quantity, "1..")], More { blocks: strips(COPPER), setup: scores(), then: vec![reading(quantity, "0,0,7", quantity)], ..More::default() });
    }
    test(t, "debug_tells_no_current", &storm, &[told("no_current", "0")], More { fail: Some(told("no_current", "1..")), message: "The other piece of copper was struck", wait: 5, blocks: strips(COPPER),
        setup: scores(), then: vec![reading("no_current", "0,0,11", "current")], ..More::default() });

    test(t, "goggles_go_on_the_head", &[(MIDDLE, "light")], &["if items entity @e[type=armor_stand,distance=..8] armor.head witch_atelier:observer_goggles".into()],
        More { setup: vec!["summon armor_stand <2,1,4>".into(), "item replace entity @e[type=armor_stand,distance=..8] armor.head with witch_atelier:observer_goggles".into()], ..More::default() });
}

/// Detectors that wait for something precise.
fn detectors(t: &mut Vec<Test>) {
    let (fire, water) = ((LEFT, "fire 40"), (RIGHT, "water 40"));
    let closed = |at: At, condition: &str, memory: i32| (at, waiting(condition, memory, DETECTOR));
    // Spells go through it
    let between = |condition: &str| vec![((4, 1, 7), waiting(condition, 12, &format!("{DETECTOR}[open=true]")))];
    test(t, "detector_wants_both", &[fire, water], &[felt("4,1,7")], More { blocks: vec![closed((4, 1, 7), "fire & water", 12)], ..More::default() });
    test(t, "detector_misses_one", &[fire], &[felt("2,1,8")], More { fail: Some(felt("2,1,6")), message: "It did not wait for the water", wait: 5,
        blocks: vec![closed((2, 1, 8), "fire & !water", 12), closed((2, 1, 6), "fire & water", 12)], ..More::default() });
    test(t, "detector_wants_either", &[water], &[felt("6,1,8")], More { blocks: vec![closed((6, 1, 8), "fire | water & wets | burns & !crushes", 12)], ..More::default() });
    test(t, "detector_tells_steam", &[fire, water], &[felt("4,1,7")], More { blocks: between("steams"), ..More::default() });
    test(t, "detector_tells_carried_flames", &[("<0,2,7> east", "wind 24 columns:inwards"), ("<3,0,7> up", "fire 40")], &[felt("7,2,7")],
        More { blocks: [wall(), vec![closed((7, 2, 7), "blazes", 12)]].concat(), ..More::default() });
    test(t, "detector_tells_setting_water", &[(LEFT, "freezing 40"), water], &[felt("4,1,7")], More { blocks: between("sets"), ..More::default() });
    test(t, "detector_tells_conduction", &[(LEFT, "lightning 40"), water], &[felt("4,1,7")], More { blocks: between("conducts"), ..More::default() });
    test(t, "detector_tells_crushing", &[(MIDDLE, "earth 40 crushing:inwards")], &[felt("4,-1,7")], More { fail: Some(felt("0,1,2")), message: "It felt a crushing from afar", wait: 2,
        blocks: vec![closed((4, -1, 7), "earth & crushes", 1200), closed((0, 1, 2), "crushes", 1200)], ..More::default() });
    test(t, "detector_remembers", &[(MIDDLE, "light 24")], &[felt("5,1,7")], More { blocks: vec![closed((5, 1, 7), "light & water", 1200), closed((3, 1, 7), "light", 12)],
        then: vec![format!("execute {} run atelier seal {MIDDLE} water 24", felt("3,1,7"))], ..More::default() });
}
