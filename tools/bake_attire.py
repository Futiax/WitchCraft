"""Paints what mages wear: textures of the shapes of MageAttireModel.java, icons and item models.

    python3 tools/bake_attire.py

Cloth is painted in light greys, for the game to dye. Whatever keeps its color goes on the overlay.
"""
import json
import math
import random
import re
import zlib
from pathlib import Path

from PIL import Image

MAIN = Path(__file__).parent.parent / "src/main"
ASSETS = MAIN / "resources/assets/witch_atelier"
SHAPES = MAIN / "java/com/witchatelier/mc/client/entity/MageAttireModel.java"

GOLD, GOLD_LIGHT, GOLD_DARK = (201, 150, 58), (240, 205, 112), (132, 88, 34)
IVORY, IVORY_DARK = (240, 234, 220), (204, 194, 176)
RIBBON, RIBBON_DARK = (62, 48, 50), (40, 30, 35)
LEATHER, LEATHER_LIGHT, LEATHER_DARK = (112, 74, 46), (146, 102, 66), (70, 45, 31)


def pieces():
    """{method: [piece]} as written in the model."""
    out, method = {}, None
    for line in SHAPES.read_text().splitlines():
        if found := re.search(r"static LayerDefinition (\w+)\(\)", line):
            method = out.setdefault(found[1], {"pieces": [], "size": None})
        elif found := re.search(r"LayerDefinition\.create\(mesh, (\d+), (\d+)\)", line):
            method["size"] = int(found[1]), int(found[2])
        elif (found := re.search(r'piece\((.+?), "(\w+)", (.+), (true|false)\);', line)) and method is not None:
            n = [float(v.strip().rstrip("F")) for v in found[3].split(",")]
            parent = re.search(r'getChild\("(\w+)"\)', found[1])
            var = re.search(r"PartDefinition (\w+) = piece", line)
            method["pieces"].append({"on": parent[1] if parent else re.sub(r"(?<!^)([A-Z])", r"_\1", found[1]).lower(), "name": found[2], "var": var and var[1], "uv": n[:2], "from": n[2:5],
                                     "size": n[5:8], "margin": n[8], "at": n[9:12], "turn": n[12:15], "mirrored": found[4] == "true"})
    return out


def faces(piece):
    """{side: (u, v, width, height)}. Columns go from the wearer's right to the left on the front, and round from there."""
    (u, v), (w, h, d) = map(int, piece["uv"]), map(int, piece["size"])
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def fold(name, side, x, y, height):
    """Light grey of the cloth: soft vertical folds, that open towards the bottom."""
    seed = zlib.crc32((name + side).encode())
    wave = math.sin(x * 1.9 + seed % 7) * (0.35 + 0.65 * y / max(1, height - 1))
    hand = random.Random(seed + x * 31 + y * 977)
    grey = 222 + 13 * wave - 14 * y / max(1, height) + hand.choice((-4, 0, 0, 3))
    return round({"top": 8, "bottom": -46, "right": -8, "left": -8, "back": -3}.get(side, 0) + grey)


def paint(shapes, details, *images):
    base, overlay = images
    for piece in shapes["pieces"]:
        if piece["mirrored"]:
            continue
        name = piece["name"].removeprefix("right_")
        for side, (u, v, w, h) in faces(piece).items():
            for y in range(h):
                for x in range(w):
                    grey = max(120, min(250, fold(name, side, x, y, h)))
                    color = details(name, side, x, y, w, h)
                    if color == "none":
                        continue
                    if isinstance(color, int):
                        grey, color = max(90, min(250, grey + color)), None
                    base.putpixel((u + x, v + y), (grey, grey, grey, 255))
                    if color:
                        k = 0.9 + grey / 2400
                        overlay.putpixel((u + x, v + y), tuple(min(255, round(c * k)) for c in color) + (255,))


