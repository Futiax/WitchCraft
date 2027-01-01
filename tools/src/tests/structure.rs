//! Blocks and entities, as structure files hold them.

use super::nbt::{byte, map, Map, Tag};
use crate::common::short;
use fancy_regex::{Captures, Regex};
use std::collections::BTreeMap;

const VERSION: i32 = 5141;

pub type At = (i32, i32, i32);

/// A block state, and what it holds.
pub type Block = (String, Option<Map>);

pub fn plain(block: &str) -> Block {
    (block.into(), None)
}

pub struct Structure {
    size: [i32; 3],
    bottom: i32,
    /// With the order in which their places were first filled
    pub blocks: BTreeMap<At, (usize, Block)>,
    filled: usize,
    /// Where they are, and what they are
    pub entities: Vec<([f64; 3], Map)>,
}

fn replace(text: &str, pattern: &str, with: impl Fn([f64; 3]) -> String) -> String {
    Regex::new(pattern).unwrap().replace_all(text, |found: &Captures| {
        let place: Vec<f64> = found[1].split(',').map(|v| v.parse().unwrap()).collect();
        with(place.try_into().expect("three coordinates"))
    }).into_owned()
}

fn relative(offsets: [f64; 3]) -> String {
    offsets.map(|v| format!("~{}", short(v))).join(" ")
}

impl Structure {
    pub fn new(size: [i32; 3], bottom: i32) -> Self {
        Structure { size, bottom, blocks: BTreeMap::new(), filled: 0, entities: Vec::new() }
    }

    pub fn set(&mut self, at: At, block: Block) {
        self.filled += 1;
        let order = self.blocks.get(&at).map_or(self.filled, |(order, _)| *order);
        self.blocks.insert(at, (order, block));
    }

    /// Commands run from the middle of their block. <<back x,y,z>> undoes `positioned <<x,y,z>>`.
    pub fn command(&mut self, at: At, text: &str, kind: &str, auto: bool) {
        let here = [at.0, at.1, at.2].map(|v| v as f64);
        let text = replace(text, r"<<back ([-\d.,]+)>>", |p| relative([0, 1, 2].map(|i| here[i] + 0.5 - p[i])));
        let text = replace(&text, r"<<([-\d.,]+)>>", |p| relative([0, 1, 2].map(|i| p[i] - here[i] - 0.5)));
        let text = replace(&text, r"<([-\d.,]+)>", |p| relative([0, 1, 2].map(|i| p[i] - here[i])));
        self.set(at, (format!("minecraft:{kind}[facing=up,conditional=false]"), Some(map! {"id": "minecraft:command_block", "Command": text, "auto": byte(auto),
            "powered": byte(0), "conditionMet": byte(1), "TrackOutput": byte(1)})));
    }

    /// One over the other: the first one of that kind, then those that follow it.
    pub fn chain(&mut self, (x, y, z): At, first: &str, commands: &[String]) {
        for (i, text) in commands.iter().enumerate() {
            self.command((x, y + i as i32, z), text, if i > 0 { "chain_command_block" } else { first }, i > 0);
        }
    }

    pub fn test_block(&mut self, at: At, mode: &str, message: &str) {
        self.set(at, (format!("minecraft:test_block[mode={mode}]"), Some(map! {"id": "minecraft:test_block", "mode": mode, "message": message, "powered": byte(0)})));
    }

    pub fn bytes(&self) -> Vec<u8> {
        let mut ordered: Vec<_> = self.blocks.iter().collect();
        ordered.sort_by_key(|(_, (order, _))| *order);
        let mut palette: Vec<&str> = Vec::new();
        let blocks = ordered.into_iter().map(|((x, y, z), (_, (block, nbt)))| {
            let state = palette.iter().position(|b| b == block).unwrap_or_else(|| {
                palette.push(block);
                palette.len() - 1
            });
            let mut entry = map! {"pos": [*x, y - self.bottom, *z], "state": state as i32};
            entry.extend(nbt.clone().map(|nbt| ("nbt".to_string(), Tag::Map(nbt))));
            Tag::Map(entry)
        }).collect();
        let entities = self.entities.iter().map(|(at, nbt)| Tag::Map(map! {"pos": *at, "blockPos": at.map(|v| v as i32), "nbt": nbt.clone()})).collect();
        Tag::Map(map! {"DataVersion": VERSION, "size": self.size, "palette": Tag::List(palette.into_iter().map(state).collect()), "blocks": Tag::List(blocks),
            "entities": Tag::List(entities)}).file()
    }
}

fn state(text: &str) -> Tag {
    let (name, properties) = text.split_once('[').unwrap_or((text, ""));
    let mut out = map! {"id": name};
    if !properties.is_empty() {
        let properties = properties.trim_end_matches(']').split(',').map(|p| p.split_once('=').unwrap()).map(|(k, v)| (k.to_string(), Tag::from(v))).collect();
        out.push(("properties".into(), Tag::Map(properties)));
    }
    Tag::Map(out)
}
