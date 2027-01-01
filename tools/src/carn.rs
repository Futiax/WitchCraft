//! Furniture of Carn and of its workshops: textures and block models.
//! Everything faces north; the blockstates turn it. The game tells cutout from solid by the texture itself, only what is
//! half transparent has to say so.

use crate::common::{cross, mix, model, rgb, Color, Cube, Out, ASSETS};
use crate::random::Random;
use crate::{cube, uv};
use image::{Rgba, RgbaImage};
use serde_json::{json, Map, Value};
use std::f64::consts::PI;

// ---------------------------------------------------------------- textures

/// Lighter above 0, darker below. Light is warm, shadow is cold.
fn shade(color: Color, t: f64) -> Color {
    if t > 0.0 { mix(color, [255, 244, 214], t) } else { mix(color, [24, 16, 34], -t) }
}

/// 16 x 16 pixels. What is drawn outside is lost.
struct Texture {
    name: String,
    image: RgbaImage,
}

impl Texture {
    fn clear(name: &str) -> Self {
        Texture { name: name.into(), image: RgbaImage::new(16, 16) }
    }

    fn of(name: &str, [r, g, b]: Color) -> Self {
        Texture { name: name.into(), image: RgbaImage::from_pixel(16, 16, Rgba([r, g, b, 255])) }
    }

    /// Each pixel on its own.
    fn paint(mut self, color: impl Fn(i32, i32) -> Option<Color>) -> Self {
        for (x, y) in all(16, 16) {
            if let Some(color) = color(x, y) {
                self.set(x, y, color);
            }
        }
        self
    }

    fn set(&mut self, x: i32, y: i32, color: Color) {
        self.glaze(x, y, color, 255);
    }

    fn glaze(&mut self, x: i32, y: i32, [r, g, b]: Color, alpha: u8) {
        if (0..16).contains(&x) && (0..16).contains(&y) {
            self.image.put_pixel(x as u32, y as u32, Rgba([r, g, b, alpha]));
        }
    }

    fn save(&self, out: &mut Out) {
        out.png(&format!("{ASSETS}/textures/block/{}.png", self.name), &self.image);
    }
}

/// Row by row.
fn all(w: i32, h: i32) -> impl Iterator<Item = (i32, i32)> {
    (0..h).flat_map(move |y| (0..w).map(move |x| (x, y)))
}

/// From the middle of a texture.
fn far(x: i32, y: i32) -> f64 {
    (x as f64 - 7.5).hypot(y as f64 - 7.5)
}

/// Boards with a lit upper edge, a dark joint and some grain.
fn planks(name: &str, base: Color, height: i32, seed: u64, vertical: bool, contrast: f64) -> Texture {
    let mut hand = Random::new(seed);
    let mut out = Texture::of(name, base);
    for row in (0..16).step_by(height as usize) {
        let tone = hand.uniform(-0.07, 0.05) * contrast;
        let joint = hand.range(3, 13) as i32;
        for y in 0..height {
            let (mut run, mut grain) = (0, 0.0);
            for x in 0..16 {
                if run == 0 {
                    run = hand.range(2, 6);
                    grain = hand.choice(&[-0.07, 0.0, 0.0, 0.05]) * contrast;
                }
                run -= 1;
                let edge = if y == 0 { 0.11 } else if y == height - 1 { -0.26 } else { 0.0 };
                let mut t = tone + grain + edge * contrast;
                if x == joint && y < height - 1 {
                    t -= 0.16 * contrast;
                }
                let (x, y) = if vertical { (row + y, x) } else { (x, row + y) };
                out.set(x, y, shade(base, t));
            }
        }
    }
    out
}

fn speckled(name: &str, base: Color, seed: u64, spread: f64) -> Texture {
    let mut hand = Random::new(seed);
    let mut out = Texture::of(name, base);
    for (x, y) in all(16, 16) {
        out.set(x, y, shade(base, hand.choice(&[-spread, -spread / 2.0, 0.0, 0.0, 0.0, spread / 2.0, spread])));
    }
    out
}

// ---------------------------------------------------------------- the rack of vials

const LIQUIDS: [u32; 6] = [0x8FB9DE, 0xE09A35, 0xA98BD0, 0x3FAE78, 0xE88FA6, 0xEDDDB0];

