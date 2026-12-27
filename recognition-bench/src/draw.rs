//! Imperfect drawings of the symbols, in pixels, the way the pen of the mod inks them.
use crate::geom::{resample, Rng, P};
use crate::symbols::{fill, Kind, Stroke, Symbol};
use std::cell::{Cell, RefCell};

/// A drawing that counts how many different pixels were looked at.
pub struct Ink { pub w: i32, pub h: i32, bits: Vec<bool>, seen: RefCell<Vec<bool>>, reads: Cell<usize> }

impl Ink {
    pub fn new(w: i32, h: i32) -> Ink {
        let n = (w * h) as usize;
        Ink { w, h, bits: vec![false; n], seen: RefCell::new(vec![false; n]), reads: Cell::new(0) }
    }
    pub fn copy(&self) -> Ink { Ink { bits: self.bits.clone(), ..Ink::new(self.w, self.h) } }
    pub fn get(&self, x: i32, y: i32) -> bool {
        if x < 0 || y < 0 || x >= self.w || y >= self.h { return false; }
        let i = (y * self.w + x) as usize;
        let mut seen = self.seen.borrow_mut();
        if !seen[i] { seen[i] = true; self.reads.set(self.reads.get() + 1); }
        self.bits[i]
    }
    /// Inks shapes resized by `k` then moved by `off`.
    pub fn trace(&mut self, shapes: &[(Kind, Vec<P>)], k: f64, off: P) {
        let to = |p: P| { let q = p.times(k) + off; (q.0.floor() as i32, q.1.floor() as i32) };
        for (kind, pts) in shapes {
            if *kind == Kind::Disc {
                for p in fill(pts, 0.5 / k) { let (x, y) = to(p); self.set(x, y); }
            }
            // A player moves the pen by about a pixel and a half between two positions
            let path = if pts.len() > 1 { resample(pts, 1.5 / k) } else { pts.clone() };
            if path.len() == 1 { let (x, y) = to(path[0]); self.set(x, y); }
            for w in path.windows(2) { line(self, to(w[0]), to(w[1])); }
        }
    }
    /// Ink made of some pixels only, with some room around, `factor` times smaller.
    pub fn of(pixels: &[(i32, i32)], factor: i32) -> Ink {
        let (x0, y0) = (pixels.iter().map(|p| p.0).min().unwrap(), pixels.iter().map(|p| p.1).min().unwrap());
        let (x1, y1) = (pixels.iter().map(|p| p.0).max().unwrap(), pixels.iter().map(|p| p.1).max().unwrap());
        let mut ink = Ink::new((x1 - x0) / factor + 7, (y1 - y0) / factor + 7);
        for p in pixels { ink.set((p.0 - x0) / factor + 3, (p.1 - y0) / factor + 3); }
        ink
    }
    pub fn set(&mut self, x: i32, y: i32) {
        if x >= 0 && y >= 0 && x < self.w && y < self.h { self.bits[(y * self.w + x) as usize] = true; }
    }
    /// Pixels looked at since the last call.
    pub fn take_reads(&self) -> usize {
        self.seen.borrow_mut().fill(false);
        self.reads.replace(0)
    }
    pub fn text(&self) -> String {
        self.bits.chunks(self.w as usize).map(|r| r.iter().map(|&b| if b { "██" } else { "· " }).collect::<String>() + "\n").collect()
    }
    /// One line of 0 and 1, to compare with other programs.
    pub fn flat(&self) -> String { self.bits.iter().map(|&b| if b { '1' } else { '0' }).collect() }
}

/// Same steps as the pen of the mod between two pixels.
fn line(ink: &mut Ink, a: (i32, i32), b: (i32, i32)) {
    let ((mut x, mut y), dx, dy) = (a, (b.0 - a.0).abs(), (b.1 - a.1).abs());
    let (sx, sy, mut err) = ((b.0 - a.0).signum(), (b.1 - a.1).signum(), dx - dy);
    loop {
        ink.set(x, y);
        if (x, y) == b { break; }
        let e2 = 2 * err;
        if e2 > -dy { err -= dy; x += sx; }
        if e2 < dx { err += dx; y += sy; }
    }
}

fn render(shapes: &[(Kind, Vec<P>)], size: f64, rng: &mut Rng) -> Ink {
    let all = || shapes.iter().flat_map(|s| s.1.iter());
    let min = P(all().map(|p| p.0).fold(f64::MAX, f64::min), all().map(|p| p.1).fold(f64::MAX, f64::min));
    let max = P(all().map(|p| p.0).fold(f64::MIN, f64::max), all().map(|p| p.1).fold(f64::MIN, f64::max));
    let k = (size - 1.0) / (max.0 - min.0).max(max.1 - min.1).max(1e-6);
    let off = P(3.0 + rng.unit(), 3.0 + rng.unit());
    let side = size as i32 + 7;
    let mut ink = Ink::new(side, side);
    ink.trace(shapes, k, off - min.times(k));
    ink
}

