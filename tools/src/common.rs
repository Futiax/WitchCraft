//! Colors, models, and files that are only written when they change.

use image::{Rgba, RgbaImage};
use serde_json::{json, Map, Value};
use std::collections::HashSet;
use std::fs;
use std::io::{Read, Write};
use std::path::{Path, PathBuf};

pub const ASSETS: &str = "src/main/resources/assets/witch_atelier";
pub const DATA: &str = "src/main/resources/data";

pub struct Out {
    pub root: PathBuf,
    /// Writes nothing, only tells what would change.
    pub dry: bool,
    pub jar: Option<PathBuf>,
    pub made: usize,
    pub changed: Vec<String>,
}

impl Out {
    pub fn new(root: PathBuf) -> Self {
        Out { root, dry: false, jar: None, made: 0, changed: Vec::new() }
    }

    pub fn read(&self, path: &str) -> String {
        fs::read_to_string(self.root.join(path)).unwrap_or_else(|e| panic!("{path}: {e}"))
    }

    fn put(&mut self, path: &str, content: &[u8], same: impl Fn(&[u8]) -> bool) {
        self.made += 1;
        let file = self.root.join(path);
        if fs::read(&file).is_ok_and(|old| same(&old)) {
            return;
        }
        self.changed.push(path.to_string());
        if !self.dry {
            fs::create_dir_all(file.parent().unwrap()).unwrap();
            fs::write(&file, content).unwrap_or_else(|e| panic!("{path}: {e}"));
        }
    }

    pub fn text(&mut self, path: &str, content: &str) {
        self.put(path, content.as_bytes(), |old| old == content.as_bytes());
    }

    pub fn json(&mut self, path: &str, content: &Value) {
        self.json_as(path, content, &(serde_json::to_string_pretty(content).unwrap() + "\n"));
    }

    /// With a layout of its own.
    pub fn json_as(&mut self, path: &str, content: &Value, text: &str) {
        self.put(path, text.as_bytes(), |old| serde_json::from_slice(old).is_ok_and(|old: Value| alike(&old, content)));
    }

    pub fn png(&mut self, path: &str, image: &RgbaImage) {
        let mut content = Vec::new();
        image.write_to(&mut std::io::Cursor::new(&mut content), image::ImageFormat::Png).unwrap();
        self.put(path, &content, |old| image::load_from_memory(old).is_ok_and(|old| old.to_rgba8() == *image));
    }

    pub fn gzip(&mut self, path: &str, content: &[u8]) {
        let mut packed = flate2::write::GzEncoder::new(Vec::new(), flate2::Compression::best());
        packed.write_all(content).unwrap();
        self.put(path, &packed.finish().unwrap(), |old| {
            let mut plain = Vec::new();
            flate2::read::GzDecoder::new(old).read_to_end(&mut plain).is_ok() && plain == content
        });
    }

    /// Removes the files of a folder that are not among these, left by a former version of a job.
    pub fn only(&mut self, folder: &str, kept: &HashSet<String>) {
        let mut names: Vec<_> = files(&self.root.join(folder)).iter().map(|f| f.strip_prefix(&self.root).unwrap().to_str().unwrap().to_string()).collect();
        names.sort();
        for name in names.into_iter().filter(|name| !kept.contains(name)) {
            if !self.dry {
                fs::remove_file(self.root.join(&name)).unwrap();
            }
            self.changed.push(format!("{name} (removed)"));
        }
    }
}

/// All the files under a folder.
pub fn files(folder: &Path) -> Vec<PathBuf> {
    let Ok(entries) = fs::read_dir(folder) else { return Vec::new() };
    entries.flat_map(|e| { let path = e.unwrap().path(); if path.is_dir() { files(&path) } else { vec![path] } }).collect()
}

/// 4 and 4.0 are the same number for the game, and so is what an addition left at 4.000000000000001.
fn alike(a: &Value, b: &Value) -> bool {
    match (a, b) {
        (Value::Number(a), Value::Number(b)) => {
            let (a, b) = (a.as_f64().unwrap(), b.as_f64().unwrap());
            (a - b).abs() <= 1e-12 * a.abs().max(b.abs())
        }
        (Value::Array(a), Value::Array(b)) => a.len() == b.len() && a.iter().zip(b).all(|(a, b)| alike(a, b)),
        (Value::Object(a), Value::Object(b)) => a.len() == b.len() && a.iter().all(|(k, a)| b.get(k).is_some_and(|b| alike(a, b))),
        _ => a == b,
    }
}

