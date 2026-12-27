//! Whole seals: rings, sigils, signs and seals inside others, composed like the reference spells of the mod.
use crate::draw::{shapes, Flaws, Ink};
use crate::geom::{Rng, P};
use crate::reader::{near, read, Px, CLEAR, Read, SealRead, Skills, READERS};
use crate::reference::java;
use crate::sheet::{self, Card};
use crate::symbols::{self, Kind, Symbol};
use crate::{flaws, option};
use std::sync::atomic::{AtomicUsize, Ordering};
use std::sync::Mutex;
use std::time::Instant;

#[derive(Clone)]
struct Placed { id: String, sigil: bool, at: P, angle: f64, size: f64, ring: usize }
struct Spell { id: String, rings: Vec<(P, f64)>, symbols: Vec<Placed>, traced: Vec<Px> }

fn answer(id: &str) -> String { if id == "repetition_sign" { "repetition".into() } else { id.into() } }

fn spells(symbols: &[Symbol]) -> Result<(Vec<Spell>, Vec<String>), String> {
    let text = java("com.witchatelier.core.magic.spell.SealBench", &["spells".into()], "")?;
    let mut all: Vec<Spell> = Vec::new();
    for line in text.lines() {
        let p: Vec<&str> = line.split(' ').collect();
        let n = |i: usize| p[i].parse::<f64>().unwrap();
        if p[0] == "spell" { all.push(Spell { id: p[1].into(), rings: vec![], symbols: vec![], traced: vec![] }); continue; }
        let s = all.last_mut().unwrap();
        if p[0] == "trace" { s.traced = p[1..].chunks(2).map(|c| (c[0].parse().unwrap(), c[1].parse().unwrap())).collect(); continue; }
        if p[0] == "ring" { s.rings.push((P(n(1), n(2)), n(3))); }
        else { s.symbols.push(Placed { id: p[1].into(), sigil: p[0] == "sigil", at: P(n(2), n(3)), angle: n(4), size: n(5), ring: s.rings.len() - 1 }); }
    }
    // The mod has two drawings of its own that are no symbol of the reference
    let (known, others) = all.into_iter().partition(|s: &Spell| s.symbols.iter().all(|p| symbols.iter().any(|s| s.answer == answer(&p.id))));
    Ok((known, others.into_iter().map(|s: Spell| s.id).collect()))
}

/// What goes wrong in a drawing, on top of a shaky hand.
#[derive(Clone, Copy, PartialEq)]
enum Trap {
    None,
    /// The largest ring is not closed: nothing in it may be read.
    Open,
    /// Ink that is no symbol, in an empty place of the largest ring.
    Scribble,
    /// A symbol slipped as close to the ring or to its neighbour as `CLEAR` allows.
    Close,
    /// A stroke of a symbol was forgotten.
    Missing,
}

const TRAPS: [(&str, Trap); 5] = [("none", Trap::None), ("open", Trap::Open), ("scribble", Trap::Scribble), ("close", Trap::Close), ("missing", Trap::Missing)];

/// A drawing, the middle of its spell, and the symbols that can be read in it.
struct Drawn { ink: Ink, middle: P, truth: Vec<Placed> }

fn bounds(shapes: &[(Kind, Vec<P>)]) -> (P, P) {
    shapes.iter().flat_map(|s| s.1.iter()).fold((P(f64::MAX, f64::MAX), P(f64::MIN, f64::MIN)), |(a, b), p| (P(a.0.min(p.0), a.1.min(p.1)), P(b.0.max(p.0), b.1.max(p.1))))
}

fn touches(ink: &Ink, pixels: &[Px], by: Px, gap: i32) -> bool {
    let r = gap + 1;
    pixels.iter().any(|p| (-r..=r).any(|y| (-r..=r).any(|x| near(x, y, gap) && ink.get(p.0 + by.0 + x, p.1 + by.1 + y))))
}

/// Ink of a shape alone.
fn pixels(drawn: &[(Kind, Vec<P>)], k: f64, off: P) -> Vec<Px> {
    let (min, max) = bounds(drawn);
    let corner = min.times(k) + off;
    let corner = P(corner.0.floor() - 1.0, corner.1.floor() - 1.0);
    let mut own = Ink::new(((max.0 - min.0) * k) as i32 + 5, ((max.1 - min.1) * k) as i32 + 5);
    own.trace(drawn, k, off - corner);
    (0..own.h).flat_map(|y| (0..own.w).map(move |x| (x, y))).filter(|p| own.get(p.0, p.1)).map(|p| (p.0 + corner.0 as i32, p.1 + corner.1 as i32)).collect()
}