fn vial_rack(out: &mut Out) {
    let wood = rgb(0x5E3B22);
    planks("apothecary_vial_rack_wood", wood, 4, 3, false, 1.0).save(out);
    let mut panel = planks("apothecary_vial_rack_side", wood, 16, 5, true, 0.6);
    for i in 0..16 {
        for (near, t) in [(0, 0.1), (1, 0.0), (2, -0.42)] {
            for (x, y) in [(i, near), (near, i), (i, 15 - near), (15 - near, i)] {
                if near <= i && i <= 15 - near {
                    panel.set(x, y, shade(wood, t + if near == 2 && (y == 13 || x == 13) { 0.2 } else { 0.0 }));
                }
            }
        }
    }
    panel.save(out);
    speckled("apothecary_vial_rack_inside", rgb(0x2C1B14), 4, 0.1).save(out);
    // Each liquid: a body of 3 by 4 pixels, lit from the left, with some empty glass on top
    let mut vials = Texture::of("apothecary_vial_rack_vials", rgb(0xC9A06A));
    for (i, liquid) in LIQUIDS.into_iter().enumerate() {
        let (x, y, liquid) = (i as i32 % 4 * 4, i as i32 / 4 * 4, rgb(liquid));
        for (column, light) in [0.45, 0.0, -0.22].into_iter().enumerate() {
            vials.set(x + column as i32, y, mix(rgb(0xDCEBF0), liquid, 0.15 + 0.12 * column as f64));
            for row in 1..4 {
                vials.set(x + column as i32, y + row, shade(liquid, light - 0.08 * (row - 1) as f64));
            }
        }
        vials.set(x, y + 1, [255; 3]);
        vials.set(x + 3, y, shade(liquid, 0.2));
    }
    for (x, y) in all(4, 4).map(|(x, y)| (12 + x, 12 + y)) {
        vials.set(x, y, shade(rgb(0xC08E55), if y == 12 { 0.12 } else if (x + y) % 3 == 0 { -0.12 } else { 0.0 }));
    }
    vials.save(out);

    let frame = || {
        let mut frame = vec![
            cube!((0, 0, 13), (16, 16, 16), "wood").with("n", "inside").with("wes", "side"),
            cube!((0, 0, 0), (1, 16, 13), "side").on("newud").with("neud", "wood"),
            cube!((15, 0, 0), (16, 16, 13), "side").on("newud").with("nwud", "wood"),
            cube!((1, 15, 0), (15, 16, 13), "wood").on("nud"),
            cube!((1, 0, 0), (15, 1, 13), "wood").on("nud"),
        ];
        // Slightly behind the outer frame, and the shelves behind the uprights
        frame.extend([5, 10].map(|x| cube!((x, 1, 0.5), (x + 1, 15, 13), "wood").on("nwe")));
        frame.extend([5, 10].into_iter().flat_map(|y| [1, 6, 11].map(|x| cube!((x, y, 0.75), (x + 4, y + 1, 13), "wood").on("nud"))));
        frame
    };
    // In which order they fill up, and what stands there: how wide, how high
    let order = [4, 0, 5, 7, 2, 6, 1, 8, 3];
    let kinds = [(2.0, 2.0), (1.6, 2.4), (2.6, 1.6)];
    for (filled, count) in [0, 2, 5, 7, 9].into_iter().enumerate() {
        let mut elements = frame();
        for cell in &order[..count] {
            let (column, row) = (cell % 3, cell / 3);
            let (wide, high) = kinds[((cell * 2 + row) % 3) as usize];
            let liquid = (cell * 5 + row) % 6;
            let (u, v) = (liquid % 4 * 4, liquid / 4 * 4);
            let (x, y, z) = ((3 + 5 * column) as f64 + (cell % 3 - 1) as f64 * 0.25, (1 + 5 * row) as f64, 3.6 + (cell % 2) as f64 * 0.8);
            let half = wide / 2.0;
            elements.push(cube!((x - half, y, z - half), (x + half, y + high, z + half), "vials").on("nweu").loose()
                .uvs(&[('*', uv!(u, v, u + 3, v + 4)), ('u', uv!(u + 3, v, u + 4, v + 1))]));
            elements.push(cube!((x - 0.5, y + high, z - 0.5), (x + 0.5, y + high + 1.0, z + 0.5), "vials").on("nweu").uv(uv!(13, 12, 15, 14)).loose());
        }
        let textures = [("wood", "apothecary_vial_rack_wood"), ("side", "apothecary_vial_rack_side"), ("inside", "apothecary_vial_rack_inside"), ("vials", "apothecary_vial_rack_vials")];
        model(out, &format!("block/apothecary_vial_rack_{filled}"), &textures, &elements, true);
    }
}

// ---------------------------------------------------------------- the leaded glass

/// A circle on each crossing of the leads: they meet from one block to the next, as over the workbench of the shop.
fn lattice_glass(out: &mut Out) {
    let mut glass = Texture::clear("atelier_lattice_glass");
    let lead = rgb(0x4A3A30);
    for (x, y) in all(16, 16) {
        let (dx, dy, far) = (x as f64 - 7.5, y as f64 - 7.5, far(x, y));
        let ring = (4.2..5.6).contains(&far);
        if ring || far >= 5.0 && dx.abs().min(dy.abs()) < 1.0 {
            let lit = if ring { dx + dy < -5.5 } else if dy.abs() < 1.0 { dy < 0.0 } else { dx < 0.0 };
            glass.set(x, y, shade(lead, if lit { 0.22 } else { -0.12 }));
            continue;
        }
        let pane = mix(rgb(0xF6F3E4), rgb(0xC4E0EC), ((x + y) as f64 / 30.0).clamp(0.0, 1.0));
        let glint = far < 4.2 && matches!(x + y, 11 | 12) || far >= 5.6 && (x - y).rem_euclid(16) == 9 && dx * dy < 0.0;
        if glint {
            glass.glaze(x, y, mix(pane, [255; 3], 0.7), 135);
        } else {
            glass.glaze(x, y, pane, if far < 4.2 { 78 } else { 66 });
        }
    }
    glass.save(out);
    out.json(&format!("{ASSETS}/models/block/atelier_lattice_glass.json"),
        &json!({"parent": "minecraft:block/cube_all", "textures": {"all": {"force_translucent": true, "sprite": "witch_atelier:block/atelier_lattice_glass"}}}));
}

// ---------------------------------------------------------------- the pens on the wall

fn pen_rack(out: &mut Out) {
    planks("pen_display_rack_wood", rgb(0x4B2F1E), 4, 8, true, 1.0).save(out);
    let mut pens = Texture::clear("pen_display_rack_pens");
    // Rows of 2 pixels, lit from above: shafts, then metals
    for (row, color) in [0xB9BEC4, 0x6B5A55, 0xD9D3C6, 0x7F8C96].into_iter().enumerate() {
        let mut hand = Random::new(row as u64);
        for x in 0..12 {
            let tone = hand.choice(&[-0.1, 0.0, 0.0, 0.08]);
            pens.set(x, row as i32 * 2, shade(rgb(color), 0.18 + tone));
            pens.set(x, row as i32 * 2 + 1, shade(rgb(color), -0.2 + tone));
        }
    }
    for (row, color) in [(0, 0xE0B04A), (1, 0xAEB9C6)] {
        for x in 0..4 {
            pens.set(12 + x, row * 2, shade(rgb(color), if x == 1 { 0.4 } else { 0.12 }));
            pens.set(12 + x, row * 2 + 1, shade(rgb(color), -0.25));
        }
    }
    // Two small feathers lying along the shaft, 7 by 2
    for (i, color) in [(0, 0xEDEBE2), (1, 0x4F9C97)] {
        for (x, y) in all(7, 2).filter(|(x, y)| *y == 1 || (1..6).contains(x)) {
            pens.set(i * 7 + x, 10 + y, shade(rgb(color), if y == 0 && x % 3 != 0 { 0.12 } else if x % 3 == 0 { -0.22 } else { 0.0 }));
        }
    }
    pens.save(out);
    let mut elements: Vec<Cube> = [3, 11].map(|x| cube!((x, 2, 14.5), (x + 2, 14, 16), "wood")).into();
    for x in [3.0, 11.0] {
        elements.extend([2.0, 13.25].map(|y| cube!((x - 0.25, y, 14.25), (x + 2.25, y + 0.75, 16), "wood").on("nweud")));
    }
    for (i, y) in [3.75, 6.25, 8.75, 11.25].into_iter().enumerate() {
        // Two pegs hold each of them
        for x in [3.5, 11.5] {
            elements.push(cube!((x, y - 0.5, 12.25), (x + 1.0, y, 14.5), "wood").on("nweud").loose());
            elements.push(cube!((x, y, 12), (x + 1.0, y + 0.75, 12.25), "wood").on("nsweu").loose());
        }
        let (metal, start, v) = (i % 2 * 2, 1.5 + (i * 3 % 4) as f64 * 0.25, i * 2);
        let long = [('*', uv!(0, v, 10, v + 2)), ('w', uv!(0, v, 1, v + 1)), ('e', uv!(0, v, 1, v + 1)), ('u', uv!(0, v, 10, v + 1)), ('d', uv!(0, v + 1, 10, v + 2))];
        let ferrule = [('*', uv!(12, metal, 14, metal + 2)), ('u', uv!(12, metal, 14, metal + 1)), ('d', uv!(12, metal + 1, 14, metal + 2))];
        elements.push(cube!((start + 2.5, y, 12.5), (13.5, y + 1.0, 13.5), "pens").uvs(&long).loose());
        elements.push(cube!((start + 1.0, y - 0.12, 12.38), (start + 2.5, y + 1.12, 13.62), "pens").uvs(&ferrule).loose());
        elements.push(cube!((start, y + 0.25, 12.75), (start + 1.0, y + 0.75, 13.25), "pens").on("nswud").uv(uv!(14, metal, 16, metal + 2)).loose());
        elements.push(cube!((13.5, y - 0.1, 12.4), (14.1, y + 1.1, 13.6), "pens").uvs(&ferrule).loose());
        if i % 2 == 1 {
            let u = if i == 1 { 0 } else { 7 };
            elements.push(cube!((5.25, y + 0.95, 13), (10.75, y + 2.25, 13), "pens").on("ns").uv(uv!(u, 10, u + 7, 12)).loose());
        }
    }
    model(out, "block/pen_display_rack", &[("wood", "pen_display_rack_wood"), ("pens", "pen_display_rack_pens")], &elements, true);
}

