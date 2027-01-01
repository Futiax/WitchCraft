//! World type of the Zozah Peninsula (witch_atelier:witch_hat), from the noise settings and density functions of the vanilla Overworld.

use crate::common::{Out, DATA};
use crate::minecraft::Minecraft;
use serde_json::{json, Value};

const CHANNELS: [&str; 5] = ["continents", "erosion", "ridges", "temperature", "vegetation"];
const DERIVED: [&str; 9] = ["ridges_folded", "offset", "factor", "jaggedness", "depth", "sloped_cheese", "final_density", "preliminary_surface_level", "chunk_surface_level"];

/// Ours instead of those of the Overworld.
fn redirect(value: &mut Value) {
    match value {
        Value::String(text) => {
            if let Some(name) = text.strip_prefix("minecraft:overworld/").filter(|name| CHANNELS.contains(name) || DERIVED.contains(name)) {
                *text = format!("witch_atelier:zozah/{name}");
            }
        }
        Value::Array(list) => list.iter_mut().for_each(redirect),
        Value::Object(map) => map.values_mut().for_each(redirect),
        _ => {}
    }
}

pub fn bake(out: &mut Out) {
    let mut minecraft = Minecraft::open(out);
    let mut vanilla = |name: &str| minecraft.json(&format!("data/minecraft/worldgen/{name}.json")).unwrap_or_else(|| panic!("{name} is not in Minecraft any more"));
    let ours = format!("{DATA}/witch_atelier/worldgen");

    // Climate and terrain, shaped by ZozahFieldFunction
    for channel in CHANNELS {
        out.json(&format!("{ours}/density_function/zozah/{channel}.json"), &json!({"type": "minecraft:cache",
            "input": {"type": "witch_atelier:zozah_field", "channel": channel, "base": format!("minecraft:overworld/{channel}")}}));
    }
    // What the Overworld makes of them
    for name in DERIVED {
        let mut function = vanilla(&format!("density_function/overworld/{name}"));
        redirect(&mut function);
        out.json(&format!("{ours}/density_function/zozah/{name}.json"), &function);
    }
    let mut settings = vanilla("noise_settings/overworld");
    redirect(&mut settings);
    out.json(&format!("{ours}/noise_settings/zozah.json"), &settings);

    // The Nether and the End stay vanilla
    let mut preset = vanilla("world_preset/normal");
    preset["dimensions"]["minecraft:overworld"]["generator"]["settings"] = json!("witch_atelier:zozah");
    out.json(&format!("{ours}/world_preset/witch_hat.json"), &preset);
    // For it to show when creating a world
    out.json(&format!("{DATA}/minecraft/tags/worldgen/world_preset/normal.json"), &json!({"replace": false, "values": ["witch_atelier:witch_hat"]}));
}
