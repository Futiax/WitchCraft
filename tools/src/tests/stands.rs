//! Stands of the test map: a spell, and what it acts on.

use super::arena::waiting;
use super::nbt::{byte, map, Map, Tag};
use super::structure::{plain, At, Block, Structure};
use super::{CORE, DETECTOR, STONE};
use crate::common::{short, Out};
use fancy_regex::{Captures, Regex};

const GROUND: i32 = 17;
const HEIGHT: i32 = 17;
const CONSOLE: i32 = 3;
/// Of the measures
const SCORES: &str = "witch_atelier";
const STORAGE: &str = "witch_atelier:stands";

/// A ground of 17 x 17 behind a console. Places are those of the ground: x and z 0 to 16, and y 0 is the ground itself.
pub struct Stand {
    pub name: String,
    pub structure: Structure,
    started: i32,
    values: Vec<(String, String)>,
    checks: Vec<(String, String)>,
    nevers: Vec<(String, String)>,
    later: Vec<(i32, String)>,
    pub within: i32,
    /// Nothing is left for eyes to judge, so the stand gives its own verdict.
    pub complete: bool,
}

pub struct Stands(pub Vec<Stand>);

pub fn still() -> Map {
    map! {"NoAI": byte(1)}
}

pub fn floating() -> Map {
    map! {"NoGravity": byte(1)}
}

impl Stands {
    pub fn get(&mut self, name: &str) -> &mut Stand {
        self.0.iter_mut().find(|stand| stand.name == name).unwrap_or_else(|| panic!("no stand {name}"))
    }

    fn add(&mut self, name: &str, ground: &str, seals: &[(At, &str, &str)]) -> &mut Stand {
        self.0.push(Stand { name: name.into(), structure: Structure::new([GROUND, HEIGHT, GROUND + CONSOLE], 0), started: 0, values: vec![], checks: vec![], nevers: vec![], later: vec![],
            within: 0, complete: false });
        let stand = self.0.last_mut().unwrap();
        for x in 0..GROUND {
            (-CONSOLE..GROUND).for_each(|z| { stand.block(x, 0, z, if z >= 0 { ground } else { "minecraft:polished_andesite" }); });
        }
        for (x, mode, message) in [(6, "accept", ""), (4, "fail", "It does not look right")] {
            stand.structure.test_block((x, 1, 1), mode, message);
            stand.structure.set((x, 1, 0), plain("minecraft:stone_button[face=wall,facing=north,powered=false]"));
        }
        stand.structure.test_block((1, 1, 1), "start", "");
        let (far, deep) = (GROUND, GROUND + CONSOLE);
        // The game walls tests in with barriers: open them, and give the ground around back
        stand.start(&format!("fill <-1,-1,-1> <{far},0,{deep}> minecraft:grass_block replace minecraft:barrier"));
        stand.start(&format!("fill <-1,1,-1> <{far},{HEIGHT},{deep}> minecraft:air replace minecraft:barrier"));
        // Way down to the test instance block
        stand.start("setblock <0,0,-1> minecraft:air");
        // They would tell each tick what they measure
        stand.start("gamerule command_block_output false");
        // Climate changes spells: neither dry nor cold here, wherever the map was laid out
        stand.start(&format!("fillbiome <0,0,0> <{},{},{}> minecraft:plains", far - 1, HEIGHT - 1, deep - 1));
        for ((x, y, z), face, drawing) in seals {
            stand.start(&format!("atelier seal <{x},{y},{}> {face} {drawing}", z + CONSOLE));
        }
        stand
    }
}

impl Stand {
    /// One more command when the stand is run.
    fn start(&mut self, text: &str) -> &mut Self {
        assert!(self.started < HEIGHT - 2, "{}", self.name);
        self.structure.command((1, 2 + self.started, 1), text, if self.started > 0 { "chain_command_block" } else { "command_block" }, self.started > 0);
        self.started += 1;
        self
    }

    // ---- What the stand measures by itself. Places are those of the ground, and {name} is a value ({name!} after < or >)

    /// A number to compare in the conditions, from the result of a command.
    pub fn value(&mut self, name: &str, command: &str) -> &mut Self {
        self.values.push((name.into(), command.into()));
        self
    }

    pub fn count(&mut self, name: &str, a: &str, b: &str, block: &str) -> &mut Self {
        self.value(name, &format!("atelier count <{a}> <{b}> {block}"))
    }

    /// A condition of /execute that must come true, at any time.
    pub fn see(&mut self, what: &str, condition: &str) -> &mut Self {
        self.checks.push((what.into(), condition.into()));
        self
    }