// ---------------------------------------------------------------- the lamp

const BRONZE: u32 = 0x8A6237;
const VERDIGRIS: u32 = 0x5E9C86;

/// Bronze with some verdigris, never much.
fn bronze(name: &str, seed: u64, tones: &[f64], stained: f64, how_much: f64) -> Texture {
    let mut hand = Random::new(seed);
    let mut metal = Texture::of(name, rgb(BRONZE));
    for (x, y) in all(16, 16) {
        let plain = shade(rgb(BRONZE), hand.choice(tones));
        metal.set(x, y, if hand.random() < stained { mix(plain, rgb(VERDIGRIS), how_much) } else { plain });
    }
    metal
}

fn pendant_lamp(out: &mut Out) {
    bronze("atelier_pendant_lamp_metal", 12, &[-0.12, -0.05, 0.0, 0.0, 0.06], 0.07, 0.45).save(out);
    Texture::clear("atelier_pendant_lamp_rim").paint(|x, y| Some(shade(rgb(BRONZE), if (x + y) % 5 == 0 { 0.42 } else { 0.26 }))).save(out);
    Texture::clear("atelier_pendant_lamp_inside").paint(|x, y| {
        let edge = (x as f64 - 7.5).abs().max((y as f64 - 7.5).abs());
        Some(mix(rgb(0xFFD98A), rgb(0xA8662C), (edge / 6.0).min(1.0)))
    }).save(out);
    Texture::clear("atelier_pendant_lamp_globe").paint(|x, y| {
        let far = ((x % 8) as f64 - 3.0).hypot((y % 8) as f64 - 3.0);
        Some(mix(rgb(0xFFFDF0), rgb(0xFFC768), (far / 5.5).min(1.0)))
    }).save(out);
    // A link seen from the front, then one seen from the side
    Texture::clear("atelier_pendant_lamp_chain").paint(|x, y| {
        let there = if matches!(y % 4, 1 | 2) { x == 0 || x == 2 } else { x == 1 };
        there.then(|| shade(rgb(0x5A4A3C), if x == 0 || y % 4 == 0 { 0.2 } else { -0.1 }))
    }).save(out);
    let mut elements: Vec<Cube> = cross(8.0, 8.0, 2.0, 10.0, 16.0, "chain", uv!(0, 0, 3, 6), 45.0).into();
    for (low, half, texture) in [(9, 1.5, "metal"), (8, 2.75, "metal"), (7, 4.0, "metal"), (6, 5.0, "rim")] {
        elements.push(cube!((8.0 - half, low, 8.0 - half), (8.0 + half, low + 1, 8.0 + half), texture).with("d", "inside").with("u", "metal"));
    }
    elements.push(cube!((7.25, 9.9, 7.25), (8.75, 10.5, 8.75), "rim").on("nsweu"));
    // Round: narrower at the bottom and where the shade holds it
    elements.push(cube!((5, 2.75, 5), (11, 5.25, 11), "globe").uvs(&[('*', uv!(0, 2, 6, 4.5)), ('u', uv!(0, 0, 6, 6)), ('d', uv!(0, 0, 6, 6))]).glow(15));
    elements.push(cube!((5.75, 2, 5.75), (10.25, 2.75, 10.25), "globe").on("nswed").uvs(&[('*', uv!(1, 5, 5.5, 5.75)), ('d', uv!(1, 1, 5.5, 5.5))]).glow(15));
    elements.push(cube!((5.75, 5.25, 5.75), (10.25, 6, 10.25), "globe").on("nswe").uv(uv!(1, 0.5, 5.5, 1.25)).glow(15));
    model(out, "block/atelier_pendant_lamp", &[("metal", "atelier_pendant_lamp_metal"), ("rim", "atelier_pendant_lamp_rim"), ("inside", "atelier_pendant_lamp_inside"),
        ("globe", "atelier_pendant_lamp_globe"), ("chain", "atelier_pendant_lamp_chain")], &elements, false);
    model(out, "block/atelier_pendant_lamp_chain_extension", &[("chain", "atelier_pendant_lamp_chain")], &cross(8.0, 8.0, 2.0, 16.0, 24.0, "chain", uv!(0, 0, 3, 8), 45.0), false);
}

// ---------------------------------------------------------------- the crates of the market

const QUARTERS: [(f64, f64); 4] = [(1.5, 1.5), (8.5, 1.5), (1.5, 8.5), (8.5, 8.5)];