/// Whether two symbols are closer than the rule allows: then whoever drew them is wrong, not the reader.
fn crowded(each: &[Vec<Px>], side: i32) -> bool {
    let mut owner = vec![0u16; (side * side) as usize];
    let at = |x: i32, y: i32| (x >= 0 && y >= 0 && x < side && y < side).then(|| (y * side + x) as usize);
    for (i, p) in each.iter().enumerate() {
        for q in p {
            for y in -CLEAR - 1..=CLEAR + 1 { for x in -CLEAR - 1..=CLEAR + 1 { if near(x, y, CLEAR) && at(q.0 + x, q.1 + y).is_some_and(|c| owner[c] != 0 && owner[c] != i as u16 + 1) { return true; } } }
        }
        for q in p { if let Some(c) = at(q.0, q.1) { owner[c] = i as u16 + 1; } }
    }
    false
}

/// The seal drawn by hand, `scale` times larger than in the mod. Nothing if this trap cannot be set in this spell,
/// or if two symbols came out too close.
fn draw(spell: &Spell, symbols: &[Symbol], scale: f64, flaws: Flaws, trap: Trap, rng: &mut Rng) -> Option<Drawn> {
    let half = spell.rings.iter().map(|r| r.0 .0.abs().max(r.0 .1.abs()) + r.1).fold(0.0, f64::max) * scale * 1.06 + 5.0;
    let side = 2 * half as i32;
    let mut ink = Ink::new(side, side);
    let middle = P(half.floor(), half.floor());
    let shake = flaws.shake;
    let largest = (0..spell.rings.len()).max_by(|&a, &b| spell.rings[a].1.total_cmp(&spell.rings[b].1)).unwrap();
    for (i, (at, r)) in spell.rings.iter().enumerate() {
        let waves: Vec<_> = (2..5).map(|k| (k as f64, rng.normal() * 0.006 * shake, rng.range(0.0, 6.283))).collect();
        let (mut from, mut turn) = (0.0, std::f64::consts::TAU);
        if trap == Trap::Open && i == largest {
            let gap = rng.range(3.5 / (r * scale), (0.12 * turn).max(5.0 / (r * scale)));
            from = rng.range(0.0, turn);
            turn -= gap;
        }
        let ring = (0..=180).map(|i| { let t = from + i as f64 / 180.0 * turn; *at + P::polar(t).times(r * (1.0 + waves.iter().map(|w| w.1 * (w.0 * t + w.2).sin()).sum::<f64>())) }).collect();
        ink.trace(&[(Kind::Circle, ring)], scale, middle);
    }
    let mut truth = spell.symbols.clone();
    let pick = |from: Vec<usize>, rng: &mut Rng| (!from.is_empty()).then(|| from[(rng.unit() * from.len() as f64) as usize]);
    let of = |p: &Placed| symbols.iter().find(|s| s.id == p.id).unwrap();
    // The symbol the trap is about, and the stroke it loses
    let (mut victim, mut lost) = (usize::MAX, usize::MAX);
    if trap == Trap::Close {
        let signs: Vec<usize> = (0..truth.len()).filter(|&i| !truth[i].sigil).collect();
        victim = pick(if signs.is_empty() { (0..truth.len()).collect() } else { signs }, rng)?;
    }
    if trap == Trap::Missing {
        victim = pick((0..truth.len()).filter(|&i| of(&truth[i]).strokes.len() >= 4).collect(), rng)?;
        let long = |k: &crate::symbols::Stroke| k.pts.windows(2).map(|w| (w[1] - w[0]).len()).sum::<f64>();
        let s = of(&truth[victim]);
        let all: f64 = s.strokes.iter().map(long).sum();
        lost = pick((0..s.strokes.len()).filter(|&k| (0.03..0.35).contains(&(long(&s.strokes[k]) / all))).collect(), rng)?;
    }
    let mut last = None;
    let mut each: Vec<Vec<Px>> = Vec::new();
    for (i, p) in truth.iter().enumerate() {
        let mut drawn = shapes(of(p), flaws, p.angle + rng.normal() * 0.03 * shake, rng);
        let (min, max) = bounds(&drawn);
        let k = p.size * scale / (max.0 - min.0).max(max.1 - min.1);
        let off = middle + p.at.times(scale) - min.lerp(max, 0.5).times(k);
        if i == victim && trap == Trap::Missing { drawn.remove(lost); }
        let pixels = pixels(&drawn, k, off);
        if i == victim && trap == Trap::Close { last = Some(pixels); continue; }
        for p in &pixels { ink.set(p.0, p.1); }
        each.push(pixels);
    }
    if let Some(pixels) = last {
        // Moved as close to something as the rule allows
        let (at, r) = spell.rings[truth[victim].ring];
        let here = truth[victim].at;
        let other = truth.iter().enumerate().filter(|(i, _)| *i != victim).map(|(_, o)| o.at - here).min_by(|a, b| a.len().total_cmp(&b.len()));
        let out = if (here - at).len() > 0.1 * r { here - at } else { P::polar(rng.range(0.0, 6.283)) };
        let way = if rng.unit() < 0.5 { out } else { other.unwrap_or(out) };
        let way = way.times(1.0 / way.len().max(1e-6));
        let by = |n: i32| ((way.0 * n as f64 * 0.5).round() as i32, (way.1 * n as f64 * 0.5).round() as i32);
        let n = (0..(1.2 * r * scale) as i32).find(|&n| touches(&ink, &pixels, by(n + 1), CLEAR))?;
        if touches(&ink, &pixels, by(n), CLEAR) { return None; }
        let pixels: Vec<Px> = pixels.iter().map(|p| (p.0 + by(n).0, p.1 + by(n).1)).collect();
        for p in &pixels { ink.set(p.0, p.1); }
        each.push(pixels);
        truth[victim].at = here + P(by(n).0 as f64, by(n).1 as f64).times(1.0 / scale);
    }
    if crowded(&each, side) { return None; }
    if trap == Trap::Scribble {
        let (at, r) = spell.rings[largest];
        let clear = ((0.05 * r * scale) as i32 - 1).max(CLEAR);
        let mut room = 0.36 * r * scale;
        let mut done = false;
        for i in 0..300 {
            if i % 60 == 59 { room *= 0.8; }
            if room < 7.0 { break; }
            let lines = crate::draw::scrawl(rng);
            let (min, max) = bounds(&lines);
            let k = room / (max.0 - min.0).max(max.1 - min.1);
            let to = middle + (at + P::polar(rng.range(0.0, 6.283)).times(r * rng.range(0.0, 0.9))).times(scale);
            let mut own = Ink::new(room as i32 + 3, room as i32 + 3);
            own.trace(&lines, k, P(1.0, 1.0) - min.times(k));
            let corner = ((to.0 - room / 2.0) as i32, (to.1 - room / 2.0) as i32);
            let pixels: Vec<Px> = (0..own.h).flat_map(|y| (0..own.w).map(move |x| (x, y))).filter(|p| own.get(p.0, p.1)).map(|p| (p.0 + corner.0, p.1 + corner.1)).collect();
            let within = |p: &Px| (P(p.0 as f64, p.1 as f64) - middle - at.times(scale)).len() < 0.93 * r * scale;
            if !pixels.iter().all(within) || touches(&ink, &pixels, (0, 0), clear) { continue; }
            for p in &pixels { ink.set(p.0, p.1); }
            done = true;
            break;
        }
        if !done { return None; }
    }
    if trap == Trap::Open { truth.retain(|p| p.ring != largest); }
    Some(Drawn { ink, middle, truth })
}

