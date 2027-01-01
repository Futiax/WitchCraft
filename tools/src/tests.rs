//! The block-based game tests of the mod: one structure and one test instance each.
//!
//! Two kinds: those that check themselves, and the stands under stand/, that wait for someone to look and press a button.
//!
//! In game, `/test run witch_atelier:*` lays them all out and runs them; `./gradlew :testmap:runGameTestServer` does it without a client.
//! They are made of vanilla test blocks and command blocks, so any of them can be opened, changed and run again by hand.
//! `/atelier testmap <pos>` lays all of them out for good, each on its test instance block.
//!
//! In a command, <x,y,z> is a block of the arena, and <<x,y,z>> a point.

mod arena;
mod measures;
mod nbt;
mod stands;
mod structure;

use crate::common::Out;
use serde_json::{json, Value};
use std::collections::HashSet;

const DATA: &str = "testmap/src/main/resources/data/witch_atelier";
const CORE: &str = "src/main/java/com/witchatelier/core/magic";
const STONE: &str = "minecraft:smooth_stone";
const DETECTOR: &str = "witch_atelier:spell_detector";

struct Writer<'a> {
    out: &'a mut Out,
    kept: HashSet<String>,
}

impl Writer<'_> {
    fn save(&mut self, name: &str, structure: &structure::Structure, ticks: i32, more: Value) {
        let (shape, test) = (format!("{DATA}/structure/test/{name}.nbt"), format!("{DATA}/test_instance/{name}.json"));
        let mut instance = json!({"type": "minecraft:block_based", "environment": "minecraft:default", "structure": format!("witch_atelier:test/{name}"), "max_ticks": ticks});
        instance.as_object_mut().unwrap().extend(more.as_object().unwrap().clone());
        self.out.gzip(&shape, &structure.bytes());
        self.out.json(&test, &instance);
        self.kept.extend([shape, test]);
    }
}

pub fn bake(out: &mut Out) {
    let tests = arena::all();
    let mut stands = stands::all(out);
    measures::all(&mut stands);
    let mut writer = Writer { out, kept: HashSet::new() };
    for test in &tests {
        writer.save(&test.name, &test.arena, test.ticks, json!({"padding": 2}));
    }
    for stand in &stands.0 {
        let name = format!("stand/{}", stand.name);
        // Those that measure all there is to see answer on their own. For the others, an hour to make up one's mind.
        // manual_only: neither the server nor /test run witch_atelier:* waits for them
        if stand.complete {
            writer.save(&name, &stand.structure, stand.within + 200, json!({"sky_access": true}));
        } else {
            writer.save(&name, &stand.structure, 72000, json!({"manual_only": true, "sky_access": true}));
        }
    }
    let Writer { kept, .. } = writer;
    for folder in ["structure/test", "test_instance"] {
        out.only(&format!("{DATA}/{folder}"), &kept);
    }
    let count = |test: fn(&&stands::Stand) -> bool| stands.0.iter().filter(test).count();
    println!("{} tests, {} stands, {} measured, {} of them completely", tests.len(), stands.0.len(), count(|s| s.within > 0), count(|s| s.complete));
}
