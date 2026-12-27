//! Follows ink pixel by pixel and cuts it into lines, arcs and circles.
use crate::draw::Ink;
use crate::geom::{circle, P};
use std::collections::{HashMap, HashSet, VecDeque};

pub const AROUND: [(i32, i32); 8] = [(0, -1), (1, -1), (1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1)];
type Px = (i32, i32);

#[derive(Clone, Copy, PartialEq, Debug)]
pub enum Shape { Line, Arc, Circle }

#[derive(Clone, Debug)]
pub struct Mark { pub shape: Shape, pub pts: Vec<P> }

impl Mark {
    pub fn a(&self) -> P { self.pts[0] }
    pub fn b(&self) -> P { *self.pts.last().unwrap() }
    pub fn len(&self) -> f64 { self.pts.windows(2).map(|w| (w[1] - w[0]).len()).sum() }
}

/// All the ink connected to one pixel. Only looks next to ink.
pub fn piece(ink: &Ink, start: Px) -> Vec<Px> {
    let mut seen = HashSet::from([start]);
    let mut todo = VecDeque::from([start]);
    let mut out = Vec::new();
    while let Some(p) = todo.pop_front() {
        out.push(p);
        for d in AROUND {
            let q = (p.0 + d.0, p.1 + d.1);
            if !seen.contains(&q) && ink.get(q.0, q.1) { seen.insert(q); todo.push_back(q); }
        }
    }
    out
}

/// Zhang and Suen's thinning: lines gone over twice become one pixel wide again.
fn thin(pixels: &[Px]) -> HashSet<Px> {
    let mut set: HashSet<Px> = pixels.iter().copied().collect();
    loop {
        let mut changed = false;
        for pass in 0..2 {
            let gone: Vec<Px> = set.iter().copied().filter(|p| {
                let n: Vec<bool> = AROUND.iter().map(|d| set.contains(&(p.0 + d.0, p.1 + d.1))).collect();
                let count = n.iter().filter(|&&b| b).count();
                let turns = (0..8).filter(|&i| !n[i] && n[(i + 1) % 8]).count();
                (2..=6).contains(&count) && turns == 1
                    && if pass == 0 { !(n[0] && n[2] && n[4]) && !(n[2] && n[4] && n[6]) } else { !(n[0] && n[2] && n[6]) && !(n[0] && n[4] && n[6]) }
            }).collect();
            changed |= !gone.is_empty();
            for p in gone { set.remove(&p); }
        }
        if !changed { break; }
    }
    // What is left of staircases: a pixel whose neighbours touch each other without it
    let mut all: Vec<Px> = set.iter().copied().collect();
    all.sort_unstable();
    for p in all {
        let n: Vec<bool> = AROUND.iter().map(|d| set.contains(&(p.0 + d.0, p.1 + d.1))).collect();
        let corner = (0..4).any(|i| n[2 * i] && n[(2 * i + 2) % 8] && !n[(2 * i + 5) % 8] && !n[(2 * i + 4) % 8] && !n[(2 * i + 6) % 8]);
        if corner { set.remove(&p); }
    }
    set
}

/// Paths between ends and crossings.
fn paths(pixels: &[Px]) -> Vec<Vec<P>> {
    let set = thin(pixels);
    let next = |p: Px, s: &HashSet<Px>| AROUND.iter().map(|d| (p.0 + d.0, p.1 + d.1)).filter(|q| s.contains(q)).collect::<Vec<_>>();
    let mut order: Vec<Px> = set.iter().copied().collect();
    order.sort_unstable();
    let knots: HashSet<Px> = order.iter().copied().filter(|&p| next(p, &set).len() >= 3).collect();
    let mut centre: HashMap<Px, P> = HashMap::new();
    for &k in order.iter().filter(|p| knots.contains(p)) {
        if centre.contains_key(&k) { continue; }
        let (mut group, mut i) = (vec![k], 0);
        while i < group.len() { for q in next(group[i], &knots) { if !group.contains(&q) { group.push(q); } } i += 1; }
        let c = group.iter().fold(P::default(), |s, p| s + P(p.0 as f64, p.1 as f64)).times(1.0 / group.len() as f64);
        for g in group { centre.insert(g, c); }
    }
    let mut free: HashSet<Px> = set.difference(&knots).copied().collect();
    let mut out = Vec::new();
    for round in 0..2 {
        for &p in &order {
            // Closed loops have no end to start from: they wait for the second round
            if !free.contains(&p) || round == 0 && next(p, &free).len() > 1 { continue; }
            let mut path = vec![p];
            free.remove(&p);
            while let Some(q) = { let n = next(*path.last().unwrap(), &free); n.iter().copied().min_by_key(|q| (q.0 - path.last().unwrap().0).abs() + (q.1 - path.last().unwrap().1).abs()) } {
                free.remove(&q);
                path.push(q);
            }
            let mut pts: Vec<P> = path.iter().map(|p| P(p.0 as f64, p.1 as f64)).collect();
            let joined = |p: Px| next(p, &knots).first().map(|k| centre[k]);
            let (first, last) = (path[0], *path.last().unwrap());
            if let Some(c) = joined(last) { pts.push(c); }
            if let Some(c) = joined(first) { if path.len() > 1 || next(first, &knots).len() == 1 && pts.len() == 1 { pts.insert(0, c); } }
            if round == 1 && path.len() > 3 && AROUND.contains(&(first.0 - last.0, first.1 - last.1)) { pts.push(pts[0]); }
            if pts.len() > 1 { out.push(pts); }
        }
    }
    out
}

