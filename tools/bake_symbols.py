#!/usr/bin/env python3
"""Bakes the original wiki drawings (reference/symboles/**/raw/*) into the masks used by SymbolShapes.

Usage (from the repository root): python3 tools/bake_symbols.py
Needs numpy and Pillow.

Output: one line per symbol, "id stroke x1 x2 x4":
  stroke      64x64 mask of 1px center lines, row by row in hex (leftmost pixel = highest bit);
  x1, x2, x4  pixel art versions, rows of 0/1 separated by "/": the same symbol with more and more detail.

The pixel art lives in reference/symboles/pixels_x1.txt, _x2.txt and _x4.txt and can be edited by hand. Symbols
missing from a file are drawn from the original and added to it, so delete an entry to have it drawn again.
"""
import re
from pathlib import Path

import numpy as np
from PIL import Image

STROKE = 64
WORK = 256
SCALES = (1, 2, 4)
# Side of the x1 version: simple symbols, the others, and those needing even more room
SIMPLE = 8
COMPLEX = 16
DENSE = {"dragon", "flower_light", "flower_water_dragon", "flower_water_rose", "scalewolf", "liongoat", "undulation",
         "wind_underfoot", "purification"}
HEADER = "# Pixel art of the symbols at x{scale} ('#' = ink), used by tools/bake_symbols.py. Edit freely.\n"
ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/data/witch_atelier/symbols/shapes.txt"
CATALOG = ROOT / "src/main/java/com/witchatelier/core/magic/SymbolCatalog.java"


def load(path):
    """Ink amount (0..1) of an original, whatever its colors, transparency or size."""
    image = Image.open(path).convert("RGBA")
    page = Image.new("RGBA", image.size, "white")
    page.alpha_composite(image)
    ink = 255.0 - np.asarray(page.convert("L"), float)
    border = np.concatenate([ink[0], ink[-1], ink[:, 0], ink[:, -1]])
    if np.median(border) > 128:  # white on black
        ink = 255.0 - ink
    ink = np.clip(ink / np.percentile(ink[ink > 40], 90), 0, 1)
    return Image.fromarray((ink * 255).astype(np.uint8))


def fit(image, size, margin=0):
    """Crops to the drawing, scales it (keeping proportions) to fill size and centers it."""
    ys, xs = np.nonzero(np.asarray(image) > 127)
    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    side = max(x1 - x0, y1 - y0) * size / (size - 2 * margin)
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    box = (cx - side / 2, cy - side / 2, cx + side / 2, cy + side / 2)
    pad = int(side) + 2  # so that the box never leaves the image
    padded = Image.new("L", (image.width + 2 * pad, image.height + 2 * pad), 0)
    padded.paste(image, (pad, pad))
    return np.asarray(padded.resize((size, size), Image.BICUBIC, tuple(v + pad for v in box))) > 127


RING = ((-1, 0), (-1, 1), (0, 1), (1, 1), (1, 0), (1, -1), (0, -1), (-1, -1))


def thin(mask):
    """Guo-Hall thinning (unlike Zhang-Suen, it keeps 2px wide diagonals)."""
    img = np.pad(mask, 1)
    while True:
        changed = False
        for step in (0, 1):
            n, ne, e, se, s, sw, w, nw = (np.roll(img, (-dy, -dx), (0, 1)) for dy, dx in RING)
            crossings = (~n & (ne | e)) * 1 + (~e & (se | s)) + (~s & (sw | w)) + (~w & (nw | n))
            pairs = np.minimum((nw | n) * 1 + (ne | e) + (se | s) + (sw | w), (n | ne) * 1 + (e | se) + (s | sw) + (w | nw))
            keep = ((s | sw | ~nw) & w) if step == 0 else ((n | ne | ~se) & e)
            kill = img & (crossings == 1) & (pairs >= 2) & (pairs <= 3) & ~keep
            if kill.any():
                img = img & ~kill
                changed = True
        if not changed:
            return img[1:-1, 1:-1]


def stroke(sid, ink):
    shape = fit(ink, WORK, 2)
    lines = thin(shape)
    ys, xs = np.nonzero(lines)
    # Every inked pixel must be about as close to a center line as the ink is wide
    iy, ix = np.nonzero(shape)
    gap = np.sqrt(((iy[:, None] - ys) ** 2 + (ix[:, None] - xs) ** 2).min(1)).max()
    width = len(iy) / len(ys)
    if gap > width + 4:
        print(f"warning: {sid}: part of the drawing is {gap:.0f}px away from the center lines (line width {width:.0f}px)")
    side = max(np.ptp(xs), np.ptp(ys)) + 1
    ox, oy = (xs.min() + xs.max() + 1 - side) / 2, (ys.min() + ys.max() + 1 - side) / 2
    mask = np.zeros((STROKE, STROKE), bool)
    mask[((ys + 0.5 - oy) * STROKE / side).astype(int), ((xs + 0.5 - ox) * STROKE / side).astype(int)] = True
    return mask


