//! The original wiki drawings (reference/symboles/**/raw/*) as the masks used by SymbolShapes.
//!
//! One line per symbol, "id stroke x1 x2 x4":
//!   stroke      64x64 mask of 1px center lines, row by row in hex (leftmost pixel = highest bit);
//!   x1, x2, x4  pixel art versions, rows of 0/1 separated by "/": the same symbol with more and more detail.
//!
//! The pixel art lives in reference/symboles/pixels_x1.txt, _x2.txt and _x4.txt and can be edited by hand. Symbols
//! missing from a file are drawn from the original and added to it, so delete an entry to have it drawn again.

use crate::common::{files, round_to, Out, DATA};
use fancy_regex::Regex;
use std::collections::{BTreeMap, BTreeSet, HashMap, HashSet};

const STROKE: usize = 64;
const WORK: usize = 256;
const SCALES: [usize; 3] = [1, 2, 4];
/// Side of the x1 version: simple symbols, the others, and those needing even more room
const SIMPLE: usize = 8;
const COMPLEX: usize = 16;
const LARGEST: usize = 20;
const DENSE: [&str; 9] = ["dragon", "flower_light", "flower_water_dragon", "flower_water_rose", "scalewolf", "liongoat", "undulation", "wind_underfoot", "purification"];
const CATALOG: &str = "src/main/java/com/witchatelier/core/magic/SymbolCatalog.java";

// ---------------------------------------------------------------- masks

/// Ink or no ink.
#[derive(Clone)]
struct Mask {
    w: usize,
    h: usize,
    ink: Vec<bool>,
}

impl Mask {
    fn from(w: usize, h: usize, ink: impl Fn(usize, usize) -> bool) -> Self {
        Mask { w, h, ink: (0..w * h).map(|i| ink(i % w, i / w)).collect() }
    }

    fn at(&self, x: usize, y: usize) -> bool {
        self.ink[y * self.w + x]
    }

    /// Nothing outside.
    fn near(&self, x: usize, y: usize, dx: i32, dy: i32) -> bool {
        let (x, y) = (x as i32 + dx, y as i32 + dy);
        x >= 0 && y >= 0 && (x as usize) < self.w && (y as usize) < self.h && self.at(x as usize, y as usize)
    }

    fn set(&mut self, x: usize, y: usize) {
        self.ink[y * self.w + x] = true;
    }

    fn pixels(&self) -> Vec<(i32, i32)> {
        (0..self.ink.len()).filter(|i| self.ink[*i]).map(|i| ((i % self.w) as i32, (i / self.w) as i32)).collect()
    }

    fn rows(&self, ink: char, none: char, between: &str) -> String {
        self.ink.chunks(self.w).map(|row| row.iter().map(|v| if *v { ink } else { none }).collect::<String>()).collect::<Vec<_>>().join(between)
    }

    /// Without the empty rows and columns around.
    fn cropped(&self) -> Mask {
        let (x0, x1, y0, y1) = bounds(&self.pixels());
        Mask::from((x1 - x0 + 1) as usize, (y1 - y0 + 1) as usize, |x, y| self.at(x + x0 as usize, y + y0 as usize))
    }
}

fn bounds(pixels: &[(i32, i32)]) -> (i32, i32, i32, i32) {
    let (xs, ys) = (pixels.iter().map(|p| p.0), pixels.iter().map(|p| p.1));
    (xs.clone().min().unwrap(), xs.max().unwrap(), ys.clone().min().unwrap(), ys.max().unwrap())
}

// ---------------------------------------------------------------- originals

/// Ink amount (0 to 255) of an original.
struct Ink {
    w: usize,
    h: usize,
    level: Vec<u8>,
}

