//! What is read in Minecraft itself.

use crate::common::Out;
use serde_json::Value;
use std::fs::File;
use std::io::Read;
use zip::ZipArchive;

pub struct Minecraft(ZipArchive<File>);

impl Minecraft {
    /// The one given by --jar, or the one that Gradle patched for the version of gradle.properties.
    pub fn open(out: &Out) -> Self {
        let path = out.jar.clone().unwrap_or_else(|| {
            let properties = out.read("gradle.properties");
            let version = properties.lines().find_map(|line| line.strip_prefix("neo_version=")).expect("neo_version in gradle.properties").trim();
            out.root.join(format!("build/moddev/artifacts/minecraft-patched-{version}.jar"))
        });
        let file = File::open(&path).unwrap_or_else(|e| {
            eprintln!("{}: {e}\nRun ./gradlew build first, or give Minecraft with --jar.", path.display());
            std::process::exit(1)
        });
        Minecraft(ZipArchive::new(file).expect("a jar"))
    }

    pub fn json(&mut self, name: &str) -> Option<Value> {
        let mut text = String::new();
        self.0.by_name(name).ok()?.read_to_string(&mut text).unwrap();
        Some(serde_json::from_str(&text).unwrap_or_else(|e| panic!("{name}: {e}")))
    }

    /// All its blocks, sorted.
    pub fn blocks(&self) -> Vec<String> {
        let mut blocks: Vec<String> = self.0.file_names()
            .filter_map(|name| name.strip_prefix("assets/minecraft/blockstates/")?.strip_suffix(".json").map(String::from)).collect();
        blocks.sort();
        blocks
    }
}
