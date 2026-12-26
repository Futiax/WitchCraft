"""Bakes the evaporation flask: its textures, block models, blockstate and item definition.

Run from anywhere: python3 tools/bake_flask.py
The flask is built from parts that the blockstate stacks: the glass, a brass stand and whatever is inside.
"""
import json
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/witch_atelier"
MODELS = ASSETS / "models/block/flask"
TEXTURES = ASSETS / "textures/block"

# Height of the liquid in the body: it goes down as it evaporates.
FULL, REDUCED, CONCENTRATED = 9, 7, 5.5


def rgba(code, alpha=255):
    return (*bytes.fromhex(code), alpha)


# ---------------------------------------------------------------- textures

def texture(name, size, paint):
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    paint(image)
    image.save(TEXTURES / f"flask_{name}.png", optimize=True)


# Areas of the glass sheet (32 px, two per model unit): x, y, width, height in model units.
GLASS = {"body": (0, 0, 8, 6), "round": (8, 0, 8, 8), "step": (0, 6, 6, 1), "disc": (0, 7, 6, 6),
         "neck": (6, 8, 3, 3), "lip": (6, 11, 4, 1), "rim": (6, 12, 4, 4)}


def paint_glass(image):
    pane, edge, shine = rgba("a9cbe0", 48), rgba("86aac4", 190), rgba("f4fbff", 215)
    for name, (ax, ay, aw, ah) in GLASS.items():
        x0, y0, w, h = (2 * v for v in (ax, ay, aw, ah))
        for y in range(h):
            for x in range(w):
                border = x in (0, w - 1) or y in (0, h - 1)
                image.putpixel((x0 + x, y0 + y), edge if border else pane)
        if name in ("body", "neck"):  # light catching the left side
            for y in range(1, h // 2 + 1):
                image.putpixel((x0 + 2, y0 + y), shine)
            if name == "body":
                for x, y in ((3, 1), (3, 2), (4, 1), (2, 8), (13, 9), (13, 8)):
                    image.putpixel((x0 + x, y0 + y), shine)
        if name in ("lip", "step"):
            for x in range(1, w - 1):
                image.putpixel((x0 + x, y0), shine)
        if name == "rim":  # the opening
            for y in range(2, h - 2):
                for x in range(2, w - 2):
                    image.putpixel((x0 + x, y0 + y), rgba("2a3346", 120))


def paint_brass(image):
    light, base, dark = rgba("e8c46a"), rgba("b98d3e"), rgba("7d5a26")
    for y in range(16):
        for x in range(16):
            image.putpixel((x, y), light if (x + 3 * y) % 11 == 0 else dark if (2 * x + y) % 7 == 0 else base)


def liquid(surface, base, deep, glint):
    def paint(image):
        for y in range(16):
            for x in range(16):
                color = deep if (x * 5 + y * 3) % 13 < 3 else base
                if y < 1:
                    color = surface
                if (x * 7 + y * 11) % 41 == 0:
                    color = glint
                image.putpixel((x, y), color)
    return paint


def frond(stem, leaf, tip):
    """Left column: the stem. From x=2: a 6 x 5 spray of thin leaves."""
    spray = ("t....t", ".l..l.", "tl.ll.", ".llsl.", "..ss..")

    def paint(image):
        for y in range(16):
            for x in range(2):
                image.putpixel((x, y), leaf if (x + y) % 4 == 0 else stem)
        for y, row in enumerate(spray):
            for x, cell in enumerate(row):
                if cell != ".":
                    image.putpixel((2 + x, y), {"s": stem, "l": leaf, "t": tip}[cell])
    return paint


# ---------------------------------------------------------------- models

SIDES = ("north", "south", "east", "west")


def box(start, end, texture, faces=SIDES + ("up", "down"), uv=None, shade=True):
    dx, dy, dz = (b - a for a, b in zip(start, end))
    span = {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy), "up": (dx, dz), "down": (dx, dz)}
    element = {"from": list(start), "to": list(end), "faces": {}}
    if not shade:
        element["shade"] = False
    for face in faces:
        w, h = span[face]
        area = (uv or {}).get(face) or (uv or {}).get("side" if face in SIDES else "cap")
        element["faces"][face] = {"uv": list(area or (0, 0, min(w, 16), min(h, 16))), "texture": f"#{texture}"}
    return element