fn line_error(p: &[P]) -> f64 {
    let (a, d) = (p[0], *p.last().unwrap() - p[0]);
    let l = d.len();
    if l < 1e-9 { return f64::MAX; }
    p.iter().map(|q| ((*q - a).0 * d.1 - (*q - a).1 * d.0).abs() / l).fold(0.0, f64::max)
}

fn turn_around(p: &[P], c: P) -> f64 {
    p.windows(2).map(|w| { let (u, v) = (w[0] - c, w[1] - c); (u.0 * v.1 - u.1 * v.0).atan2(u.dot(v)) }).sum::<f64>()
}

fn arc_error(p: &[P]) -> f64 {
    match circle(p) {
        Some((c, r)) if p.len() > 3 => {
            if turn_around(p, c).abs() > 6.6 { return f64::MAX; }
            p.iter().map(|q| ((*q - c).len() - r).abs()).fold(0.0, f64::max)
        }
        _ => f64::MAX,
    }
}

fn best(p: &[P], tolerance: f64) -> Option<(f64, Shape)> {
    let (l, a) = (line_error(p), arc_error(p));
    if l <= tolerance { Some((1.0 + 0.2 * l, Shape::Line)) } else if a <= tolerance { Some((1.3 + 0.2 * a, Shape::Arc)) } else { None }
}

/// The fewest lines and arcs that stay on a path.
fn cut(path: &[P], tolerance: f64) -> Vec<Mark> {
    let step = path.len().div_ceil(48).max(1);
    let mut at: Vec<usize> = (0..path.len()).step_by(step).collect();
    if *at.last().unwrap() != path.len() - 1 { at.push(path.len() - 1); }
    let mut cost = vec![(f64::MAX, 0, Shape::Line); at.len()];
    cost[0].0 = 0.0;
    for j in 1..at.len() {
        for i in 0..j {
            if let Some((c, s)) = best(&path[at[i]..=at[j]], tolerance) {
                if cost[i].0 + c < cost[j].0 { cost[j] = (cost[i].0 + c, i, s); }
            }
        }
    }
    let (mut out, mut j) = (Vec::new(), at.len() - 1);
    while j > 0 { let (_, i, shape) = cost[j]; out.push(Mark { shape, pts: path[at[i]..=at[j]].to_vec() }); j = i; }
    out
}

/// Strokes that go on in the same way across a crossing are one stroke.
fn join(mut marks: Vec<Mark>, tolerance: f64) -> Vec<Mark> {
    loop {
        let mut found: Option<(f64, usize, usize, Mark)> = None;
        for i in 0..marks.len() {
            for j in 0..i {
                for turn in 0..4 {
                    let (mut p, mut q) = (marks[i].pts.clone(), marks[j].pts.clone());
                    if turn & 1 == 1 { p.reverse(); }
                    if turn & 2 == 2 { q.reverse(); }
                    if (*p.last().unwrap() - q[0]).len() > 2.3 { continue; }
                    let (u, v) = (*p.last().unwrap() - p[p.len().saturating_sub(5)], q[4.min(q.len() - 1)] - q[0]);
                    if u.dot(v) < 0.75 * u.len() * v.len() { continue; }
                    p.extend(&q);
                    if let Some((c, shape)) = best(&p, tolerance) {
                        if found.as_ref().is_none_or(|f| c < f.0) { found = Some((c, i, j, Mark { shape, pts: p })); }
                    }
                }
            }
        }
        match found {
            Some((_, i, j, m)) => { marks.swap_remove(i); marks.swap_remove(j); marks.push(m); }
            None => break,
        }
    }
    for m in &mut marks {
        if m.shape == Shape::Arc && (m.a() - m.b()).len() < 3.0 {
            if let Some((c, r)) = circle(&m.pts) { if r > 1.5 && turn_around(&m.pts, c).abs() > 5.0 { m.shape = Shape::Circle; } }
        }
    }
    marks
}

/// Longest first.
pub fn marks(pixels: &[Px]) -> Vec<Mark> {
    let tolerance = 0.9;
    let mut out = join(paths(pixels).iter().flat_map(|p| cut(p, tolerance)).collect(), tolerance);
    out.sort_by(|a, b| b.len().total_cmp(&a.len()));
    out
}
