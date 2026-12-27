//! Compares ways to recognize the symbols of the mod on the same imperfect drawings. See README.md.
mod draw;
mod geom;
mod reader;
mod ratios;
mod reference;
mod seals;
mod sheet;
mod symbols;
mod trace;

use draw::{Flaws, Ink};
use geom::Rng;
use ratios::{Ratios, Start, LIKELY};
use std::collections::HashMap;
use std::sync::atomic::{AtomicUsize, Ordering};
use std::sync::Mutex;
use std::time::Instant;
use symbols::Symbol;

/// `place` is the symbol and where it lies on the drawing, for algorithms that know it.
pub struct Answer { pub symbol: Option<String>, pub score: f64, pub place: Option<(usize, geom::Pose)> }
impl Answer { pub fn none() -> Answer { Answer { symbol: None, score: 0.0, place: None } } }

/// Add an algorithm by implementing this and listing it in `algorithms`.
pub trait Recognizer: Sync {
    fn name(&self) -> &'static str;
    /// `skip` is a symbol it must act as if it did not know. `angle` is the true one: only for algorithms that say they are told.
    fn recognize(&self, ink: &Ink, symbols: &[Symbol], skip: &str, angle: f64) -> Answer;
}

pub const ROOT: &str = concat!(env!("CARGO_MANIFEST_DIR"), "/..");

fn algorithms() -> Vec<Box<dyn Recognizer>> {
    vec![
        Box::new(Ratios::new(Start::Strokes)),
        Box::new(Ratios::new(Start::Blind)),
        Box::new(Ratios::new(Start::Turns)),
        Box::new(Ratios::new(Start::Both)),
        Box::new(Ratios { direction: true, ..Ratios::new(Start::Turns) }),
        Box::new(Ratios { direction: true, likely: LIKELY, ..Ratios::new(Start::Turns) }),
    ]
}

#[derive(Clone, Copy, PartialEq)]
enum Test { Known, Unknown, Scribble }

struct Job { test: Test, symbol: usize, size: usize, seed: u64 }
struct Run { algorithm: usize, job: usize, right: bool, answer: String, score: f64, reads: usize, micros: f64, place: Option<(usize, geom::Pose)> }

pub fn option<T: std::str::FromStr>(args: &[String], name: &str, default: T) -> T {
    args.iter().position(|a| a == name).and_then(|i| args.get(i + 1)).map_or(default, |v| v.parse().unwrap_or_else(|_| panic!("bad value for {name}: {v}")))
}

fn main() {
    let args: Vec<String> = std::env::args().skip(1).collect();
    let symbols = symbols::load(&format!("{ROOT}/reference/symboles/strokes.json"));
    match args.first().map(String::as_str) {
        Some("show") => show(&args, &symbols),
        Some("seals") => seals::bench(&args, &symbols),
        None | Some("bench") => bench(&args, &symbols),
        Some(other) => { eprintln!("unknown command {other}: use bench, seals or show"); std::process::exit(2); }
    }
    reference::clean();
}

pub fn flaws(args: &[String]) -> Flaws { Flaws { shake: option(args, "--shake", 1.0), stretch: option(args, "--stretch", 1.0), stray: option(args, "--stray", 0.0) } }

fn angle(args: &[String]) -> Option<f64> { args.iter().any(|a| a == "--angle").then(|| option(args, "--angle", 0.0f64).to_radians()) }

/// One drawing, the strokes found in it, and what each algorithm says.
fn show(args: &[String], symbols: &[Symbol]) {
    let id = args.get(1).expect("which symbol?");
    let s = symbols.iter().find(|s| &s.id == id).unwrap_or_else(|| panic!("no symbol {id}"));
    let (ink, a) = draw::symbol(s, option(args, "--size", 32.0), flaws(args), angle(args), &mut Rng(option(args, "--seed", 1)));
    println!("{}", ink.text());
    let mut taken: std::collections::HashSet<(i32, i32)> = Default::default();
    for y in 0..ink.h {
        for x in 0..ink.w {
            if taken.contains(&(x, y)) || !ink.get(x, y) { continue; }
            let p = trace::piece(&ink, (x, y));
            taken.extend(&p);
            println!("piece of {} pixels", p.len());
            for m in trace::marks(&p) { println!("  {:?} ({:.0}, {:.0}) to ({:.0}, {:.0}), length {:.1}", m.shape, m.a().0, m.a().1, m.b().0, m.b().1, m.len()); }
        }
    }
    let one = [(ink, String::new(), a)];
    match reference::run(&one, 1, 0.0) {
        Ok(answers) => for (name, (r, _)) in reference::NAMES.iter().zip(answers.into_iter().flatten()) { println!("{name:<30} {:<24} score {:5.1}", r.symbol.unwrap_or_else(|| "nothing".into()), r.score); },
        Err(e) => println!("No reference: {e}"),
    }
    let ink = &one[0].0;
    for algorithm in algorithms() {
        ink.take_reads();
        let r = algorithm.recognize(ink, symbols, "", a);
        println!("{:<30} {:<24} score {:5.1}, {} pixels read", algorithm.name(), r.symbol.unwrap_or_else(|| "nothing".into()), r.score, ink.take_reads());
    }
    let mut seen = Vec::new();
    for f in Ratios::new(Start::Both).rank(ink, symbols, "") {
        if !seen.contains(&f.symbol) { seen.push(f.symbol); println!("  ratios: {} {:.3}", symbols[f.symbol].id, f.bad); }
    }
}