/// The empty crate.
fn walls() -> Vec<Cube> {
    let mut walls = vec![
        cube!((0.5, 0, 0.5), (15.5, 10, 1.5), "wood").on("nsud").loose(),
        cube!((0.5, 0, 14.5), (15.5, 10, 15.5), "wood").on("nsud").loose(),
        cube!((0.5, 0, 1.5), (1.5, 10, 14.5), "wood").on("weu").loose(),
        cube!((14.5, 0, 1.5), (15.5, 10, 14.5), "wood").on("weu").loose(),
    ];
    walls.extend([(0, 0), (0, 14), (14, 0), (14, 14)].map(|(x, z)| cube!((x, 0, z), (x + 2, 11, z + 2), "post")));
    walls.extend([
        cube!((1.5, 0, 1.5), (14.5, 1, 14.5), "wood").on("d"),
        cube!((7.5, 5, 1.5), (8.5, 10.25, 14.5), "wood").on("uwens").loose(),
        cube!((1.5, 5, 7.5), (7.5, 10, 8.5), "wood").on("uns").loose(),
        cube!((8.5, 5, 7.5), (14.5, 10, 8.5), "wood").on("uns").loose(),
        cube!((5, 3, 0.2), (11, 7, 0.5), "label").on("nweud").loose()
            .uvs(&[('*', uv!(0, 0, 6, 4)), ('w', uv!(0, 0, 1, 4)), ('e', uv!(5, 0, 6, 4)), ('u', uv!(0, 0, 6, 1)), ('d', uv!(0, 3, 6, 4))]),
    ]);
    walls
}

/// Something round, of that size around its center.
fn ball([x, y, z]: [f64; 3], size: f64) -> Cube {
    let half = size / 2.0;
    cube!((x - half, y - half, z - half), (x + half, y + half, z + half), "goods").on("nsweu").loose()
}

fn crates(out: &mut Out) {
    let honey = rgb(0xB98A52);
    planks("market_spice_crate_wood", honey, 4, 21, false, 1.0).save(out);
    let mut post = planks("market_spice_crate_post", shade(honey, -0.16), 4, 22, true, 0.7);
    for y in [2, 7, 13] {
        [1, 14].into_iter().for_each(|x| post.set(x, y, rgb(0x4B4640)));
    }
    post.save(out);
    parchment().save(out);
    let mut save = |variant: i32, goods: Texture, elements: Vec<Cube>| {
        goods.save(out);
        model(out, &format!("block/market_spice_crate_{variant}"), &[("wood", "market_spice_crate_wood"), ("post", "market_spice_crate_post"), ("label", "market_spice_crate_label"),
            ("goods", &goods.name)], &elements, true);
    };
    save(0, powders(), powder_heaps());
    save(1, fruits(), fruit_heaps());
    save(2, herbs(), herb_heaps());
}

fn powders() -> Texture {
    let mut powders = Texture::clear("market_spice_crate_powders");
    for (i, color) in [0xF2B632, 0xC8401F, 0xD98324, 0x7C86D0].into_iter().enumerate() {
        let mut hand = Random::new(i as u64 + 40);
        for (x, y) in all(8, 8) {
            powders.set(i as i32 % 2 * 8 + x, i as i32 / 2 * 8 + y, shade(rgb(color), hand.choice(&[-0.16, -0.06, 0.0, 0.0, 0.08, 0.2])));
        }
    }
    powders
}

fn powder_heaps() -> Vec<Cube> {
    let mut elements = walls();
    for (i, (x, z)) in QUARTERS.into_iter().enumerate() {
        let (u, v) = ((i % 2 * 8) as f64, (i / 2 * 8) as f64);
        let top = [0.0, 0.35, 0.15, 0.45][i];
        for (inset, low, high) in [(0.0, 5.0, 9.0), (0.8, 9.0, 10.4), (1.6, 10.4, 11.5), (2.35, 11.5, 12.5 + top)] {
            let size = 6.0 - 2.0 * inset;
            elements.push(cube!((x + inset, low, z + inset), (x + inset + size, high, z + inset + size), "goods").on(if inset == 0.0 { "u" } else { "nsweu" }).loose()
                .uvs(&[('*', uv!(u + inset, v + 1.0, u + inset + size, v + 1.0 + high - low)), ('u', uv!(u + inset, v + inset, u + inset + size, v + inset + size))]));
        }
    }
    elements
}

/// One is 4 by 4 pixels: its side, its top, and a bed of them.
fn fruits() -> Texture {
    let mut fruits = Texture::clear("market_spice_crate_fruits");
    for (i, color) in [(0, 0xEB8A24), (1, 0xBF2A26), (2, 0xC9C24A), (3, 0x6A3C80)] {
        for (x, y) in all(4, 4) {
            let base = rgb(color);
            fruits.set(i * 4 + x, y, shade(base, if (x, y) == (1, 1) { 0.45 } else if x + y < 3 { 0.14 } else if x + y > 4 { -0.26 } else { 0.0 }));
            fruits.set(i * 4 + x, 4 + y, shade(base, if (x, y) == (2, 1) { -0.6 } else if y < 2 && x < 2 { 0.22 } else if x + y < 5 { 0.05 } else { -0.16 }));
            fruits.set(i * 4 + x, 8 + y, shade(base, if x == 3 || y == 3 { -0.45 } else if (x, y) == (0, 0) { 0.12 } else { -0.12 }));
        }
    }
    for (x, y) in all(3, 2) {
        fruits.set(x, 12 + y, shade(rgb(0x5F8F3A), if y == 0 { 0.15 } else { -0.1 }));
    }
    fruits
}

/// A bed of fruits, and some on top.
fn fruit_heaps() -> Vec<Cube> {
    let mut elements = walls();
    for (i, (x, z)) in QUARTERS.into_iter().enumerate() {
        let mut hand = Random::new(i as u64 + 71);
        let u = i * 4;
        for (a, b) in [(0, 0), (0, 3), (3, 0), (3, 3)] {
            let high = 9.0 + 0.4 * ((a + b + i as i32) % 2) as f64;
            let (x, z) = (x + a as f64, z + b as f64);
            elements.push(cube!((x, 5, z), (x + 3.0, high, z + 3.0), "goods").on("nsweu").uvs(&[('*', uv!(u, 8, u + 4, 12)), ('u', uv!(u, 4, u + 4, 8))]).loose());
        }
        let small = i == 3;
        let size = if small { 1.7 } else { 2.7 };
        let spots: &[(f64, f64)] = if small { &[(1.0, 1.1), (3.0, 1.0), (4.8, 1.4), (1.3, 3.0), (3.1, 3.1), (4.9, 3.3), (1.1, 4.9), (3.0, 4.9), (4.8, 5.0)] } else { &[(1.6, 1.6), (4.4, 1.9), (1.7, 4.4), (4.3, 4.6)] };
        for (n, (a, b)) in spots.iter().enumerate() {
            let low = 9.1 + hand.uniform(0.0, 0.5) + if small && n == 4 { 0.9 } else { 0.0 };
            let center = [x + a, low + size / 2.0, z + b];
            elements.push(ball(center, size).uvs(&[('*', uv!(u, 0, u + 4, 4)), ('u', uv!(u, 4, u + 4, 8))]).turned(center, 'y', crate::common::round_to(hand.uniform(-35.0, 35.0), 1)));
        }
        if i == 1 {
            elements.push(cube!((x + 1.9, 12, z + 1.4), (x + 3.4, 12.25, z + 2.2), "goods").uv(uv!(0, 12, 3, 14)).loose());
        }
    }
    elements
}

