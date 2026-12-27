//! Reads whole seals: finds the rings, then which pieces of ink make which symbols.
use crate::draw::Ink;
use crate::geom::{circle, Pose, Rng, P};
use crate::ratios::{placings, reach, Fit, Page, Ratios, Start, LIKELY};
use crate::symbols::Symbol;
use crate::trace::{marks, piece, AROUND};
use std::cell::RefCell;
use std::collections::{BTreeMap, HashMap, HashSet};

pub type Px = (i32, i32);

/// What a reader can do on top of joining pieces of ink.
#[derive(Clone, Copy)]
pub struct Skills {
    pub name: &'static str,
    /// Removes the ink of what it knows, the ring first, and reads what is left.
    pub erase: bool,
    /// Ink must go the same way as the symbol.
    pub direction: bool,
    /// Rules symbols out by their fingerprint before turning them.
    pub filter: bool,
    /// Trusts that symbols are kept apart: ink no farther than `CLEAR` belongs to the same one.
    pub spaced: bool,
    /// Looks for each sign everywhere else around the ring.
    pub copies: bool,
}

/// Two symbols must leave strictly more than one pixel of length between them.
pub const CLEAR: i32 = 1;

/// Whether the edges of two pixels are at most `gap` apart, as the crow flies. An empty pixel between them is 1 long
/// when straight, but 1.41 when they face each other by their corners.
pub fn near(x: i32, y: i32, gap: i32) -> bool {
    let (x, y) = ((x.abs() - 1).max(0), (y.abs() - 1).max(0));
    x * x + y * y <= gap * gap
}

const NONE: Skills = Skills { name: "ratios", erase: false, direction: false, filter: false, spaced: false, copies: false };
/// Each one adds a skill to the one before, but for direction: it was measured to do harm on small signs, so the next ones go without.
pub const READERS: [Skills; 6] = [
    NONE,
    Skills { name: "+ erase", erase: true, ..NONE },
    Skills { name: "+ erase, direction", erase: true, direction: true, ..NONE },
    Skills { name: "+ erase, fingerprint", erase: true, filter: true, ..NONE },
    Skills { name: "+ erase, fingerprint, copies", erase: true, filter: true, copies: true, ..NONE },
    Skills { name: "+ erase, fingerprint, spacing", erase: true, filter: true, spaced: true, ..NONE },
];

/// A symbol as it was read, from the middle of its ring.
#[derive(Clone, Debug)]
pub struct Read { pub id: String, pub from: P, pub place: Option<(usize, Pose)>, /** How far it is turned clockwise, when it is known. */ pub angle: Option<f64>, /** How sure it is, 0 to 1. */ pub good: f64 }
#[derive(Clone, Debug)]
pub struct SealRead { pub at: P, pub r: f64, pub symbols: Vec<Read> }

/// Below this score, a group of ink is no symbol.
const ACCEPTED: f64 = 84.0;
/// Same, as how badly it fits.
const WORST: f64 = 2.0 * (1.0 - ACCEPTED / 100.0);
/// Farther apart than this share of the ring, two pieces of ink are not in the same symbol.
const GAP: f64 = 0.2;
const RING: f64 = 12.0;
/// A group explained less than this is looked at again, symbol by symbol.
const POOR: f64 = 0.75;
/// Reading by erasing must account for this share of the ink, or it sees symbols in any scribble.
const ENOUGH: f64 = 0.85;
/// Two symbols that touch do so in a place or two. A symbol cut out of a scribble touches the rest all around.
const CONTACTS: usize = 2;
/// Smaller than this share of the ring, or than this many pixels, a symbol fits in any scribble.
/// Symbols less sure than this are not kept in the end: 99% of the true ones are above 0.55.
const SURE: f64 = 0.4;
/// Two symbols that fit equally well, give or take this: then the one that the same ring already has is more likely.
const DOUBT: f64 = 0.1;
/// In a group explained less than `HALF`, it takes more.
const SURER: f64 = 0.65;
const HALF: f64 = 0.5;
/// The smallest signs of the spells are about 0.09 times the radius of their ring.
const SMALLEST: f64 = 0.05;
/// A forgotten stroke leaves more missing than `WORST`, but no ink unexplained: then this much may be missing.
const LOOSE: (f64, f64) = (0.38, 0.95);
/// Worth of each pixel in symbols that leave no doubt: 1.3 is a perfect drawing.
const CLEAN: f64 = 1.2;
/// How much better a symbol must fit to be believed when it stands askew, for each radian.
const UPRIGHT: f64 = 0.4;
/// Same as `DOUBT`, for a symbol and itself once turned.
const TURNED: f64 = 0.25;
const TINY: (f64, f64) = (0.12, 7.0);
/// Symbols erased in turn from the same ink.
const DEEP: usize = 3;

