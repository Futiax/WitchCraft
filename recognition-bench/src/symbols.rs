//! The symbols as exact strokes, read from `reference/symboles/strokes.json`.
use crate::geom::{resample, spread, P};
use serde_json::Value;

#[derive(Clone, Copy, PartialEq, Debug)]
pub enum Kind { Line, Arc, Spiral, Circle, Disc, Dot }

pub struct Stroke { pub kind: Kind, pub pts: Vec<P> }

/// Side of the distance map, and what it leaves around the 0..100 square of the symbol.
const SIDE: usize = 144;
const MARGIN: f64 = 22.0;

pub struct Symbol {
    pub id: String,
    /// Symbols with the same drawing share one answer.
    pub answer: String,
    pub strokes: Vec<Stroke>,
    /// Every stroke as points one unit apart.
    pub samples: Vec<P>,
    pub centre: P,
    pub spread: f64,
    /// Direction of the ink around each sample, seen from close, from farther and from far. See `flow`.
    flows: [Vec<P>; 3],
    /// What the drawing looks like whatever its angle and size. See `fingerprint`.
    pub print: Vec<f64>,
    nearest: Vec<u16>,
    /// For a drawing in pixels, the side of one: it only makes sense at that size.
    pub pixel: Option<f64>,
}

impl Symbol {
    /// The point of the symbol closest to `p`.
    pub fn closest(&self, p: P) -> P { self.samples[self.closest_index(p)] }

    pub fn closest_index(&self, p: P) -> usize {
        let cell = |v: f64| (v + MARGIN).clamp(0.0, SIDE as f64 - 1.0) as usize;
        self.nearest[cell(p.1) * SIDE + cell(p.0)] as usize
    }

    /// Directions as an eye that sees `radius` around each point finds them.
    pub fn flow(&self, radius: f64) -> &[P] { &self.flows[if radius < 6.3 { 0 } else if radius < 10.6 { 1 } else { 2 }] }

    /// Whether it looks the same, or nearly, once turned by this much.
    pub fn same_when_turned(&self, angle: f64) -> bool {
        let (o, turn) = (self.middle(&crate::geom::Pose { turn: P(1.0, 0.0), shift: P::default() }), P::polar(angle));
        self.samples.iter().map(|p| { let q = o + turn * (*p - o); (self.closest(q) - q).len() }).sum::<f64>() / (self.samples.len() as f64) < 3.0
    }

    /// Middle of the box around the symbol once on the page.
    pub fn middle(&self, pose: &crate::geom::Pose) -> P {
        let (mut min, mut max) = (P(f64::MAX, f64::MAX), P(f64::MIN, f64::MIN));
        for p in &self.samples { let q = pose.to_page(*p); min = P(min.0.min(q.0), min.1.min(q.1)); max = P(max.0.max(q.0), max.1.max(q.1)); }
        min.lerp(max, 0.5)
    }
}

/// Direction of the points around `p`: twice its angle, so that both ways along a line are the same.
/// 1 long on a line, 0 long where no direction wins, like in a disc.
pub fn flow(p: P, around: impl Iterator<Item = P>, radius: f64) -> P {
    let (mut sum, mut all) = (P::default(), 0.0);
    for q in around { let d = q - p; if d.sq() <= radius * radius { sum = sum + d * d; all += d.sq(); } }
    if all > 0.0 { sum.times(1.0 / all) } else { sum }
}

/// How far the points are from their centre, and how strongly they repeat 1 to 6 times around it.
pub fn fingerprint(pts: &[P], centre: P, spread: f64) -> Vec<f64> {
    const FAR: usize = 10;
    let mut out = vec![0.0; FAR + 6];
    let mut turns = [P::default(); 6];
    let k = 1.0 / pts.len() as f64;
    for p in pts {
        let d = (*p - centre).times(1.0 / spread.max(1e-6));
        let at = (d.len() * 4.5).min(FAR as f64 - 1.001);
        out[at as usize] += k * (1.0 - at.fract());
        out[at as usize + 1] += k * at.fract();
        let one = if d.len() > 1e-6 { d.times(1.0 / d.len()) } else { P::default() };
        let mut turn = one;
        for t in &mut turns { *t = *t + turn.times(k * d.len()); turn = turn * one; }
    }
    for (o, t) in out[FAR..].iter_mut().zip(turns) { *o = 0.5 * t.len(); }
    out
}

fn point(v: &Value) -> P { P(v[0].as_f64().unwrap(), v[1].as_f64().unwrap()) }