/// Herbs, flowers and roots.
fn herbs() -> Texture {
    let mut herbs = Texture::clear("market_spice_crate_herbs");
    for (i, (leaf, tips)) in [(0x7E9A6B, [0x9DB588, 0xB4C79C]), (0x6E8A45, [0xF0C93A, 0xF7E27A]), (0x71875C, [0x8E6CC4, 0xB59AE0])].into_iter().enumerate() {
        let mut hand = Random::new(i as u64 + 90);
        let (ox, oy) = (i as i32 % 2 * 8, i as i32 / 2 * 8);
        for x in 0..8 {
            let top = [2, 0, 1, 0, 1, 0, 2, 1][(x as usize + i * 3) % 8];
            for y in top..8 {
                if y < 3 {
                    herbs.set(ox + x, oy + y, rgb(tips[hand.below(2)]));
                } else if hand.random() < 0.8 || y > 5 {
                    herbs.set(ox + x, oy + y, shade(rgb(leaf), hand.choice(&[-0.3, -0.12, 0.0, 0.12])));
                }
            }
        }
    }
    for (x, y) in all(4, 4) {
        let bulb = shade(rgb(0xEDE3CC), if (x, y) == (1, 1) { 0.3 } else if x + y > 4 { -0.24 } else { 0.0 });
        herbs.set(8 + x, 8 + y, if y == 0 { mix(bulb, rgb(0xB07AA8), 0.35) } else { bulb });
        herbs.set(12 + x, 8 + y, if matches!((x, y), (1, 1) | (2, 2)) { rgb(0x9DB06A) } else { bulb });
        herbs.set(8 + x, 12 + y, shade(rgb(0x5E6E3E), [-0.25, -0.05, 0.1][((x * 2 + y * 3) % 3) as usize]));
        herbs.set(12 + x, 12 + y, shade(rgb(0xCDBE9E), if x == 3 || y == 3 { -0.4 } else { 0.0 }));
    }
    herbs
}

fn herb_heaps() -> Vec<Cube> {
    let mut elements = walls();
    for (i, (x, z)) in QUARTERS.into_iter().enumerate() {
        let roots = i == 3;
        elements.push(cube!((x, 5, z), (x + 6.0, 8.6, z + 6.0), "goods").on("u").uv(if roots { uv!(12, 12, 16, 16) } else { uv!(8, 12, 12, 16) }).loose());
        if roots {
            let mut hand = Random::new(5);
            for (a, b, low) in [(1.6, 1.6, 8.5), (4.4, 1.8, 8.6), (1.7, 4.4, 8.6), (4.4, 4.5, 8.5), (3.0, 3.1, 10.0)] {
                let center = [x + a, low + 1.25, z + b];
                elements.push(ball(center, 2.5).uvs(&[('*', uv!(8, 8, 12, 12)), ('u', uv!(12, 8, 16, 12))]).turned(center, 'y', crate::common::round_to(hand.uniform(-40.0, 40.0), 1)));
            }
            continue;
        }
        let (u, v) = (i % 2 * 8, i / 2 * 8);
        for (a, b, high) in [(1.9, 2.0, 12.6), (4.1, 2.2, 12.1), (2.1, 4.2, 12.2), (4.1, 4.1, 13.0)] {
            elements.extend(cross(x + a, z + b, 3.6, 8.6, high, "goods", uv!(u, v, u + 8, v + 7), if (a + b) % 2.0 < 1.0 { 45.0 } else { 30.0 }));
        }
    }
    elements
}

/// The parchment on the front, 6 by 4: two lines of the script of witches cannot be read at that size.
fn parchment() -> Texture {
    let paper = rgb(0xE9D8AE);
    Texture::of("market_spice_crate_label", paper).paint(|x, y| match (x, y) {
        (1 | 2 | 4, 1) | (1 | 3 | 4, 2) => Some(rgb(0x7A5A3C)),
        (0 | 5, 0 | 3) => Some(shade(paper, -0.18)),
        _ => None,
    })
}

// ---------------------------------------------------------------- the dried herbs

/// Hung by the stems: the string on top, the tie, then the plants spreading out down to their heads.
fn bunch(name: &str, stems: u32, leaves: u32, heads: [u32; 3], seed: u64) -> Texture {
    let mut hand = Random::new(seed);
    let mut out = Texture::clear(name);
    for y in 0..3 {
        out.set(7 + y % 2, y, shade(rgb(0xC9B184), -0.15 * (y % 2) as f64));
    }
    for (x, y) in all(4, 3) {
        out.set(6 + x, 2 + y, shade(rgb(stems), hand.choice(&[-0.2, 0.0, 0.12])));
    }
    for strand in 0..9i32 {
        let lean = (strand - 4) as f64 / 4.0;
        let end = 14 - (strand - 4).abs() / 2 - hand.below(2) as i32;
        for y in 5..end {
            let x = (7.5 + lean * (1.2 + 4.0 * ((y - 5) as f64 / 8.0).powf(0.8))).round_ties_even() as i32;
            let head = y >= end - if strand % 2 != 0 { 3 } else { 2 };
            let color = rgb(if head { heads[strand as usize % 3] } else if (y + strand) % 3 != 0 { leaves } else { stems });
            out.set(x, y, shade(color, hand.choice(&[-0.2, 0.0, 0.0, 0.14])));
            if (head || y > 7) && hand.random() < 0.55 {
                out.set(x + if lean >= 0.0 { 1 } else { -1 }, y, shade(color, -0.25));
            }
        }
    }
    // The hemp that ties them
    for x in 6..10 {
        out.set(x, 4, rgb(if x % 2 != 0 { 0xE0CB9C } else { 0xB4986A }));
    }
    out
}

