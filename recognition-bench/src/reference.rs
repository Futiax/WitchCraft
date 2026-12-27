//! The recognition of the mod itself: its compiled Java code, run on the drawings of the bench.
use crate::draw::Ink;
use crate::{Answer, ROOT};
use std::io::Write;
use std::process::{Command, Stdio};

/// The first one is what the others are compared with.
pub const NAMES: [&str; 1] = ["mod"];

/// Compiles the Java side of the bench if needed, then runs one of its classes on `input`.
pub fn java(class: &str, args: &[String], input: &str) -> Result<String, String> {
    let classes = format!("{ROOT}/build/classes/java/main");
    if !std::path::Path::new(&format!("{classes}/com/witchatelier/core/magic/reading/SymbolReader.class")).exists() {
        return Err("the mod is not compiled: run ./gradlew compileJava first".into());
    }
    let (sources, out) = (format!("{ROOT}/recognition-bench/java/com/witchatelier/core/magic"), format!("{ROOT}/recognition-bench/target/java"));
    let files = [format!("{sources}/ModReference.java"), format!("{sources}/spell/SealBench.java")];
    // In a folder of its own, then renamed: two benches may run at the same time
    static ONCE: std::sync::OnceLock<Result<String, String>> = std::sync::OnceLock::new();
    let compiled = ONCE.get_or_init(|| {
        let own = format!("{out}/{}", std::process::id());
        let done = Command::new("javac").args(["-nowarn", "-proc:none", "-cp", &classes, "-d", &own]).args(&files).output().map_err(|e| format!("cannot start javac: {e}"))?;
        if done.status.success() { Ok(own) } else { Err(String::from_utf8_lossy(&done.stderr).into_owned()) }
    }).clone()?;
    let mut java = Command::new("java")
        // No help from other threads, so that times can be compared
        .args(["-Djava.util.concurrent.ForkJoinPool.common.parallelism=0", "-cp", &format!("{compiled}:{classes}:{ROOT}/src/main/resources"), class]).args(args)
        .stdin(Stdio::piped()).stdout(Stdio::piped()).stderr(Stdio::piped()).spawn().map_err(|e| format!("cannot start java: {e}"))?;
    // Java reads everything before it answers. If it fails instead, its own message says why
    let _ = java.stdin.take().unwrap().write_all(input.as_bytes());
    let done = java.wait_with_output().map_err(|e| e.to_string())?;
    if done.status.success() { Ok(String::from_utf8_lossy(&done.stdout).into_owned()) } else { Err(String::from_utf8_lossy(&done.stderr).into_owned()) }
}

/// Removes what `java` compiled.
pub fn clean() { let _ = std::fs::remove_dir_all(format!("{ROOT}/recognition-bench/target/java/{}", std::process::id())); }

/// For each drawing, the answer and the microseconds of each of `NAMES`.
pub fn run(drawings: &[(Ink, String, f64)], threads: usize, warm_up: f64) -> Result<Vec<[(Answer, f64); 1]>, String> {
    let lines: Vec<String> = drawings.iter().map(|(ink, _, _)| format!("{} {}", ink.w, ink.flat())).collect();
    let text = java("com.witchatelier.core.magic.ModReference", &[threads.to_string(), warm_up.to_string()], &lines.join("\n"))?;
    let answers: Vec<_> = text.lines().map(|l| {
        let p: Vec<&str> = l.split(' ').collect();
        let answer = |i: usize| {
            let symbol = match p[i] { "-" => None, "repetition_sign" => Some("repetition".to_string()), id => Some(id.to_string()) };
            (Answer { symbol, score: p[i + 1].parse().unwrap(), place: None }, p[i + 2].parse().unwrap())
        };
        [answer(0)]
    }).collect();
    if answers.len() == drawings.len() { Ok(answers) } else { Err(format!("java answered {} drawings out of {}", answers.len(), drawings.len())) }
}
