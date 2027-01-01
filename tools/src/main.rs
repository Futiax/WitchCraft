//! Writes the files of the mod that nobody draws or types by hand: textures, models, data and game tests.
//!
//! Each job says what it makes. A file is only written when what it holds changes, so running a job again leaves git alone.

mod attire;
mod carn;
mod common;
mod dust;
mod flask;
mod goggles;
mod matter;
mod minecraft;
mod random;
mod strokes;
mod symbols;
mod tests;
mod zozah;

use common::Out;
use std::path::PathBuf;
use std::process::ExitCode;

type Job = fn(&mut Out);

const JOBS: [(&str, &str, Job); 10] = [
    ("strokes", "exact strokes of the symbols, from reference/symboles/strokes.json", strokes::bake),
    ("symbols", "pixel art of the symbols, from the original drawings and reference/symboles/pixels_x*.txt", symbols::bake),
    ("matter", "how each block carries heat and lightning (needs Minecraft)", matter::bake),
    ("zozah", "world type of the Zozah Peninsula (needs Minecraft)", zozah::bake),
    ("attire", "clothes of the mages, on the shapes of MageAttireModel.java", attire::bake),
    ("carn", "furniture of Carn and of its workshops", carn::bake),
    ("dust", "soft clouds of ground matter", dust::bake),
    ("flask", "evaporation flask", flask::bake),
    ("goggles", "observer goggles", goggles::bake),
    ("tests", "game tests and stands of the test map", tests::bake),
];

fn usage() -> ExitCode {
    eprintln!("Usage: cargo run --release -- <all | job...> [--check] [--jar <minecraft.jar>]\n");
    eprintln!("  --check  writes nothing, and fails if a file is not what its job makes");
    eprintln!("  --jar    Minecraft to read, instead of the one that Gradle leaves in build/moddev\n\nJobs:");
    for (name, what, _) in JOBS {
        eprintln!("  {name:<8} {what}");
    }
    ExitCode::from(2)
}

fn main() -> ExitCode {
    let root = PathBuf::from(env!("CARGO_MANIFEST_DIR")).parent().expect("tools/ is in the repository").to_path_buf();
    let mut out = Out::new(root);
    let mut wanted = Vec::new();
    let mut args = std::env::args().skip(1);
    while let Some(arg) = args.next() {
        match arg.as_str() {
            "--check" => out.dry = true,
            "--jar" => match args.next() {
                Some(path) => out.jar = Some(path.into()),
                None => return usage(),
            },
            "all" => wanted.extend(JOBS),
            name => match JOBS.iter().find(|job| job.0 == name) {
                Some(job) => wanted.push(*job),
                None => return usage(),
            },
        }
    }
    if wanted.is_empty() {
        return usage();
    }
    for (name, _, job) in wanted {
        let (made, changed) = (out.made, out.changed.len());
        job(&mut out);
        println!("{name}: {} files, {} {}", out.made - made, out.changed.len() - changed, if out.dry { "out of date" } else { "written" });
        for path in &out.changed[changed..] {
            println!("  {path}");
        }
    }
    if out.dry && !out.changed.is_empty() {
        ExitCode::FAILURE
    } else {
        ExitCode::SUCCESS
    }
}
