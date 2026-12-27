//! Recognizes a symbol by its angles and the ratios between its lengths, at any size and any angle.
//!
//! One followed stroke places a symbol on the page. Everything else is then predicted, and compared with the ink.
use crate::draw::Ink;
use crate::geom::{circle, spread, Pose, P};
use crate::symbols::{self, fingerprint, Kind, Symbol};
use crate::trace::{marks, piece, Mark, Shape};
use crate::{Answer, Recognizer};
use std::collections::HashSet;

/// How the symbols are first placed on the page.
#[derive(Clone, Copy, PartialEq)]
pub enum Start {
    /// On the strokes found by following the ink.
    Strokes,
    /// Same, but only the first piece of ink is followed. The rest is looked at where symbols predict it.
    Blind,
    /// Same centre and same spread as the ink, at every angle. Nothing has to be cut into strokes.
    Turns,
    /// Strokes and turns together.
    Both,
}

/// Symbols that are tried once the others are ruled out by their fingerprint.
pub const LIKELY: usize = 24;

pub struct Ratios {
    pub start: Start,
    /// The ink must also go the same way as the symbol, not only pass at the same place.
    pub direction: bool,
    /// Only this many symbols are tried: those whose fingerprint is closest to that of the ink.
    pub likely: usize,
}

/// A symbol at a place, and how badly it fits: 0 to 2.
#[derive(Clone, Copy)]
pub struct Fit { pub bad: f64, pub symbol: usize, pub pose: Pose }

/// Strokes used to place the symbols.
const STARTS: usize = 16;
/// Placings of each symbol that are looked at closely, then kept.
const CLOSER: usize = 30;
const KEPT: usize = 2;
/// Cosine of the angle from which a placing points elsewhere than the best one.
const ELSEWHERE: f64 = 0.7;
/// Placings of all symbols that are adjusted to the ink.
const ADJUSTED: usize = 20;

/// Angles tried when no stroke gives one.
const TURNS: usize = 36;

/// How far ink may be from where it should be: a share of the symbol's size, between two limits in pixels.
const REACH: (f64, f64, f64) = (0.08, 1.2, 5.0);
/// Smaller than this, in pixels, a symbol would fit on any stroke.
const SMALLEST: f64 = 5.0;
/// Larger drawings are made smaller first, or a hand that is off by the same share would leave the margins.
const ENOUGH: i32 = 40;

/// Ink allowed for each pixel that a clean trace of the symbol has.
const ALLOWANCE: f64 = 1.6;
/// How much larger or smaller than itself a drawing in pixels may be copied.
const SAME_SIZE: std::ops::Range<f64> = 0.88..1.14;

/// What ink going the wrong way costs, when it passes at the right place.
const SLANT: f64 = 0.6;
/// How far around a pixel its direction is looked for.
const EYE: f64 = 2.5;

pub fn reach(pose: &Pose) -> f64 { (REACH.0 * 80.0 * pose.scale()).clamp(REACH.1, REACH.2) }

/// Half a pixel off is what any drawing in pixels has.
fn cost(d: f64, reach: f64) -> f64 { ((d - 0.5).max(0.0) / reach).powi(2).min(1.0) }

pub struct Page<'a> { ink: &'a Ink, pub known: Vec<P>, near: Vec<(f64, i32, i32)>, flow: Vec<P>,
    /// The ink closest to each pixel, and its distance, once all the ink is known.
    map: Vec<(f32, u32)> }