def outfit(name, side, x, y, w, h):
    """What is not plain cloth: a color of the overlay, an offset of the grey, or "none"."""
    round_it = side in ("right", "front", "left", "back")
    middle = abs(x - (w - 1) / 2)
    # ---- the hat
    if name == "band":
        if side == "bottom":
            return RIBBON_DARK
        # Higher on the front than behind
        top = {"front": 0, "back": 2}.get(side, 0 if (x if side == "right" else w - 1 - x) > 5 else 1)
        if round_it and y == top - 1:
            return RIBBON
        if round_it and y >= top:
            return IVORY_DARK if y == h - 1 else IVORY
    if name == "cone":
        # The band ends in a peak, over the forehead
        if side == "front" and middle <= 0.5 + y:
            return IVORY
        if side == "front" and middle <= 1.5 + y or round_it and side != "back" and side != "front" and y == h - 1 and (x if side == "right" else w - 1 - x) > 4:
            return RIBBON
    if name == "stud":
        return GOLD_LIGHT if side in ("front", "top") else GOLD
    if name == "tip" and side != "bottom" and (y == 0 or side == "top"):
        return GOLD
    if name == "tassel":
        return GOLD_LIGHT if y == 0 or side == "top" else GOLD_DARK if y == 1 else GOLD if (x + y) % 2 else GOLD_LIGHT
    # ---- the mantle
    if name == "cape":
        if side == "front":
            if middle < 1 and y < 3 - middle or middle < 2 and y == 0:
                return RIBBON
            if middle == 2.5 and y in (1, 3):
                return GOLD
        if side == "back" and (x, y) in ((2, 1), (3, 1), (4, 1), (5, 2), (5, 3), (4, 3), (3, 3), (3, 2)):
            return IVORY
        if round_it and y == h - 1:
            return -34
    if name == "coat" and side == "front":
        if middle == 2.5 and y in (6, 8):
            return GOLD
        if middle < 1:
            return -26 if x < w / 2 else -8
    if name == "mantle":
        if side == "back" or side == "front":
            if y == h - 2 and x % 2 == 0:
                return GOLD
            if y == h - 1:
                return GOLD_DARK if x % 2 else GOLD
            if side == "back" and (x, y) in ((5, 14), (6, 14), (4, 15), (7, 15), (5, 16), (6, 16)):
                return GOLD
            if side == "front":
                return -40
    if name == "shoulder" and round_it and y == h - 1:
        return -34
    if name == "sleeve" and round_it:
        # The armband of those who learn and teach
        if y in (5, 7):
            return RIBBON
        if y == 6:
            return IVORY
        if y >= 9:
            return -30
    if name == "cuff":
        if side == "bottom":
            return RIBBON_DARK
        if round_it and y == h - 1:
            return GOLD if x % 2 else GOLD_DARK
    if name == "skirt" and round_it:
        if y == h - 1:
            return GOLD_DARK if x % 2 else GOLD
        if side == "left":
            return -30
    # ---- under it
    if name == "sash":
        return RIBBON if y != 1 or not round_it else RIBBON_DARK
    if name == "buckle":
        return GOLD_LIGHT if side == "front" and (x + y) % 2 == 0 else GOLD
    if name == "pouch":
        if side == "right" or side == "left":
            return LEATHER_LIGHT if y == 0 else GOLD if (x, y) == (1, 1) else LEATHER
        return LEATHER_LIGHT if side == "top" else LEATHER_DARK if side == "bottom" else LEATHER
    if name == "tunic" and side == "front" and middle < 1:
        return -28
    if name == "trouser":
        if round_it and y == 9:
            return RIBBON
        if round_it and y > 9:
            return -22
        return -10
    # ---- the boots
    if name == "sole" and side != "top":
        return LEATHER_DARK
    if name == "shaft" and round_it:
        if y in (1, 4):
            return GOLD if side == "front" and x == 1 else LEATHER
        return -16
    if name == "turn":
        return 12
    if name == "toe":
        return -6 if y else 8
    return None