    pub fn never(&mut self, what: &str, condition: &str) -> &mut Self {
        self.nevers.push((what.into(), condition.into()));
        self
    }

    pub fn at(&mut self, tick: i32, command: &str) -> &mut Self {
        self.later.push((tick, command.into()));
        self
    }

    /// within: ticks before it is a failure. hold: ticks to wait for what must not happen.
    pub fn measure(&mut self, within: i32, hold: i32) {
        self.complete = true;
        self.measure_partly(within, hold);
    }

    /// The looks are left to players.
    pub fn measure_partly(&mut self, within: i32, hold: i32) {
        // Without a spell, it must not succeed
        assert!(!self.checks.is_empty(), "{}", self.name);
        self.within = within;
        self.keep_still();
        let name = self.name.clone();
        let score = |of: &str| format!("score ${name}.{of} {SCORES}");
        let told = |of: &str| format!("data storage {STORAGE} {name}.{of}");
        let (named, placed) = (Regex::new(r"\{(\w+)(!?)\}").unwrap(), Regex::new(r"<([-\d.]+,[-\d.]+),([-\d.]+)>").unwrap());
        let fill = |text: &str| {
            let text = named.replace_all(text, |m: &Captures| if m[2].is_empty() { score(&m[1]) } else { score(&m[1]).replacen("score ", "", 1) });
            placed.replace_all(&text, |m: &Captures| format!("<{},{}>", &m[1], short(m[2].parse::<f64>().unwrap() + CONSOLE as f64))).into_owned()
        };
        let quoted = |text: String| serde_json::to_string(&text).unwrap();

        let mut first = vec![format!("scoreboard players add ${name}.t {SCORES} 1"), format!("execute if {} matches 1 run setblock <15,2,1> minecraft:light_blue_concrete", score("t"))];
        first.extend(self.later.iter().map(|(tick, command)| format!("execute if {} matches {tick} run {}", score("t"), fill(command))));
        first.extend(self.values.iter().map(|(value, command)| format!("execute store result {} run {}", score(value), fill(command))));
        first.extend(self.checks.iter().enumerate().map(|(i, (_, condition))| format!("execute {} run data modify storage {STORAGE} {name}.c{i} set value 1b", fill(condition))));

        let mut second: Vec<String> = self.checks.iter().enumerate().map(|(i, (what, _))| format!("execute if {} matches {within}.. unless {} run data modify block <10,1,2> message set value {}",
            score("t"), told(&format!("c{i}")), quoted(format!("Measured, but not seen: {what}")))).collect();
        second.extend(self.nevers.iter().map(|(what, condition)| format!("execute {} run data modify block <10,1,2> message set value {}", fill(condition), quoted(format!("Measured, but wrong: {what}")))));
        let wrong = told("wrong");
        second.extend([
            format!("execute unless data block <10,1,2> {{message:\"\"}} run data modify storage {STORAGE} {name}.wrong set value 1b"),
            format!("execute if {wrong} run setblock <15,2,1> minecraft:red_concrete"),
            format!("execute if {wrong} run setblock <10,2,2> minecraft:redstone_block"),
            format!("execute if {wrong} run setblock <15,1,1> minecraft:air"),
        ]);
        let seen: String = (0..self.checks.len()).map(|i| format!(" if {}", told(&format!("c{i}")))).collect();
        let done = |then: &str| format!("execute unless {wrong} if {} matches {}..{seen} run {then}", score("t"), hold.max(1));
        second.push(done("setblock <15,2,1> minecraft:lime_concrete"));
        if self.complete {
            second.push(done("setblock <12,2,2> minecraft:redstone_block"));
        }
        second.push(done("setblock <15,1,1> minecraft:air"));
        for (x, commands) in [(14, first), (16, second)] {
            assert!((commands.len() as i32) < HEIGHT, "{name}: {} commands", commands.len());
            self.structure.chain((x, 1, 1), "repeating_command_block", &commands);
        }
        self.structure.test_block((12, 1, 2), "accept", "Measured");
        self.structure.test_block((10, 1, 2), "fail", "");
        self.structure.set((15, 2, 1), plain("minecraft:yellow_concrete"));
        self.start(&format!("scoreboard objectives add {SCORES} dummy"));
        self.start(&format!("scoreboard players set ${name}.t {SCORES} 0"));
        self.start(&format!("data remove storage {STORAGE} {name}"));
        // Spells rest when nobody is around
        self.start("summon armor_stand <<8.5,1,1.5>> {Marker:1b,Invisible:1b}");
        self.start("setblock <15,1,1> minecraft:redstone_block");
    }