impl Page<'_> {
    pub fn new(ink: &Ink, known: Vec<P>, direction: bool) -> Page<'_> {
        let r = (1.5 * REACH.2 + 0.5) as i32;
        let mut near: Vec<(f64, i32, i32)> = (-r..=r).flat_map(|y| (-r..=r).map(move |x| (((x * x + y * y) as f64).sqrt(), x, y))).collect();
        near.sort_by(|a, b| a.0.total_cmp(&b.0));
        let mut flow = Vec::new();
        if direction {
            flow = vec![P::default(); (ink.w * ink.h) as usize];
            let eye: Vec<_> = near.iter().take_while(|n| n.0 <= EYE).collect();
            for p in &known {
                let (x, y) = (p.0 as i32, p.1 as i32);
                flow[(y * ink.w + x) as usize] = symbols::flow(*p, eye.iter().filter(|n| ink.get(x + n.1, y + n.2)).map(|n| P((x + n.1) as f64, (y + n.2) as f64)), EYE);
            }
        }
        Page { ink, known, near, flow, map: Vec::new() }
    }
    /// All the ink of a drawing.
    pub fn all(ink: &Ink, direction: bool) -> Page<'_> {
        let known = (0..ink.h).flat_map(|y| (0..ink.w).map(move |x| (x, y))).filter(|p| ink.get(p.0, p.1)).map(|p| P(p.0 as f64, p.1 as f64)).collect();
        Page::new(ink, known, direction).mapped()
    }
    fn mapped(mut self) -> Self {
        let (w, h) = (self.ink.w, self.ink.h);
        self.map = vec![(f32::MAX, 0); (w * h) as usize];
        for (i, p) in self.known.iter().enumerate() {
            for (d, dx, dy) in &self.near {
                let (x, y) = (p.0 as i32 + dx, p.1 as i32 + dy);
                if x < 0 || y < 0 || x >= w || y >= h { continue; }
                let cell = &mut self.map[(y * w + x) as usize];
                if (*d as f32) < cell.0 { *cell = (*d as f32, i as u32); }
            }
        }
        self
    }
    /// What it costs that the ink at `q` stands for sample `i` of the symbol.
    fn off(&self, q: P, s: &Symbol, i: usize, pose: &Pose) -> f64 {
        let near = cost((pose.to_page(s.samples[i]) - q).len(), reach(pose));
        if self.flow.is_empty() || near >= 1.0 { return near; }
        let (ink, turn) = (self.flow[(q.1 as i32 * self.ink.w + q.0 as i32) as usize], pose.turn.times(1.0 / pose.scale()));
        let own = s.flow(EYE / pose.scale())[i] * turn * turn;
        (near + SLANT * (ink.len() * own.len() - ink.dot(own)) / 2.0).min(1.0)
    }
    /// Which of the known ink the symbol accounts for.
    pub fn explained(&self, s: &Symbol, pose: &Pose) -> usize {
        self.known.iter().filter(|p| self.off(**p, s, s.closest_index(pose.to_symbol(**p)), pose) < 0.7).count()
    }
    /// The ink closest to a point, no farther than `reach` or so.
    fn closest(&self, p: P, reach: f64) -> Option<P> {
        let (x, y) = (p.0.round() as i32, p.1.round() as i32);
        if !self.map.is_empty() && x >= 0 && y >= 0 && x < self.ink.w && y < self.ink.h {
            let (d, i) = self.map[(y * self.ink.w + x) as usize];
            return (d as f64 <= reach + 0.5).then(|| self.known[i as usize]);
        }
        self.near.iter().take_while(|n| n.0 <= reach + 0.5).find(|(_, dx, dy)| self.ink.get(x + dx, y + dy)).map(|(_, dx, dy)| P((x + dx) as f64, (y + dy) as f64))
    }
    /// How badly the ink already known fits the symbol: 0 to 1. Looks at nothing new.
    fn unexplained(&self, s: &Symbol, pose: &Pose, most: usize) -> f64 {
        let step = (self.known.len() / most).max(1);
        let (mut sum, mut n) = (0.0, 0);
        for p in self.known.iter().step_by(step) {
            sum += self.off(*p, s, s.closest_index(pose.to_symbol(*p)), pose);
            n += 1;
        }
        sum / n as f64
    }
    /// How much of the symbol has no ink where it should be: 0 to 1.
    pub fn missing(&self, s: &Symbol, pose: &Pose, most: usize, give_up: f64) -> f64 {
        let step = (s.samples.len() / most).max(1);
        let total = s.samples.len().div_ceil(step) as f64;
        let mut sum = 0.0;
        // Far apart first: a wrong symbol is given up after a few looks
        for first in 0..4 {
            for i in (0..s.samples.len()).step_by(step).skip(first).step_by(4) {
                sum += self.closest(pose.to_page(s.samples[i]), reach(pose)).map_or(1.0, |q| self.off(q, s, i, pose));
            }
            if sum / total > give_up { return 1.0; }
        }
        sum / total
    }
    /// How much more ink there is than the symbol takes, 0 to 1: filling an area covers any symbol.
    fn excess(&self, s: &Symbol, pose: &Pose) -> f64 {
        let taken: HashSet<(i32, i32)> = s.samples.iter().map(|p| { let q = pose.to_page(*p); (q.0.round() as i32, q.1.round() as i32) }).collect();
        (1.0 - ALLOWANCE * taken.len() as f64 / self.known.len() as f64).max(0.0)
    }
    /// `alone`: all the ink belongs to the symbol.
    pub fn adjust(&self, s: &Symbol, pose: &Pose, alone: bool) -> Option<Pose> {
        let step = (s.samples.len() / 90).max(1);
        let mut pairs: Vec<(P, P)> = s.samples.iter().step_by(step).filter_map(|p| self.closest(pose.to_page(*p), 1.5 * reach(pose)).map(|q| (*p, q))).collect();
        for p in self.known.iter().step_by((self.known.len() / 90).max(1)).filter(|_| alone) {
            let q = s.closest(pose.to_symbol(*p));
            if (pose.to_page(q) - *p).len() < 2.0 * reach(pose) { pairs.push((q, *p)); }
        }
        Pose::fit(&pairs)
    }
}