fn herb_bundle(out: &mut Out) {
    bunch("dried_herb_bundle_sage", 0xB48A3E, 0x8C9A6E, [0xE9D27A, 0xD9B550, 0xA4AF84], 31).save(out);
    bunch("dried_herb_bundle_lavender", 0xA98544, 0x868F66, [0x8F78B8, 0xAE9AD0, 0x78639E], 32).save(out);
    // The drawing is 14 pixels high and hangs from the ceiling
    let whole = uv!(3, 0, 13, 14);
    let mut elements: Vec<Cube> = cross(8.0, 8.0, 9.6, 2.0, 16.0, "sage", whole, 45.0).into();
    elements.extend(cross(8.0, 8.0, 9.0, 3.2, 16.0, "lavender", whole, 0.0));
    elements.push(cube!((7, 11.2, 7), (9, 12.2, 9), "sage").on("nswe").uv(uv!(6, 4, 10, 5)).loose());
    model(out, "block/dried_herb_bundle", &[("sage", "dried_herb_bundle_sage"), ("lavender", "dried_herb_bundle_lavender")], &elements, false);
}

// ---------------------------------------------------------------- the stairs around the Silver Tree

/// Treads without risers, on carved strings.
fn step(low: f64) -> Vec<Cube> {
    let mut out = vec![
        cube!((0, low + 6.0, 0), (16, low + 8.0, 16), "tread").loose(),
        cube!((0.5, low + 5.25, 0.5), (15.5, low + 6.0, 15.5), "side").on("nswed").uv(uv!(0, 7, 15, 7.75)).loose(),
    ];
    out.extend([0.25, 14.25].map(|x| cube!((x, low, 0), (x + 1.5, low + 5.25, 16), "side").on("nswed").loose()
        .uvs(&[('w', uv!(0, 0, 16, 5.25)), ('e', uv!(0, 0, 16, 5.25)), ('d', uv!(0, 8, 1.5, 16)), ('*', uv!(6, 8, 7.5, 13.25))])));
    // The corbel under the middle
    out.push(cube!((1.75, low + 3.25, 5), (14.25, low + 5.25, 11), "tread").on("nsd").loose());
    out.push(cube!((1.75, low + 1.75, 6.5), (14.25, low + 3.25, 9.5), "tread").on("nsd").loose());
    out
}

/// Two branches twisted together, as in the shop: the handrail climbs half a block over each step and goes on from one to the next.
/// Along the west side: how far each end climbs, from 0 for level with this step to 1 for the next.
fn rail(low: f64, south: f64, north: f64) -> Vec<Cube> {
    let foot = low + 15.0 + 8.0 * south;
    let climb = 8.0 * (north - south);
    let angle = (climb / 16.0).atan().to_degrees();
    let length = 16.0 / angle.to_radians().cos();
    let middle = [1.0, foot + climb / 2.0, 8.0];
    let mut out = Vec::new();
    for (strand, v) in [(0.0, 0), (PI, 8)] {
        for i in 0..8 {
            // Two turns over a block, so that the next one takes over where this one ends
            let turn = strand + i as f64 * PI / 2.0 + 0.4;
            let (a, b) = (0.62 * turn.sin(), 0.62 * turn.cos());
            let (from, to) = (-length / 2.0 + i as f64 * length / 8.0 - 0.1, -length / 2.0 + (i + 1) as f64 * length / 8.0 + 0.1);
            let piece = cube!((1.0 + b - 0.65, middle[1] + a - 0.65, 8.0 - to), (1.0 + b + 0.65, middle[1] + a + 0.65, 8.0 - from), "rail").loose().uv(uv!(i * 2, v, i * 2 + 2, v + 2));
            out.push(if climb != 0.0 { piece.turned(middle, 'x', crate::common::round_to(angle, 3)) } else { piece });
        }
    }
    for z in [4.0, 12.0] {
        out.extend(baluster(1.0, z, low + 8.0, foot + climb * (1.0 - z / 16.0)));
    }
    out
}

/// Turned: a foot, a thin shaft, a ring.
fn baluster(x: f64, z: f64, low: f64, high: f64) -> [Cube; 3] {
    let middle = (low + high) / 2.0;
    [(0.8, low, low + 0.8), (0.45, low + 0.8, high), (0.7, middle - 0.4, middle + 0.4)].map(|(half, a, b)| cube!((x - half, a, z - half), (x + half, b, z + half), "rail").loose())
}

/// Where the railings of the west and of the north meet.
fn post(low: f64, climb: f64) -> Vec<Cube> {
    let top = low + 15.0 + 8.0 * climb;
    let mut out = vec![
        cube!((0, low + 8.0, 0), (2, (top + 1.2).min(32.0), 2), "side").loose(),
        cube!((-0.25, low + 8.0, -0.25), (2.25, low + 9.0, 2.25), "tread").uv(uv!(0, 0, 3, 3)).loose(),
    ];
    if top + 3.0 <= 32.0 {
        out.push(cube!((-0.25, top + 1.2, -0.25), (2.25, top + 2.0, 2.25), "tread").uv(uv!(0, 0, 3, 3)).loose());
        out.push(cube!((0.4, top + 2.0, 0.4), (1.6, top + 3.0, 1.6), "tread").uv(uv!(4, 0, 6, 2)).loose());
    }
    out
}

