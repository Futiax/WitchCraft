#!/usr/bin/env python3
"""Bakes the exact strokes of the symbols (reference/symboles/strokes.json) into the file read by SymbolStrokes.

Usage (from the repository root): python3 tools/bake_strokes.py

Output: one line per symbol, its id then its strokes, on a page 100 units wide with y down:
  line x1 y1 x2 y2           arc cx cy radius start sweep (degrees, clockwise)
  circle cx cy radius        disc cx cy radius (filled)
  dot x y                    path n x1 y1 ... xn yn
"""
import json
import math
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "reference/symboles/strokes.json"
OUT = ROOT / "src/main/resources/data/witch_atelier/symbols/strokes.txt"


def describe(stroke):
    kind = stroke["type"]
    if kind == "line":
        return [kind, *stroke["a"], *stroke["b"]]
    if kind == "arc":
        (cx, cy), a, middle = stroke["center"], stroke["a"], stroke["middle"]
        start = math.degrees(math.atan2(a[1] - cy, a[0] - cx))
        to_middle = (math.degrees(math.atan2(middle[1] - cy, middle[0] - cx)) - start) % 360
        return [kind, cx, cy, stroke["radius"], start, stroke["sweep"] * (1 if to_middle < 180 else -1)]
    if kind == "spiral":
        return ["path", len(stroke["points"]), *(v for p in stroke["points"] for v in p)]
    if kind in ("circle", "disc"):
        return [kind, *stroke["center"], stroke["radius"]]
    return ["dot", *stroke["center"]]


def main():
    symbols = json.loads(SOURCE.read_text())
    text = lambda v: v if isinstance(v, str) else f"{round(v, 2):g}"
    lines = [" ".join([sid, *(text(v) for stroke in symbol["strokes"] for v in describe(stroke))]) for sid, symbol in symbols.items()]
    OUT.write_text("\n".join(lines) + "\n")
    print(f"{len(lines)} symbols -> {OUT.relative_to(ROOT)}, {OUT.stat().st_size // 1024} kB")


if __name__ == "__main__":
    main()