    /// An animal that walks around would get there without any spell. Those that are called do walk.
    fn keep_still(&mut self) {
        if self.name == "element_calling" || self.values.iter().any(|(_, text)| text.contains("movement_speed")) {
            return;
        }
        let looked: Vec<&str> = self.checks.iter().chain(&self.nevers).map(|(_, text)| text.as_str()).filter(|text| text.contains("positioned")).collect();
        let looked = looked.join(" ");
        for (_, nbt) in &mut self.structure.entities {
            let Some(Tag::Text(id)) = nbt.iter().find(|(key, _)| key == "id").map(|(_, id)| id) else { continue };
            let watched = Regex::new(&format!(r"type=(minecraft:)?{}\b", id.trim_start_matches("minecraft:"))).unwrap();
            if !nbt.iter().any(|(key, _)| key == "PersistenceRequired") || !watched.is_match(&looked).unwrap() {
                continue;
            }
            let speed = Tag::Map(map! {"id": "minecraft:movement_speed", "base": 0.0});
            match nbt.iter_mut().find(|(key, _)| key == "attributes") {
                Some((_, Tag::List(attributes))) => attributes.push(speed),
                _ => nbt.push(("attributes".into(), Tag::List(vec![speed]))),
            }
        }
    }

    // ---- What is there

    /// To whoever runs the stand, unless they still have some.
    fn give(&mut self, item: &str, count: i32) -> &mut Self {
        let kind = item.split('[').next().unwrap();
        self.start(&format!("execute as @p[distance=..24] unless items entity @s container.* {kind} run give @s {item} {count}"))
    }

    pub fn block(&mut self, x: i32, y: i32, z: i32, block: &str) -> &mut Self {
        self.holding(x, y, z, plain(block))
    }

    fn holding(&mut self, x: i32, y: i32, z: i32, block: Block) -> &mut Self {
        self.structure.set((x, y, z + CONSOLE), block);
        self
    }

    fn remove(&mut self, x: i32, y: i32, z: i32) {
        self.structure.blocks.remove(&(x, y, z + CONSOLE)).expect("a block to remove");
    }

    fn fill(&mut self, a: At, b: At, block: &str) -> &mut Self {
        self.fill_if(a, b, block, |_| true)
    }

    /// Its sides only.
    fn shell(&mut self, a: At, b: At, block: &str) -> &mut Self {
        self.fill_if(a, b, block, |(x, y, z)| x == a.0 || x == b.0 || y == a.1 || y == b.1 || z == a.2 || z == b.2)
    }

    fn fill_if(&mut self, a: At, b: At, block: &str, test: impl Fn(At) -> bool) -> &mut Self {
        for x in a.0..=b.0 {
            for y in a.1..=b.1 {
                for z in (a.2..=b.2).filter(|z| test((x, y, *z))) {
                    self.block(x, y, z, block);
                }
            }
        }
        self
    }

    pub fn entity(&mut self, kind: &str, x: impl Into<f64>, y: impl Into<f64>, z: impl Into<f64>, nbt: Map) -> &mut Self {
        let mut all = map! {"id": format!("minecraft:{kind}")};
        if kind != "item" {
            // Monsters vanish as soon as every player is far away
            all.push(("PersistenceRequired".into(), byte(1)));
        }
        all.extend(nbt);
        self.structure.entities.push(([x.into(), y.into(), z.into() + CONSOLE as f64], all));
        self
    }

    pub fn item(&mut self, kind: &str, count: i32, x: impl Into<f64>, y: impl Into<f64>, z: impl Into<f64>, nbt: Map) -> &mut Self {
        self.stack(map! {"id": format!("minecraft:{kind}"), "count": count}, x, y, z, nbt)
    }

    fn stack(&mut self, stack: Map, x: impl Into<f64>, y: impl Into<f64>, z: impl Into<f64>, nbt: Map) -> &mut Self {
        // Neither picked up by whoever comes to look, nor gone after five minutes
        self.entity("item", x, y, z, [map! {"Item": stack, "PickupDelay": 32767, "Age": -32768}, nbt].concat())
    }
}

/// On the ground, in the middle or at that x.
fn up(drawing: &str, x: i32) -> (At, &str, &str) {
    ((x, 0, 8), "up", drawing)
}

fn ids(out: &Out, file: &str, pattern: &str) -> Vec<String> {
    let found: Vec<String> = Regex::new(pattern).unwrap().captures_iter(&out.read(&format!("{CORE}/{file}"))).map(|found| found.unwrap()[1].to_string()).collect();
    assert!(!found.is_empty(), "{file}");
    found
}

const GRASS: &str = "minecraft:grass_block";
const CANDLE: &str = "minecraft:candle[candles=3,lit=false]";
const LIT_CANDLE: &str = "minecraft:candle[candles=3,lit=true]";

