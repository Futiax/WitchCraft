//! Points as complex numbers: turning and resizing is one multiplication.
use std::ops::{Add, Mul, Sub};

#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct P(pub f64, pub f64);

impl Add for P { type Output = P; fn add(self, o: P) -> P { P(self.0 + o.0, self.1 + o.1) } }
impl Sub for P { type Output = P; fn sub(self, o: P) -> P { P(self.0 - o.0, self.1 - o.1) } }
impl Mul for P { type Output = P; fn mul(self, o: P) -> P { P(self.0 * o.0 - self.1 * o.1, self.0 * o.1 + self.1 * o.0) } }
impl P {
    pub fn len(self) -> f64 { self.0.hypot(self.1) }
    pub fn sq(self) -> f64 { self.0 * self.0 + self.1 * self.1 }
    pub fn times(self, k: f64) -> P { P(self.0 * k, self.1 * k) }
    pub fn conj(self) -> P { P(self.0, -self.1) }
    pub fn over(self, o: P) -> P { (self * o.conj()).times(1.0 / o.sq()) }
    pub fn dot(self, o: P) -> f64 { self.0 * o.0 + self.1 * o.1 }
    pub fn polar(angle: f64) -> P { P(angle.cos(), angle.sin()) }
    pub fn lerp(self, o: P, t: f64) -> P { self + (o - self).times(t) }
}

/// Where a symbol lies on the page: `turn` rotates and resizes, `shift` moves. No other deformation is allowed.
#[derive(Clone, Copy, Debug)]
pub struct Pose { pub turn: P, pub shift: P }

impl Pose {
    pub fn to_page(&self, p: P) -> P { self.turn * p + self.shift }
    pub fn to_symbol(&self, p: P) -> P { (p - self.shift).over(self.turn) }
    pub fn scale(&self) -> f64 { self.turn.len() }

    /// The pose that takes `a` to `c` and `b` to `d`.
    pub fn through(a: P, b: P, c: P, d: P) -> Pose {
        let turn = (d - c).over(b - a);
        Pose { turn, shift: c - turn * a }
    }

    /// Least squares over (point of the symbol, point of the page).
    pub fn fit(pairs: &[(P, P)]) -> Option<Pose> {
        if pairs.len() < 2 { return None; }
        let k = 1.0 / pairs.len() as f64;
        let (mut ma, mut mb) = (P::default(), P::default());
        for (a, b) in pairs { ma = ma + a.times(k); mb = mb + b.times(k); }
        let (mut up, mut down) = (P::default(), 0.0);
        for (a, b) in pairs { up = up + (*a - ma).conj() * (*b - mb); down += (*a - ma).sq(); }
        if down < 1e-9 || up.sq() < 1e-18 { return None; }
        let turn = up.times(1.0 / down);
        Some(Pose { turn, shift: mb - turn * ma })
    }
}

/// Centre of some points, and how far from it they are on average.
pub fn spread(pts: &[P]) -> (P, f64) {
    let k = 1.0 / pts.len() as f64;
    let c = pts.iter().fold(P::default(), |s, p| s + p.times(k));
    (c, (pts.iter().map(|p| (*p - c).sq()).sum::<f64>() * k).sqrt())
}

/// Points every `step` along a line.
pub fn resample(pts: &[P], step: f64) -> Vec<P> {
    let total: f64 = pts.windows(2).map(|w| (w[1] - w[0]).len()).sum();
    if total < 1e-9 { return pts[..1].to_vec(); }
    let n = (total / step).round().max(1.0) as usize;
    let (mut out, mut at, mut seg) = (Vec::with_capacity(n + 1), 0.0, 0);
    for i in 0..=n {
        let want = total * i as f64 / n as f64;
        while seg + 2 < pts.len() && at + (pts[seg + 1] - pts[seg]).len() < want { at += (pts[seg + 1] - pts[seg]).len(); seg += 1; }
        let l = (pts[seg + 1] - pts[seg]).len();
        out.push(pts[seg].lerp(pts[seg + 1], if l > 0.0 { ((want - at) / l).clamp(0.0, 1.0) } else { 0.0 }));
    }
    out
}

/// Circle closest to some points: centre and radius.
pub fn circle(pts: &[P]) -> Option<(P, f64)> {
    let k = 1.0 / pts.len() as f64;
    let m = pts.iter().fold(P::default(), |s, p| s + p.times(k));
    let (mut uu, mut vv, mut uv, mut a, mut b) = (0.0, 0.0, 0.0, 0.0, 0.0);
    for p in pts {
        let d = *p - m;
        uu += d.0 * d.0; vv += d.1 * d.1; uv += d.0 * d.1;
        a += d.0 * d.sq() / 2.0; b += d.1 * d.sq() / 2.0;
    }
    let det = uu * vv - uv * uv;
    if det.abs() < 1e-6 * (uu + vv).powi(2) { return None; }
    let c = P((a * vv - b * uv) / det, (b * uu - a * uv) / det);
    Some((c + m, (c.sq() + (uu + vv) * k).sqrt()))
}

/// Small repeatable random numbers.
pub struct Rng(pub u64);
impl Rng {
    pub fn next(&mut self) -> u64 {
        self.0 = self.0.wrapping_add(0x9E3779B97F4A7C15);
        let mut z = self.0;
        z = (z ^ (z >> 30)).wrapping_mul(0xBF58476D1CE4E5B9);
        z = (z ^ (z >> 27)).wrapping_mul(0x94D049BB133111EB);
        z ^ (z >> 31)
    }
    pub fn unit(&mut self) -> f64 { (self.next() >> 11) as f64 / (1u64 << 53) as f64 }
    pub fn range(&mut self, a: f64, b: f64) -> f64 { a + (b - a) * self.unit() }
    pub fn normal(&mut self) -> f64 { (-2.0 * (1.0 - self.unit()).ln()).sqrt() * (std::f64::consts::TAU * self.unit()).cos() }
}