#[derive(Clone)]
struct Found { symbol: usize, pose: Pose, at: P, good: f64,
    /// Other symbols that fit almost as well.
    others: Vec<(usize, Pose, f64)>,
    /// The same symbol turned another way, when it fits almost as well.
    turned: Vec<(Pose, f64)> }
#[derive(Clone)]
struct Group { pixels: Vec<Px>, worth: f64, found: Vec<Found>, read: usize }

struct Reader<'a> {
    symbols: &'a [Symbol],
    skills: Skills,
    /// What each group of ink was read as: erasing asks for the same groups again and again.
    known: RefCell<HashMap<u64, Option<Found>>>,
    erased: RefCell<HashMap<(u64, usize), Option<Group>>>,
}

/// The same for the same pixels in any order.
fn key(pixels: &[Px]) -> u64 { pixels.iter().fold(0, |k, p| k.wrapping_add(Rng((p.0 as u64) << 32 | p.1 as u64).next())) }

/// Ink made of some pixels, `factor` times smaller, and the pose on the whole drawing of a pose on this ink.
fn frame(pixels: &[Px], factor: i32) -> (Ink, impl Fn(&Pose) -> Pose) {
    let corner = P(pixels.iter().map(|p| p.0).min().unwrap() as f64, pixels.iter().map(|p| p.1).min().unwrap() as f64);
    let f = factor as f64;
    (Ink::of(pixels, factor), move |p: &Pose| Pose { turn: p.turn.times(f), shift: (p.shift - P(3.0, 3.0)).times(f) + corner + P(f / 2.0, f / 2.0) })
}

fn centre_of(p: &Px) -> P { P(p.0 as f64 + 0.5, p.1 as f64 + 0.5) }