fn spiral_stair(out: &mut Out) {
    const NAME: &str = "silverwood_spiral_stair";
    let wood = rgb(0x6A4529);
    planks("silverwood_spiral_stair_tread", wood, 4, 51, false, 1.0).save(out);
    let mut side = planks("silverwood_spiral_stair_side", shade(wood, -0.18), 8, 52, false, 1.0);
    for x in 0..16 {
        // A carved wave along the string
        let wave = 2 + (1.2 * (x as f64 * PI / 8.0).sin()).round_ties_even() as i32;
        side.set(x, wave, shade(wood, 0.2));
        side.set(x, wave + 1, shade(wood, -0.45));
    }
    side.save(out);
    planks("silverwood_spiral_stair_rail", rgb(0x3F2B20), 2, 53, false, 0.8).save(out);

    let wooden = [("tread", "silverwood_spiral_stair_tread"), ("side", "silverwood_spiral_stair_side")];
    let railing = [("rail", "silverwood_spiral_stair_rail")];
    // Where a level railing meets one that climbs away from it, each takes half of the slope
    let rails = [("flat", 0.0, 0.0), ("right", 0.0, 1.0), ("left", 1.0, 0.0), ("right_low", 0.0, 0.5), ("right_high", 0.5, 1.0), ("left_low", 0.5, 0.0), ("left_high", 1.0, 0.5)];
    let mut parts: Vec<Value> = Vec::new();
    // when: states of some sides, as in "right=flat|left"
    let mut part = |which: String, y: i32, when: &[(&str, &str)]| {
        let when: Map<String, Value> = when.iter().map(|(k, v)| (k.to_string(), json!(v))).collect();
        let mut apply = json!({"model": format!("witch_atelier:block/{NAME}_{which}")});
        if y != 0 {
            apply["y"] = json!(y);
        }
        parts.push(json!({"when": when, "apply": apply}));
    };
    const SIDES: [(&str, i32); 4] = [("west", 0), ("north", 90), ("east", 180), ("south", 270)];
    for (half, low) in [("bottom", 0.0), ("top", 8.0)] {
        model(out, &format!("block/{NAME}_open_{half}"), &wooden, &step(low), true);
        for (facing, y) in [("north", 0), ("east", 90), ("south", 180), ("west", 270)] {
            part(format!("open_{half}"), y, &[("facing", facing), ("half", half)]);
        }
        for (kind, south, north) in rails {
            model(out, &format!("block/{NAME}_rail_{kind}_{half}"), &railing, &rail(low, south, north), true);
        }
        for (kind, climb) in [("flat", 0.0), ("half", 0.5), ("high", 1.0)] {
            model(out, &format!("block/{NAME}_post_{kind}_{half}"), &wooden, &post(low, climb), true);
        }
        for (i, (side, y)) in SIDES.into_iter().enumerate() {
            let [right, across, left] = [1, 2, 3].map(|n| SIDES[(i + n) % 4].0);
            let shapes: [(&str, &[(&str, &str)]); 15] = [
                ("rail_right_high", &[(side, "right"), (left, "flat")]),
                ("rail_right", &[(side, "right"), (left, "none|left|right")]),
                ("rail_left_high", &[(side, "left"), (right, "flat"), (across, "none|flat|left")]),
                ("rail_left", &[(side, "left"), (right, "none|left|right")]),
                ("rail_left", &[(side, "left"), (right, "flat"), (across, "right")]),
                ("rail_right_low", &[(side, "flat"), (right, "right")]),
                ("rail_left_low", &[(side, "flat"), (left, "left"), (right, "none|flat|left")]),
                ("rail_flat", &[(side, "flat"), (left, "none|flat|right"), (right, "none|flat|left")]),
                ("post_high", &[(side, "right"), (right, "flat|left|right")]),
                ("post_high", &[(side, "flat|left"), (right, "left")]),
                ("post_half", &[(side, "flat"), (right, "right")]),
                ("post_half", &[(side, "left"), (right, "flat"), (across, "none|flat|left")]),
                ("post_flat", &[(side, "flat"), (right, "flat")]),
                ("post_flat", &[(side, "left"), (right, "right")]),
                ("post_flat", &[(side, "left"), (right, "flat"), (across, "right")]),
            ];
            for (shape, when) in shapes {
                part(format!("{shape}_{half}"), y, &[&[("half", half)], when].concat());
            }
        }
    }
    let rows: Vec<String> = parts.iter().map(|part| format!("    {part}")).collect();
    out.json_as(&format!("{ASSETS}/blockstates/{NAME}.json"), &json!({"multipart": parts}), &format!("{{\n  \"multipart\": [\n{}\n  ]\n}}\n", rows.join(",\n")));

    // In the hand: a length of it, in the middle
    let held: Vec<Cube> = rail(0.0, 0.0, 0.0).into_iter().map(|piece| piece.moved(7.0, -4.0)).collect();
    model(out, "item/silverwood_railing", &railing, &held, true);
}

// ---------------------------------------------------------------- Glowstone Path (Olruggio's stepping stone)

/// A beveled rim: how light the top, the left, the bottom and the right are.
fn rimmed(mut stone: Texture, base: Color, [top, left, bottom, right]: [f64; 4]) -> Texture {
    for i in 0..16 {
        stone.set(i, 0, shade(base, top));
        stone.set(0, i, shade(base, left));
        stone.set(i, 15, shade(base, bottom));
        stone.set(15, i, shade(base, right));
    }
    stone
}

fn glowstone_path(out: &mut Out) {
    let base = rgb(0x88847B);
    rimmed(speckled("glowstone_path_stone", base, 88, 0.11), base, [0.16, 0.12, -0.22, -0.18]).save(out);
    let mut side = speckled("glowstone_path_side", shade(base, -0.06), 89, 0.10);
    for x in 0..16 {
        [(0, 0.12), (4, -0.35), (5, -0.28), (15, -0.20)].into_iter().for_each(|(y, t)| side.set(x, y, shade(base, t)));
    }
    side.save(out);

    // Tintable carved seal seam on top (white/grey so BlockTintSource colors it cleanly)
    Texture::clear("glowstone_path_rune").paint(|x, y| {
        // Outer carved ring + 4 cardinal ticks + central diamond
        let far = far(x, y);
        let center = (x as f64 - 7.5).abs() + (y as f64 - 7.5).abs() <= 2.3;
        let tick = matches!((x, y), (7 | 8, 2 | 13) | (2 | 13, 7 | 8));
        let bright = (4.7..=5.3).contains(&far) || center;
        ((4.4..=5.65).contains(&far) || center || tick).then_some([if bright { 250 } else { 215 }; 3])
    }).save(out);
    // Solid white tintable strip for the nested split seam between lower & upper paving stones
    Texture::clear("glowstone_path_seam").paint(|x, y| Some([if (x + y) % 3 != 0 { 235 } else { 255 }; 3])).save(out);

    let textures = [("stone", "glowstone_path_stone"), ("side", "glowstone_path_side"), ("rune", "glowstone_path_rune"), ("seam", "glowstone_path_seam")];
    for (name, low, high, top, glow) in [("off", 10.5, 11.5, 15.0, 0), ("lit", 10.2, 11.2, 14.5, 14)] {
        model(out, &format!("block/glowstone_path_{name}"), &textures, &[
            // Lower socket base
            cube!((0, 0, 0), (16, low, 16), "side").with("d", "stone"),
            // Nested luminous split seam
            cube!((0.25, low, 0.25), (15.75, high, 15.75), "seam").on("nswe").loose().glow(glow).tint(0),
            // Upper stepped flagstone cap
            cube!((0, high, 0), (16, top, 16), "side").on("nsweu").with("u", "stone").loose(),
            // Carved rune ring overlay on top
            cube!((0, top + 0.04, 0), (16, top + 0.04, 16), "rune").on("u").uv(uv!(0, 0, 16, 16)).loose().glow(glow).tint(0),
        ], glow == 0);
    }
}