// ---------------------------------------------------------------- numbers

/// Whole numbers are written as such.
pub fn number(v: f64) -> Value {
    if v.fract() == 0.0 && v.abs() < 1e15 { json!(v as i64) } else { json!(v) }
}

pub fn round_to(v: f64, digits: usize) -> f64 {
    format!("{v:.digits$}").parse().unwrap()
}

fn numbers(v: &[f64]) -> Value {
    v.iter().map(|v| number(round_to(*v, 3))).collect()
}

/// Six digits at most, and no useless zero.
pub fn short(v: f64) -> String {
    format!("{v:.5e}").parse::<f64>().unwrap().to_string()
}

// ---------------------------------------------------------------- colors

pub type Color = [u8; 3];

pub const fn rgb(c: u32) -> Color {
    [(c >> 16) as u8, (c >> 8) as u8, c as u8]
}

pub fn mix(a: Color, b: Color, t: f64) -> Color {
    std::array::from_fn(|i| (a[i] as f64 + (b[i] as f64 - a[i] as f64) * t).round_ties_even() as u8)
}

pub fn opaque(c: Color) -> Rgba<u8> {
    Rgba([c[0], c[1], c[2], 255])
}

// ---------------------------------------------------------------- models

/// A box of a block model. Sides are given by their first letters, as in "nsweud".
pub struct Cube {
    from: [f64; 3],
    to: [f64; 3],
    texture: String,
    sides: String,
    uv: Vec<(char, [f64; 4])>,
    loose: bool,
    turn: Option<([f64; 3], char, f64)>,
    glow: i32,
    even: bool,
    tint: Option<i32>,
    others: Vec<(char, String)>,
}

const SIDES: [(char, &str); 6] = [('n', "north"), ('s', "south"), ('w', "west"), ('e', "east"), ('u', "up"), ('d', "down")];

pub fn cube_of(from: [f64; 3], to: [f64; 3], texture: &str) -> Cube {
    Cube { from, to, texture: texture.into(), sides: "nsweud".into(), uv: Vec::new(), loose: false, turn: None, glow: 0, even: false, tint: None, others: Vec::new() }
}

/// cube!((x, y, z), (x, y, z), texture), with whole numbers or not.
#[macro_export]
macro_rules! cube {
    (($a:expr, $b:expr, $c:expr), ($d:expr, $e:expr, $f:expr), $texture:expr) => {
        $crate::common::cube_of([$a as f64, $b as f64, $c as f64], [$d as f64, $e as f64, $f as f64], $texture)
    };
}

/// A region of a texture.
#[macro_export]
macro_rules! uv {
    ($a:expr, $b:expr, $c:expr, $d:expr) => {
        [$a as f64, $b as f64, $c as f64, $d as f64]
    };
}

impl Cube {
    pub fn on(mut self, sides: &str) -> Self {
        self.sides = sides.into();
        self
    }

    /// The same region for all sides.
    pub fn uv(self, region: [f64; 4]) -> Self {
        self.uvs(&[('*', region)])
    }

    /// One region for each side, and '*' for those that are not named.
    pub fn uvs(mut self, regions: &[(char, [f64; 4])]) -> Self {
        self.uv = regions.to_vec();
        self
    }

    /// Its sides are drawn even against another block.
    pub fn loose(mut self) -> Self {
        self.loose = true;
        self
    }

    pub fn turned(mut self, origin: [f64; 3], axis: char, angle: f64) -> Self {
        self.turn = Some((origin, axis, angle));
        self
    }

    pub fn glow(mut self, light: i32) -> Self {
        self.glow = light;
        self
    }

    pub fn tint(mut self, index: i32) -> Self {
        self.tint = Some(index);
        self
    }

    /// Another texture on some sides.
    pub fn with(mut self, sides: &str, texture: &str) -> Self {
        self.others.extend(sides.chars().map(|side| (side, texture.to_string())));
        self
    }