impl Reader<'_> {
    /// Ink that is in the same symbol for sure.
    fn parts(&self, pixels: &[Px]) -> Vec<Vec<Px>> { clusters(pixels, if self.skills.spaced { CLEAR } else { 0 }) }

    /// What a group of ink is as a whole.
    fn whole(&self, pixels: &[Px], r: f64) -> Option<Found> {
        let size = extent(pixels);
        if size < 4 || pixels.len() < 5 { return None; }
        let key = key(pixels);
        if let Some(f) = self.known.borrow().get(&key) { return f.clone(); }
        let (ink, place) = frame(pixels, (size / 40).max(1));
        let how = Ratios { direction: self.skills.direction, likely: if self.skills.filter { LIKELY } else { usize::MAX }, ..Ratios::new(Start::Turns) };
        let good = |f: &Fit| 1.0 - f.bad / WORST;
        let ranked = how.rank(&ink, self.symbols, "");
        let f = ranked.first().copied().filter(|f| f.bad < WORST);
        let f = f.filter(|f| !self.skills.erase || 80.0 * place(&f.pose).scale() >= SMALLEST * r).map(|f| Found { symbol: f.symbol, pose: place(&f.pose), at: middle(pixels), good: good(&f),
            others: ranked[1..].iter().filter(|o| good(o) > good(&f) - DOUBT && self.symbols[o.symbol].answer != self.symbols[f.symbol].answer).map(|o| (o.symbol, place(&o.pose), good(o))).collect(),
            turned: ranked[1..].iter().filter(|o| good(o) > good(&f) - TURNED && self.symbols[o.symbol].answer == self.symbols[f.symbol].answer).map(|o| (place(&o.pose), good(o))).collect() });
        self.known.borrow_mut().insert(key, f.clone());
        f
    }

    fn group(&self, pixels: Vec<Px>, worth: f64, found: Vec<Found>, read: usize, centre: P, r: f64) -> Group {
        let own = self.whole(&pixels, r);
        let n = pixels.len();
        let mut g = Group { worth, found, pixels, read };
        if let Some(f) = own {
            let all = (0.3 + f.good) * n as f64;
            if all >= g.worth { g.worth = all; g.found = vec![f]; g.read = n; }
        }
        // A sign may go around the sigil: then the pieces closest to the middle are one symbol, the others another
        if (g.worth < CLEAN * n as f64 || g.read < n) && (middle(&g.pixels) - centre).len() < 0.12 * r {
            let mut parts = self.parts(&g.pixels);
            let away = |q: &Px| (P(q.0 as f64, q.1 as f64) - centre).len();
            // By where each piece starts, then by where it ends: a sign in one piece may reach in between those of the sigil
            for last in [false, true] {
                let far = |p: &Vec<Px>| if last { p.iter().map(away).fold(0.0, f64::max) } else { p.iter().map(away).fold(f64::MAX, f64::min) };
                parts.sort_by(|a, b| far(a).total_cmp(&far(b)));
                for k in 1..parts.len().min(14) {
                    let (inner, outer) = (parts[..k].concat(), parts[k..].concat());
                    if extent(&outer) <= extent(&inner) { continue; }
                    if let (Some(a), Some(b)) = (self.whole(&inner, r), self.whole(&outer, r)) {
                        let both = (0.3 + a.good) * inner.len() as f64 + (0.3 + b.good) * outer.len() as f64;
                        if both > g.worth { g.worth = both; g.found = vec![a, b]; g.read = n; }
                    }
                }
            }
        }
        g
    }

    /// Joins the closest pieces first. At each step a group is one symbol if that explains it better than its parts.
    fn split(&self, parts: Vec<Vec<Px>>, centre: P, r: f64) -> Vec<Group> {
        let mut pairs = Vec::new();
        for i in 0..parts.len() {
            for j in 0..i {
                let d = gap(&parts[i], &parts[j], GAP * r);
                if d <= GAP * r { pairs.push(((d * 2.0).round() as i64, i, j)); }
            }
        }
        pairs.sort_unstable();
        let mut groups: Vec<Option<Group>> = parts.into_iter().map(|p| Some(self.group(p, 0.0, vec![], 0, centre, r))).collect();
        let mut of: Vec<usize> = (0..groups.len()).collect();
        let mut at = 0;
        while at < pairs.len() {
            // All that is equally close at once: a symbol often has several gaps alike
            let end = pairs[at..].iter().position(|p| p.0 != pairs[at].0).map_or(pairs.len(), |n| at + n);
            let mut into: BTreeMap<usize, Vec<usize>> = BTreeMap::new();
            let before = of.clone();
            for &(_, i, j) in &pairs[at..end] {
                let (a, b) = (of[i], of[j]);
                if a != b { for o in of.iter_mut().filter(|o| **o == a) { *o = b; } }
            }
            let mut old: Vec<usize> = before.clone();
            old.sort_unstable();
            old.dedup();
            for o in old { let now = of[before.iter().position(|&b| b == o).unwrap()]; into.entry(now).or_default().push(o); }
            for (now, from) in into.into_iter().filter(|e| e.1.len() > 1) {
                let (mut pixels, mut worth, mut found, mut read) = (vec![], 0.0, vec![], 0);
                for f in from { let g = groups[f].take().unwrap(); pixels.extend(g.pixels); worth += g.worth; found.extend(g.found); read += g.read; }
                // Too large for one symbol: it stays as its parts
                groups[now] = Some(if extent(&pixels) as f64 > 1.5 * r { Group { pixels, worth, found, read } } else { self.group(pixels, worth, found, read, centre, r) });
            }
            at = end;
        }
        groups.into_iter().flatten().collect()
    }

    /// A sign around the sigil, whose pieces each look like a symbol alone: the corners of `expansion` are all `regions`.
    /// Tries the closest pieces to the middle, as many as it takes, when together they are centred on the ring.
    fn around(&self, groups: Vec<Group>, mut parts: Vec<Vec<Px>>, centre: P, r: f64) -> Vec<Group> {
        let Some(sigil) = groups.iter().flat_map(|g| &g.found).filter(|f| (f.at - centre).len() < 0.1 * r).min_by(|a, b| a.pose.scale().total_cmp(&b.pose.scale())).cloned() else { return groups };
        let core = 0.55 * 80.0 * sigil.pose.scale();
        let far = |p: &Vec<Px>| p.iter().map(|q| (centre_of(q) - centre).len()).fold(f64::MAX, f64::min);
        parts.sort_by(|a, b| far(a).total_cmp(&far(b)));
        let k = parts.iter().filter(|p| p.iter().all(|q| (centre_of(q) - centre).len() < 1.3 * core)).count();
        if k == 0 { return groups; }
        let mut best: Option<(usize, Found)> = None;
        for m in k + 4..=parts.len().min(k + 20) {
            let sign = parts[k..m].concat();
            if (middle(&sign) - centre).len() > 0.08 * r { continue; }
            if let Some(f) = self.whole(&sign, r) { if f.good > 0.5 && best.as_ref().is_none_or(|b| f.good > b.1.good) { best = Some((m, f)); } }
        }
        let Some((m, sign)) = best else { return groups };
        let Some(inner) = self.whole(&parts[..k].concat(), r) else { return groups };
        let one = |f: Found, pixels: Vec<Px>| Group { worth: (0.3 + f.good) * pixels.len() as f64, read: pixels.len(), found: vec![f], pixels };
        let mut new = vec![one(inner, parts[..k].concat()), one(sign, parts[k..m].concat())];
        new.extend(self.split(parts[m..].to_vec(), centre, r));
        let worth = |g: &[Group]| g.iter().map(|g| g.worth).sum::<f64>();
        let count = |g: &[Group]| g.iter().map(|g| g.found.len()).sum::<usize>();
        // Fewer symbols that explain as much are more likely
        if worth(&new) > worth(&groups) || count(&new) + 3 <= count(&groups) && worth(&new) > 0.9 * worth(&groups) && worth(&groups) < CLEAN * groups.iter().map(|g| g.pixels.len()).sum::<usize>() as f64 { new } else { groups }
    }

    /// Signs mostly come in several: in doubt, one is the same as two others at its distance from the middle.
    fn settle(&self, found: &mut [Found], centre: P, r: f64) {
        let sure: Vec<(usize, f64)> = found.iter().filter(|f| f.others.is_empty()).map(|f| (f.symbol, (f.at - centre).len())).collect();
        for f in found {
            // Upright, or turned with the ring by any quarter
            let away = f.at - centre;
            let askew = |p: &Pose| {
                let off = |from: P| { let a = p.turn.over(from); let quarter = std::f64::consts::FRAC_PI_2; let t = a.1.atan2(a.0).rem_euclid(quarter); t.min(quarter - t) };
                off(P(1.0, 0.0)).min(if away.len() > 0.25 * r { off(away) } else { 1.0 })
            };
            let likely = |pose: &Pose, good: f64| good - UPRIGHT * askew(pose);
            if let Some((pose, good)) = f.turned.iter().copied().max_by(|a, b| likely(&a.0, a.1).total_cmp(&likely(&b.0, b.1))) {
                if likely(&pose, good) > likely(&f.pose, f.good) { f.pose = pose; f.good = good; }
            }
            let far = away.len();
            let alike = |s: usize| sure.iter().filter(|o| self.symbols[o.0].answer == self.symbols[s].answer && (o.1 - far).abs() < 0.15 * r).count();
            if far < 0.25 * r || alike(f.symbol) > 0 { continue; }
            if let Some((symbol, pose, good)) = f.others.iter().copied().filter(|o| alike(o.0) >= 2).max_by_key(|o| alike(o.0)) { f.symbol = symbol; f.pose = pose; f.good = good; }
        }
    }

    fn all(&self, parts: Vec<Vec<Px>>, centre: P, r: f64, deep: usize) -> Vec<Group> {
        let whole_ring = self.skills.spaced && deep == DEEP;
        let kept = if whole_ring { parts.clone() } else { vec![] };
        let mut groups = self.split(parts, centre, r);
        if whole_ring { groups = self.around(groups, kept, centre, r); }
        if !self.skills.erase || deep == 0 { return groups; }
        for i in 0..groups.len() {
            let g = &groups[i];
            if g.worth >= POOR * g.pixels.len() as f64 { continue; }
            let key = (key(&g.pixels), deep);
            let known = self.erased.borrow().get(&key).cloned();
            let better = known.unwrap_or_else(|| { let b = self.erase(&g.pixels, centre, r, deep); self.erased.borrow_mut().insert(key, b.clone()); b });
            if let Some(better) = better { if better.worth > 1.05 * g.worth { groups[i] = better; } }
        }
        groups
    }

    /// Looks for a symbol inside the ink, whatever else is there, erases it, and reads what is left.
    fn erase(&self, pixels: &[Px], centre: P, r: f64, deep: usize) -> Option<Group> {
        let size = extent(pixels);
        if size < 8 || pixels.len() < 12 || size as f64 > 2.2 * r { return None; }
        let factor = (size / 80).max(1);
        let (ink, place) = frame(pixels, factor);
        let page = Page::all(&ink, self.skills.direction);
        let known: Vec<Px> = page.known.iter().map(|p| (p.0 as i32, p.1 as i32)).collect();
        let mut strokes: Vec<_> = pieces(&known).iter().flat_map(|p| marks(p)).collect();
        strokes.sort_by(|a, b| b.len().total_cmp(&a.len()));
        // The middle of the ring, on this ink
        let zero = place(&Pose { turn: P(1.0, 0.0), shift: P::default() });
        let c = zero.to_symbol(centre);
        let central = pixels.iter().any(|p| (centre_of(p) - centre).len() < 0.25 * r) && (middle(pixels) - centre).len() < 0.5 * r;
        let widest = ink.w.max(ink.h) as f64;
        let mut tries: Vec<(f64, usize, Pose, f64)> = Vec::new();
        for (i, s) in self.symbols.iter().enumerate() {
            let mut poses = Vec::new();
            for m in strokes.iter().take(24) { placings(m, s, &mut poses); }
            if central {
                let box_middle = s.middle(&Pose { turn: P(1.0, 0.0), shift: P::default() });
                for size in 0..12 {
                    let k = widest * 0.25 * 1.14f64.powi(size) / 80.0;
                    for a in 0..36 { let turn = P::polar(a as f64 * std::f64::consts::TAU / 36.0).times(k); poses.push(Pose { turn, shift: c - turn * box_middle }); }
                }
            }
            let mut own: Vec<(f64, Pose)> = poses.into_iter().filter(|p| (5.0..1.2 * widest).contains(&(80.0 * p.scale())))
                .map(|p| (page.missing(s, &p, 40, 0.4), p)).filter(|t| t.0 < 0.4).collect();
            // The larger of two that fit alike explains more
            own.sort_by(|a, b| (a.0 - 0.3 * a.1.scale() * 80.0 / widest).total_cmp(&(b.0 - 0.3 * b.1.scale() * 80.0 / widest)));
            for (_, mut pose) in own.into_iter().take(3) {
                let mut best = (f64::MAX, pose);
                for _ in 0..5 {
                    let bad = page.missing(s, &pose, 400, 1.0);
                    if bad < best.0 { best = (bad, pose); }
                    match page.adjust(s, &pose, false) { Some(p) => pose = p, None => break }
                }
                if best.0 < LOOSE.0 {
                    let n = page.explained(s, &best.1) as f64;
                    // Alone and nothing left over: only a forgotten stroke
                    let alone = n >= LOOSE.1 * page.known.len() as f64;
                    if best.0 > 0.75 * WORST && !alone { continue; }
                    let good = 1.0 - best.0 / LOOSE.0 * if alone { 0.6 } else { 1.0 };
                    if n > 0.1 * page.known.len() as f64 { tries.push(((0.3 + good) * n, i, best.1, good)); }
                }
            }
        }
        tries.sort_by(|a, b| b.0.total_cmp(&a.0));
        let mut best: Option<Group> = None;
        let mut seen: Vec<usize> = Vec::new();
        for (_, i, pose, good) in tries {
            if seen.contains(&i) { continue; }
            seen.push(i);
            if seen.len() > 4 { break; }
            let found = Found { symbol: i, pose: place(&pose), at: self.symbols[i].middle(&place(&pose)), good, others: vec![], turned: vec![] };
            if 80.0 * found.pose.scale() < TINY.1.max(TINY.0 * r) { continue; }
            let Some((g, _)) = self.without(pixels, found, centre, r, deep - 1) else { continue };
            if g.read as f64 >= ENOUGH * pixels.len() as f64 && best.as_ref().is_none_or(|b| g.worth > b.worth) { best = Some(g); }
        }
        best
    }

    /// The ink once a symbol is known to be there: that symbol, and what the rest is read as.
    fn without(&self, pixels: &[Px], found: Found, centre: P, r: f64, deep: usize) -> Option<(Group, usize)> {
        let s = &self.symbols[found.symbol];
        let limit = reach(&found.pose).max(0.5 * 0.08 * 80.0 * found.pose.scale());
        let on = |p: &Px| { let q = centre_of(p); (found.pose.to_page(s.closest(found.pose.to_symbol(q))) - q).len() <= limit };
        let (mut own, mut rest): (Vec<Px>, Vec<Px>) = (Vec::new(), Vec::new());
        if self.skills.spaced {
            // All of a part or nothing: a symbol that takes half of one is not there
            for p in self.parts(pixels) {
                let share = p.iter().filter(|p| on(p)).count() as f64 / p.len() as f64;
                if share > 0.85 { own.extend(p) } else if share < 0.15 { rest.extend(p) } else { return None; }
            }
        } else { (own, rest) = pixels.iter().partition(|p| on(p)); }
        let mine: HashSet<Px> = own.iter().copied().collect();
        let mut contacts: Vec<Px> = Vec::new();
        for p in rest.iter().filter(|p| AROUND.iter().any(|d| mine.contains(&(p.0 + d.0, p.1 + d.1)))) {
            if contacts.iter().all(|c| (p.0 - c.0).abs().max((p.1 - c.1).abs()) as f64 > 3.0 + limit) { contacts.push(*p); }
        }
        if contacts.len() > CONTACTS { return None; }
        let mut g = Group { pixels: pixels.to_vec(), worth: (0.3 + found.good) * own.len() as f64, read: own.len(), found: vec![found] };
        // Crumbs along the erased strokes are nothing
        let parts: Vec<Vec<Px>> = self.parts(&rest).into_iter().filter(|p| p.len() > 2).collect();
        if !parts.is_empty() { for o in self.all(parts, centre, r, deep) { g.worth += o.worth; g.read += o.read; g.found.extend(o.found); } }
        Some((g, own.len()))
    }

    /// Slides every sure sign around the ring, and keeps each place where it fits the ink better than what was read there.
    /// Nothing is assumed about how many there are: signs repeated 3 and 4 times on the same ring are both found.
    fn copies(&self, mut groups: Vec<Group>, centre: P, r: f64) -> Vec<Group> {
        let mut seeds: Vec<Found> = groups.iter().flat_map(|g| &g.found).filter(|f| f.good > 0.4 && (f.at - centre).len() > 0.25 * r).cloned().collect();
        seeds.sort_by(|a, b| b.good.total_cmp(&a.good));
        let mut done: Vec<(usize, f64)> = Vec::new();
        let all: Vec<Px> = groups.iter().flat_map(|g| g.pixels.iter().copied()).collect();
        // Nothing to look for when everything is well read
        if seeds.is_empty() || groups.iter().all(|g| g.worth >= POOR * g.pixels.len() as f64) { return groups; }
        let (ink, place) = frame(&all, (r / 110.0).max(1.0) as i32);
        let page = Page::all(&ink, self.skills.direction);
        let zero = place(&Pose { turn: P(1.0, 0.0), shift: P::default() });
        for seed in seeds {
            let far = (seed.at - centre).len();
            if done.iter().any(|d| d.0 == seed.symbol && (d.1 - far).abs() < 0.08 * r) { continue; }
            done.push((seed.symbol, far));
            if done.len() > 8 { break; }
            let s = &self.symbols[seed.symbol];
            let small = |p: Pose| Pose { turn: p.turn.times(1.0 / zero.scale()), shift: zero.to_symbol(p.shift) };
            let steps = (std::f64::consts::TAU * far / zero.scale() / 1.2).ceil() as usize;
            let mut hits: Vec<(f64, Pose)> = Vec::new();
            for flip in [1.0, -1.0] {
                let at: Vec<(f64, Pose)> = (0..steps).map(|k| {
                    let t = P::polar(std::f64::consts::TAU * k as f64 / steps as f64);
                    let shift = centre + t * (seed.pose.shift - centre);
                    let mut p = Pose { turn: t * seed.pose.turn, shift };
                    if flip < 0.0 { let m = centre + t * (seed.at - centre); p = Pose { turn: p.turn.times(-1.0), shift: m.times(2.0) - p.shift }; }
                    let p = small(p);
                    (page.missing(s, &p, 40, 0.5), p)
                }).collect();
                hits.extend((0..steps).filter(|&k| at[k].0 < 0.5 && at[k].0 <= at[(k + 1) % steps].0 && at[k].0 < at[(k + steps - 1) % steps].0).map(|k| at[k]));
            }
            for (_, mut pose) in hits {
                let mut best = (f64::MAX, pose);
                for _ in 0..4 {
                    let bad = page.missing(s, &pose, 400, 1.0);
                    if bad < best.0 { best = (bad, pose); }
                    match page.adjust(s, &pose, false) { Some(p) => pose = p, None => break }
                }
                // Same sign, same size: a copy is not a third smaller than its model
                if best.0 > WORST || !(0.8..1.25).contains(&(best.1.scale() * zero.scale() / seed.pose.scale())) { continue; }
                let pose = place(&best.1);
                let found = Found { symbol: seed.symbol, at: s.middle(&pose), pose, good: 1.0 - best.0 / WORST, others: vec![], turned: vec![] };
                if groups.iter().flat_map(|g| &g.found).any(|f| f.symbol == found.symbol && (f.at - found.at).len() < 0.3 * 80.0 * pose.scale()) { continue; }
                let limit = reach(&pose);
                let under = |g: &Group| g.pixels.iter().filter(|p| { let q = centre_of(p); (pose.to_page(s.closest(pose.to_symbol(q))) - q).len() <= limit }).count();
                let (on, off): (Vec<Group>, Vec<Group>) = groups.iter().cloned().partition(|g| under(g) * 20 > g.pixels.len().min(200));
                let before: f64 = on.iter().map(|g| g.worth).sum();
                let pixels: Vec<Px> = on.iter().flat_map(|g| g.pixels.iter().copied()).collect();
                if pixels.is_empty() || before >= 0.9 * pixels.len() as f64 { continue; }
                let Some((mut g, own)) = self.without(&pixels, found, centre, r, 1) else { continue };
                // It is expected there: that counts for it
                g.worth += 0.3 * own as f64;
                if g.worth > 1.05 * before && g.read as f64 >= ENOUGH * pixels.len() as f64 { groups = off; groups.push(g); }
            }
        }
        groups
    }
}