/// Whatever its colors, transparency or size.
fn load(path: &std::path::Path) -> Ink {
    let image = image::open(path).unwrap_or_else(|e| panic!("{}: {e}", path.display())).to_rgba8();
    let (w, h) = (image.width() as usize, image.height() as usize);
    let mut ink: Vec<f64> = image.pixels().map(|p| {
        // Over white, then in grey
        let [r, g, b] = [0, 1, 2].map(|i| {
            let cover = p[3] as u32 * 128;
            let sum = p[i] as u32 * cover + 255 * (255 * 128 - cover) + (0x80 << 7);
            (((sum >> 8) + sum) >> 8) >> 7
        });
        255.0 - ((r * 19595 + g * 38470 + b * 7471 + 0x8000) >> 16) as f64
    }).collect();
    let mut border: Vec<f64> = (0..w).flat_map(|x| [ink[x], ink[(h - 1) * w + x]]).chain((0..h).flat_map(|y| [ink[y * w], ink[y * w + w - 1]])).collect();
    border.sort_by(f64::total_cmp);
    if (border[border.len() / 2] + border[(border.len() - 1) / 2]) / 2.0 > 128.0 { // white on black
        ink.iter_mut().for_each(|v| *v = 255.0 - *v);
    }
    let mut dark: Vec<f64> = ink.iter().copied().filter(|v| *v > 40.0).collect();
    dark.sort_by(f64::total_cmp);
    let place = 0.9 * (dark.len() - 1) as f64;
    let (low, high) = (dark[place as usize], dark[(place as usize + 1).min(dark.len() - 1)]);
    let full = low + (high - low) * place.fract();
    Ink { w, h, level: ink.iter().map(|v| ((v / full).clamp(0.0, 1.0) * 255.0) as u8).collect() }
}

fn bicubic(x: f64) -> f64 {
    const A: f64 = -0.5;
    let x = x.abs();
    if x < 1.0 {
        ((A + 2.0) * x - (A + 3.0)) * x * x + 1.0
    } else if x < 2.0 {
        (((x - 5.0) * x + 8.0) * x - 4.0) * A
    } else {
        0.0
    }
}

/// For each pixel of the result, the first one that it takes from, and how much of each. In fixed point, as Pillow does it.
fn weights(size: usize, from: f32, to: f32, wanted: usize) -> Vec<(usize, Vec<i64>)> {
    let scale = (to - from) as f64 / wanted as f64;
    let wide = scale.max(1.0);
    let support = 2.0 * wide;
    (0..wanted).map(|i| {
        let center = from as f64 + (i as f64 + 0.5) * scale;
        let first = ((center - support + 0.5) as i64).max(0) as usize;
        let last = ((center + support + 0.5) as i64).min(size as i64) as usize;
        let weights: Vec<f64> = (first..last).map(|x| bicubic((x as f64 - center + 0.5) * (1.0 / wide))).collect();
        let sum: f64 = weights.iter().sum();
        (first, weights.iter().map(|w| { let w = w / sum * (1 << 22) as f64; (if w < 0.0 { w - 0.5 } else { w + 0.5 }) as i64 }).collect())
    }).collect()
}

fn blend(weights: &(usize, Vec<i64>), level: impl Fn(usize) -> u8) -> u8 {
    let sum: i64 = weights.1.iter().enumerate().map(|(i, w)| w * level(weights.0 + i) as i64).sum();
    ((sum + (1 << 21)) >> 22).clamp(0, 255) as u8
}

/// Crops to the drawing, scales it (keeping proportions) to fill the work size but for a margin, and centers it.
fn fit(ink: &Ink) -> Mask {
    const MARGIN: f64 = 2.0;
    let drawn = Mask::from(ink.w, ink.h, |x, y| ink.level[y * ink.w + x] > 127);
    let (x0, x1, y0, y1) = bounds(&drawn.pixels());
    let (x1, y1) = (x1 + 1, y1 + 1);
    let side = (x1 - x0).max(y1 - y0) as f64 * WORK as f64 / (WORK as f64 - 2.0 * MARGIN);
    let (cx, cy) = ((x0 + x1) as f64 / 2.0, (y0 + y1) as f64 / 2.0);
    let pad = side as usize + 2; // so that the box never leaves the image
    let (w, h) = (ink.w + 2 * pad, ink.h + 2 * pad);
    let padded = |x: usize, y: usize| if x < pad || y < pad || x >= pad + ink.w || y >= pad + ink.h { 0 } else { ink.level[(y - pad) * ink.w + x - pad] };
    let edge = |v: f64| (v + pad as f64) as f32;
    let (across, down) = (weights(w, edge(cx - side / 2.0), edge(cx + side / 2.0), WORK), weights(h, edge(cy - side / 2.0), edge(cy + side / 2.0), WORK));
    let narrow: Vec<u8> = (0..h).flat_map(|y| across.iter().map(move |k| blend(k, |x| padded(x, y))).collect::<Vec<_>>()).collect();
    Mask::from(WORK, WORK, |x, y| blend(&down[y], |v| narrow[v * WORK + x]) > 127)
}