// ---------------------------------------------------------------- Floatglow Lamp (levitating perforated cone)

/// Its saucer and its cone, which floats over a warm orb when it is lit.
fn saucer_and_cone(x: f64, y: f64, z: f64, lit: bool) -> Vec<Cube> {
    // As wide as twice this, around the middle of the lamp
    let disc = |half: f64, low: f64, high: f64, texture: &str| cube!((x - half, low, z - half), (x + half, high, z + half), texture).loose();
    let mut out = vec![
        // Circular-stepped bronze saucer tray
        disc(3.2, y, y + 0.9, "metal"),
        disc(3.6, y + 0.7, y + 1.35, "rim"),
        disc(2.0, y + 1.35, y + 1.65, "metal"),
    ];
    if lit {
        out.push(disc(1.5, y + 2.9, y + 5.7, "globe").uv(uv!(0, 0, 6, 6)).glow(15));
        out.push(disc(1.1, y + 2.5, y + 6.1, "globe").uv(uv!(1, 1, 5, 5)).glow(15));
    }
    let (foot, cone) = if lit { (y + 6.8, "cone") } else { (y + 1.35, "cone_off") };
    // Tapered perforated bronze cone (4 concentric tiers + finial ring)
    for (up, half, texture, tall) in [(0.0, 3.1, "rim", 0.9), (0.9, 2.55, cone, 1.1), (2.0, 1.9, cone, 1.1), (3.1, 1.25, cone, 1.1), (4.1, 0.7, "metal", 0.9)] {
        out.push(disc(half, foot + up, foot + up + tall, texture).with("d", if lit { "inside" } else { "metal" }).glow(if texture == "cone" { 6 } else { 0 }));
    }
    out.push(disc(0.35, foot + 4.9, foot + 5.6, "rim"));
    out
}

fn floatglow_lamp(out: &mut Out) {
    // Tiny perforated star-holes, glowing warmly along the cone
    let holes = [(3, 6), (8, 4), (12, 7), (5, 11), (10, 12), (2, 13), (14, 12)];
    for (name, hole) in [("floatglow_lamp_cone", rgb(0xFFE5A0)), ("floatglow_lamp_cone_off", shade(rgb(BRONZE), -0.55))] {
        let mut cone = bronze(name, 63, &[-0.14, -0.05, 0.0, 0.05], 0.06, 0.35);
        holes.into_iter().for_each(|(x, y)| cone.set(x, y, hole));
        cone.save(out);
    }
    for (state, lit, cone) in [("on", true, ("cone", "floatglow_lamp_cone")), ("off", false, ("cone_off", "floatglow_lamp_cone_off"))] {
        let textures = [("metal", "atelier_pendant_lamp_metal"), ("rim", "atelier_pendant_lamp_rim"), ("inside", "atelier_pendant_lamp_inside"), ("globe", "atelier_pendant_lamp_globe"), cone];
        model(out, &format!("block/floatglow_lamp_{state}"), &textures, &saucer_and_cone(8.0, 0.0, 8.0, lit), false);
        // On a wall: a plate against it, and the lamp at the end of an arm
        let mut sconce = vec![
            cube!((6.5, 2.2, 14.8), (9.5, 6.2, 16.0), "metal").loose(),
            cube!((7.2, 3.4, 9.2), (8.8, 4.4, 15.0), "rim").loose(),
            cube!((7.4, 2.5, 11.2), (8.6, 3.6, 15.0), "metal").loose(),
        ];
        sconce.extend(saucer_and_cone(8.0, 3.6, 9.2, lit));
        model(out, &format!("block/floatglow_lamp_wall_{state}"), &textures, &sconce, false);
    }
}

// ---------------------------------------------------------------- Beastward Tablet (hide-framed ward backing)

fn beastward_tablet(out: &mut Out) {
    let stone = rgb(0x746D66);
    let mut side = speckled("beastward_tablet_side", stone, 91, 0.12);
    for i in 0..16 {
        [(i, 0, 0.14), (i, 15, -0.22), (0, i, 0.10), (15, i, -0.18)].into_iter().for_each(|(x, y, t)| side.set(x, y, shade(stone, t)));
    }
    side.save(out);

    for (name, hide, stud) in [("inactive", 0xD7C8A6, 0x8C6B43), ("active", 0xE8D9B5, 0xFFE38E)] {
        let active = name == "active";
        let mut front = Texture::of(&format!("beastward_tablet_front_{name}"), stone);
        let mut hand = Random::new(95);
        for (x, y) in all(16, 16) {
            // Carved stone frame, 2 pixels wide, around a stretched hide to draw on. Each has a dark edge
            let edge = x.min(y).min(15 - x).min(15 - y);
            let (base, tones, dark) = if edge < 2 { (stone, [-0.14, -0.05, 0.0, 0.08], 0.14) } else { (rgb(hide), [-0.05, 0.0, 0.0, 0.04], 0.10) };
            let t = hand.choice(&tones) - if [x, y].iter().any(|v| matches!((edge < 2, v), (true, 1 | 14) | (false, 2 | 13))) { dark } else { 0.0 };
            front.set(x, y, shade(base, t));
        }
        // Brass studs, or glowing ward runes
        [(1, 1), (14, 1), (1, 14), (14, 14)].into_iter().for_each(|(x, y)| front.set(x, y, rgb(stud)));
        front.save(out);

        let mut elements = vec![cube!((0, 0, 0), (16, 16, 16), "side").with("n", "front")];
        if active {
            // Subtle glowing brass corner pins on the front face
            elements.extend([(0.8, 0.8), (14.0, 0.8), (0.8, 14.0), (14.0, 14.0)]
                .map(|(x, y)| cube!((x, y, -0.08), (x + 1.2, y + 1.2, 0.02), "front").on("n").uv(uv!(1, 1, 2, 2)).loose().glow(12)));
        }
        model(out, &format!("block/beastward_tablet_{name}"), &[("side", "beastward_tablet_side"), ("front", &front.name)], &elements, !active);
    }
}

pub fn bake(out: &mut Out) {
    vial_rack(out);
    lattice_glass(out);
    pen_rack(out);
    pendant_lamp(out);
    crates(out);
    herb_bundle(out);
    spiral_stair(out);
    glowstone_path(out);
    floatglow_lamp(out);
    beastward_tablet(out);
}
