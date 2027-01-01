//! Soft clouds of ground matter, in the shades of the cubes that spells of Earth throw (see SpellVisual).

use crate::common::{mix, rgb, Color, Out, ASSETS};
use crate::random::Random;
use image::{Rgba, RgbaImage};
use serde_json::{json, Map};

/// Map colors of what a spell of Earth makes of each ground, as in EarthMatter.color
const MATTERS: [(&str, u32); 4] = [("sand", 0xF7E9A3), ("red_sand", 0xD87F33), ("dirt", 0x976D4D), ("gravel", 0x707070)];
const ALPHA: u8 = 175;
const HEIGHTS: [i32; 4] = [16, 13, 10, 8];
/// Side of a cube, in pixels
const CUBE: u32 = 4;

fn texture(ground: Color, seed: u64) -> RgbaImage {
    const WHITE: Color = [255; 3];
    // Close to each other, so that a bed looks like one cloud
    let shades = [mix(ground, WHITE, 0.14), mix(ground, WHITE, 0.07), ground, mix(ground, [0; 3], 0.06)];
    let cells = 16 / CUBE;
    // As many of each shade
    let mut order: Vec<Color> = (0..(cells * cells) as usize).map(|i| shades[i % 4]).collect();
    Random::new(seed).shuffle(&mut order);
    RgbaImage::from_fn(16, 16, |u, v| {
        let [r, g, b] = order[(v / CUBE * cells + u / CUBE) as usize];
        Rgba([r, g, b, ALPHA])
    })
}

pub fn bake(out: &mut Out) {
    for (matter, color) in MATTERS {
        out.png(&format!("{ASSETS}/textures/block/dust_cloud_{matter}.png"), &texture(rgb(color), 7));
        for sunk in 0..HEIGHTS.len() {
            out.json(&format!("{ASSETS}/models/block/dust_cloud_{matter}_{sunk}.json"), &json!({"parent": format!("witch_atelier:block/dust_cloud_{sunk}"),
                "textures": {"all": {"force_translucent": true, "sprite": format!("witch_atelier:block/dust_cloud_{matter}")}}}));
        }
    }
    for (sunk, height) in HEIGHTS.into_iter().enumerate() {
        // DustCloudBlock tells which sides are inside the cloud, and only sides with a cullface are asked for
        let mut faces = Map::new();
        for side in ["north", "south", "west", "east"] {
            faces.insert(side.into(), json!({"uv": [0, 16 - height, 16, 16], "texture": "#all", "cullface": side}));
        }
        faces.insert("up".into(), json!({"uv": [0, 0, 16, 16], "texture": "#all"}));
        if height == 16 {
            faces["up"]["cullface"] = json!("up");
        }
        faces.insert("down".into(), json!({"uv": [0, 0, 16, 16], "texture": "#all", "cullface": "down"}));
        out.json(&format!("{ASSETS}/models/block/dust_cloud_{sunk}.json"), &json!({"parent": "minecraft:block/block", "textures": {"particle": "#all"},
            "elements": [{"from": [0, 0, 0], "to": [16, height, 16], "faces": faces}]}));
    }
}
