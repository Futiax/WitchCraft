//! Evaporation flask: its textures, block models, blockstate and item definition.
//! It is built from parts that the blockstate stacks: the glass, a brass stand and whatever is inside.

use crate::common::{Cube, Out, ASSETS};
use crate::{cube, uv};
use image::{Rgba, RgbaImage};
use serde_json::{json, Value};

/// Height of the liquid in the body: it goes down as it evaporates.
const FULL: f64 = 9.0;
const REDUCED: f64 = 7.0;
const CONCENTRATED: f64 = 5.5;

const fn rgba(c: u32, alpha: u8) -> Rgba<u8> {
    Rgba([(c >> 16) as u8, (c >> 8) as u8, c as u8, alpha])
}

const fn solid(c: u32) -> Rgba<u8> {
    rgba(c, 255)
}

// ---------------------------------------------------------------- textures

/// Areas of the glass sheet (32 px, two per model unit): x, y, width, height in model units.
const GLASS: [(&str, [u32; 4]); 7] = [("body", [0, 0, 8, 6]), ("round", [8, 0, 8, 8]), ("step", [0, 6, 6, 1]), ("disc", [0, 7, 6, 6]),
    ("neck", [6, 8, 3, 3]), ("lip", [6, 11, 4, 1]), ("rim", [6, 12, 4, 4])];

fn glass_sheet() -> RgbaImage {
    let (pane, edge, shine) = (rgba(0xa9cbe0, 48), rgba(0x86aac4, 190), rgba(0xf4fbff, 215));
    let mut image = RgbaImage::new(32, 32);
    for (name, area) in GLASS {
        let [x0, y0, w, h] = area.map(|v| 2 * v);
        for y in 0..h {
            for x in 0..w {
                let border = x == 0 || x == w - 1 || y == 0 || y == h - 1;
                image.put_pixel(x0 + x, y0 + y, if border { edge } else { pane });
            }
        }
        if name == "body" || name == "neck" { // light catching the left side
            (1..=h / 2).for_each(|y| image.put_pixel(x0 + 2, y0 + y, shine));
        }
        if name == "body" {
            for (x, y) in [(3, 1), (3, 2), (4, 1), (2, 8), (13, 9), (13, 8)] {
                image.put_pixel(x0 + x, y0 + y, shine);
            }
        }
        if name == "lip" || name == "step" {
            (1..w - 1).for_each(|x| image.put_pixel(x0 + x, y0, shine));
        }
        if name == "rim" { // the opening
            for y in 2..h - 2 {
                (2..w - 2).for_each(|x| image.put_pixel(x0 + x, y0 + y, rgba(0x2a3346, 120)));
            }
        }
    }
    image
}

fn brass() -> RgbaImage {
    RgbaImage::from_fn(16, 16, |x, y| solid(if (x + 3 * y) % 11 == 0 { 0xe8c46a } else if (2 * x + y) % 7 == 0 { 0x7d5a26 } else { 0xb98d3e }))
}

fn liquid([surface, base, deep, glint]: [u32; 4]) -> RgbaImage {
    RgbaImage::from_fn(16, 16, |x, y| {
        solid(if (x * 7 + y * 11) % 41 == 0 { glint } else if y == 0 { surface } else if (x * 5 + y * 3) % 13 < 3 { deep } else { base })
    })
}

/// Left column: the stem. From x=2: a 6 x 5 spray of thin leaves.
fn frond([stem, leaf, tip]: [u32; 3]) -> RgbaImage {
    let mut image = RgbaImage::new(16, 16);
    for y in 0..16 {
        (0..2).for_each(|x| image.put_pixel(x, y, solid(if (x + y) % 4 == 0 { leaf } else { stem })));
    }
    for (y, row) in ["t....t", ".l..l.", "tl.ll.", ".llsl.", "..ss.."].iter().enumerate() {
        for (x, cell) in row.chars().enumerate().filter(|(_, cell)| *cell != '.') {
            image.put_pixel(2 + x as u32, y as u32, solid(match cell { 's' => stem, 'l' => leaf, _ => tip }));
        }
    }
    image
}

// ---------------------------------------------------------------- models

fn area(name: &str) -> [f64; 4] {
    let [x, y, w, h] = GLASS.iter().find(|(n, _)| *n == name).unwrap().1;
    uv!(x, y, x + w, y + h)
}

/// A region for the four sides, and one for the top and the bottom.
fn around(side: [f64; 4], cap: [f64; 4]) -> [(char, [f64; 4]); 3] {
    [('*', side), ('u', cap), ('d', cap)]
}

fn glass() -> Vec<Cube> {
    let step = around(area("step"), area("disc"));
    vec![
        cube!((5, 3, 5), (11, 4, 11), "glass").on("nsewd").uvs(&step),
        cube!((4, 4, 4), (12, 10, 12), "glass").uvs(&around(area("body"), area("round"))),
        cube!((5, 10, 5), (11, 11, 11), "glass").on("nsewu").uvs(&step),
        cube!((6.5, 11, 6.5), (9.5, 14, 9.5), "glass").on("nsew").uv(area("neck")),
        cube!((6, 14, 6), (10, 15, 10), "glass").uvs(&around(area("lip"), area("rim"))),
    ]
}