// ---------------------------------------------------------------- center lines

/// Guo-Hall thinning (unlike Zhang-Suen, it keeps 2px wide diagonals).
fn thin(mask: &Mask) -> Mask {
    let mut ink = mask.clone();
    loop {
        let mut changed = false;
        for step in [0, 1] {
            let kill: Vec<usize> = (0..ink.ink.len()).filter(|i| ink.ink[*i]).filter(|i| {
                let (x, y) = (i % ink.w, i / ink.w);
                let [n, ne, e, se, s, sw, w, nw] = [(0, -1), (1, -1), (1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1)].map(|(dx, dy)| ink.near(x, y, dx, dy));
                let count = |tests: [bool; 4]| tests.into_iter().filter(|t| *t).count();
                let crossings = count([!n && (ne || e), !e && (se || s), !s && (sw || w), !w && (nw || n)]);
                let pairs = count([nw || n, ne || e, se || s, sw || w]).min(count([n || ne, e || se, s || sw, w || nw]));
                let keep = if step == 0 { (s || sw || !nw) && w } else { (n || ne || !se) && e };
                crossings == 1 && (2..=3).contains(&pairs) && !keep
            }).collect();
            changed |= !kill.is_empty();
            kill.into_iter().for_each(|i| ink.ink[i] = false);
        }
        if !changed {
            return ink;
        }
    }
}

fn stroke(id: &str, shape: &Mask, lines: &Mask) -> Mask {
    let (ink, center) = (shape.pixels(), lines.pixels());
    // Every inked pixel must be about as close to a center line as the ink is wide
    let gap = ink.iter().map(|p| center.iter().map(|q| (p.0 - q.0).pow(2) + (p.1 - q.1).pow(2)).min().unwrap()).max().unwrap() as f64;
    let (gap, width) = (gap.sqrt(), ink.len() as f64 / center.len() as f64);
    if gap > width + 4.0 {
        println!("warning: {id}: part of the drawing is {gap:.0}px away from the center lines (line width {width:.0}px)");
    }
    let (x0, x1, y0, y1) = bounds(&center);
    let side = ((x1 - x0).max(y1 - y0) + 1) as f64;
    let (ox, oy) = (((x0 + x1 + 1) as f64 - side) / 2.0, ((y0 + y1 + 1) as f64 - side) / 2.0);
    let mut mask = Mask::from(STROKE, STROKE, |_, _| false);
    for (x, y) in center {
        let place = |v: i32, o: f64| ((v as f64 + 0.5 - o) * STROKE as f64 / side) as usize;
        mask.set(place(x, ox), place(y, oy));
    }
    mask
}

// ---------------------------------------------------------------- pixel art

type Pixel = (i32, i32);
type Point = [f64; 2];

fn point(p: Pixel) -> Point {
    [p.0 as f64, p.1 as f64]
}

fn far(a: Point, b: Point) -> f64 {
    (a[0] - b[0]).hypot(a[1] - b[1])
}

fn middle(pixels: &[Pixel]) -> Point {
    let n = pixels.len() as f64;
    [pixels.iter().map(|p| p.0 as i64).sum::<i64>() as f64 / n, pixels.iter().map(|p| p.1 as i64).sum::<i64>() as f64 / n]
}

/// Groups of things that were found to be one.
struct Groups<T>(HashMap<T, T>);

impl<T: Copy + Eq + std::hash::Hash> Groups<T> {
    fn root(&mut self, mut of: T) -> T {
        while *self.0.entry(of).or_insert(of) != of {
            of = self.0[&of];
        }
        of
    }

    fn join(&mut self, a: T, b: T) {
        let (a, b) = (self.root(a), self.root(b));
        self.0.insert(a, b);
    }
}