/// The drawing of a job, the symbol to act as if unknown, and the true angle. Always the same for the same job.
fn drawing(job: &Job, symbols: &[Symbol], flaws: Flaws, angle: Option<f64>) -> (Ink, String, f64) {
    let s = &symbols[job.symbol];
    let mut rng = Rng((job.size as u64) << 32 | (job.symbol as u64) << 16 | job.seed);
    let (ink, a) = if job.test == Test::Scribble { (draw::scribble(job.size as f64, &mut rng), 0.0) } else { draw::symbol(s, job.size as f64, flaws, angle, &mut rng) };
    (ink, if job.test == Test::Unknown { s.answer.clone() } else { String::new() }, a)
}

fn bench(args: &[String], symbols: &[Symbol]) {
    let sizes: Vec<usize> = option(args, "--sizes", "12,16,24,32,48".to_string()).split(',').map(|s| s.parse().expect("bad size")).collect();
    let (copies, from): (u64, u64) = (option(args, "--copies", 4), option(args, "--seed", 0));
    let threads: usize = option(args, "--threads", 6);
    let (flaws, angle) = (flaws(args), angle(args));
    let only: String = option(args, "--only", String::new());
    let algorithms: Vec<_> = algorithms().into_iter().filter(|a| a.name().contains(&only)).collect();
    let mut jobs = Vec::new();
    for &size in &sizes {
        for symbol in 0..symbols.len() {
            for seed in 0..copies { jobs.push(Job { test: Test::Known, symbol, size, seed: from + seed }); }
            jobs.push(Job { test: Test::Unknown, symbol, size, seed: from + 1000 });
            jobs.push(Job { test: Test::Scribble, symbol, size, seed: from + 2000 });
        }
    }
    let is_right = |job: &Job, answer: &Answer| job.test == Test::Known && answer.symbol.as_ref() == Some(&symbols[job.symbol].answer);
    let start = Instant::now();
    let mut names: Vec<&str> = Vec::new();
    let mut first = Vec::new();
    // Before the others rather than with them: they would slow each other down
    let drawings: Vec<_> = jobs.iter().map(|j| drawing(j, symbols, flaws, angle)).collect();
    match reference::run(&drawings, threads, 4.0) {
        Ok(answers) => {
            names.extend(reference::NAMES);
            for (job, pair) in answers.into_iter().enumerate() {
                let ink = &drawings[job].0;
                for (algorithm, (r, micros)) in pair.into_iter().enumerate() {
                    first.push(Run { algorithm, job, right: is_right(&jobs[job], &r), answer: r.symbol.unwrap_or_default(), score: r.score, reads: (ink.w * ink.h) as usize, micros, place: None });
                }
            }
        }
        Err(e) => println!("No reference: {e}\n"),
    }
    drop(drawings);
    let shift = names.len();
    names.extend(algorithms.iter().map(|a| a.name()));
    let (next, runs) = (AtomicUsize::new(0), Mutex::new(first));
    std::thread::scope(|scope| {
        for _ in 0..threads {
            scope.spawn(|| loop {
                let j = next.fetch_add(1, Ordering::Relaxed);
                let Some(job) = jobs.get(j) else { break };
                let (ink, skip, a) = drawing(job, symbols, flaws, angle);
                for (i, algorithm) in algorithms.iter().enumerate() {
                    ink.take_reads();
                    let at = Instant::now();
                    let r = algorithm.recognize(&ink, symbols, &skip, a);
                    let micros = at.elapsed().as_secs_f64() * 1e6;
                    runs.lock().unwrap().push(Run { algorithm: shift + i, job: j, right: is_right(job, &r), answer: r.symbol.unwrap_or_default(), score: r.score, reads: ink.take_reads(), micros, place: r.place });
                }
            });
        }
    });
    let mut runs = runs.into_inner().unwrap();
    runs.sort_by_key(|r| (r.algorithm, r.job));
    println!("{} drawings, {} copies of each symbol per size, shake {}, stretch {}, stray {}, angle {}, {:.1} s\n", jobs.len(), copies, flaws.shake, flaws.stretch, flaws.stray,
        angle.map_or("random".into(), |a| format!("{:.0}°", a.to_degrees())), start.elapsed().as_secs_f64());
    println!("Between brackets: compared with \"{}\", at the same size.\n", if shift > 0 { names[0] } else { "nothing" });
    println!("| Algorithm | Size | Right first | Right accepted | Threshold | Pixels read | Time |\n| :--- | ---: | ---: | ---: | ---: | ---: | ---: |");
    let mut wrong: HashMap<(usize, &str, &str), usize> = HashMap::new();
    let mut base: HashMap<usize, [f64; 3]> = HashMap::new();
    for (i, name) in names.iter().enumerate() {
        for &size in &sizes {
            let of = |test: fn(Test) -> bool| runs.iter().filter(|r| r.algorithm == i && jobs[r.job].size == size && test(jobs[r.job].test)).collect::<Vec<_>>();
            let known = of(|t| t == Test::Known);
            // The mod cannot be told to forget a symbol, so only scribbles are unknown to it
            let mut others: Vec<f64> = of(if i < shift { |t| t == Test::Scribble } else { |t| t != Test::Known }).iter().map(|r| r.score).collect();
            others.sort_by(|a, b| b.total_cmp(a));
            // The score that lets one in twenty of the unknown drawings through
            let limit = others[others.len() / 20];
            let share = |f: &dyn Fn(&&Run) -> bool| 100.0 * known.iter().filter(|r| f(r)).count() as f64 / known.len() as f64;
            let mean = |f: fn(&Run) -> f64| known.iter().map(|r| f(r)).sum::<f64>() / known.len() as f64;
            let now = [share(&|r| r.right), share(&|r| r.right && r.score > limit), mean(|r| r.micros) / 1000.0];
            if i == 0 && shift > 0 { base.insert(size, now); }
            let than = |k: usize| match base.get(&size) {
                Some(_) if i == 0 => " (reference)".to_string(),
                Some(b) if k == 2 => format!(" (x{:.1})", now[2] / b[2]),
                Some(b) => format!(" ({:+.1})", now[k] - b[k]),
                None => String::new(),
            };
            println!("| {name} | {size} px | {:.1}%{} | {:.1}%{} | {limit:.0} | {:.0} | {:.2} ms{} |", now[0], than(0), now[1], than(1), mean(|r| r.reads as f64), now[2], than(2));
        }
    }
    let file: String = option(args, "--sheet", String::new());
    if !file.is_empty() {
        let cards: Vec<sheet::Card> = runs.iter().filter(|r| jobs[r.job].test == Test::Known && !r.right).map(|r| {
            let (job, a) = (&jobs[r.job], if r.answer.is_empty() { "nothing" } else { &r.answer });
            let (ink, _, turned) = drawing(job, symbols, flaws, angle);
            let clean = Flaws { shake: 0.0, stretch: 1.0, stray: 0.0 };
            let perfect = draw::symbol(&symbols[job.symbol], job.size as f64, clean, Some(turned), &mut Rng(0)).0;
            let mut card = sheet::Card::new(names[r.algorithm], &format!("{} read as {a}", symbols[job.symbol].id), &format!("{} px, score {:.0}", job.size, r.score), &ink, Some(&perfect));
            match (&r.place, symbols.iter().find(|s| s.answer == r.answer)) {
                (Some((i, pose)), _) => card.guess(&symbols[*i], &geom::Pose { shift: pose.shift + geom::P(0.5, 0.5), ..*pose }, "wrong"),
                // The mod does not say where: shown as if at the true angle
                (None, Some(s)) => card.drawn(&draw::symbol(s, job.size as f64, clean, Some(turned), &mut Rng(0)).0, "wrong"),
                _ => {}
            }
            card
        }).collect();
        sheet::write(&file, "Symbols read wrong", &cards);
    }
    for r in runs.iter().filter(|r| jobs[r.job].test == Test::Known && !r.right) { *wrong.entry((r.algorithm, symbols[jobs[r.job].symbol].id.as_str(), r.answer.as_str())).or_default() += 1; }
    println!();
    for (i, name) in names.iter().enumerate() {
        let mut list: Vec<_> = wrong.iter().filter(|w| w.0 .0 == i).collect();
        list.sort_by(|a, b| b.1.cmp(a.1).then(a.0.cmp(b.0)));
        println!("Most frequent mistakes, {name}: {}", list.iter().take(8).map(|((_, a, b), n)| format!("{a} read as {} ({n})", if b.is_empty() { "nothing" } else { b })).collect::<Vec<_>>().join(", "));
    }
}
