//! Exact strokes of the symbols, for SymbolStrokes. One line per symbol, its id then its strokes, on a page 100 units wide with y down:
//!   line x1 y1 x2 y2           arc cx cy radius start sweep (degrees, clockwise)
//!   circle cx cy radius        disc cx cy radius (filled)
//!   dot x y                    path n x1 y1 ... xn yn

use crate::common::{round_to, short, Out, DATA};
use serde_json::Value;

fn list(v: &Value) -> Vec<f64> {
    v.as_array().unwrap().iter().map(|v| v.as_f64().unwrap()).collect()
}

fn describe(stroke: &Value) -> (&str, Vec<f64>) {
    let radius = || stroke["radius"].as_f64().unwrap();
    match stroke["type"].as_str().unwrap() {
        "line" => ("line", [list(&stroke["a"]), list(&stroke["b"])].concat()),
        "arc" => {
            let (c, a, middle) = (list(&stroke["center"]), list(&stroke["a"]), list(&stroke["middle"]));
            let angle = |p: &[f64]| (p[1] - c[1]).atan2(p[0] - c[0]).to_degrees();
            let start = angle(&a);
            let way = if (angle(&middle) - start).rem_euclid(360.0) < 180.0 { 1.0 } else { -1.0 };
            ("arc", vec![c[0], c[1], radius(), start, stroke["sweep"].as_f64().unwrap() * way])
        }
        "spiral" => {
            let points = stroke["points"].as_array().unwrap();
            ("path", std::iter::once(points.len() as f64).chain(points.iter().flat_map(list)).collect())
        }
        kind @ ("circle" | "disc") => (kind, [list(&stroke["center"]), vec![radius()]].concat()),
        _ => ("dot", list(&stroke["center"])),
    }
}

pub fn bake(out: &mut Out) {
    let symbols: Value = serde_json::from_str(&out.read("reference/symboles/strokes.json")).unwrap();
    let mut text = String::new();
    for (id, symbol) in symbols.as_object().unwrap() {
        text += id;
        for stroke in symbol["strokes"].as_array().unwrap() {
            let (kind, values) = describe(stroke);
            text += &format!(" {kind}");
            values.iter().for_each(|v| text += &format!(" {}", short(round_to(*v, 2))));
        }
        text += "\n";
    }
    out.text(&format!("{DATA}/witch_atelier/symbols/strokes.txt"), &text);
}