/// The drawing as polylines: skeleton split at crossings, without thinning artifacts. Then its dots.
fn trace(shape: &Mask, lines: &Mask) -> (Vec<Vec<Point>>, Vec<Point>) {
    let pixels: BTreeSet<Pixel> = lines.pixels().into_iter().collect();
    let width = shape.pixels().len() as f64 / pixels.len() as f64;
    let links: HashMap<Pixel, Vec<Pixel>> = pixels.iter().map(|&(x, y)| {
        let there = |p: Pixel| pixels.contains(&p);
        let mut out: Vec<Pixel> = [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)].into_iter().filter(|p| there(*p)).collect();
        // Diagonals only where there is no way around
        out.extend([(1, 1), (1, -1), (-1, 1), (-1, -1)].into_iter().filter(|(dx, dy)| there((x + dx, y + dy)) && !there((x + dx, y)) && !there((x, y + dy))).map(|(dx, dy)| (x + dx, y + dy)));
        ((x, y), out)
    }).collect();
    let nodes: BTreeSet<Pixel> = pixels.iter().copied().filter(|p| links[p].len() != 2).collect();
    let onward = |path: &[Pixel]| *links[&path[path.len() - 1]].iter().find(|r| **r != path[path.len() - 2]).unwrap();

    let (mut paths, mut used, mut dots) = (Vec::new(), HashSet::new(), Vec::new());
    for &n in &nodes {
        if links[&n].is_empty() {
            dots.push(n);
        }
        for &q in &links[&n] {
            if used.contains(&(n, q)) {
                continue;
            }
            let mut path = vec![n, q];
            while !nodes.contains(&path[path.len() - 1]) {
                path.push(onward(&path));
            }
            used.insert((n, q));
            used.insert((path[path.len() - 1], path[path.len() - 2]));
            paths.push(path);
        }
    }
    let mut seen: HashSet<Pixel> = nodes.iter().chain(paths.iter().flatten()).copied().collect();
    for &p in &pixels { // closed loops without any crossing
        if seen.contains(&p) {
            continue;
        }
        let mut path = vec![p, links[&p][0]];
        while path[path.len() - 1] != p {
            path.push(onward(&path));
        }
        seen.extend(&path);
        let center = middle(&path);
        let last = path.len() - 1;
        let start = (0..last).fold(0, |best, t| if far(point(path[t]), center) > far(point(path[best]), center) { t } else { best });
        paths.push([&path[start..last], &path[..=start]].concat());
    }

    // Crossings of thick lines come out as several nodes joined by short links: merge them
    let mut groups = Groups(HashMap::new());
    let mut kept = Vec::new();
    for path in paths {
        let (a, b) = (path[0], path[path.len() - 1]);
        if nodes.contains(&a) && path.len() as f64 <= width * 0.9 && a != b {
            match [a, b].map(|end| links[&end].len() == 1) {
                [true, true] => dots.push(path[path.len() / 2]),
                [false, false] => groups.join(a, b),
                _ => {} // short stub: artifact
            }
            continue;
        }
        kept.push(path);
    }
    let mut members: HashMap<Pixel, Vec<Pixel>> = HashMap::new();
    nodes.iter().for_each(|n| members.entry(groups.root(*n)).or_default().push(*n));
    let result = kept.into_iter().map(|path| {
        let (first, last) = (path[0], path[path.len() - 1]);
        if !nodes.contains(&first) {
            return path.into_iter().map(point).collect();
        }
        let ends = [first, last].map(|end| (middle(&members[&groups.root(end)]), links[&end].len() > 1));
        let inner = path[1..path.len() - 1].iter().map(|q| point(*q)).filter(|q| ends.iter().all(|(end, crossing)| !crossing || far(*q, *end) >= width * 0.7));
        std::iter::once(ends[0].0).chain(inner).chain([ends[1].0]).collect()
    }).collect();
    (result, dots.into_iter().map(point).collect())
}

/// Douglas-Peucker.
fn simplify(points: &[Point], tolerance: f64) -> Vec<Point> {
    if points.len() < 3 {
        return points.to_vec();
    }
    let (a, b) = (points[0], points[points.len() - 1]);
    let (d, length) = ([b[0] - a[0], b[1] - a[1]], far(b, a));
    let gap = |q: Point| if length < 1.0 { far(q, a) } else { (d[0] * (q[1] - a[1]) - d[1] * (q[0] - a[0])).abs() / length };
    let t = (1..points.len() - 1).fold(1, |best, t| if gap(points[t]) > gap(points[best]) { t } else { best });
    if gap(points[t]) <= tolerance {
        return vec![a, b];
    }
    let mut out = simplify(&points[..=t], tolerance);
    out.pop();
    out.extend(simplify(&points[t..], tolerance));
    out
}