/// What makes a drawing imperfect.
#[derive(Clone, Copy)]
pub struct Flaws {
    pub shake: f64,
    /// How much longer one direction, picked at random, is than the other: 1.2 is 20%.
    pub stretch: f64,
    /// Length of a line that should not be there, relative to the symbol.
    pub stray: f64,
}

/// `shake` 1 bends the page by about 1.5% and makes the ends miss by about 0.7%. The symbol is `size` pixels wide or tall.
/// Also returns the angle, clockwise, in radians.
pub fn symbol(symbol: &Symbol, size: f64, flaws: Flaws, angle: Option<f64>, rng: &mut Rng) -> (Ink, f64) {
    let angle = angle.unwrap_or_else(|| rng.range(0.0, std::f64::consts::TAU));
    (render(&shapes(symbol, flaws, angle, rng), size, rng), angle)
}

/// The strokes of a symbol drawn by hand and turned, 100 wide or so.
pub fn shapes(symbol: &Symbol, flaws: Flaws, angle: f64, rng: &mut Rng) -> Vec<(Kind, Vec<P>)> {
    let shake = flaws.shake;
    let waves: Vec<[P; 3]> = (0..3).map(|_| [P(rng.normal() * 0.022, rng.normal() * 0.022), P(rng.range(0.0, 6.283), rng.range(0.0, 6.283)),
        P(rng.normal(), rng.normal()).times(1.5 * shake / 1.7)]).collect();
    let shaky = |s: &Stroke, rng: &mut Rng| {
        let mut pts = if s.pts.len() > 1 { resample(&s.pts, 1.5) } else { s.pts.clone() };
        let (n, long) = (pts.len(), 1.5 * s.pts.len().max(1) as f64);
        let miss = if matches!(s.kind, Kind::Line | Kind::Arc | Kind::Spiral) { (0.7 * shake).min(0.06 * long.max(1.5 * n as f64)) } else { 0.0 };
        let (a, b) = (P(rng.normal(), rng.normal()).times(miss), P(rng.normal(), rng.normal()).times(miss));
        for (i, p) in pts.iter_mut().enumerate() {
            let q = *p - P(50.0, 50.0);
            let bend = waves.iter().fold(P::default(), |d, w| { let t = std::f64::consts::TAU * q.dot(w[0]); d + P(w[2].0 * (t + w[1].0).sin(), w[2].1 * (t + w[1].1).sin()) });
            *p = P::polar(angle) * (q + bend + a.lerp(b, i as f64 / (n.max(2) - 1) as f64));
        }
        (s.kind, pts)
    };
    let mut shapes: Vec<_> = symbol.strokes.iter().map(|s| shaky(s, rng)).collect();
    if flaws.stretch != 1.0 {
        let along = P::polar(rng.range(0.0, std::f64::consts::PI));
        for p in shapes.iter_mut().flat_map(|s| s.1.iter_mut()) { *p = *p + along.times(p.dot(along) * (flaws.stretch - 1.0)); }
    }
    if flaws.stray > 0.0 {
        // Starts on the ink, like a slip of the pen
        let s = &shapes[(rng.unit() * shapes.len() as f64) as usize].1;
        let from = s[(rng.unit() * s.len() as f64) as usize];
        shapes.push((Kind::Line, vec![from, from + P::polar(rng.range(0.0, std::f64::consts::TAU)).times(80.0 * flaws.stray)]));
    }
    shapes
}

/// Ink that is no symbol: a few random lines, some of them joined.
pub fn scribble(size: f64, rng: &mut Rng) -> Ink { render(&scrawl(rng), size, rng) }

pub fn scrawl(rng: &mut Rng) -> Vec<(Kind, Vec<P>)> {
    let mut shapes = Vec::new();
    let mut at = P(rng.range(0.0, 100.0), rng.range(0.0, 100.0));
    for _ in 0..3 + (rng.unit() * 6.0) as usize {
        if rng.unit() < 0.35 { at = P(rng.range(0.0, 100.0), rng.range(0.0, 100.0)); }
        let to = P(rng.range(0.0, 100.0), rng.range(0.0, 100.0));
        let bulge = at.lerp(to, 0.5) + ((to - at) * P(0.0, 1.0)).times(if rng.unit() < 0.5 { 0.0 } else { rng.range(-0.6, 0.6) });
        shapes.push((Kind::Arc, (0..=20).map(|i| { let t = i as f64 / 20.0; at.lerp(bulge, t).lerp(bulge.lerp(to, t), t) }).collect()));
        at = to;
    }
    shapes
}
