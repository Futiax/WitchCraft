//! Observer goggles: the item, and what is worn (the head of an armor texture).

use crate::common::{opaque, rgb, Out, ASSETS};
use image::RgbaImage;

const COLORS: [(char, u32); 8] = [('s', 0x5b3a24), ('S', 0x7a5233), ('d', 0x7d5312), ('g', 0xc9922e), ('G', 0xf3cf6b), ('b', 0x2f8fa8), ('c', 0x6fd6e0), ('w', 0xe6fdff)];

/// From row 4
const ITEM: [&str; 9] = [
    "s..............s",
    "S.dgg......ggd.S",
    "SdgGGg....gGGgdS",
    ".gGbcGg..gGbcGg.",
    ".gbbcwgGGgbbcwg.",
    ".gbbccgddgbbccg.",
    ".gbbbcg..gbbbcg.",
    ".dgbbgd..dgbbgd.",
    "..dggd....dggd..",
];
/// Right side, front, left side and back of the head, 8 pixels each, from row 11
const WORN: [&str; 4] = [
    "........dGGddGGd",
    "SSSSSSSSgbwggbwgSSSSSSSSSSSSSSSS",
    "ssssssssgbcggbcgssssssssssssssss",
    "........dggddggd",
];

fn draw(image: &mut RgbaImage, rows: &[&str], top: u32) {
    for (y, row) in rows.iter().enumerate() {
        for (x, code) in row.chars().enumerate() {
            if let Some((_, color)) = COLORS.iter().find(|(c, _)| *c == code) {
                image.put_pixel(x as u32, top + y as u32, opaque(rgb(*color)));
            }
        }
    }
}

pub fn bake(out: &mut Out) {
    let mut item = RgbaImage::new(16, 16);
    draw(&mut item, &ITEM, 4);
    out.png(&format!("{ASSETS}/textures/item/observer_goggles.png"), &item);
    let mut worn = RgbaImage::new(64, 32);
    draw(&mut worn, &WORN, 11);
    out.png(&format!("{ASSETS}/textures/entity/equipment/humanoid/observer_goggles.png"), &worn);
}