/// The pixels that the mod asks to trace, without a mistake.
fn traced(spell: &Spell) -> (Ink, P) {
    let (x, y) = (spell.traced.iter().map(|p| p.0).min().unwrap(), spell.traced.iter().map(|p| p.1).min().unwrap());
    (Ink::of(&spell.traced, 1), P(3.5 - x as f64, 3.5 - y as f64))
}

// ------------------------------------------------------------------ the mod, and the comparison

fn read_by_mod(drawings: &[&Ink], threads: usize, warm_up: f64) -> Result<Vec<(Vec<SealRead>, f64)>, String> {
    let input: Vec<String> = drawings.iter().map(|i| format!("{} {}", i.w, i.flat())).collect();
    let text = java("com.witchatelier.core.magic.spell.SealBench", &["read".into(), threads.to_string(), warm_up.to_string()], &input.join("\n"))?;
    Ok(text.lines().map(|l| {
        let p: Vec<&str> = l.split(' ').collect();
        let n = |i: usize| p[i].parse::<f64>().unwrap();
        let (mut seals, mut i): (Vec<SealRead>, usize) = (vec![], 1);
        while i < p.len() {
            if p[i] == "seal" {
                let symbols = if p[i + 4] == "-" { vec![] } else { vec![Read { id: answer(p[i + 4]), from: P(0.0, 0.0), place: None, angle: None, good: 1.0 }] };
                seals.push(SealRead { at: P(n(i + 1), n(i + 2)), r: 0.0, symbols });
                i += 5;
            } else {
                let s = seals.last_mut().unwrap();
                s.symbols.push(Read { id: answer(p[i + 1]), from: P(n(i + 2), n(i + 3)) - s.at, place: None, angle: Some(n(i + 4)), good: 1.0 });
                i += 5;
            }
        }
        (seals, n(0))
    }).collect())
}