fn extent(p: &[Px]) -> i32 {
    let side = |f: fn(&Px) -> i32| p.iter().map(f).max().unwrap() - p.iter().map(f).min().unwrap() + 1;
    side(|p| p.0).max(side(|p| p.1))
}

fn middle(p: &[Px]) -> P {
    let mid = |f: fn(&Px) -> i32| (p.iter().map(f).max().unwrap() + p.iter().map(f).min().unwrap()) as f64 / 2.0 + 0.5;
    P(mid(|p| p.0), mid(|p| p.1))
}

fn gap(a: &[Px], b: &[Px], limit: f64) -> f64 {
    let bounds = |p: &[Px]| (p.iter().map(|q| q.0).min().unwrap(), p.iter().map(|q| q.0).max().unwrap(), p.iter().map(|q| q.1).min().unwrap(), p.iter().map(|q| q.1).max().unwrap());
    let (s, t) = (bounds(a), bounds(b));
    if (s.0 - t.1).max(t.0 - s.1).max(s.2 - t.3).max(t.2 - s.3) as f64 > limit { return f64::MAX; }
    // On large drawings one pixel out of a few is enough
    let step = |p: &[Px]| (p.len() / 150).max(1);
    a.iter().step_by(step(a)).flat_map(|p| b.iter().step_by(step(b)).map(move |q| ((p.0 - q.0) as f64).hypot((p.1 - q.1) as f64))).fold(f64::MAX, f64::min)
}