# ---------------------------------------------------------------- icons: digits are cloth, from dark to light

COLORS = {"g": GOLD, "h": GOLD_LIGHT, "j": GOLD_DARK, "i": IVORY, "k": IVORY_DARK, "r": RIBBON, "s": RIBBON_DARK, "l": LEATHER, "m": LEATHER_LIGHT, "n": LEATHER_DARK}
GREYS = {"1": 104, "2": 158, "3": 192, "4": 220, "5": 245}
ICONS = {
    "mage_hat": """
        ..........hg....
        .........1ghj...
        ........141.g...
        .......1541.j...
        .......1431.....
        ......15421.....
        ......15431.....
        .....154321.....
        .....1544321....
        ....15543321....
        ....154ii321....
        ...155iiii321...
        ...1riiihiiir1..
        ..1riiiiiiiikr1.
        ..1iiiiiiiiikk1.
        ...1111kkk1111..""",
    "mage_robe": """
        .....rrrrrr.....
        ...1155rr5511...
        ..155555555431..
        .15554g55g44321.
        .15544555543321.
        .1111g4554g1111.
        1541r544431r1431
        15ir15444321ri31
        14r.14544321.r31
        1431145443211431
        jgj.15444321.jgj
        ....15434321....
        ...1554434321...
        ...1544334321...
        ..1gjgjgjgjgj1..
        ..111111111111..""",
    "mage_leggings": """
        ................
        ...srrrrrrrrs...
        ...srrrhgrrrs...
        ...1rrrggrrll...
        ...1544443lml1..
        ...1544433lgl1..
        ...15443143nn1..
        ...15431154321..
        ...15431.15431..
        ...15431.15431..
        ...15431.15431..
        ...15431.15431..
        ...rrrrr.rrrrr..
        ...13321.13321..
        ...13321.13321..
        ...11111.11111..""",
    "mage_boots": """
        ................
        ................
        ..11111..11111..
        .1555431155543..
        .1444321144432..
        ..14431..14431..
        ..llgll..llgll..
        ..15431..15431..
        ..15431..15431..
        ..14431..14431..
        ..llgll..llgll..
        .115431.115431..
        1555431155543...
        1443321144332...
        nnnnnnnnnnnnn...
        ................"""}


def icon(name, drawing):
    base, overlay = Image.new("RGBA", (16, 16)), Image.new("RGBA", (16, 16))
    for y, line in enumerate(drawing.split()):
        assert len(line) == 16, (name, y, len(line))
        for x, c in enumerate(line):
            if c in GREYS:
                base.putpixel((x, y), (GREYS[c],) * 3 + (255,))
            elif c != ".":
                overlay.putpixel((x, y), COLORS[c] + (255,))
    base.save(ASSETS / f"textures/item/{name}.png")
    overlay.save(ASSETS / f"textures/item/{name}_overlay.png")
    model = {"parent": "minecraft:item/generated", "textures": {"layer0": "witch_atelier:item/" + name, "layer1": f"witch_atelier:item/{name}_overlay"}}
    (ASSETS / f"models/item/{name}.json").write_text(json.dumps(model, indent=2) + "\n")


def main():
    shapes = pieces()
    for folder, methods in ("humanoid", ("hat", "robe", "boots")), ("humanoid_leggings", ("leggings",)):
        size = shapes[methods[0]]["size"]
        images = Image.new("RGBA", size), Image.new("RGBA", size)
        for method in methods:
            paint(shapes[method], outfit, *images)
        (ASSETS / "textures/entity/equipment" / folder).mkdir(parents=True, exist_ok=True)
        for image, suffix in zip(images, ("", "_overlay")):
            image.save(ASSETS / "textures/entity/equipment" / folder / f"mage_attire{suffix}.png")
    (ASSETS / "models/item").mkdir(parents=True, exist_ok=True)
    for name, drawing in ICONS.items():
        icon(name, drawing)


if __name__ == "__main__":
    main()