/// Whether what was read is this symbol, at its place.
fn fits(spell: &Spell, truth: &[Placed], scale: f64, middle: P, t: &Placed, s: &SealRead, r: &Read) -> bool {
    let (at, radius) = spell.rings[t.ring];
    let place = t.at - at;
    let away = (s.at - middle - at.times(scale)).len();
    // The mod gives the signs of an outer ring to each seal in it, as if around that one
    let given = !truth.iter().any(|o| o.sigil && o.ring == t.ring) && away < radius * scale;
    r.id == answer(&t.id) && (away < 0.2 * radius * scale + 3.0 || given) && (r.from - place.times(scale)).len() < (0.5 * t.size * scale).max(3.0) + 2.0
}

/// Symbols found where they are, and symbols read that are not there.
fn compare(spell: &Spell, d: &Drawn, scale: f64, seals: &[SealRead]) -> (usize, usize) {
    let fits = |t: &Placed, s: &SealRead, r: &Read| fits(spell, &d.truth, scale, d.middle, t, s, r);
    let found = d.truth.iter().filter(|t| seals.iter().any(|s| s.symbols.iter().any(|r| fits(t, s, r)))).count();
    let wrong = seals.iter().flat_map(|s| s.symbols.iter().map(move |r| (s, r))).filter(|(s, r)| !d.truth.iter().any(|t| fits(t, s, r))).count();
    (found, wrong)
}

/// Signs found that point another way than they were drawn, for those where it shows.
fn astray(spell: &Spell, d: &Drawn, scale: f64, seals: &[SealRead], symbols: &[Symbol]) -> usize {
    d.truth.iter().filter(|t| !t.sigil).filter(|t| {
        let Some(s) = symbols.iter().find(|s| s.answer == answer(&t.id)) else { return false };
        seals.iter().flat_map(|s| s.symbols.iter().map(move |r| (s, r))).find(|(s, r)| fits(spell, &d.truth, scale, d.middle, t, s, r)).is_some_and(|(_, r)| r.angle.is_some_and(|a| {
            let off = a - t.angle;
            let wrong = off.cos() < 0.9 && !s.same_when_turned(off);
            if wrong && std::env::args().any(|a| a == "--astray") { println!("{} in {}: drawn at {:.0}, read at {:.0} degrees", t.id, spell.id, t.angle.to_degrees(), a.to_degrees().rem_euclid(360.0)); }
            wrong
        }))
    }).count()
}

/// Draws what was read as perfect symbols at their places.
fn picture(card: &mut Card, d: &Drawn, spell: &Spell, scale: f64, seals: &[SealRead], symbols: &[Symbol]) {
    let ok = |t: &Placed, s: &SealRead, r: &Read| fits(spell, &d.truth, scale, d.middle, t, s, r);
    for s in seals {
        card.ring(s.at, s.r);
        for r in &s.symbols {
            let class = if d.truth.iter().any(|t| ok(t, s, r)) { "ok" } else { "wrong" };
            if let Some((i, pose)) = &r.place { card.guess(&symbols[*i], pose, class); }
        }
    }
    for t in d.truth.iter().filter(|t| !seals.iter().any(|s| s.symbols.iter().any(|r| ok(t, s, r)))) {
        card.missed(d.middle + t.at.times(scale), 0.55 * t.size * scale, &t.id);
    }
    // Above everything else
    for s in seals { for r in s.symbols.iter().filter(|r| !d.truth.iter().any(|t| ok(t, s, r))) { card.label(s.at + r.from - P(0.0, 2.0 + r.place.map_or(0.0, |p| 50.0 * p.1.scale())), &r.id, "wrong"); } }
}