fn read(s: &Value) -> Stroke {
    let around = |c: P, from: f64, sweep: f64, r: f64, n: usize| (0..=n).map(|i| c + P::polar(from + sweep * i as f64 / n as f64).times(r)).collect::<Vec<_>>();
    let tau = std::f64::consts::TAU;
    match s["type"].as_str().unwrap() {
        "line" => Stroke { kind: Kind::Line, pts: vec![point(&s["a"]), point(&s["b"])] },
        "arc" => {
            let (c, a, m) = (point(&s["center"]), point(&s["a"]), point(&s["middle"]));
            let from = (a - c).1.atan2((a - c).0);
            let side = ((m - c).1.atan2((m - c).0) - from).rem_euclid(tau) < tau / 2.0;
            let sweep = s["sweep"].as_f64().unwrap().to_radians() * if side { 1.0 } else { -1.0 };
            Stroke { kind: Kind::Arc, pts: around(c, from, sweep, s["radius"].as_f64().unwrap(), 48) }
        }
        "spiral" => Stroke { kind: Kind::Spiral, pts: s["points"].as_array().unwrap().iter().map(point).collect() },
        "circle" => Stroke { kind: Kind::Circle, pts: around(point(&s["center"]), 0.0, tau, s["radius"].as_f64().unwrap(), 72) },
        "disc" => Stroke { kind: Kind::Disc, pts: around(point(&s["center"]), 0.0, tau, s["radius"].as_f64().unwrap(), 72) },
        _ => Stroke { kind: Kind::Dot, pts: vec![point(&s["center"])] },
    }
}

/// The points that a disc fills.
pub fn fill(pts: &[P], step: f64) -> Vec<P> {
    let c = pts[0].lerp(pts[pts.len() / 2], 0.5);
    let r = (pts[0] - c).len();
    let n = (r / step).ceil() as i32;
    (-n..=n).flat_map(|y| (-n..=n).map(move |x| P(x as f64 * step, y as f64 * step))).filter(|d| d.len() <= r).map(|d| c + d).collect()
}

pub fn load(path: &str) -> Vec<Symbol> {
    let text = std::fs::read_to_string(path).unwrap_or_else(|e| panic!("cannot read {path}: {e}"));
    let all: Value = serde_json::from_str(&text).unwrap();
    all.as_object().unwrap().iter().map(|(id, s)| {
        let strokes: Vec<Stroke> = s["strokes"].as_array().unwrap().iter().map(read).collect();
        let answer = if id == "repetition_sign" { "repetition".into() } else { id.clone() };
        build(id.clone(), answer, strokes)
    }).collect()
}

/// A symbol as the mod shows it in pixels, `#` for ink. The smallest versions leave out details, so that they are symbols of their own.
pub fn of_pixels(id: &str, rows: &[&str]) -> Symbol {
    let size = rows.len().max(rows[0].len()) as f64;
    // As wide as the others on their page
    let k = 80.0 / size;
    let (w, h) = (rows[0].len() as f64, rows.len() as f64);
    let strokes = rows.iter().enumerate().flat_map(|(y, r)| r.bytes().enumerate().filter(|c| c.1 == b'#').map(move |(x, _)| (x, y)))
        .map(|(x, y)| Stroke { kind: Kind::Dot, pts: vec![P(50.0 + (x as f64 + 0.5 - w / 2.0) * k, 50.0 + (y as f64 + 0.5 - h / 2.0) * k)] }).collect();
    Symbol { pixel: Some(k), ..build(format!("{id} in pixels"), if id == "repetition_sign" { "repetition".into() } else { id.into() }, strokes) }
}

fn build(id: String, answer: String, strokes: Vec<Stroke>) -> Symbol {
        let samples: Vec<P> = strokes.iter().flat_map(|s| if s.kind == Kind::Disc { fill(&s.pts, 1.5) } else { resample(&s.pts, 1.0) }).collect();
        let (centre, spread) = spread(&samples);
        let nearest = (0..SIDE * SIDE).map(|i| {
            let p = P((i % SIDE) as f64 + 0.5 - MARGIN, (i / SIDE) as f64 + 0.5 - MARGIN);
            (0..samples.len()).min_by(|&a, &b| (samples[a] - p).sq().total_cmp(&(samples[b] - p).sq())).unwrap() as u16
        }).collect();
        let flows = [5.0, 8.0, 14.0].map(|r| samples.iter().map(|p| flow(*p, samples.iter().copied(), r)).collect());
        Symbol { flows, print: fingerprint(&samples, centre, spread), answer, id, centre, spread, strokes, samples, nearest, pixel: None }
}