def model(name, textures, elements):
    data = {"parent": "minecraft:block/block", "render_type": "translucent",
            "textures": {**{k: f"witch_atelier:block/flask_{v}" for k, v in textures.items()},
                         "particle": "witch_atelier:block/flask_glass"},
            "elements": elements}
    write(MODELS / f"{name}.json", data)


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def glass():
    area = {k: (x, y, x + w, y + h) for k, (x, y, w, h) in GLASS.items()}
    step = {"side": area["step"], "cap": area["disc"]}
    return [
        box((5, 3, 5), (11, 4, 11), "glass", SIDES + ("down",), step),
        box((4, 4, 4), (12, 10, 12), "glass", uv={"side": area["body"], "cap": area["round"]}),
        box((5, 10, 5), (11, 11, 11), "glass", SIDES + ("up",), step),
        box((6.5, 11, 6.5), (9.5, 14, 9.5), "glass", SIDES, {"side": area["neck"]}),
        box((6, 14, 6), (10, 15, 10), "glass", uv={"side": area["lip"], "cap": area["rim"]}),
    ]


def stand(left, right, foot):
    """Two arches joined by two bars, `left` to `right`, with legs going down to `foot`."""
    parts = []
    for z in (4.5, 10.5):
        parts.append(box((left, 2, z), (right, 3, z + 1), "brass"))
        for x in (left, right - 1):
            top = 2
            while top > foot:  # a face shows at most 16 pixels of texture
                bottom = max(foot, top - 16)
                parts.append(box((x, bottom, z), (x + 1, top, z + 1), "brass", SIDES + (("down",) if bottom == foot else ())))
                top = bottom
    for x in (4, 11):
        parts.append(box((x, 2, 5.5), (x + 1, 3, 10.5), "brass", ("east", "west", "up", "down")))
    return parts


def filling(level):
    return [
        box((5.3, 3.2, 5.3), (10.7, 4.2, 10.7), "liquid", SIDES + ("down",)),
        box((4.3, 4.2, 4.3), (11.7, level, 11.7), "liquid"),
    ]


def plant():
    spray = {"north": (2, 0, 8, 5), "south": (2, 0, 8, 5), "east": (2, 0, 8, 5), "west": (2, 0, 8, 5)}
    return [
        box((7.5, 3.5, 7.5), (8.5, 15.5, 8.5), "plant", uv={"side": (0, 0, 1, 12), "cap": (0, 0, 1, 1)}),
        box((5, 15, 8), (11, 20, 8), "plant", ("north", "south"), spray, shade=False),
        box((8, 15, 5), (8, 20, 11), "plant", ("east", "west"), spray, shade=False),
    ]


def main():
    TEXTURES.mkdir(parents=True, exist_ok=True)
    texture("glass", 32, paint_glass)
    texture("brass", 16, paint_brass)
    texture("water", 16, liquid(rgba("8fd0ee"), rgba("4f9fd0"), rgba("3f86bb"), rgba("c4ecfa")))
    texture("brew", 16, liquid(rgba("6d7c96"), rgba("3c4860"), rgba("2f394e"), rgba("93a5c0")))
    texture("ink", 16, liquid(rgba("4a5878"), rgba("181c2a"), rgba("10131e"), rgba("829baf")))
    texture("fiber", 16, frond(rgba("2a2e3a"), rgba("424858"), rgba("707a8c")))
    texture("twig", 16, frond(rgba("a2adbc"), rgba("c6cfda"), rgba("e2e9f1")))

    model("glass", {"glass": "glass"}, glass())
    model("stand", {"brass": "brass"}, stand(3, 13, 0))
    model("stand_campfire", {"brass": "brass"}, stand(0, 16, -16))
    model("water", {"liquid": "water"}, filling(FULL))
    model("brew", {"liquid": "brew"}, filling(FULL))
    model("brew_reduced", {"liquid": "brew"}, filling(REDUCED))
    model("ink", {"liquid": "ink"}, filling(CONCENTRATED))
    model("fiber", {"plant": "fiber"}, plant())
    model("twig", {"plant": "twig"}, plant())

    def part(name, **when):
        entry = {"apply": {"model": f"witch_atelier:block/flask/{name}"}}
        return {"when": when, **entry} if when else entry

    write(ASSETS / "blockstates/evaporation_flask.json", {"multipart": [
        part("glass"),
        part("stand", on_campfire="false"),
        part("stand_campfire", on_campfire="true"),
        part("water", stage="1"),
        part("water", stage="3", boiling="false"),
        part("brew", stage="3", boiling="true"),
        part("brew_reduced", stage="4|5"),
        part("ink", stage="6"),
        part("fiber", stage="2|3"),
        part("twig", stage="4"),
    ]})
    write(ASSETS / "items/evaporation_flask.json", {"model": {"type": "minecraft:composite", "models": [
        {"type": "minecraft:model", "model": f"witch_atelier:block/flask/{name}"} for name in ("stand", "glass")]}})


if __name__ == "__main__":
    main()