def trace(ink):
    """The drawing as polylines of (x, y) points: skeleton split at crossings, without thinning artifacts."""
    shape = fit(ink, WORK, 2)
    lines = thin(shape)
    pixels = {(int(x), int(y)) for y, x in np.argwhere(lines)}
    width = shape.sum() / len(pixels)

    def neighbors(p):
        x, y = p
        out = [q for q in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)) if q in pixels]
        for dx, dy in ((1, 1), (1, -1), (-1, 1), (-1, -1)):  # diagonals only where there is no way around
            if (x + dx, y + dy) in pixels and (x + dx, y) not in pixels and (x, y + dy) not in pixels:
                out.append((x + dx, y + dy))
        return out

    links = {p: neighbors(p) for p in pixels}
    nodes = {p for p in pixels if len(links[p]) != 2}
    paths, used, dots = [], set(), []
    for n in sorted(nodes):
        if not links[n]:
            dots.append(n)
        for q in links[n]:
            if (n, q) in used:
                continue
            path = [n, q]
            while path[-1] not in nodes:
                path.append(next(r for r in links[path[-1]] if r != path[-2]))
            used |= {(n, q), (path[-1], path[-2])}
            paths.append(path)
    seen = nodes | {p for path in paths for p in path}
    for p in sorted(pixels - seen):  # closed loops without any crossing
        if p in seen:
            continue
        path = [p, links[p][0]]
        while path[-1] != p:
            path.append(next(r for r in links[path[-1]] if r != path[-2]))
        seen |= set(path)
        center = np.mean(path, 0)
        far = max(range(len(path) - 1), key=lambda t: np.hypot(*(path[t] - center)))
        paths.append(path[far:-1] + path[:far + 1])

    # Crossings of thick lines come out as several nodes joined by short links: merge them
    group = {n: n for n in nodes}

    def find(n):
        while group[n] != n:
            n = group[n]
        return n

    kept = []
    for path in paths:
        a, b = path[0], path[-1]
        ends = [len(links[e]) == 1 for e in (a, b)]
        if a in nodes and len(path) <= width * 0.9 and a != b:
            if all(ends):
                dots.append(path[len(path) // 2])
            elif not any(ends):
                group[find(a)] = find(b)
            continue  # short stub: artifact
        kept.append(path)
    members = {}
    for n in nodes:
        members.setdefault(find(n), []).append(n)
    place = {n: np.mean(m, 0) for m in members.values() for n in m}
    result = []
    for path in kept:
        points = [np.array(q, float) for q in path]
        if path[0] in nodes:
            a, b = place[path[0]], place[path[-1]]
            crossing = [len(links[path[0]]) > 1, len(links[path[-1]]) > 1]
            inner = [q for q in points[1:-1] if not (crossing[0] and np.hypot(*(q - a)) < width * 0.7)
                     and not (crossing[1] and np.hypot(*(q - b)) < width * 0.7)]
            points = [a] + inner + [b]
        result.append(points)
    return result, [np.array(d, float) for d in dots]


def simplify(points, tolerance):
    """Douglas-Peucker."""
    a, b = points[0], points[-1]
    if len(points) < 3:
        return points
    line = np.array(points[1:-1])
    d, length = b - a, np.hypot(*(b - a))
    gaps = np.hypot(*(line - a).T) if length < 1 else np.abs(d[0] * (line[:, 1] - a[1]) - d[1] * (line[:, 0] - a[0])) / length
    t = int(gaps.argmax()) + 1
    if gaps[t - 1] <= tolerance:
        return [a, b]
    return simplify(points[:t + 1], tolerance)[:-1] + simplify(points[t:], tolerance)


def straighten(lines):
    """Makes almost horizontal or vertical lines exactly so, across the crossings they go through."""
    for axis in (0, 1):
        group = {}

        def find(k):
            while group.setdefault(k, k) != k:
                k = group[k]
            return k

        key = lambda q: (round(q[0], 3), round(q[1], 3))
        for line in lines:
            for a, b in zip(line, line[1:]):
                d = np.abs(b - a)
                if d[1 - axis] > 16 and d[axis] < 0.12 * d[1 - axis]:
                    group[find(key(a))] = find(key(b))
        members = {}
        for k in {key(q) for line in lines for q in line if key(q) in group}:
            members.setdefault(find(k), []).append(k)
        level = {k: np.mean([m[axis] for m in ks]) for ks in members.values() for k in ks}
        lines = [[np.array([level.get(key(q), q[axis]) if t == axis else q[t] for t in (0, 1)]) for q in line] for line in lines]
    return lines


def symmetries(ink):
    shape = fit(ink, WORK, 2)
    near = np.zeros_like(shape)
    for dy in range(-5, 6):
        for dx in range(-5, 6):
            near |= np.roll(shape, (dy, dx), (0, 1))
    same = lambda other: (near & other).sum() >= 0.985 * shape.sum()
    return same(shape[:, ::-1]), same(shape[::-1]), same(shape[::-1, ::-1])


def pixelate(ink, side):
    """1px version on a grid of odd side: straight lines stay straight and symmetric drawings symmetric."""
    paths, dots = trace(ink)
    everything = np.array([q for path in paths for q in path] + dots)
    low, high = everything.min(0), everything.max(0)
    cell = (high - low).max() / (side - 1)
    mirror_x, mirror_y, turn = symmetries(ink)
    half = side // 2
    if turn and not mirror_x:  # a line through the center must go exactly through it, or both halves would not meet
        middle = (low + high) / 2
        for i, path in enumerate(paths):
            t = min(range(len(path)), key=lambda t: np.hypot(*(path[t] - middle)))
            if 0 < t < len(path) - 1 and np.hypot(*(path[t] - middle)) < 8:
                paths[i:i + 1] = [path[:t] + [middle], [middle] + path[t + 1:]]
                break

    def snap(q):
        v = (q - (low + high) / 2) / cell
        for axis, mirrored in ((0, mirror_x), (1, mirror_y)):
            if mirrored and abs(v[axis]) < 0.8:
                v[axis] = 0
        return (np.sign(v) * np.floor(np.abs(v) + 0.5)).astype(int) + half

    mask = np.zeros((side, side), bool)
    for path in straighten([simplify(path, max(3.0, 0.5 * cell)) for path in paths]):
        corners = [snap(q) for q in path]
        for a, b in zip(corners, corners[1:]):
            steps = max(np.abs(b - a).max(), 1)
            for t in range(steps + 1):
                x, y = np.floor(a + (b - a) * t / steps + 0.5).astype(int)
                mask[y, x] = True
    for d in dots:
        x, y = snap(d)
        mask[y, x] = True
        if side > 24:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if 0 <= x + dx < side and 0 <= y + dy < side:
                    mask[y + dy, x + dx] = True
    if mirror_x:
        mask[:, half + 1:] = mask[:, :half][:, ::-1]
    if mirror_y:
        mask[half + 1:] = mask[:half][::-1]
    if turn and not mirror_x and not mirror_y:
        mask[half + 1:] = mask[:half][::-1, ::-1]
        mask[half] |= mask[half, ::-1]
    rows, columns = mask.any(1).nonzero()[0], mask.any(0).nonzero()[0]
    return mask[rows[0]:rows[-1] + 1, columns[0]:columns[-1] + 1]


def read_drawings(path):
    drawings = {}
    if path.exists():
        for block in path.read_text().split("[")[1:]:
            sid, *rows = block.split()
            drawings[sid.rstrip("]")] = np.array([[c == "#" for c in row] for row in rows])
    return drawings


def to_hex(mask):
    return np.packbits(mask).tobytes().hex()


def main():
    raws = {p.stem: p for p in (ROOT / "reference/symboles").rglob("raw/*")}
    files = {scale: ROOT / f"reference/symboles/pixels_x{scale}.txt" for scale in SCALES}
    drawings = {scale: read_drawings(path) for scale, path in files.items()}
    added = {scale: "" for scale in SCALES}
    lines = []
    for sid in re.findall(r'reg\("(\w+)"', CATALOG.read_text()):
        ink = load(raws[sid])
        versions = []
        for scale in SCALES:
            if sid not in drawings[scale]:
                unit = SIMPLE if max(drawings[1].get(sid, np.zeros((99, 1))).shape) <= SIMPLE else 20 if sid in DENSE else COMPLEX
                mask = drawings[scale][sid] = pixelate(ink, unit * scale - 1)
                added[scale] += f"\n[{sid}]\n" + "\n".join("".join(".#"[int(v)] for v in row) for row in mask) + "\n"
            versions.append("/".join("".join("01"[int(v)] for v in row) for row in drawings[scale][sid]))
        lines.append(" ".join([sid, to_hex(stroke(sid, ink)), *versions]))
    for scale, path in files.items():
        if added[scale]:
            header = "" if path.exists() else HEADER.format(scale=scale)
            with path.open("a") as f:
                f.write(header + added[scale])
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text("\n".join(lines) + "\n")
    print(f"{len(lines)} symbols -> {OUT.relative_to(ROOT)}, drawn now: " + ", ".join(f"x{c} {t.count('[')}" for c, t in added.items()))


if __name__ == "__main__":
    main()