pub fn all(out: &Out) -> Stands {
    let mut stands = Stands(Vec::new());
    let s = &mut stands;
    let passing = format!("{DETECTOR}[open=true]");
    for name in ["closed_box", "open_box"] {
        // As tight as the ring allows: the whirlwind would go well past the glass if nothing held it
        let stand = s.add(name, STONE, &[up("whorling_wind 45 dispersion:outwards", 8)]).shell((6, 1, 6), (10, 4, 10), "minecraft:glass");
        for (x, z) in (7..10).flat_map(|x| (7..10).map(move |z| (x, z))) {
            stand.remove(x, 1, z);
        }
        for (x, z) in [(5, 8), (11, 8), (8, 5), (8, 11)] {
            // They stay lit for a minute, so that nothing goes unseen
            stand.holding(x, 1, z, waiting("whirls", 1200, &passing));
        }
        if name == "open_box" {
            for (y, z) in (1..4).flat_map(|y| (7..10).map(move |z| (y, z))) {
                stand.remove(6, y, z);
            }
        }
    }
    s.add("detectors", STONE, &[up("fire 24 columns:inwards", 8)]).block(6, 1, 8, DETECTOR).block(10, 1, 8, DETECTOR).block(8, 3, 8, &passing).block(8, 5, 8, DETECTOR);
    let several = s.add("conditions", STONE, &[up("fire 40", 6), up("water 40", 10)]);
    for (x, condition) in [(11, "water & !fire"), (8, "steams"), (5, "fire & !water")] {
        // Matters only mix where both get to: a solid one would keep them apart
        several.holding(x, 1, 8, waiting(condition, 100, &format!("{DETECTOR}[open={}]", condition == "steams")));
    }
    s.add("wind", GRASS, &[up("wind 40", 8)]).block(10, 1, 8, "minecraft:oak_door[facing=east,half=lower]").block(10, 2, 8, "minecraft:oak_door[facing=east,half=upper]")
        .block(6, 1, 8, "minecraft:oak_fence_gate[facing=west]").block(8, 1, 6, "minecraft:bell[attachment=floor]").block(9, 1, 9, "minecraft:snow")
        .block(7, 1, 9, "minecraft:leaf_litter[segment_amount=4]").block(8, 1, 10, "minecraft:iron_trapdoor");
    s.add("smoke", GRASS, &[up("smoke 40", 8)]).block(9, 1, 8, "minecraft:beehive[honey_level=5]").block(7, 1, 8, "minecraft:beehive[honey_level=5]")
        .give("minecraft:shears", 1).give("minecraft:glass_bottle", 1).entity("bee", 7, 2, 9, vec![]).entity("bee", 9, 3, 7, vec![]).item("salmon", 3, 8.5, 1.3, 10, floating());
    s.add("mud", "minecraft:dirt", &[up("water rain:inwards", 8)]).block(10, 1, 8, "minecraft:sponge").block(6, 1, 8, "minecraft:dried_ghast");
    let cloud = s.add("cloud", GRASS, &[up("billow levitation:inwards", 8)]).fill((8, 1, 11), (8, 3, 11), "minecraft:oak_log");
    for y in 1..4 {
        cloud.block(8, y, 10, "minecraft:ladder[facing=north]");
    }
    let helmet = map! {"equipment": map!{"head": map!{"id": "minecraft:iron_helmet", "count": 1}}};
    s.add("undead", STONE, &[up("light 40", 8)]).fill((3, 7, 3), (13, 7, 13), STONE).entity("zombie", 10.5, 1, 8.5, still()).entity("skeleton", 6.5, 1, 8.5, still())
        .entity("zombie", 8.5, 1, 10.5, [helmet, still()].concat());
    let sturdy = map! {"attributes": [map!{"id": "minecraft:max_health", "base": 1000.0}], "Health": 1000.0};
    s.add("lightning", STONE, &[up("lightning 60", 8)]).entity("pig", 10.5, 1, 8.5, still()).entity("villager", 6.5, 1, 8.5, still()).entity("creeper", 8.5, 1, 10.5, [sturdy, still()].concat())
        .item("iron_ingot", 5, 11.5, 1.2, 10.5, vec![]).item("gold_ingot", 5, 5.5, 1.2, 10.5, vec![]);
    s.add("sand", "minecraft:sand", &[up("sand 40", 8)]).block(9, 1, 8, "minecraft:stone").block(7, 1, 8, "minecraft:stone_bricks").block(8, 1, 9, "minecraft:mossy_cobblestone");
    s.add("mixed_ground", STONE, &[up("earth 40 partition:outwards", 8)]).fill((8, 0, 0), (16, 0, 16), "minecraft:sand").fill((0, 0, 9), (16, 0, 16), "minecraft:dirt");
    s.add("sand_clouds", "minecraft:sand", &[up("sand 40", 4), up("sand 40 gathering:inwards", 12)]);
    // The same pillar twice, too far from the sand for the one that does not gather, and from the sandstone paths around the stand
    let every_other = |sign: &str, from: i32| (0..4).map(|i| format!("{sign}:inwards@{}/8", from + 2 * i)).collect::<Vec<_>>().join(" ");
    let pillar = format!("sand 56 {}", every_other("columns", 0));
    s.add("gathering", STONE, &[up(&pillar, 4), up(&format!("{pillar} {}", every_other("gathering", 1)), 12)]).fill((2, 0, 14), (14, 0, 14), "minecraft:sand")
        // There is sandstone under the map too
        .start(&format!("fill <0,-7,{CONSOLE}> <16,-1,{}> minecraft:oak_planks", CONSOLE + 16));

    let held = every_other("binding", 1);
    // Sand that stands as it is, and gravel that falls into bound water
    let (bound, pool) = (format!("{pillar} {held}"), format!("water 56 {} {held}", every_other("columns", 0)));
    s.add("binding", "minecraft:sand", &[up(&pillar, 4), up(&bound, 12), ((8, 0, 13), "up", &pool)]);
    // Around someone, and over what the seal is drawn on when nobody is there
    s.add("envelopment", STONE, &[up("fire 48 envelopment:inwards", 4), ((12, 3, 8), "up", "water 56 envelopment:inwards")]).fill((10, 1, 6), (14, 3, 10), STONE)
        .entity("cow", 4.5, 1, 8.5, still()).entity("pig", 6.1, 1, 8.5, still()).holding(10, 2, 8, waiting("water", 1200, DETECTOR));

    s.add("rain_cloud", "minecraft:dirt", &[up("billow 40", 4), up("billow 40 gathering:inwards", 12)]);
    s.add("heavy_water", GRASS, &[up("water 40", 4), up("water 40 gathering:inwards", 12)]).fill((16, 0, 0), (16, 0, 16), "minecraft:water");
    s.add("deep_snow", STONE, &[up("freezing 40", 4), up("freezing 40 gathering:inwards", 12)]);
    s.add("steam", STONE, &[up("fire 40", 6), up("water 40", 10)]);
    s.add("blaze", GRASS, &[((4, 2, 8), "east", "wind 24 columns:inwards"), up("fire 40", 7)]).fill((4, 1, 7), (4, 3, 9), "minecraft:stone").fill((13, 1, 6), (13, 3, 10), "minecraft:hay_block");
    s.add("ice_wall", STONE, &[up("freezing 40", 6), up("water 40", 10)]);
    s.add("pond", STONE, &[up("lightning 15", 8)]).fill((2, 0, 6), (14, 0, 10), "minecraft:water").block(8, 0, 8, STONE).entity("cow", 3.5, 0.2, 8.5, still()).entity("cow", 3.5, 1, 13.5, still());
    s.add("conduction", STONE, &[((8, 0, 5), "up", "fire 40")]).fill((9, 1, 5), (9, 1, 14), "minecraft:copper_block").fill((7, 1, 5), (7, 1, 14), "minecraft:iron_block")
        .block(9, 1, 15, CANDLE).block(7, 1, 15, CANDLE);

    for (name, drawing) in [("fire", "fire 24 dispersion:outwards"), ("frost", "freezing 60"), ("lightning", "lightning 60"), ("water", "water 60"), ("wind", "wind 60")] {
        let stand = s.add(&format!("traces_{name}"), GRASS, &[up(drawing, 8)]);
        if name != "wind" {
            stand.fill((0, 0, 0), (8, 0, 8), "minecraft:stone").fill((9, 0, 0), (16, 0, 8), "minecraft:sand").fill((0, 0, 9), (8, 0, 16), "minecraft:dirt")
                .block(10, 1, 8, "minecraft:chest").block(6, 1, 8, "minecraft:ender_chest").block(8, 1, 10, "minecraft:barrel");
        }
    }
    s.add("traces_wall", GRASS, &[up("fire 24 dispersion:outwards", 8)]).fill((11, 1, 2), (11, 5, 14), "minecraft:stone_bricks");
    for element in ids(out, "spell/SpellElement.java", r"(?m)^    [A-Z_]+\((.+)\)[,;]") {
        let element = match element.split_once('.') {
            Some((_, constant)) if !element.contains('"') => ids(out, "SymbolShapes.java", &format!(r#"{constant} = "(\w+)""#)).remove(0),
            _ => element.trim_matches('"').to_string(),
        };
        if element != "bearer" {
            alone(s, &format!("element_{element}"), &format!("{element} 40"));
        }
    }
    for spell in ids(out, "spell/ReferenceSpell.java", r#"(?m)^            (?:exact|partial)\("(\w+)""#) {
        alone(s, &format!("spell_{spell}"), &format!("spell:{spell}"));
    }
    furniture(s);
    attire(s);
    stands
}

/// No spell: the blocks of the workshops, to be looked at. Consoles are to the north, and so is their front.
fn furniture(s: &mut Stands) {
    const WOOD: &str = "minecraft:dark_oak_planks";
    let stand = s.add("furniture", "minecraft:oak_planks", &[]).fill((1, 1, 12), (15, 5, 12), WOOD).fill((1, 5, 9), (15, 5, 11), WOOD);
    let inks = ["witch_atelier:magic_ink", "witch_atelier:azuremoon_ink", "witch_atelier:crimson_ink", "witch_atelier:verdant_ink", "witch_atelier:luminous_ink", "witch_atelier:gilded_ink",
        "witch_atelier:amethyst_ink", "witch_atelier:amber_honey_ink", "minecraft:glass_bottle"];
    let rack = |slots: &[i8]| -> Block {
        let items = slots.iter().map(|slot| Tag::Map(map! {"Slot": byte(*slot), "id": inks[(*slot as usize + slots.len()) % inks.len()], "count": 1})).collect();
        ("witch_atelier:apothecary_vial_rack[facing=north]".into(),
            Some(map! {"id": "witch_atelier:apothecary_vial_rack", "Items": Tag::List(items), "last_interacted_slot": slots.last().map_or(-1, |slot| *slot as i32)}))
    };
    let full: Vec<i8> = (0..9).collect();
    for (col, slots) in [&[][..], &[1, 4], &[0, 2, 4, 7], &[0, 1, 2, 3, 5, 6, 8], &full].into_iter().enumerate() {
        let col = col as i32;
        stand.holding(2 + col, 1 + col % 2, 11, rack(slots)).holding(2 + col, 2 - col % 2, 11, rack(&full));
    }
    stand.give("witch_atelier:azuremoon_ink", 1).give("witch_atelier:crimson_ink", 1);
    for x in [8, 9] {
        stand.block(x, 2, 11, "witch_atelier:pen_display_rack[facing=north]");
    }
    for variant in 0..3 {
        stand.block(11 + variant, 1, 10, &format!("witch_atelier:market_spice_crate[facing=north,variant={variant}]"));
    }
    // Each of its sides, the way it is turned in a town
    for (x, z, facing) in [(3, 5, "west"), (4, 4, "north"), (5, 5, "east"), (4, 6, "south")] {
        stand.block(x, 1, z, &format!("witch_atelier:market_spice_crate[facing={facing},variant=0]"));
    }
    for x in [4, 8] {
        stand.block(x, 4, 10, "witch_atelier:atelier_pendant_lamp[extended=false]").block(x + 2, 4, 10, "witch_atelier:dried_herb_bundle");
    }
    stand.block(12, 5, 10, "minecraft:dark_oak_slab[type=top]").block(12, 4, 10, "witch_atelier:atelier_pendant_lamp[extended=true]").block(14, 4, 10, "witch_atelier:dried_herb_bundle")
        .fill((9, 1, 5), (13, 4, 5), "witch_atelier:atelier_lattice_glass");
}

/// What mages wear, in several dyes, and to be tried on. Behind, stairs around a trunk as in the shop.
fn attire(s: &mut Stands) {
    let stand = s.add("attire", "minecraft:oak_planks", &[]);
    for (i, [cloth, legs, boots]) in [[0xF2ECE1, 0xDFD5C5, 0x4A3A2E], [0x3F8F8E, 0x5A4C46, 0x4A3A2E], [0x6D2E46, 0x4A2535, 0x3A2622], [0x263455, 0x1C253B, 0x2B231E]].into_iter().enumerate() {
        let worn = |piece: &str, dye: i32| map! {"id": format!("witch_atelier:mage_{piece}"), "count": 1, "components": map!{"minecraft:dyed_color": dye}};
        let equipment = map! {"head": worn("hat", cloth), "chest": worn("robe", cloth), "legs": worn("leggings", legs), "feet": worn("boots", boots)};
        stand.entity("armor_stand", 3.5 + 3.0 * i as f64, 1, 5.5, map! {"equipment": equipment, "ShowArms": byte(1), "Rotation": [180.0, 0.0]});
    }
    for piece in ["hat", "robe", "leggings", "boots"] {
        stand.give(&format!("witch_atelier:mage_{piece}"), 1);
    }
    stand.fill((7, 1, 11), (9, 8, 13), "witch_atelier:silverwood_log[axis=y]");
    // Up the west side, along the north one and down the east one. The railing is on the outside, on the left of who climbs
    let path = [(-2, 1, "north"), (-2, 0, "north"), (-2, -1, "north"), (-2, -2, "north"), (-1, -2, "east"), (0, -2, "east"), (1, -2, "east"), (2, -2, "east"),
        (2, -1, "south"), (2, 0, "south"), (2, 1, "south")];
    for (step, (x, z, facing)) in path.into_iter().enumerate() {
        let outside = match facing { "north" => "west", "east" => "north", _ => "east" };
        let rails = match step {
            0 | 10 => String::new(),
            // And ahead too where the stairs turn
            3 | 7 => format!(",{outside}=flat,{facing}=right"),
            _ => format!(",{outside}=right"),
        };
        let half = if step % 2 == 1 { "top" } else { "bottom" };
        stand.block(8 + x, 1 + step as i32 / 2, 12 + z, &format!("witch_atelier:silverwood_spiral_stair[facing={facing},half={half}{rails}]"));
    }
}

/// A single symbol or a known spell, with what it takes to see it at work.
fn alone(s: &mut Stands, name: &str, drawing: &str) {
    let ground = match name {
        "element_sand" | "spell_bed_of_sand" => "minecraft:sand",
        "spell_wall_breaker" | "spell_integration" | "spell_boulder_stretch_rope" => "minecraft:stone",
        _ => GRASS,
    };
    match name {
        "element_bridging" => {
            // From one platform to the other: it only builds over what is empty
            let stand = s.add(name, ground, &[((8, 4, 13), "up", drawing)]).fill((6, 4, 1), (10, 4, 4), STONE).fill((6, 4, 11), (10, 4, 15), STONE);
            for x in 3..6 {
                stand.fill((x, 1, 12), (x, x - 2, 14), STONE).fill((x, x - 2, 12), (x, x - 2, 14), "minecraft:stone_brick_stairs[facing=east]");
            }
            return;
        }
        "element_doorways" => {
            s.add(name, ground, &[up(drawing, 4), up(drawing, 12)]).entity("chicken", 6.5, 1, 8.5, vec![]);
            return;
        }
        "spell_wall_floatglow_lamp" => {
            s.add(name, ground, &[((8, 5, 10), "north", drawing)]).fill((3, 1, 10), (13, 9, 10), STONE);
            return;
        }
        _ => {}
    }
    let stand = s.add(name, ground, &[up(match name {
        "element_guidance" => "guidance 40 columns:outwards@2/4",
        "element_selection" => "selection 40 levitation:inwards",
        _ => drawing,
    }, 8)]);
    const AROUND: [(i32, i32); 4] = [(6, 8), (10, 8), (8, 6), (8, 10)];
    const SNOW: &str = "minecraft:snow[layers=2]";
    let worn = || map! {"minecraft:damage": 200};
    match name {
        "element_fire" | "spell_ring_of_fire" | "spell_snugstone" => {
            stand.block(6, 1, 8, CANDLE).block(10, 1, 8, SNOW).item("porkchop", 1, 8.5, 1.3, 10, floating());
        }
        // Dry farmland may turn to dirt before the water gets there
        "element_water" => {
            stand.block(6, 1, 8, LIT_CANDLE).block(10, 1, 8, "minecraft:cauldron").block(8, 0, 10, "minecraft:farmland[moisture=6]");
        }
        "element_wind" => {
            stand.entity("pig", 9.5, 1, 8.5, vec![]).block(6, 1, 8, "minecraft:leaf_litter[segment_amount=4]").block(8, 1, 10, LIT_CANDLE);
        }
        "element_whorling_wind" | "spell_grasping_wind" | "spell_grasping_wind_slanted" | "spell_flying_puppet" | "spell_billow_cluster" => {
            let places = if name == "spell_flying_puppet" { [(7, 8), (9, 8), (8, 7), (8, 9)] } else { AROUND };
            for ((x, z), kind) in places.into_iter().zip(["feather", "paper", "stick", "apple"]) {
                stand.item(kind, 1, x as f64 + 0.5, 1.2, z as f64 + 0.5, vec![]);
            }
        }
        "element_light" | "element_flickering_light" | "element_concealment" => {
            stand.entity("pig", 6.5, 1, 8.5, still()).entity("cow", 10.5, 1, 8.5, still());
        }
        "element_freezing" => {
            stand.fill((9, 0, 6), (11, 0, 10), "minecraft:water").block(6, 1, 8, LIT_CANDLE);
        }
        "element_purification" | "spell_purify" => {
            stand.block(6, 1, 8, "minecraft:mossy_cobblestone").block(10, 1, 8, "minecraft:infested_stone").item("poisonous_potato", 3, 8.5, 1.2, 10, vec![])
                .item("rotten_flesh", 3, 7.5, 1.2, 9.5, vec![]).item("diamond", 1, 9.5, 1.2, 9.5, vec![]);
        }
        "element_aeriforms" | "spell_bubble_carriage" => {
            stand.shell((3, 1, 3), (13, 6, 13), "minecraft:glass").fill((4, 1, 4), (12, 5, 12), "minecraft:water");
            for (x, z) in (4..13).flat_map(|x| (4..13).map(move |z| (x, z))) {
                stand.remove(x, 6, z);
            }
        }
        "element_wind_underfoot" | "element_undulation" | "spell_skysoaring" | "spell_sylph_shoes" | "spell_rising_platform" => {
            stand.entity("pig", 8.5, 1, 8.5, vec![]).entity("chicken", 7.5, 1, 8.5, vec![]);
        }
        "element_sand" => {
            stand.entity("pig", 7.5, 1, 8.5, still());
        }
        "element_lightning" => {
            for piece in ["helmet", "chestplate", "leggings", "boots"] {
                stand.give(&format!("minecraft:iron_{piece}"), 1);
            }
        }
        "element_smoke" => {
            stand.entity("bee", 7, 2, 9, vec![]).entity("bee", 9, 3, 7, vec![]);
        }
        "element_billow" => {
            stand.block(9, 1, 9, LIT_CANDLE);
        }
        "element_sword" => {
            stand.entity("pig", 8.5, 1, 7.5, still()).block(9, 1, 8, "minecraft:cobweb");
            for (x, z) in [(7, 8), (8, 9)] {
                stand.block(x, 0, z, "minecraft:farmland[moisture=7]").block(x, 1, z, "minecraft:wheat[age=7]");
            }
        }
        "element_guidance" | "element_calling" => {
            let places: &[(i32, i32)] = if name == "element_guidance" { &[(8, 8), (7, 9), (9, 9)] } else { &[(2, 2), (14, 2), (2, 14), (14, 14)] };
            for (x, z) in places {
                stand.entity("cow", *x as f64 + 0.5, 1, *z as f64 + 0.5, vec![]);
            }
        }
        "element_repetition" | "spell_repetition" => {
            stand.fill((6, 1, 8), (6, 2, 8), "minecraft:stone_bricks").fill((10, 1, 8), (10, 2, 8), "minecraft:stone_bricks")
                .stack(map! {"id": "minecraft:iron_sword", "count": 1, "components": worn()}, 8.5, 1.2, 8.5, vec![]).give(r#"minecraft:iron_pickaxe[can_break={blocks:"minecraft:stone_bricks"}]"#, 1);
        }
        "spell_magic_cookpot" => {
            let sword = map! {"Slot": byte(13), "id": "minecraft:iron_sword", "count": 1, "components": worn()};
            stand.holding(8, 0, 8, ("minecraft:barrel[facing=down]".into(), Some(map! {"id": "minecraft:barrel", "Items": [sword]})));
        }
        "element_selection" | "spell_borrowshade" | "spell_expansion" | "spell_reduction" => {
            stand.entity("pig", 8.5, 1, 8.5, if name == "element_selection" { vec![] } else { still() });
        }
        "element_rain_flipped" | "spell_rainwarding" => {
            stand.start("weather rain 45s");
        }
        "spell_glowstone_path" => {
            stand.fill((7, 1, 1), (9, 1, 16), "minecraft:cobblestone_slab[type=bottom,waterlogged=false]");
        }
        "spell_integration" => {
            stand.item("iron_sword", 1, 8.5, 1.2, 8.5, vec![]).item("bow", 1, 9.2, 1.2, 8.5, vec![]);
        }
        "spell_bed_of_sand" => {
            stand.entity("pig", 8.5, 1, 8.5, vec![]);
        }
        "spell_wind_wall" => {
            stand.give("minecraft:snowball", 16);
        }
        "spell_rainflinger" => {
            stand.block(6, 1, 8, CANDLE).block(10, 1, 8, SNOW).entity("pig", 9.5, 1, 9.5, vec![]);
        }
        _ if name.starts_with("element_flower") => {
            for (x, z) in AROUND {
                stand.block(x, 0, z, "minecraft:farmland[moisture=0]").block(x, 1, z, "minecraft:wheat[age=0]");
            }
        }
        _ => {}
    }
}