/// From the corner of the texture, as large as each side.
fn sized(from: [f64; 3], to: [f64; 3], texture: &str) -> Cube {
    let [x, y, z]: [f64; 3] = std::array::from_fn(|i| (to[i] - from[i]).min(16.0));
    crate::common::cube_of(from, to, texture).uvs(&[('n', uv!(0, 0, x, y)), ('s', uv!(0, 0, x, y)), ('e', uv!(0, 0, z, y)), ('w', uv!(0, 0, z, y)), ('*', uv!(0, 0, x, z))])
}

/// Two arches joined by two bars, `left` to `right`, with legs going down to `foot`.
fn stand(left: f64, right: f64, foot: f64) -> Vec<Cube> {
    let mut parts = Vec::new();
    for z in [4.5, 10.5] {
        parts.push(sized([left, 2.0, z], [right, 3.0, z + 1.0], "brass"));
        for x in [left, right - 1.0] {
            let mut top = 2.0;
            while top > foot { // a face shows at most 16 pixels of texture
                let bottom = foot.max(top - 16.0);
                parts.push(sized([x, bottom, z], [x + 1.0, top, z + 1.0], "brass").on(if bottom == foot { "nsewd" } else { "nsew" }));
                top = bottom;
            }
        }
    }
    parts.extend([4.0, 11.0].map(|x| sized([x, 2.0, 5.5], [x + 1.0, 3.0, 10.5], "brass").on("ewud")));
    parts
}

fn filling(level: f64) -> Vec<Cube> {
    vec![sized([5.3, 3.2, 5.3], [10.7, 4.2, 10.7], "liquid").on("nsewd"), sized([4.3, 4.2, 4.3], [11.7, level, 11.7], "liquid")]
}

fn plant() -> Vec<Cube> {
    vec![
        cube!((7.5, 3.5, 7.5), (8.5, 15.5, 8.5), "plant").uvs(&around(uv!(0, 0, 1, 12), uv!(0, 0, 1, 1))),
        cube!((5, 15, 8), (11, 20, 8), "plant").on("ns").uv(uv!(2, 0, 8, 5)),
        cube!((8, 15, 5), (8, 20, 11), "plant").on("ew").uv(uv!(2, 0, 8, 5)),
    ]
}

fn model(out: &mut Out, name: &str, key: &str, texture: &str, elements: Vec<Cube>) {
    let elements: Value = elements.into_iter().map(|e| {
        let mut element = e.loose().json();
        // The sheets of leaves
        if element["from"][0] == element["to"][0] || element["from"][2] == element["to"][2] {
            element["shade"] = json!(false);
        }
        element
    }).collect();
    out.json(&format!("{ASSETS}/models/block/flask/{name}.json"), &json!({"parent": "minecraft:block/block", "render_type": "translucent",
        "textures": {key: format!("witch_atelier:block/flask_{texture}"), "particle": "witch_atelier:block/flask_glass"}, "elements": elements}));
}

pub fn bake(out: &mut Out) {
    for (name, image) in [
        ("glass", glass_sheet()),
        ("brass", brass()),
        ("water", liquid([0x8fd0ee, 0x4f9fd0, 0x3f86bb, 0xc4ecfa])),
        ("brew", liquid([0x6d7c96, 0x3c4860, 0x2f394e, 0x93a5c0])),
        ("ink", liquid([0x4a5878, 0x181c2a, 0x10131e, 0x829baf])),
        ("fiber", frond([0x2a2e3a, 0x424858, 0x707a8c])),
        ("twig", frond([0xa2adbc, 0xc6cfda, 0xe2e9f1])),
    ] {
        out.png(&format!("{ASSETS}/textures/block/flask_{name}.png"), &image);
    }

    model(out, "glass", "glass", "glass", glass());
    model(out, "stand", "brass", "brass", stand(3.0, 13.0, 0.0));
    model(out, "stand_campfire", "brass", "brass", stand(0.0, 16.0, -16.0));
    model(out, "water", "liquid", "water", filling(FULL));
    model(out, "brew", "liquid", "brew", filling(FULL));
    model(out, "brew_reduced", "liquid", "brew", filling(REDUCED));
    model(out, "ink", "liquid", "ink", filling(CONCENTRATED));
    model(out, "fiber", "plant", "fiber", plant());
    model(out, "twig", "plant", "twig", plant());

    let part = |name: &str, when: Value| {
        let apply = json!({"model": format!("witch_atelier:block/flask/{name}")});
        if when.is_null() { json!({"apply": apply}) } else { json!({"when": when, "apply": apply}) }
    };
    out.json(&format!("{ASSETS}/blockstates/evaporation_flask.json"), &json!({"multipart": [
        part("glass", Value::Null),
        part("stand", json!({"on_campfire": "false"})),
        part("stand_campfire", json!({"on_campfire": "true"})),
        part("water", json!({"stage": "1"})),
        part("water", json!({"stage": "3", "boiling": "false"})),
        part("brew", json!({"stage": "3", "boiling": "true"})),
        part("brew_reduced", json!({"stage": "4|5"})),
        part("ink", json!({"stage": "6"})),
        part("fiber", json!({"stage": "2|3"})),
        part("twig", json!({"stage": "4"})),
    ]}));
    let models = ["stand", "glass"].map(|name| json!({"type": "minecraft:model", "model": format!("witch_atelier:block/flask/{name}")}));
    out.json(&format!("{ASSETS}/items/evaporation_flask.json"), &json!({"model": {"type": "minecraft:composite", "models": models}}));
}