struct Case { scale: f64, trap: usize }
struct Job { case: usize, spell: usize, drawn: Drawn }
struct Run { reader: usize, job: usize, found: usize, wrong: usize, astray: usize, micros: f64, seals: Vec<SealRead> }

/// The strokes of every symbol, then its drawings in pixels, up to `largest` times the smallest size.
fn known(args: &[String]) -> Result<Vec<Symbol>, String> {
    let mut all = symbols::load(&format!("{}/reference/symboles/strokes.json", crate::ROOT));
    let largest: i32 = option(args, "--pixels", 4);
    for line in java("com.witchatelier.core.magic.spell.SealBench", &["drawings".into()], "")?.lines() {
        let p: Vec<&str> = line.split(' ').collect();
        if p[1].parse::<i32>().unwrap() <= largest {
            let mut s = symbols::of_pixels(p[0], &p[2..]);
            if p[1] == "0" { s.pixel = None; }
            all.push(s);
        }
    }
    Ok(all)
}

pub fn bench(args: &[String], symbols: &[Symbol]) {
    let all = known(args);
    let symbols = match &all { Ok(s) => s, Err(e) => { println!("Without the drawings in pixels: {e}"); symbols } };
    let (all, others) = match spells(symbols) { Ok(s) => s, Err(e) => { println!("Seals need the mod: {e}"); return; } };
    let only: String = option(args, "--spell", String::new());
    let has = |name: &str| args.iter().any(|a| a == name);
    let exact = has("--traced");
    let scales: Vec<f64> = option(args, "--scales", if exact { "1" } else { "1,2,4,8" }.to_string()).split(',').map(|s| s.parse().expect("bad scale")).collect();
    let traps: String = option(args, "--trap", "none".to_string());
    let traps: Vec<usize> = if traps == "all" { (0..TRAPS.len()).collect() } else { traps.split(',').map(|t| TRAPS.iter().position(|k| k.0 == t).unwrap_or_else(|| panic!("no trap {t}"))).collect() };
    let (copies, threads, from): (u64, usize, u64) = (option(args, "--copies", 1), option(args, "--threads", 6), option(args, "--seed", 0));
    let flaws = flaws(args);
    let all: Vec<Spell> = all.into_iter().filter(|s| s.id.contains(&only)).collect();
    // Nobody can draw by hand what only exists in pixels
    let all: Vec<Spell> = all.into_iter().filter(|s| exact || s.symbols.iter().all(|p| symbols.iter().any(|k| k.id == p.id))).collect();
    assert!(!all.is_empty(), "no such spell");
    let cases: Vec<Case> = traps.iter().flat_map(|&trap| scales.iter().map(move |&scale| Case { scale, trap })).collect();
    let label = |c: &Case| if c.trap == 0 { format!("x{}", c.scale) } else { format!("x{}, {}", c.scale, TRAPS[c.trap].0) };
    let mut jobs: Vec<Job> = Vec::new();
    let mut never: Vec<Vec<&str>> = cases.iter().map(|_| Vec::new()).collect();
    for (case, c) in cases.iter().enumerate() {
        for (i, spell) in all.iter().enumerate() {
            for seed in from..from + copies {
                let drawn = if exact { let (ink, middle) = traced(spell); Some(Drawn { ink, middle, truth: spell.symbols.clone() }) }
                    else {
                        // Drawn again until the symbols are far enough apart
                        let mut rng = Rng((case as u64) << 40 | (i as u64) << 16 | seed);
                        (0..20).find_map(|_| draw(spell, symbols, c.scale, flaws, TRAPS[c.trap].1, &mut rng))
                    };
                if let Some(drawn) = drawn { jobs.push(Job { case, spell: i, drawn }); } else if !never[case].contains(&spell.id.as_str()) { never[case].push(&spell.id); }
            }
        }
    }
    if has("--print") { println!("{}", jobs[0].drawn.ink.text()); }
    let start = Instant::now();
    let run = |reader: usize, job: usize, seals: Vec<SealRead>, micros: f64| {
        let j = &jobs[job];
        let (found, wrong) = compare(&all[j.spell], &j.drawn, cases[j.case].scale, &seals);
        Run { reader, job, found, wrong, astray: astray(&all[j.spell], &j.drawn, cases[j.case].scale, &seals, symbols), micros, seals }
    };
    let which: String = option(args, "--readers", String::new());
    let readers: Vec<Skills> = READERS.into_iter().enumerate().filter(|(i, _)| which.is_empty() || which.split(',').any(|w| w == i.to_string())).map(|r| r.1).collect();
    let names: Vec<&str> = std::iter::once("mod").chain(readers.iter().map(|r| r.name)).collect();
    let mut results: Vec<Run> = Vec::new();
    if !has("--no-mod") {
        match read_by_mod(&jobs.iter().map(|j| &j.drawn.ink).collect::<Vec<_>>(), threads, 3.0) {
            Ok(reads) => {
                if has("--print") { for (j, (seals, _)) in reads.iter().enumerate() { println!("{}, mod: {seals:.0?}", all[jobs[j].spell].id); } }
                results.extend(reads.into_iter().enumerate().map(|(j, (seals, micros))| run(0, j, seals, micros)))
            }
            Err(e) => println!("No reference: {e}"),
        }
    }
    let inks: Vec<Mutex<Ink>> = jobs.iter().map(|j| Mutex::new(j.drawn.ink.copy())).collect();
    let titles: Vec<String> = jobs.iter().map(|j| format!("{} {}", all[j.spell].id, label(&cases[j.case]))).collect();
    let (next, more) = (AtomicUsize::new(0), Mutex::new(Vec::new()));
    std::thread::scope(|scope| for _ in 0..threads {
        scope.spawn(|| loop {
            let j = next.fetch_add(1, Ordering::Relaxed);
            let Some(ink) = inks.get(j) else { break };
            let ink = ink.lock().unwrap();
            for (a, skills) in readers.iter().enumerate() {
                let at = Instant::now();
                let seals = read(&ink, symbols, *skills);
                let micros = at.elapsed().as_secs_f64() * 1e6;
                if has("--print") { println!("{}, {}: {seals:.3?}", titles[j], skills.name); }
                if has("--slow") && micros > 3e6 { println!("{}, {}: {:.1} s", titles[j], skills.name, micros / 1e6); }
                more.lock().unwrap().push((a + 1, j, seals, micros));
            }
        });
    });
    results.extend(more.into_inner().unwrap().into_iter().map(|(a, j, seals, micros)| run(a, j, seals, micros)));
    results.sort_by_key(|r| (r.reader, r.job));
    let perfect = |r: &Run| r.found == jobs[r.job].drawn.truth.len() && r.wrong == 0;
    println!("{} drawings of {} spells, shake {}, stretch {}, stray {}, {:.1} s", jobs.len(), all.len(), flaws.shake, flaws.stretch, flaws.stray, start.elapsed().as_secs_f64());
    if !others.is_empty() { println!("Left out, they use a drawing that is not in the reference: {}", others.join(", ")); }
    for (c, n) in cases.iter().zip(&never).filter(|c| !c.1.is_empty()) { println!("Left out, {}, the trap does not fit or symbols always come out too close: {}", label(c), n.join(", ")); }
    println!("\n| Reader | Drawings | Seals read perfectly | Symbols found | Wrong symbols per seal | Signs pointing the wrong way | Time |\n| :--- | ---: | ---: | ---: | ---: | ---: | ---: |");
    for (k, c) in cases.iter().enumerate() {
        for (a, name) in names.iter().enumerate() {
            let r: Vec<&Run> = results.iter().filter(|r| r.reader == a && jobs[r.job].case == k).collect();
            if r.is_empty() { continue; }
            let n = r.len() as f64;
            let total: usize = r.iter().map(|r| jobs[r.job].drawn.truth.len()).sum();
            let found = if total == 0 { "-".into() } else { format!("{:.1}%", 100.0 * r.iter().map(|r| r.found).sum::<usize>() as f64 / total as f64) };
            println!("| {name} | {} {} | {:.0}% | {found} | {:.2} | {} | {:.0} ms |", r.len(), label(c), 100.0 * r.iter().filter(|r| perfect(r)).count() as f64 / n,
                r.iter().map(|r| r.wrong).sum::<usize>() as f64 / n, r.iter().map(|r| r.astray).sum::<usize>(), r.iter().map(|r| r.micros).sum::<f64>() / n / 1000.0);
        }
    }
    let top: usize = option(args, "--top", 0);
    if top > 0 {
        let mut order: Vec<usize> = (0..all.len()).collect();
        order.sort_by_key(|&i| std::cmp::Reverse(all[i].symbols.len()));
        println!("\nSymbols found, by {}\n\n| Spell with the most symbols | Symbols | Rings | {} |\n| :--- | ---: | ---: | {} |", names.join(" / "), cases.iter().map(label).collect::<Vec<_>>().join(" | "), cases.iter().map(|_| "---:").collect::<Vec<_>>().join(" | "));
        for &i in order.iter().take(top) {
            let cells: Vec<String> = (0..cases.len()).map(|k| (0..names.len()).map(|a| {
                let r: Vec<_> = results.iter().filter(|r| r.reader == a && jobs[r.job].case == k && jobs[r.job].spell == i).collect();
                let total: usize = r.iter().map(|r| jobs[r.job].drawn.truth.len()).sum();
                if total == 0 { "-".into() } else { format!("{:.0}%", 100.0 * r.iter().map(|r| r.found).sum::<usize>() as f64 / total as f64) }
            }).collect::<Vec<_>>().join(" / ")).collect();
            println!("| {} | {} | {} | {} |", all[i].id, all[i].symbols.len(), all[i].rings.len(), cells.join(" | "));
        }
    }
    println!();
    for (a, name) in names.iter().enumerate() {
        for (k, c) in cases.iter().enumerate() {
            let mut bad: Vec<&str> = results.iter().filter(|r| r.reader == a && jobs[r.job].case == k && !perfect(r)).map(|r| all[jobs[r.job].spell].id.as_str()).collect();
            bad.dedup();
            println!("Not always perfect, {name}, {}: {}", label(c), if bad.is_empty() { "none".into() } else { bad.join(", ") });
        }
    }
    if has("--scores") {
        for (a, name) in names.iter().enumerate().skip(1) {
            for (k, c) in cases.iter().enumerate() {
                let (mut right, mut wrong) = (Vec::new(), Vec::new());
                for r in results.iter().filter(|r| r.reader == a && jobs[r.job].case == k) {
                    let j = &jobs[r.job];
                    for s in &r.seals { for x in &s.symbols { if j.drawn.truth.iter().any(|t| fits(&all[j.spell], &j.drawn.truth, c.scale, j.drawn.middle, t, s, x)) { right.push(x.good) } else { wrong.push(x.good) } } }
                }
                let tenths = |v: &mut Vec<f64>| { v.sort_by(f64::total_cmp); if v.is_empty() { "none".into() } else { [1, 5, 10, 25, 50, 75, 90].map(|q| format!("{:.2}", v[(v.len() - 1) * q / 100])).join(" ") } };
                println!("Scores at 1, 5, 10, 25, 50, 75, 90%, {name}, {}: right {} / wrong {}", label(c), tenths(&mut right), tenths(&mut wrong));
            }
        }
    }
    let file: String = option(args, "--sheet", String::new());
    if !file.is_empty() {
        let last = names.len() - 1;
        // The last reader is the one worked on
        let cards: Vec<Card> = results.iter().filter(|r| !perfect(r) && r.reader == last).map(|r| {
            let (j, c) = (&jobs[r.job], &cases[jobs[r.job].case]);
            let clean = Flaws { shake: 0.0, stretch: 1.0, stray: 0.0 };
            let perfect = draw(&all[j.spell], symbols, c.scale, clean, Trap::None, &mut Rng(0));
            let mut card = Card::new(&format!("{}, {}", names[r.reader], label(c)), &all[j.spell].id, &format!("{} of {} symbols, {} wrong", r.found, j.drawn.truth.len(), r.wrong), &j.drawn.ink, perfect.as_ref().map(|p| &p.ink));
            picture(&mut card, &j.drawn, &all[j.spell], c.scale, &r.seals, symbols);
            card
        }).collect();
        sheet::write(&file, "Seals not read perfectly", &cards);
    }
}
