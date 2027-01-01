//! What mages wear: textures of the shapes of MageAttireModel.java, icons and item models.
//! Cloth is painted in light greys, for the game to dye. Whatever keeps its color goes on the overlay.

use crate::common::{opaque, Color, Out, ASSETS};
use crate::random::Random;
use fancy_regex::Regex;
use image::RgbaImage;
use serde_json::json;
use std::collections::HashMap;

const SHAPES: &str = "src/main/java/com/witchatelier/mc/client/entity/MageAttireModel.java";

const GOLD: Color = [201, 150, 58];
const GOLD_LIGHT: Color = [240, 205, 112];
const GOLD_DARK: Color = [132, 88, 34];
const IVORY: Color = [240, 234, 220];
const IVORY_DARK: Color = [204, 194, 176];
const RIBBON: Color = [62, 48, 50];
const RIBBON_DARK: Color = [40, 30, 35];
const LEATHER: Color = [112, 74, 46];
const LEATHER_LIGHT: Color = [146, 102, 66];
const LEATHER_DARK: Color = [70, 45, 31];

struct Piece {
    name: String,
    uv: [i32; 2],
    size: [i32; 3],
}

#[derive(Default)]
struct Layer {
    pieces: Vec<Piece>,
    size: (u32, u32),
}

/// The pieces of each method, as written in the model. Those that are mirrored show the texture of the other side.
fn layers(java: &str) -> HashMap<String, Layer> {
    let method = Regex::new(r"static LayerDefinition (\w+)\(\)").unwrap();
    let sheet = Regex::new(r"LayerDefinition\.create\(mesh, (\d+), (\d+)\)").unwrap();
    let piece = Regex::new(r#"piece\((.+?), "(\w+)", (.+), (true|false)\);"#).unwrap();
    let (mut all, mut current) = (HashMap::<String, Layer>::new(), String::new());
    for line in java.lines() {
        if let Some(found) = method.captures(line).unwrap() {
            current = found[1].to_string();
            all.insert(current.clone(), Layer::default());
        } else if let Some(found) = sheet.captures(line).unwrap() {
            all.get_mut(&current).unwrap().size = (found[1].parse().unwrap(), found[2].parse().unwrap());
        } else if let (Some(found), Some(layer)) = (piece.captures(line).unwrap(), all.get_mut(&current)) {
            let n: Vec<i32> = found[3].split(',').map(|v| v.trim().trim_end_matches('F').parse::<f64>().unwrap() as i32).collect();
            if &found[4] == "false" {
                layer.pieces.push(Piece { name: found[2].to_string(), uv: [n[0], n[1]], size: [n[5], n[6], n[7]] });
            }
        }
    }
    all
}

/// Where each side is on the sheet: u, v, width, height.
/// Columns go from the wearer's right to the left on the front, and round from there.
fn faces(piece: &Piece) -> [(&'static str, [i32; 4]); 6] {
    let ([u, v], [w, h, d]) = (piece.uv, piece.size);
    [("top", [u + d, v, w, d]), ("bottom", [u + d + w, v, w, d]), ("right", [u, v + d, d, h]), ("front", [u + d, v + d, w, h]),
        ("left", [u + d + w, v + d, d, h]), ("back", [u + 2 * d + w, v + d, w, h])]
}

/// Light grey of the cloth: soft vertical folds, that open towards the bottom.
fn fold(name: &str, side: &str, x: i32, y: i32, height: i32) -> i32 {
    let mut crc = flate2::Crc::new();
    crc.update(format!("{name}{side}").as_bytes());
    let seed = crc.sum() as u64;
    let (down, tall) = (y as f64, height as f64);
    let wave = (x as f64 * 1.9 + (seed % 7) as f64).sin() * (0.35 + 0.65 * down / (tall - 1.0).max(1.0));
    let mut hand = Random::new(seed + x as u64 * 31 + y as u64 * 977);
    let grey = 222.0 + 13.0 * wave - 14.0 * down / tall.max(1.0) + hand.choice(&[-4.0, 0.0, 0.0, 3.0]);
    let light = match side { "top" => 8.0, "bottom" => -46.0, "right" | "left" => -8.0, "back" => -3.0, _ => 0.0 };
    (light + grey).round_ties_even() as i32
}

enum Look {
    Cloth,
    /// Darker or lighter cloth
    Shade(i32),
    Dyed(Color),
}

use Look::{Cloth, Dyed, Shade};

/// What is not plain cloth.
fn outfit(name: &str, side: &str, x: i32, y: i32, w: i32, h: i32) -> Look {
    let around = matches!(side, "right" | "front" | "left" | "back");
    let middle = (x as f64 - (w - 1) as f64 / 2.0).abs();
    let to_back = if side == "right" { x } else { w - 1 - x };
    let hem = around && y == h - 1;
    let stitched = |even: Color, odd: Color| Dyed(if x % 2 == 0 { even } else { odd });
    match name {
        // ---- the hat
        "band" => {
            // Higher on the front than behind
            let top = match side { "front" => 0, "back" => 2, _ => (to_back <= 5) as i32 };
            match () {
                _ if side == "bottom" => Dyed(RIBBON_DARK),
                _ if around && y == top - 1 => Dyed(RIBBON),
                _ if around && y >= top => Dyed(if y == h - 1 { IVORY_DARK } else { IVORY }),
                _ => Cloth,
            }
        }
        // The band ends in a peak, over the forehead
        "cone" if side == "front" && middle <= 0.5 + y as f64 => Dyed(IVORY),
        "cone" if side == "front" && middle <= 1.5 + y as f64 => Dyed(RIBBON),
        "cone" if matches!(side, "left" | "right") && hem && to_back > 4 => Dyed(RIBBON),
        "stud" => Dyed(if matches!(side, "front" | "top") { GOLD_LIGHT } else { GOLD }),
        "tip" if side != "bottom" && (y == 0 || side == "top") => Dyed(GOLD),
        "tassel" => Dyed(if y == 0 || side == "top" { GOLD_LIGHT } else if y == 1 { GOLD_DARK } else if (x + y) % 2 != 0 { GOLD } else { GOLD_LIGHT }),
        // ---- the mantle
        "cape" if side == "front" && (middle < 1.0 && (y as f64) < 3.0 - middle || middle < 2.0 && y == 0) => Dyed(RIBBON),
        "cape" if side == "front" && middle == 2.5 && matches!(y, 1 | 3) => Dyed(GOLD),
        "cape" if side == "back" && matches!((x, y), (2, 1) | (3, 1) | (4, 1) | (5, 2) | (5, 3) | (4, 3) | (3, 3) | (3, 2)) => Dyed(IVORY),
        "cape" | "shoulder" if hem => Shade(-34),
        "coat" if side == "front" && middle == 2.5 && matches!(y, 6 | 8) => Dyed(GOLD),
        "coat" if side == "front" && middle < 1.0 => Shade(if 2 * x < w { -26 } else { -8 }),
        "mantle" if matches!(side, "back" | "front") => match () {
            _ if y == h - 2 && x % 2 == 0 => Dyed(GOLD),
            _ if y == h - 1 => stitched(GOLD, GOLD_DARK),
            _ if side == "front" => Shade(-40),
            _ if matches!((x, y), (5, 14) | (6, 14) | (4, 15) | (7, 15) | (5, 16) | (6, 16)) => Dyed(GOLD),
            _ => Cloth,
        },
        // The armband of those who learn and teach
        "sleeve" if around && matches!(y, 5 | 7) => Dyed(RIBBON),
        "sleeve" if around && y == 6 => Dyed(IVORY),
        "sleeve" if around && y >= 9 => Shade(-30),
        "cuff" if side == "bottom" => Dyed(RIBBON_DARK),
        "cuff" if hem => stitched(GOLD_DARK, GOLD),
        "skirt" if hem => stitched(GOLD, GOLD_DARK),
        "skirt" if side == "left" => Shade(-30),
        // ---- under it
        "sash" => Dyed(if y != 1 || !around { RIBBON } else { RIBBON_DARK }),
        "buckle" => Dyed(if side == "front" && (x + y) % 2 == 0 { GOLD_LIGHT } else { GOLD }),
        "pouch" => Dyed(match side {
            "right" | "left" if y == 0 => LEATHER_LIGHT,
            "right" | "left" if (x, y) == (1, 1) => GOLD,
            "top" => LEATHER_LIGHT,
            "bottom" => LEATHER_DARK,
            _ => LEATHER,
        }),
        "tunic" if side == "front" && middle < 1.0 => Shade(-28),
        "trouser" if around && y == 9 => Dyed(RIBBON),
        "trouser" => Shade(if around && y > 9 { -22 } else { -10 }),
        // ---- the boots
        "sole" if side != "top" => Dyed(LEATHER_DARK),
        "shaft" if around && matches!(y, 1 | 4) => Dyed(if side == "front" && x == 1 { GOLD } else { LEATHER }),
        "shaft" if around => Shade(-16),
        "turn" => Shade(12),
        "toe" => Shade(if y != 0 { -6 } else { 8 }),
        _ => Cloth,
    }
}

fn paint(layer: &Layer, base: &mut RgbaImage, overlay: &mut RgbaImage) {
    for piece in &layer.pieces {
        let name = piece.name.strip_prefix("right_").unwrap_or(&piece.name);
        for (side, [u, v, w, h]) in faces(piece) {
            for (x, y) in (0..h).flat_map(|y| (0..w).map(move |x| (x, y))) {
                let mut grey = fold(name, side, x, y, h).clamp(120, 250);
                let look = outfit(name, side, x, y, w, h);
                if let Shade(more) = look {
                    grey = (grey + more).clamp(90, 250);
                }
                let at = ((u + x) as u32, (v + y) as u32);
                base.put_pixel(at.0, at.1, opaque([grey as u8; 3]));
                if let Dyed(color) = look {
                    let light = 0.9 + grey as f64 / 2400.0;
                    overlay.put_pixel(at.0, at.1, opaque(color.map(|c| (c as f64 * light).round_ties_even().min(255.0) as u8)));
                }
            }
        }
    }
}

// ---------------------------------------------------------------- icons: digits are cloth, from dark to light

const COLORS: [(char, Color); 10] = [('g', GOLD), ('h', GOLD_LIGHT), ('j', GOLD_DARK), ('i', IVORY), ('k', IVORY_DARK), ('r', RIBBON), ('s', RIBBON_DARK), ('l', LEATHER),
    ('m', LEATHER_LIGHT), ('n', LEATHER_DARK)];
const GREYS: [u8; 5] = [104, 158, 192, 220, 245];
const ICONS: [(&str, [&str; 16]); 4] = [
    ("mage_hat", [
        "..........hg....",
        ".........1ghj...",
        "........141.g...",
        ".......1541.j...",
        ".......1431.....",
        "......15421.....",
        "......15431.....",
        ".....154321.....",
        ".....1544321....",
        "....15543321....",
        "....154ii321....",
        "...155iiii321...",
        "...1riiihiiir1..",
        "..1riiiiiiiikr1.",
        "..1iiiiiiiiikk1.",
        "...1111kkk1111..",
    ]),
    ("mage_robe", [
        ".....rrrrrr.....",
        "...1155rr5511...",
        "..155555555431..",
        ".15554g55g44321.",
        ".15544555543321.",
        ".1111g4554g1111.",
        "1541r544431r1431",
        "15ir15444321ri31",
        "14r.14544321.r31",
        "1431145443211431",
        "jgj.15444321.jgj",
        "....15434321....",
        "...1554434321...",
        "...1544334321...",
        "..1gjgjgjgjgj1..",
        "..111111111111..",
    ]),
    ("mage_leggings", [
        "................",
        "...srrrrrrrrs...",
        "...srrrhgrrrs...",
        "...1rrrggrrll...",
        "...1544443lml1..",
        "...1544433lgl1..",
        "...15443143nn1..",
        "...15431154321..",
        "...15431.15431..",
        "...15431.15431..",
        "...15431.15431..",
        "...15431.15431..",
        "...rrrrr.rrrrr..",
        "...13321.13321..",
        "...13321.13321..",
        "...11111.11111..",
    ]),
    ("mage_boots", [
        "................",
        "................",
        "..11111..11111..",
        ".1555431155543..",
        ".1444321144432..",
        "..14431..14431..",
        "..llgll..llgll..",
        "..15431..15431..",
        "..15431..15431..",
        "..14431..14431..",
        "..llgll..llgll..",
        ".115431.115431..",
        "1555431155543...",
        "1443321144332...",
        "nnnnnnnnnnnnn...",
        "................",
    ]),
];

fn icon(out: &mut Out, name: &str, drawing: &[&str; 16]) {
    let (mut base, mut overlay) = (RgbaImage::new(16, 16), RgbaImage::new(16, 16));
    for (y, line) in drawing.iter().enumerate() {
        assert_eq!(line.len(), 16, "{name}, line {y}");
        for (x, c) in line.chars().enumerate() {
            if let Some(shade) = c.to_digit(10) {
                base.put_pixel(x as u32, y as u32, opaque([GREYS[shade as usize - 1]; 3]));
            } else if let Some((_, color)) = COLORS.iter().find(|(code, _)| *code == c) {
                overlay.put_pixel(x as u32, y as u32, opaque(*color));
            }
        }
    }
    out.png(&format!("{ASSETS}/textures/item/{name}.png"), &base);
    out.png(&format!("{ASSETS}/textures/item/{name}_overlay.png"), &overlay);
    out.json(&format!("{ASSETS}/models/item/{name}.json"), &json!({"parent": "minecraft:item/generated",
        "textures": {"layer0": format!("witch_atelier:item/{name}"), "layer1": format!("witch_atelier:item/{name}_overlay")}}));
}

pub fn bake(out: &mut Out) {
    let layers = layers(&out.read(SHAPES));
    for (folder, methods) in [("humanoid", vec!["hat", "robe", "boots"]), ("humanoid_leggings", vec!["leggings"])] {
        let (w, h) = layers[methods[0]].size;
        let (mut base, mut overlay) = (RgbaImage::new(w, h), RgbaImage::new(w, h));
        methods.iter().for_each(|method| paint(&layers[*method], &mut base, &mut overlay));
        out.png(&format!("{ASSETS}/textures/entity/equipment/{folder}/mage_attire.png"), &base);
        out.png(&format!("{ASSETS}/textures/entity/equipment/{folder}/mage_attire_overlay.png"), &overlay);
    }
    ICONS.iter().for_each(|(name, drawing)| icon(out, name, drawing));
}