/// Makes almost horizontal or vertical lines exactly so, across the crossings they go through.
fn straighten(mut lines: Vec<Vec<Point>>) -> Vec<Vec<Point>> {
    let key = |q: &Point| q.map(|v| (round_to(v, 3) * 1000.0).round() as i64);
    for axis in [0, 1] {
        let mut groups = Groups(HashMap::new());
        for line in &lines {
            for pair in line.windows(2) {
                let d = [0, 1].map(|i| (pair[1][i] - pair[0][i]).abs());
                if d[1 - axis] > 16.0 && d[axis] < 0.12 * d[1 - axis] {
                    groups.join(key(&pair[0]), key(&pair[1]));
                }
            }
        }
        let mut members: BTreeMap<[i64; 2], Vec<i64>> = BTreeMap::new();
        for k in lines.iter().flatten().map(key).filter(|k| groups.0.contains_key(k)).collect::<BTreeSet<_>>() {
            members.entry(groups.root(k)).or_default().push(k[axis]);
        }
        for q in lines.iter_mut().flatten() {
            let k = key(q);
            if groups.0.contains_key(&k) {
                let level = &members[&groups.root(k)];
                q[axis] = level.iter().map(|v| *v as f64 / 1000.0).sum::<f64>() / level.len() as f64;
            }
        }
    }
    lines
}

/// Left and right alike, top and bottom alike, alike once turned by half a turn.
fn symmetries(shape: &Mask) -> [bool; 3] {
    let wrap = |v: usize, d: usize| (v + WORK + d - 5) % WORK;
    let near = Mask::from(WORK, WORK, |x, y| (0..11).any(|dy| (0..11).any(|dx| shape.at(wrap(x, dx), wrap(y, dy)))));
    let pixels = shape.pixels();
    [(true, false), (false, true), (true, true)].map(|(across, down)| {
        let turned = |v: i32, yes: bool| if yes { WORK - 1 - v as usize } else { v as usize };
        pixels.iter().filter(|(x, y)| near.at(turned(*x, across), turned(*y, down))).count() as f64 >= 0.985 * pixels.len() as f64
    })
}

/// 1px version on a grid of odd side: straight lines stay straight and symmetric drawings symmetric.
fn pixelate(shape: &Mask, lines: &Mask, side: usize) -> Mask {
    let (mut paths, dots) = trace(shape, lines);
    let everything = || paths.iter().flatten().chain(&dots);
    let low = [0, 1].map(|i| everything().map(|q| q[i]).fold(f64::INFINITY, f64::min));
    let high = [0, 1].map(|i| everything().map(|q| q[i]).fold(f64::NEG_INFINITY, f64::max));
    let cell = (high[0] - low[0]).max(high[1] - low[1]) / (side - 1) as f64;
    let center = [0, 1].map(|i| (low[i] + high[i]) / 2.0);
    let [mirror_x, mirror_y, turn] = symmetries(shape);
    let half = side / 2;
    if turn && !mirror_x { // a line through the center must go exactly through it, or both halves would not meet
        for i in 0..paths.len() {
            let path = &paths[i];
            let t = (0..path.len()).fold(0, |best, t| if far(path[t], center) < far(path[best], center) { t } else { best });
            if 0 < t && t < path.len() - 1 && far(path[t], center) < 8.0 {
                let (before, after) = ([&path[..t], &[center]].concat(), [&[center], &path[t + 1..]].concat());
                paths.splice(i..=i, [before, after]);
                break;
            }
        }
    }
    let snap = |q: Point| -> [i32; 2] {
        std::array::from_fn(|i| {
            let v = (q[i] - center[i]) / cell;
            let v = if [mirror_x, mirror_y][i] && v.abs() < 0.8 { 0.0 } else { v };
            (if v < 0.0 { -1.0 } else { 1.0 } * (v.abs() + 0.5).floor()) as i32 + half as i32
        })
    };
    let mut mask = Mask::from(side, side, |_, _| false);
    for path in straighten(paths.iter().map(|path| simplify(path, (0.5 * cell).max(3.0))).collect()) {
        for pair in path.into_iter().map(snap).collect::<Vec<_>>().windows(2) {
            let d = [0, 1].map(|i| pair[1][i] - pair[0][i]);
            let steps = d[0].abs().max(d[1].abs()).max(1);
            for t in 0..=steps {
                let [x, y] = [0, 1].map(|i| (pair[0][i] as f64 + (d[i] * t) as f64 / steps as f64 + 0.5).floor() as usize);
                mask.set(x, y);
            }
        }
    }
    for [x, y] in dots.into_iter().map(snap) {
        mask.set(x as usize, y as usize);
        if side > 24 {
            for (x, y) in [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)] {
                if (0..side as i32).contains(&x) && (0..side as i32).contains(&y) {
                    mask.set(x as usize, y as usize);
                }
            }
        }
    }
    if mirror_x {
        mask = Mask::from(side, side, |x, y| mask.at(x.min(side - 1 - x), y));
    }
    if mirror_y {
        mask = Mask::from(side, side, |x, y| mask.at(x, y.min(side - 1 - y)));
    }
    if turn && !mirror_x && !mirror_y {
        mask = Mask::from(side, side, |x, y| match y.cmp(&half) {
            std::cmp::Ordering::Less => mask.at(x, y),
            std::cmp::Ordering::Equal => mask.at(x, y) || mask.at(side - 1 - x, y),
            std::cmp::Ordering::Greater => mask.at(side - 1 - x, side - 1 - y),
        });
    }
    mask.cropped()
}