fn pieces(pixels: &[Px]) -> Vec<Vec<Px>> { clusters(pixels, 0) }

/// Ink that holds together when gaps up to `far` are allowed.
fn clusters(pixels: &[Px], far: i32) -> Vec<Vec<Px>> {
    let mut left: HashSet<Px> = pixels.iter().copied().collect();
    let mut out = Vec::new();
    for &p in pixels {
        if !left.remove(&p) { continue; }
        let (mut group, mut i) = (vec![p], 0);
        while i < group.len() {
            for y in -far - 1..=far + 1 { for x in -far - 1..=far + 1 { if !near(x, y, far) { continue; } let q = (group[i].0 + x, group[i].1 + y); if left.remove(&q) { group.push(q); } } }
            i += 1;
        }
        out.push(group);
    }
    out
}

/// A circle and nothing else. It may be open by a hair.
fn plain_ring(p: &[Px]) -> Option<(P, f64)> {
    if (extent(p) as f64) < RING { return None; }
    let pts: Vec<P> = p.iter().map(centre_of).collect();
    let (c, r) = circle(&pts)?;
    let mut seen = [false; 48];
    let mut off = 0;
    for q in &pts {
        let d = *q - c;
        if (d.len() - r).abs() > 1.2 + 0.05 * r { off += 1; }
        seen[((d.1.atan2(d.0) / std::f64::consts::TAU + 1.0) * 48.0) as usize % 48] = true;
    }
    (off * 50 <= pts.len() && seen.iter().filter(|&&b| b).count() >= 47).then_some((c, r))
}

