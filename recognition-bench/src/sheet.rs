//! A page with every drawing that was read wrong, next to what was read and to the perfect drawing.
use crate::draw::Ink;
use crate::geom::{Pose, P};
use crate::symbols::{Kind, Symbol};
use std::fmt::Write;

/// More would make the page too heavy to open.
const MOST: usize = 240;

/// One line of the page: perfect drawings of what was read, the drawing itself, and what it should have looked like.
pub struct Card { group: String, title: String, note: String, w: i32, h: i32, ink: String, body: String, perfect: String }

fn path(ink: &Ink, class: &str) -> String {
    let mut path = String::new();
    for y in 0..ink.h {
        let mut x = 0;
        while x < ink.w {
            let from = x;
            while ink.get(x, y) { x += 1; }
            if x > from { write!(path, "M{from} {y}h{}v1H{from}z", x - from).unwrap(); }
            x += 1;
        }
    }
    format!("<path class={class} d=\"{path}\"/>")
}

fn picture(w: i32, h: i32, body: &str) -> String { format!("<svg viewBox=\"0 0 {w} {h}\">{body}</svg>") }

impl Card {
    pub fn new(group: &str, title: &str, note: &str, ink: &Ink, perfect: Option<&Ink>) -> Card {
        Card { group: group.into(), title: title.into(), note: note.into(), w: ink.w, h: ink.h, ink: path(ink, "ink"), body: String::new(), perfect: perfect.map_or(String::new(), |p| picture(p.w, p.h, &path(p, "ink"))) }
    }

    /// Inks a perfect symbol where it was read.
    pub fn guess(&mut self, s: &Symbol, pose: &Pose, class: &str) {
        let shapes: Vec<_> = s.strokes.iter().map(|k| (k.kind, k.pts.iter().map(|p| pose.to_page(*p)).collect())).collect();
        self.ink(&shapes, class);
    }

    pub fn ring(&mut self, at: P, r: f64) {
        self.ink(&[(Kind::Circle, (0..=180).map(|i| at + P::polar(i as f64 / 180.0 * std::f64::consts::TAU).times(r)).collect())], "ink");
    }

    /// A guess that is already a drawing.
    pub fn drawn(&mut self, ink: &Ink, class: &str) { self.body.push_str(&path(ink, class)); }

    fn ink(&mut self, shapes: &[(Kind, Vec<P>)], class: &str) {
        let mut ink = Ink::new(self.w, self.h);
        ink.trace(shapes, 1.0, P::default());
        self.drawn(&ink, class);
    }

    pub fn label(&mut self, at: P, label: &str, class: &str) {
        let text = self.w.max(self.h) as f64 / 24.0;
        write!(self.body, "<text class={class} x={:.1} y={:.1} font-size={text:.1}>{label}</text>", at.0, at.1).unwrap();
    }

    /// Something that was not read.
    pub fn missed(&mut self, at: P, r: f64, label: &str) {
        write!(self.body, "<circle class=missed cx={:.1} cy={:.1} r={r:.1} />", at.0, at.1).unwrap();
        self.label(at - P(0.0, r + 1.0), label, "missed");
    }
}

pub fn write(file: &str, title: &str, cards: &[Card]) {
    let mut page = format!("<!DOCTYPE html><meta charset=utf-8><meta name=viewport content=\"width=device-width\"><title>{title}</title><style>
:root{{color-scheme:light dark;--ink:light-dark(#222,#ddd);--ok:light-dark(#16803c,#4ade80);--missed:light-dark(#c81e1e,#f87171);--wrong:light-dark(#b45309,#fbbf24)}}
body{{font:14px system-ui;margin:24px;background:light-dark(#fafafa,#161616);color:var(--ink)}}
table{{width:100%;max-width:1300px;table-layout:fixed;border-collapse:collapse}}th,td{{padding:8px 12px;border:1px solid light-dark(#ddd,#333);text-align:left}}
thead th{{position:sticky;top:0;background:light-dark(#fafafa,#161616)}}tbody th{{font-weight:400;border-bottom:0;padding-top:16px}}tbody{{break-inside:avoid}}svg{{display:block;width:100%;height:auto;max-height:420px}}
.ink{{fill:var(--ink);opacity:.75}}
circle{{fill:none;stroke-width:2;vector-effect:non-scaling-stroke}}path.ok{{fill:var(--ok)}}path.wrong{{fill:var(--wrong)}}text{{text-anchor:middle}}
circle.missed{{stroke:var(--missed);stroke-dasharray:5 4}}text.missed{{fill:var(--missed)}}text.wrong{{fill:var(--wrong)}}
</style><h1>{title}</h1><p>{} drawings{}. <span style=\"color:var(--ok)\">Green: read right.</span> <span style=\"color:var(--missed)\">Red dashes: missed.</span> <span style=\"color:var(--wrong)\">Orange: read, but not there.</span></p>",
        cards.len(), if cards.len() > MOST { format!(", the first {MOST} shown") } else { String::new() });
    let mut group = "";
    for c in cards.iter().take(MOST) {
        if c.group != group { write!(page, "{}<h2>{}</h2><table><thead><tr><th>What was read<th>Drawing<th>Perfect drawing</thead>", if group.is_empty() { "" } else { "</table>" }, c.group).unwrap(); group = &c.group; }
        write!(page, "<tbody><tr><th colspan=3><b>{}</b>: {}<tr><td>{}<td>{}<td>{}</tbody>", c.title, c.note, picture(c.w, c.h, &c.body), picture(c.w, c.h, &c.ink), c.perfect).unwrap();
    }
    page.push_str(if cards.is_empty() { "<p>Nothing was read wrong.</p>" } else { "</table>" });
    match std::fs::write(file, page) { Ok(()) => println!("Pictures of {} failures: {file}", cards.len()), Err(e) => println!("Cannot write {file}: {e}") }
}