// ---------------------------------------------------------------- files

fn read_drawings(text: &str) -> HashMap<String, Mask> {
    text.split('[').skip(1).map(|block| {
        let (id, rows) = block.split_once(']').unwrap();
        let rows: Vec<Vec<bool>> = rows.split_whitespace().map(|row| row.chars().map(|c| c == '#').collect()).collect();
        (id.to_string(), Mask { w: rows[0].len(), h: rows.len(), ink: rows.concat() })
    }).collect()
}

pub fn bake(out: &mut Out) {
    let originals: HashMap<String, std::path::PathBuf> = files(&out.root.join("reference/symboles")).into_iter()
        .filter(|path| path.parent().unwrap().ends_with("raw")).map(|path| (path.file_stem().unwrap().to_str().unwrap().to_string(), path)).collect();
    let paths = SCALES.map(|scale| format!("reference/symboles/pixels_x{scale}.txt"));
    let mut texts = paths.each_ref().map(|path| out.read(path));
    let mut drawings = texts.each_ref().map(|text| read_drawings(text));
    let catalog = out.read(CATALOG);
    let mut shapes = String::new();
    for found in Regex::new(r#"reg\("(\w+)""#).unwrap().captures_iter(&catalog) {
        let id = found.unwrap()[1].to_string();
        let shape = fit(&load(originals.get(&id).unwrap_or_else(|| panic!("no original drawing of {id}"))));
        let lines = thin(&shape);
        let mut versions = Vec::new();
        for (i, scale) in SCALES.into_iter().enumerate() {
            if !drawings[i].contains_key(&id) {
                let simple = drawings[0].get(&id).is_some_and(|mask| mask.w.max(mask.h) <= SIMPLE);
                let unit = if simple { SIMPLE } else if DENSE.contains(&id.as_str()) { LARGEST } else { COMPLEX };
                let mask = pixelate(&shape, &lines, unit * scale - 1);
                texts[i] += &format!("\n[{id}]\n{}\n", mask.rows('#', '.', "\n"));
                drawings[i].insert(id.clone(), mask);
            }
            versions.push(drawings[i][&id].rows('1', '0', "/"));
        }
        let hex: String = stroke(&id, &shape, &lines).ink.chunks(4).map(|four| {
            char::from_digit(four.iter().fold(0, |n, v| n * 2 + *v as u32), 16).unwrap()
        }).collect();
        shapes += &format!("{id} {hex} {}\n", versions.join(" "));
    }
    paths.iter().zip(&texts).for_each(|(path, text)| out.text(path, text));
    out.text(&format!("{DATA}/witch_atelier/symbols/shapes.txt"), &shapes);
}