struct Ring { at: P, r: f64, pixels: Vec<Px>, rest: Vec<Px> }

/// A closed circle, and the ink that touches it. Closed means that water poured outside does not get in.
fn closed_ring(p: &[Px]) -> Option<Ring> {
    if (extent(p) as f64) < RING { return None; }
    let (x0, y0) = (p.iter().map(|p| p.0).min().unwrap() - 1, p.iter().map(|p| p.1).min().unwrap() - 1);
    let (w, h) = (p.iter().map(|p| p.0).max().unwrap() - x0 + 2, p.iter().map(|p| p.1).max().unwrap() - y0 + 2);
    // 1 is ink, 2 is water
    let mut map = vec![0u8; (w * h) as usize];
    for q in p { map[((q.1 - y0) * w + q.0 - x0) as usize] = 1; }
    let mut queue = vec![(0, 0)];
    map[0] = 2;
    while let Some((x, y)) = queue.pop() {
        for (x, y) in [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)] {
            if x < 0 || y < 0 || x >= w || y >= h || map[(y * w + x) as usize] != 0 { continue; }
            map[(y * w + x) as usize] = 2;
            queue.push((x, y));
        }
    }
    let wet = |q: &Px| AROUND.iter().any(|d| map[((q.1 - y0 + d.1) * w + q.0 - x0 + d.0) as usize] == 2);
    let edge: Vec<Px> = p.iter().copied().filter(|q| wet(q)).collect();
    // Signs that touch the ring from outside pull the circle: forget the farthest ink and start again
    let mut pts: Vec<P> = edge.iter().map(centre_of).collect();
    let (mut c, mut r) = circle(&pts)?;
    for _ in 0..8 {
        let mut far: Vec<f64> = pts.iter().map(|q| ((*q - c).len() - r).abs()).collect();
        far.sort_by(f64::total_cmp);
        let limit = (2.5 * far[far.len() / 2]).max(1.2 + 0.02 * r);
        let kept: Vec<P> = pts.iter().copied().filter(|q| ((*q - c).len() - r).abs() <= limit).collect();
        if kept.len() == pts.len() || kept.len() < 12 { break; }
        pts = kept;
        (c, r) = circle(&pts)?;
    }
    let dry = map.get(((c.1 as i32 - y0) * w + c.0 as i32 - x0) as usize).is_some_and(|v| *v != 2);
    let on = |q: &Px| ((centre_of(q) - c).len() - r).abs() <= 1.2 + 0.05 * r && wet(q);
    let (pixels, rest): (Vec<Px>, Vec<Px>) = p.iter().copied().partition(on);
    let mut seen = [false; 48];
    for q in &pixels { let d = centre_of(q) - c; seen[((d.1.atan2(d.0) / std::f64::consts::TAU + 1.0) * 48.0) as usize % 48] = true; }
    (dry && seen.iter().filter(|&&b| b).count() >= 46).then_some(Ring { at: c, r, pixels, rest })
}