/// Every way a followed stroke may be a stroke of the symbol.
pub fn placings(mark: &Mark, s: &Symbol, out: &mut Vec<Pose>) {
    let middle = |p: &[P]| p[p.len() / 2];
    if mark.shape == Shape::Circle {
        let Some((c, r)) = circle(&mark.pts) else { return };
        for k in s.strokes.iter().filter(|k| matches!(k.kind, Kind::Circle | Kind::Disc)) {
            let o = k.pts[0].lerp(middle(&k.pts), 0.5);
            let only = s.strokes.iter().all(|k| matches!(k.kind, Kind::Circle | Kind::Disc));
            for i in 0..if only { 1 } else { 48 } {
                let turn = P::polar(i as f64 * std::f64::consts::TAU / 48.0).times(r / (k.pts[0] - o).len());
                out.push(Pose { turn, shift: c - turn * o });
            }
        }
        return;
    }
    let (a, b, m) = (mark.a(), mark.b(), middle(&mark.pts));
    if (b - a).len() < 2.0 { return; }
    for k in s.strokes.iter().filter(|k| matches!(k.kind, Kind::Line | Kind::Arc)) {
        let (c, d) = (k.pts[0], *k.pts.last().unwrap());
        if (d - c).len() < 2.0 { continue; }
        let mid = if k.pts.len() > 2 { middle(&k.pts) } else { c.lerp(d, 0.5) };
        for (c, d) in [(c, d), (d, c)] {
            let pose = Pose::through(c, d, a, b);
            if (pose.to_page(mid) - m).len() < 1.6 + 0.08 * (b - a).len() { out.push(pose); }
        }
    }
}

impl Recognizer for Ratios {
    fn name(&self) -> &'static str { match self.start { Start::Strokes => "ratios, from strokes", Start::Blind => "ratios, blind", Start::Turns if self.likely < usize::MAX => "ratios, turns, direction, fingerprint", Start::Turns if self.direction => "ratios, turns, direction", Start::Turns => "ratios, from turns", Start::Both => "ratios, strokes and turns" } }

    fn recognize(&self, ink: &Ink, symbols: &[Symbol], skip: &str, _angle: f64) -> Answer {
        self.rank(ink, symbols, skip).first().map_or(Answer::none(), |t| Answer { symbol: Some(symbols[t.symbol].answer.clone()), score: 100.0 * (1.0 - t.bad / 2.0), place: Some((t.symbol, t.pose)) })
    }
}

impl Ratios {
    pub fn new(start: Start) -> Ratios { Ratios { start, direction: false, likely: usize::MAX } }