    /// Its textures stay as they were laid before.
    pub fn moved(mut self, x: f64, y: f64) -> Self {
        let named = |side: char| self.uv.iter().any(|(s, _)| *s == side || *s == '*');
        let laid: Vec<_> = self.sides.chars().filter(|side| !named(*side)).map(|side| (side, self.laid(side))).collect();
        self.uv.extend(laid);
        for at in [&mut self.from, &mut self.to] {
            at[0] += x;
            at[1] += y;
        }
        self
    }

    /// Where a side lies on a texture laid over the whole block, as the game does it.
    fn laid(&self, side: char) -> [f64; 4] {
        let ([x1, y1, z1], [x2, y2, z2]) = (self.from, self.to);
        match side {
            'n' => [16.0 - x2, 16.0 - y2, 16.0 - x1, 16.0 - y1],
            's' => [x1, 16.0 - y2, x2, 16.0 - y1],
            'w' => [z1, 16.0 - y2, z2, 16.0 - y1],
            'e' => [16.0 - z2, 16.0 - y2, 16.0 - z1, 16.0 - y1],
            'u' => [x1, z1, x2, z2],
            _ => [x1, 16.0 - z2, x2, 16.0 - z1],
        }
    }

    pub fn json(&self) -> Value {
        let mut faces = Map::new();
        for side in self.sides.chars() {
            let find = |wanted: char| self.uv.iter().find(|(s, _)| *s == wanted).map(|(_, region)| *region);
            let region = find(side).or_else(|| find('*')).unwrap_or_else(|| self.laid(side));
            let texture = self.others.iter().find(|(s, _)| *s == side).map_or(&self.texture, |(_, t)| t);
            let mut face = json!({"uv": numbers(&region), "texture": format!("#{texture}")});
            if let Some(tint) = self.tint {
                face["tintindex"] = json!(tint);
            }
            let edge = match side {
                'n' => self.from[2] == 0.0,
                's' => self.to[2] == 16.0,
                'w' => self.from[0] == 0.0,
                'e' => self.to[0] == 16.0,
                'u' => self.to[1] == 16.0,
                _ => self.from[1] == 0.0,
            };
            let name = SIDES.iter().find(|(s, _)| *s == side).unwrap().1;
            if edge && !self.loose && self.turn.is_none() {
                face["cullface"] = json!(name);
            }
            faces.insert(name.into(), face);
        }
        let mut element = json!({"from": numbers(&self.from), "to": numbers(&self.to)});
        if let Some((origin, axis, angle)) = self.turn {
            element["rotation"] = json!({"origin": numbers(&origin), "axis": axis.to_string(), "angle": number(angle)});
        }
        if self.glow > 0 || self.even {
            element["shade_direction_override"] = json!("up");
        }
        if self.glow > 0 {
            element["light_emission"] = json!(self.glow);
        }
        element["faces"] = Value::Object(faces);
        element
    }
}

/// Two sheets through each other, lit alike from everywhere.
pub fn cross(x: f64, z: f64, wide: f64, low: f64, high: f64, texture: &str, region: [f64; 4], angle: f64) -> [Cube; 2] {
    [angle, angle + 90.0].map(|turned| {
        let turned = if turned <= 180.0 { turned } else { turned - 360.0 };
        let mut sheet = cube!((x - wide / 2.0, low, z), (x + wide / 2.0, high, z), texture).on("ns").uv(region).turned([x, 8.0, z], 'y', turned);
        sheet.even = true;
        sheet
    })
}

/// Model src/main/resources/.../models/<name>.json. The first texture is also that of the particles.
pub fn model(out: &mut Out, name: &str, textures: &[(&str, &str)], elements: &[Cube], smooth: bool) {
    let mut content = json!({"parent": "minecraft:block/block"});
    if !smooth {
        content["ambientocclusion"] = json!(false);
    }
    let mut named = Map::new();
    named.insert("particle".into(), json!(format!("witch_atelier:block/{}", textures[0].1)));
    for (key, texture) in textures {
        named.insert(key.to_string(), json!(format!("witch_atelier:block/{texture}")));
    }
    content["textures"] = Value::Object(named);
    content["elements"] = elements.iter().map(Cube::json).collect();
    out.json(&format!("{ASSETS}/models/{name}.json"), &content);
}