pub fn read(ink: &Ink, symbols: &[Symbol], skills: Skills) -> Vec<SealRead> {
    let reader = Reader { symbols, skills, known: Default::default(), erased: Default::default() };
    let mut taken: HashSet<Px> = HashSet::new();
    let mut todo = Vec::new();
    for y in 0..ink.h {
        for x in 0..ink.w {
            if taken.contains(&(x, y)) || !ink.get(x, y) { continue; }
            let p = piece(ink, (x, y));
            taken.extend(&p);
            todo.push(p);
        }
    }
    let (mut rings, mut parts): (Vec<Ring>, Vec<Vec<Px>>) = (Vec::new(), Vec::new());
    if skills.erase {
        // Largest first: rings that touch are taken apart from the outside
        todo.sort_by_key(|p| std::cmp::Reverse(extent(p)));
        let mut i = 0;
        while i < todo.len() {
            let p = std::mem::take(&mut todo[i]);
            i += 1;
            let Some(ring) = closed_ring(&p) else { parts.push(p); continue };
            // Ink that touches the circle may make a symbol of it, like a sigil with a circle
            let clean = ring.rest.len() * 50 <= p.len();
            if !clean && reader.whole(&p, 0.0).is_some_and(|f| f.good > 0.4) { parts.push(p); continue; }
            if clean { rings.push(ring); continue; }
            let inside = |q: &Vec<Px>| (middle(q) - ring.at).len() + extent(q) as f64 / 2.0 < 1.1 * ring.r;
            if todo[i..].iter().chain(&parts).filter(|q| inside(q)).count() < 2 { parts.push(p); continue; }
            todo.extend(pieces(&ring.rest).into_iter().filter(|p| p.len() > 2));
            rings.push(ring);
        }
    } else {
        for p in todo { match plain_ring(&p) { Some((at, r)) => rings.push(Ring { at, r, pixels: p, rest: vec![] }), None => parts.push(p) } }
    }
    // A circle with nothing in it is part of a symbol
    let (full, empty): (Vec<_>, Vec<_>) = rings.into_iter().partition(|k| parts.iter().filter(|p| (middle(p) - k.at).len() + extent(p) as f64 / 2.0 < 1.1 * k.r).count() >= 2);
    parts.extend(empty.into_iter().map(|r| r.pixels));
    if skills.spaced { parts = reader.parts(&parts.concat()); }
    let mut inside: Vec<Vec<Vec<Px>>> = full.iter().map(|_| Vec::new()).collect();
    for p in parts {
        let m = middle(&p);
        let own = (0..full.len()).filter(|&i| (m - full[i].at).len() < full[i].r).min_by(|&a, &b| full[a].r.total_cmp(&full[b].r));
        if let Some(i) = own { inside[i].push(p); }
    }
    full.iter().zip(inside).map(|(k, parts)| {
        let mut groups = reader.all(parts, k.at, k.r, DEEP);
        if skills.copies { groups = reader.copies(groups, k.at, k.r); }
        // In a group that is mostly a riddle, the bits that look like something are luck
        if skills.erase {
            for g in &mut groups {
                let limit = if (g.read as f64) < HALF * g.pixels.len() as f64 { SURER } else { SURE };
                g.found.retain(|f| f.good >= limit);
            }
        }
        let mut found: Vec<Found> = groups.into_iter().flat_map(|g| g.found).collect();
        if skills.spaced { reader.settle(&mut found, k.at, k.r); }
        SealRead { at: k.at, r: k.r, symbols: found.into_iter().map(|f| Read { id: symbols[f.symbol].answer.clone(), from: f.at - k.at, place: Some((f.symbol, f.pose)), angle: Some(f.pose.turn.1.atan2(f.pose.turn.0)), good: f.good }).collect() }
    }).collect()
}