    /// The likely symbols, best first.
    pub fn rank(&self, ink: &Ink, symbols: &[Symbol], skip: &str) -> Vec<Fit> {
        let (w, h) = (ink.w - 6, ink.h - 6);
        if self.start != Start::Blind && w.max(h) >= 2 * ENOUGH {
            let all: Vec<_> = (0..ink.h).flat_map(|y| (0..ink.w).map(move |x| (x, y))).filter(|p| ink.get(p.0, p.1)).collect();
            if all.is_empty() { return Vec::new(); }
            let k = w.max(h) / ENOUGH;
            let corner = P(all.iter().map(|p| p.0).min().unwrap() as f64, all.iter().map(|p| p.1).min().unwrap() as f64);
            let (half, k2) = ((k - 1) as f64 / 2.0, k as f64);
            return self.rank(&Ink::of(&all, k), symbols, skip).into_iter()
                .map(|f| Fit { pose: Pose { turn: f.pose.turn.times(k2), shift: (f.pose.shift - P(3.0, 3.0)).times(k2) + corner + P(half, half) }, ..f }).collect();
        }
        let mut taken: HashSet<(i32, i32)> = HashSet::new();
        let mut pieces = Vec::new();
        'scan: for y in 0..ink.h {
            for x in 0..ink.w {
                if taken.contains(&(x, y)) || !ink.get(x, y) { continue; }
                let p = piece(ink, (x, y));
                taken.extend(&p);
                let enough = p.len() >= 6;
                pieces.push(p);
                // The blind one stops at the first piece that has a stroke to follow
                if self.start == Start::Blind && enough { break 'scan; }
            }
        }
        let mut found: Vec<Mark> = if self.start == Start::Turns { Vec::new() } else { pieces.iter().flat_map(|p| marks(p)).collect() };
        found.sort_by(|a, b| b.len().total_cmp(&a.len()));
        let known: Vec<P> = pieces.iter().flatten().map(|p| P(p.0 as f64, p.1 as f64)).collect();
        let turns = matches!(self.start, Start::Turns | Start::Both);
        if known.is_empty() || found.is_empty() && !turns { return Vec::new(); }
        let page = Page::new(ink, known, self.direction);
        let page = if self.start == Start::Blind { page } else { page.mapped() };

        let (centre, spread) = spread(&page.known);
        let mut likely: Vec<usize> = (0..symbols.len()).filter(|&i| symbols[i].answer != skip).collect();
        // A drawing in pixels is copied as it is, give or take a few of them
        likely.retain(|&i| symbols[i].pixel.is_none_or(|k| SAME_SIZE.contains(&(spread / symbols[i].spread * k))));
        if self.likely < likely.len() {
            let print = fingerprint(&page.known, centre, spread);
            let far = |i: usize| symbols[i].print.iter().zip(&print).map(|(a, b)| (a - b).powi(2)).sum::<f64>();
            likely.sort_by(|&a, &b| far(a).total_cmp(&far(b)));
            // As many of each: small drawings all look alike, and would take the room of the others
            let (mut strokes, mut pixels) = (0, 0);
            likely.retain(|&i| { let n = if symbols[i].pixel.is_some() { &mut pixels } else { &mut strokes }; *n += 1; *n <= self.likely });
        }
        // 1. Place every symbol. Each keeps its own best placings: symbols full of ink would take all the room
        let mut tries: Vec<(f64, usize, Pose)> = Vec::new();
        let mut poses = Vec::new();
        for (i, s) in likely.into_iter().map(|i| (i, &symbols[i])) {
            poses.clear();
            for m in found.iter().take(STARTS) { placings(m, s, &mut poses); }
            if turns {
                for i in 0..TURNS {
                    let turn = P::polar(i as f64 * std::f64::consts::TAU / TURNS as f64).times(spread / s.spread);
                    poses.push(Pose { turn, shift: centre - turn * s.centre });
                }
            }
            let mut own: Vec<(f64, usize, Pose)> = poses.iter().filter(|p| (SMALLEST..1.3 * ink.w.max(ink.h) as f64).contains(&(80.0 * p.scale())))
                .map(|p| (page.unexplained(s, p, 40), i, *p)).filter(|t| t.0 < 0.8).collect();
            own.sort_by(|a, b| a.0.total_cmp(&b.0));
            own.truncate(CLOSER);
            // 2. Look where each placing says the rest should be
            for t in &mut own { t.0 += page.missing(s, &t.2, 40, 0.85); }
            own.sort_by(|a, b| a.0.total_cmp(&b.0));
            // The best ones, and the best of those that point elsewhere: some symbols nearly look the same once turned
            let first = own.first().map(|t| t.2);
            let other = own.iter().skip(KEPT).find(|t| first.is_some_and(|f| f.turn.dot(t.2.turn) < ELSEWHERE * f.turn.len() * t.2.turn.len())).copied();
            tries.extend(own.into_iter().take(KEPT).chain(other));
        }
        tries.sort_by(|a, b| a.0.total_cmp(&b.0));
        tries.truncate(ADJUSTED);
        // 3. Adjust the best ones to the ink
        let mut top: Vec<Fit> = Vec::new();
        for (_, i, pose) in &tries {
            let (s, mut pose) = (&symbols[*i], *pose);
            let mut best = Fit { bad: f64::MAX, symbol: *i, pose };
            for _ in 0..5 {
                let bad = page.unexplained(s, &pose, 400) + page.missing(s, &pose, 400, 1.0);
                if bad < best.bad { best.bad = bad; best.pose = pose; }
                match page.adjust(s, &pose, true) { Some(p) => pose = p, None => break }
            }
            best.bad += page.excess(s, &best.pose);
            top.push(best);
        }
        top.sort_by(|a, b| a.bad.total_cmp(&b.bad));
        top
    }
}
