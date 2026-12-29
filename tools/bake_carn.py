"""Draws the furniture of Carn and of its workshops: textures and block models.

    python3 tools/bake_carn.py

Everything faces north; the blockstates turn it. The game tells cutout from solid by the texture itself, only what is
half transparent has to say so.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).parent.parent / "src/main/resources/assets/witch_atelier"
CLEAR = (0, 0, 0, 0)


# ---------------------------------------------------------------- textures

def rgb(color):
    return color >> 16 & 255, color >> 8 & 255, color & 255


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def shade(color, t):
    """Lighter above 0, darker below. Light is warm, shadow is cold."""
    return mix(color, (255, 244, 214), t) if t > 0 else mix(color, (24, 16, 34), -t)


class Texture:
    def __init__(self, name, fill=CLEAR):
        self.name = name
        self.image = Image.new("RGBA", (16, 16), fill if len(fill) == 4 else fill + (255,))

    def set(self, x, y, color, alpha=255):
        if 0 <= x < 16 and 0 <= y < 16:
            self.image.putpixel((x, y), tuple(color) + (alpha,))

    def rect(self, x, y, w, h, color):
        for j in range(h):
            for i in range(w):
                self.set(x + i, y + j, color)

    def save(self):
        self.image.save(ASSETS / f"textures/block/{self.name}.png")


def planks(name, base, height=4, seed=1, vertical=False, contrast=1.0):
    """Boards with a lit upper edge, a dark joint and some grain."""
    hand = random.Random(seed)
    out = Texture(name, base)
    for row in range(0, 16, height):
        tone = hand.uniform(-0.07, 0.05) * contrast
        joint = hand.randrange(3, 13)
        for y in range(height):
            run, grain = 0, 0.0
            for x in range(16):
                if run == 0:
                    run, grain = hand.randrange(2, 6), hand.choice((-0.07, 0.0, 0.0, 0.05)) * contrast
                run -= 1
                t = tone + grain + (0.11 if y == 0 else -0.26 if y == height - 1 else 0.0) * contrast
                if x == joint and y < height - 1:
                    t -= 0.16 * contrast
                out.set(*((row + y, x) if vertical else (x, row + y)), shade(base, t))
    return out


def speckled(name, base, seed, spread=0.16):
    hand = random.Random(seed)
    out = Texture(name, base)
    for y in range(16):
        for x in range(16):
            out.set(x, y, shade(base, hand.choice((-spread, -spread / 2, 0, 0, 0, spread / 2, spread))))
    return out


# ---------------------------------------------------------------- models

def face_uv(side, a, b):
    """Where a face lies on a texture laid over the whole block, as the game does it."""
    (x1, y1, z1), (x2, y2, z2) = a, b
    return {"north": [16 - x2, 16 - y2, 16 - x1, 16 - y1], "south": [x1, 16 - y2, x2, 16 - y1], "west": [z1, 16 - y2, z2, 16 - y1],
            "east": [16 - z2, 16 - y2, 16 - z1, 16 - y1], "up": [x1, z1, x2, z2], "down": [x1, 16 - z2, x2, 16 - z1]}[side]


SIDES = ("north", "south", "west", "east", "up", "down")


def box(a, b, texture, sides=SIDES, uv=None, cull=True, turn=None, glow=0, **other):
    """uv: one region for all faces, or one for each. other: texture of some sides."""
    faces = {}
    edge = {"north": a[2] == 0, "south": b[2] == 16, "west": a[0] == 0, "east": b[0] == 16, "up": b[1] == 16, "down": a[1] == 0}
    for side in sides:
        region = uv.get(side, uv.get("all")) if isinstance(uv, dict) else uv
        faces[side] = {"uv": [round(n, 3) for n in region or face_uv(side, a, b)], "texture": "#" + other.get(side, texture)}
        if cull and edge[side] and turn is None:
            faces[side]["cullface"] = side
    element = {"from": [round(n, 3) for n in a], "to": [round(n, 3) for n in b]}
    if turn:
        origin, axis, angle = turn
        element["rotation"] = {"origin": [round(n, 3) for n in origin], "axis": axis, "angle": angle}
    if glow:
        element |= {"shade_direction_override": "up", "light_emission": glow}
    return element | {"faces": faces}


def cross(x, z, wide, low, high, texture, uv, angle=45, glow=0):
    """Two sheets through each other, lit alike from everywhere."""
    out = []
    for turned in (angle, angle + 90):
        e = box((x - wide / 2, low, z), (x + wide / 2, high, z), texture, ("north", "south"), uv, False, ((x, 8, z), "y", turned if turned <= 180 else turned - 360), glow)
        out.append({"from": e["from"], "to": e["to"], "rotation": e["rotation"], "shade_direction_override": "up"} | ({"light_emission": glow} if glow else {}) | {"faces": e["faces"]})
    return out


def model(name, textures, elements, particle, smooth=True, display=None):
    content = {"parent": "minecraft:block/block"}
    if not smooth:
        content["ambientocclusion"] = False
    if display:
        content["display"] = display
    named = {key: texture if isinstance(texture, dict) or ":" in texture else "witch_atelier:block/" + texture for key, texture in textures.items()}
    content["textures"] = {"particle": named[particle]} | named
    content["elements"] = elements
    text = json.dumps(content, indent=2)
    (ASSETS / f"models/block/{name}.json").write_text(text + "\n")


# ---------------------------------------------------------------- the rack of vials

LIQUIDS = [rgb(c) for c in (0x8FB9DE, 0xE09A35, 0xA98BD0, 0x3FAE78, 0xE88FA6, 0xEDDDB0)]


def vial_rack():
    wood = rgb(0x5E3B22)
    planks("apothecary_vial_rack_wood", wood, 4, 3).save()
    panel = planks("apothecary_vial_rack_side", wood, 16, 5, True, 0.6)
    for i in range(16):
        for near, t in ((0, 0.1), (1, 0.0), (2, -0.42)):
            for x, y in ((i, near), (near, i), (i, 15 - near), (15 - near, i)):
                if near <= i <= 15 - near:
                    panel.set(x, y, shade(wood, t + (0.2 if near == 2 and (y == 13 or x == 13) else 0.0)))
    panel.save()
    speckled("apothecary_vial_rack_inside", rgb(0x2C1B14), 4, 0.1).save()
    # Each liquid: a body of 3 by 4 pixels, lit from the left, with some empty glass on top
    vials = Texture("apothecary_vial_rack_vials", rgb(0xC9A06A))
    for i, liquid in enumerate(LIQUIDS):
        x, y = i % 4 * 4, i // 4 * 4
        for column, light in enumerate((0.45, 0.0, -0.22)):
            vials.set(x + column, y, mix(rgb(0xDCEBF0), liquid, 0.15 + 0.12 * column))
            for row in range(1, 4):
                vials.set(x + column, y + row, shade(liquid, light - 0.08 * (row - 1)))
        vials.set(x, y + 1, (255, 255, 255))
        vials.set(x + 3, y, shade(liquid, 0.2))
    for x in range(12, 16):
        for y in range(12, 16):
            vials.set(x, y, shade(rgb(0xC08E55), 0.12 if y == 12 else -0.12 if (x + y) % 3 == 0 else 0.0))
    vials.save()

    frame = [box((0, 0, 13), (16, 16, 16), "wood", ("south", "north", "up", "down", "west", "east"), north="inside", west="side", east="side", south="side"),
             box((0, 0, 0), (1, 16, 13), "side", ("north", "east", "west", "up", "down"), north="wood", east="wood", up="wood", down="wood"),
             box((15, 0, 0), (16, 16, 13), "side", ("north", "east", "west", "up", "down"), north="wood", west="wood", up="wood", down="wood"),
             box((1, 15, 0), (15, 16, 13), "wood", ("north", "up", "down")), box((1, 0, 0), (15, 1, 13), "wood", ("north", "up", "down"))]
    # Slightly behind the outer frame, and the shelves behind the uprights
    frame += [box((x, 1, 0.5), (x + 1, 15, 13), "wood", ("north", "west", "east")) for x in (5, 10)]
    frame += [box((x, y, 0.75), (x + 4, y + 1, 13), "wood", ("north", "up", "down")) for y in (5, 10) for x in (1, 6, 11)]
    cells = [(column, row) for row in range(3) for column in range(3)]
    # In which order they fill up, and what stands there: how wide, how high
    order = [4, 0, 5, 7, 2, 6, 1, 8, 3]
    kinds = [(2.0, 2.0), (1.6, 2.4), (2.6, 1.6)]
    for filled, count in enumerate((0, 2, 5, 7, 9)):
        elements = list(frame)
        for place, cell in enumerate(order[:count]):
            column, row = cells[cell]
            wide, high = kinds[(cell * 2 + row) % 3]
            liquid = (cell * 5 + row) % 6
            u, v = liquid % 4 * 4, liquid // 4 * 4
            x, y, z = 3 + 5 * column + (cell % 3 - 1) * 0.25, 1 + 5 * row, 3.6 + cell % 2 * 0.8
            half = wide / 2
            elements.append(box((x - half, y, z - half), (x + half, y + high, z + half), "vials", ("north", "west", "east", "up"),
                                {"all": [u, v, u + 3, v + 4], "up": [u + 3, v, u + 4, v + 1]}, False))
            elements.append(box((x - 0.5, y + high, z - 0.5), (x + 0.5, y + high + 1, z + 0.5), "vials", ("north", "west", "east", "up"), [13, 12, 15, 14], False))
        model(f"apothecary_vial_rack_{filled}", {"wood": "apothecary_vial_rack_wood", "side": "apothecary_vial_rack_side",
                                                 "inside": "apothecary_vial_rack_inside", "vials": "apothecary_vial_rack_vials"}, elements, "wood")


# ---------------------------------------------------------------- the leaded glass

def lattice_glass():
    """A circle on each crossing of the leads: they meet from one block to the next, as over the workbench of the shop."""
    out = Texture("atelier_lattice_glass")
    lead = rgb(0x4A3A30)
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            far = math.hypot(dx, dy)
            ring = 4.2 <= far < 5.6
            spoke = far >= 5.0 and min(abs(dx), abs(dy)) < 1.0
            if ring or spoke:
                lit = dx + dy < -5.5 if ring else (dy < 0 if abs(dy) < 1 else dx < 0)
                out.set(x, y, shade(lead, 0.22 if lit else -0.12))
                continue
            glass = mix(rgb(0xF6F3E4), rgb(0xC4E0EC), min(1.0, max(0.0, (x + y) / 30)))
            glint = far < 4.2 and x + y in (11, 12) or far >= 5.6 and (x - y) % 16 == 9 and dx * dy < 0
            out.set(x, y, mix(glass, (255, 255, 255), 0.7) if glint else glass, 135 if glint else 78 if far < 4.2 else 66)
    out.save()
    content = {"parent": "minecraft:block/cube_all", "textures": {"all": {"force_translucent": True, "sprite": "witch_atelier:block/atelier_lattice_glass"}}}
    (ASSETS / "models/block/atelier_lattice_glass.json").write_text(json.dumps(content, indent=2) + "\n")


# ---------------------------------------------------------------- the pens on the wall

def pen_rack():
    planks("pen_display_rack_wood", rgb(0x4B2F1E), 4, 8, True).save()
    pens = Texture("pen_display_rack_pens")
    # Rows of 2 pixels, lit from above: shafts, then metals
    for row, color in enumerate((0xB9BEC4, 0x6B5A55, 0xD9D3C6, 0x7F8C96)):
        hand = random.Random(row)
        for x in range(12):
            tone = hand.choice((-0.1, 0.0, 0.0, 0.08))
            pens.set(x, row * 2, shade(rgb(color), 0.18 + tone))
            pens.set(x, row * 2 + 1, shade(rgb(color), -0.2 + tone))
    for row, color in enumerate((0xE0B04A, 0xAEB9C6)):
        for x in range(4):
            pens.set(12 + x, row * 2, shade(rgb(color), 0.4 if x == 1 else 0.12))
            pens.set(12 + x, row * 2 + 1, shade(rgb(color), -0.25))
    # Two small feathers lying along the shaft, 7 by 2
    for i, color in enumerate((0xEDEBE2, 0x4F9C97)):
        for y, line in enumerate((".#####.", "#######")):
            for x, there in enumerate(line):
                if there == "#":
                    pens.set(i * 7 + x, 10 + y, shade(rgb(color), 0.12 if y == 0 and x % 3 else -0.22 if x % 3 == 0 else 0.0))
    pens.save()
    elements = [box((x, 2, 14.5), (x + 2, 14, 16), "wood") for x in (3, 11)]
    elements += [box((x - 0.25, y, 14.25), (x + 2.25, y + 0.75, 16), "wood", ("north", "west", "east", "up", "down")) for x in (3, 11) for y in (2, 13.25)]
    for i, y in enumerate((3.75, 6.25, 8.75, 11.25)):
        # Two pegs hold each of them
        for x in (3.5, 11.5):
            elements.append(box((x, y - 0.5, 12.25), (x + 1, y, 14.5), "wood", ("north", "west", "east", "up", "down"), cull=False))
            elements.append(box((x, y, 12), (x + 1, y + 0.75, 12.25), "wood", ("north", "south", "west", "east", "up"), cull=False))
        metal, start, v = i % 2 * 2, 1.5 + (i * 3 % 4) * 0.25, i * 2
        long = {"all": [0, v, 10, v + 2], "west": [0, v, 1, v + 1], "east": [0, v, 1, v + 1], "up": [0, v, 10, v + 1], "down": [0, v + 1, 10, v + 2]}
        ferrule = {"all": [12, metal, 14, metal + 2], "up": [12, metal, 14, metal + 1], "down": [12, metal + 1, 14, metal + 2]}
        elements.append(box((start + 2.5, y, 12.5), (13.5, y + 1, 13.5), "pens", uv=long, cull=False))
        elements.append(box((start + 1, y - 0.12, 12.38), (start + 2.5, y + 1.12, 13.62), "pens", uv=ferrule, cull=False))
        elements.append(box((start, y + 0.25, 12.75), (start + 1, y + 0.75, 13.25), "pens", ("north", "south", "west", "up", "down"), [14, metal, 16, metal + 2], False))
        elements.append(box((13.5, y - 0.1, 12.4), (14.1, y + 1.1, 13.6), "pens", uv=ferrule, cull=False))
        if i in (1, 3):
            u = 0 if i == 1 else 7
            elements.append(box((5.25, y + 0.95, 13), (10.75, y + 2.25, 13), "pens", ("north", "south"), [u, 10, u + 7, 12], False))
    model("pen_display_rack", {"wood": "pen_display_rack_wood", "pens": "pen_display_rack_pens"}, elements, "wood")


# ---------------------------------------------------------------- the lamp

def pendant_lamp():
    bronze = rgb(0x8A6237)
    metal = Texture("atelier_pendant_lamp_metal", bronze)
    hand = random.Random(12)
    for y in range(16):
        for x in range(16):
            t = hand.choice((-0.12, -0.05, 0.0, 0.0, 0.06))
            # Some verdigris, never much
            metal.set(x, y, mix(shade(bronze, t), rgb(0x5E9C86), 0.45) if hand.random() < 0.07 else shade(bronze, t))
    metal.save()
    rim = Texture("atelier_pendant_lamp_rim", shade(bronze, 0.3))
    for x in range(16):
        for y in range(16):
            rim.set(x, y, shade(bronze, 0.42 if (x + y) % 5 == 0 else 0.26))
    rim.save()
    inside = Texture("atelier_pendant_lamp_inside", bronze)
    for y in range(16):
        for x in range(16):
            inside.set(x, y, mix(rgb(0xFFD98A), rgb(0xA8662C), min(1.0, max(abs(x - 7.5), abs(y - 7.5)) / 6.0)))
    inside.save()
    globe = Texture("atelier_pendant_lamp_globe")
    for y in range(16):
        for x in range(16):
            far = math.hypot(x % 8 - 3.0, y % 8 - 3.0)
            globe.set(x, y, mix(rgb(0xFFFDF0), rgb(0xFFC768), min(1.0, far / 5.5)))
    globe.save()
    chain = Texture("atelier_pendant_lamp_chain")
    for y in range(16):
        # A link seen from the front, then one seen from the side
        for x in ((0, 2) if y % 4 in (1, 2) else (1,)):
            chain.set(x, y, shade(rgb(0x5A4A3C), 0.2 if x == 0 or y % 4 == 0 else -0.1))
    chain.save()
    elements = cross(8, 8, 2, 10, 16, "chain", [0, 0, 3, 6])
    for low, half, texture in ((9, 1.5, "metal"), (8, 2.75, "metal"), (7, 4, "metal"), (6, 5, "rim")):
        elements.append(box((8 - half, low, 8 - half), (8 + half, low + 1, 8 + half), texture, down="inside", up="metal"))
    elements.append(box((7.25, 9.9, 7.25), (8.75, 10.5, 8.75), "rim", ("north", "south", "west", "east", "up")))
    # Round: narrower at the bottom and where the shade holds it
    elements += [box((5, 2.75, 5), (11, 5.25, 11), "globe", uv={"all": [0, 2, 6, 4.5], "up": [0, 0, 6, 6], "down": [0, 0, 6, 6]}, glow=15),
                 box((5.75, 2, 5.75), (10.25, 2.75, 10.25), "globe", ("north", "south", "west", "east", "down"), {"all": [1, 5, 5.5, 5.75], "down": [1, 1, 5.5, 5.5]}, glow=15),
                 box((5.75, 5.25, 5.75), (10.25, 6, 10.25), "globe", ("north", "south", "west", "east"), [1, 0.5, 5.5, 1.25], glow=15)]
    model("atelier_pendant_lamp", {part: "atelier_pendant_lamp_" + part for part in ("metal", "rim", "inside", "globe", "chain")}, elements, "metal", False)
    chain_extension = cross(8, 8, 2, 16, 24, "chain", [0, 0, 3, 8])
    model("atelier_pendant_lamp_chain_extension", {"chain": "atelier_pendant_lamp_chain"}, chain_extension, "chain", False)


# ---------------------------------------------------------------- the crates of the market

QUARTERS = [(1.5, 1.5), (8.5, 1.5), (1.5, 8.5), (8.5, 8.5)]


def crate():
    honey = rgb(0xB98A52)
    planks("market_spice_crate_wood", honey, 4, 21).save()
    post = planks("market_spice_crate_post", shade(honey, -0.16), 4, 22, True, 0.7)
    for y in (2, 7, 13):
        for x in (1, 14):
            post.set(x, y, rgb(0x4B4640))
    post.save()
    parchment().save()
    walls = [box((0.5, 0, 0.5), (15.5, 10, 1.5), "wood", ("north", "south", "up", "down"), cull=False), box((0.5, 0, 14.5), (15.5, 10, 15.5), "wood", ("north", "south", "up", "down"), cull=False),
             box((0.5, 0, 1.5), (1.5, 10, 14.5), "wood", ("west", "east", "up"), cull=False), box((14.5, 0, 1.5), (15.5, 10, 14.5), "wood", ("west", "east", "up"), cull=False)]
    walls += [box((x, 0, z), (x + 2, 11, z + 2), "post") for x in (0, 14) for z in (0, 14)]
    walls += [box((1.5, 0, 1.5), (14.5, 1, 14.5), "wood", ("down",)), box((7.5, 5, 1.5), (8.5, 10.25, 14.5), "wood", ("up", "west", "east", "north", "south"), cull=False),
              box((1.5, 5, 7.5), (7.5, 10, 8.5), "wood", ("up", "north", "south"), cull=False), box((8.5, 5, 7.5), (14.5, 10, 8.5), "wood", ("up", "north", "south"), cull=False)]
    walls.append(box((5, 3, 0.2), (11, 7, 0.5), "label", ("north", "west", "east", "up", "down"), {"all": [0, 0, 6, 4], "west": [0, 0, 1, 4], "east": [5, 0, 6, 4], "up": [0, 0, 6, 1], "down": [0, 3, 6, 4]}, False))
    common = {"wood": "market_spice_crate_wood", "post": "market_spice_crate_post", "label": "market_spice_crate_label"}

    # Powders, heaped up
    powders = Texture("market_spice_crate_powders")
    for i, color in enumerate((0xF2B632, 0xC8401F, 0xD98324, 0x7C86D0)):
        hand = random.Random(i + 40)
        for y in range(8):
            for x in range(8):
                powders.set(i % 2 * 8 + x, i // 2 * 8 + y, shade(rgb(color), hand.choice((-0.16, -0.06, 0, 0, 0.08, 0.2))))
    powders.save()
    elements = list(walls)
    for i, (x, z) in enumerate(QUARTERS):
        u, v = i % 2 * 8, i // 2 * 8
        top = (0.0, 0.35, 0.15, 0.45)[i]
        for inset, low, high in ((0, 5, 9), (0.8, 9, 10.4), (1.6, 10.4, 11.5), (2.35, 11.5, 12.5 + top)):
            size = 6 - 2 * inset
            faces = ("up",) if inset == 0 else ("north", "south", "west", "east", "up")
            elements.append(box((x + inset, low, z + inset), (x + inset + size, high, z + inset + size), "goods", faces,
                                {"all": [u + inset, v + 1, u + inset + size, v + 1 + high - low], "up": [u + inset, v + inset, u + inset + size, v + inset + size]}, False))
    model("market_spice_crate_0", common | {"goods": "market_spice_crate_powders"}, elements, "wood")

    # Fruits: a bed of them, and some on top. One is 4 by 4 pixels
    fruits = Texture("market_spice_crate_fruits")
    colors = (0xEB8A24, 0xBF2A26, 0xC9C24A, 0x6A3C80)
    for i, color in enumerate(colors):
        base = rgb(color)
        for x in range(4):
            for y in range(4):
                fruits.set(i * 4 + x, y, shade(base, 0.45 if (x, y) == (1, 1) else 0.14 if x + y < 3 else -0.26 if x + y > 4 else 0.0))
                fruits.set(i * 4 + x, 4 + y, shade(base, -0.6 if (x, y) == (2, 1) else 0.22 if y < 2 and x < 2 else 0.05 if x + y < 5 else -0.16))
                fruits.set(i * 4 + x, 8 + y, shade(base, -0.45 if x == 3 or y == 3 else 0.12 if (x, y) == (0, 0) else -0.12))
    for x in range(3):
        for y in range(2):
            fruits.set(x, 12 + y, shade(rgb(0x5F8F3A), 0.15 if y == 0 else -0.1))
    fruits.save()
    elements = list(walls)
    for i, (x, z) in enumerate(QUARTERS):
        hand = random.Random(i + 71)
        u = i * 4
        for a in (0, 3):
            for b in (0, 3):
                elements.append(box((x + a, 5, z + b), (x + a + 3, 9 + 0.4 * ((a + b + i) % 2), z + b + 3), "goods", ("north", "south", "west", "east", "up"), {"all": [u, 8, u + 4, 12], "up": [u, 4, u + 4, 8]}, False))
        size = 1.7 if i == 3 else 2.7
        spots = [(1.0, 1.1), (3.0, 1.0), (4.8, 1.4), (1.3, 3.0), (3.1, 3.1), (4.9, 3.3), (1.1, 4.9), (3.0, 4.9), (4.8, 5.0)] if i == 3 else [(1.6, 1.6), (4.4, 1.9), (1.7, 4.4), (4.3, 4.6)]
        for n, (a, b) in enumerate(spots):
            low = 9.1 + hand.uniform(0.0, 0.5) + (0.9 if i == 3 and n == 4 else 0.0)
            c = (x + a, low + size / 2, z + b)
            elements.append(box(tuple(p - size / 2 for p in c), tuple(p + size / 2 for p in c), "goods", ("north", "south", "west", "east", "up"),
                                {"all": [u, 0, u + 4, 4], "up": [u, 4, u + 4, 8]}, False, (c, "y", round(hand.uniform(-35, 35), 1))))
        if i == 1:
            elements.append(box((x + 1.9, 12.0, z + 1.4), (x + 3.4, 12.25, z + 2.2), "goods", uv=[0, 12, 3, 14], cull=False))
    model("market_spice_crate_1", common | {"goods": "market_spice_crate_fruits"}, elements, "wood")

    # Herbs, flowers and roots
    herbs = Texture("market_spice_crate_herbs")
    for i, (leaf, tips) in enumerate(((0x7E9A6B, (0x9DB588, 0xB4C79C)), (0x6E8A45, (0xF0C93A, 0xF7E27A)), (0x71875C, (0x8E6CC4, 0xB59AE0)))):
        hand = random.Random(i + 90)
        ox, oy = i % 2 * 8, i // 2 * 8
        for x in range(8):
            top = (2, 0, 1, 0, 1, 0, 2, 1)[(x + i * 3) % 8]
            for y in range(top, 8):
                if y < 3:
                    herbs.set(ox + x, oy + y, rgb(tips[hand.randrange(2)]))
                elif hand.random() < 0.8 or y > 5:
                    herbs.set(ox + x, oy + y, shade(rgb(leaf), hand.choice((-0.3, -0.12, 0.0, 0.12))))
    for x in range(4):
        for y in range(4):
            bulb = shade(rgb(0xEDE3CC), 0.3 if (x, y) == (1, 1) else -0.24 if x + y > 4 else 0.0)
            herbs.set(8 + x, 8 + y, mix(bulb, rgb(0xB07AA8), 0.35) if y == 0 else bulb)
            herbs.set(12 + x, 8 + y, rgb(0x9DB06A) if (x, y) in ((1, 1), (2, 2)) else bulb)
            herbs.set(8 + x, 12 + y, shade(rgb(0x5E6E3E), (-0.25, -0.05, 0.1)[(x * 2 + y * 3) % 3]))
            herbs.set(12 + x, 12 + y, shade(rgb(0xCDBE9E), -0.4 if x == 3 or y == 3 else 0.0))
    herbs.save()
    elements = list(walls)
    for i, (x, z) in enumerate(QUARTERS):
        roots = i == 3
        elements.append(box((x, 5, z), (x + 6, 8.6, z + 6), "goods", ("up",), [12, 12, 16, 16] if roots else [8, 12, 12, 16], False))
        if roots:
            hand = random.Random(5)
            for a, b, low in ((1.6, 1.6, 8.5), (4.4, 1.8, 8.6), (1.7, 4.4, 8.6), (4.4, 4.5, 8.5), (3.0, 3.1, 10.0)):
                c = (x + a, low + 1.25, z + b)
                elements.append(box(tuple(p - 1.25 for p in c), tuple(p + 1.25 for p in c), "goods", ("north", "south", "west", "east", "up"),
                                    {"all": [8, 8, 12, 12], "up": [12, 8, 16, 12]}, False, (c, "y", round(hand.uniform(-40, 40), 1))))
            continue
        u, v = i % 2 * 8, i // 2 * 8
        for a, b, wide, high in ((1.9, 2.0, 3.6, 12.6), (4.1, 2.2, 3.6, 12.1), (2.1, 4.2, 3.6, 12.2), (4.1, 4.1, 3.6, 13)):
            elements += cross(x + a, z + b, wide, 8.6, high, "goods", [u, v, u + 8, v + 7], 45 if (a + b) % 2 < 1 else 30)
    model("market_spice_crate_2", common | {"goods": "market_spice_crate_herbs"}, elements, "wood")


def parchment():
    """The parchment on the front, 6 by 4: two lines of the script of witches cannot be read at that size."""
    label = Texture("market_spice_crate_label", rgb(0xE9D8AE))
    for x in range(6):
        for y in range(4):
            label.set(x, y, shade(rgb(0xE9D8AE), -0.18 if x in (0, 5) and y in (0, 3) else 0.0))
    for x, y in ((1, 1), (2, 1), (4, 1), (1, 2), (3, 2), (4, 2)):
        label.set(x, y, rgb(0x7A5A3C))
    return label


# ---------------------------------------------------------------- the dried herbs

def herb_bundle():
    def bunch(name, stems, leaves, heads, seed):
        """Hung by the stems: the string on top, the tie, then the plants spreading out down to their heads."""
        hand = random.Random(seed)
        out = Texture(name)
        for y in range(0, 3):
            out.set(7 + y % 2, y, shade(rgb(0xC9B184), -0.15 * (y % 2)))
        for y in range(2, 5):
            for x in range(6, 10):
                out.set(x, y, shade(rgb(stems), hand.choice((-0.2, 0.0, 0.12))))
        for strand in range(9):
            lean = (strand - 4) / 4
            end = 14 - abs(strand - 4) // 2 - hand.randrange(0, 2)
            for y in range(5, end):
                x = round(7.5 + lean * (1.2 + 4.0 * ((y - 5) / 8) ** 0.8))
                head = y >= end - (3 if strand % 2 else 2)
                color = rgb(heads[strand % len(heads)]) if head else rgb(leaves if (y + strand) % 3 else stems)
                out.set(x, y, shade(color, hand.choice((-0.2, 0.0, 0.0, 0.14))))
                if (head or y > 7) and hand.random() < 0.55:
                    out.set(x + (1 if lean >= 0 else -1), y, shade(color, -0.25))
        # The hemp that ties them
        for x in range(6, 10):
            out.set(x, 4, rgb(0xE0CB9C) if x % 2 else rgb(0xB4986A))
        out.save()

    bunch("dried_herb_bundle_sage", 0xB48A3E, 0x8C9A6E, (0xE9D27A, 0xD9B550, 0xA4AF84), 31)
    bunch("dried_herb_bundle_lavender", 0xA98544, 0x868F66, (0x8F78B8, 0xAE9AD0, 0x78639E), 32)
    # The drawing is 14 pixels high and hangs from the ceiling
    whole = [3, 0, 13, 14]
    elements = cross(8, 8, 9.6, 2, 16, "sage", whole) + cross(8, 8, 9.0, 3.2, 16, "lavender", whole, 0)
    elements.append(box((7, 11.2, 7), (9, 12.2, 9), "sage", ("north", "south", "west", "east"), [6, 4, 10, 5], False))
    model("dried_herb_bundle", {"sage": "dried_herb_bundle_sage", "lavender": "dried_herb_bundle_lavender"}, elements, "sage", False)


# ---------------------------------------------------------------- the stairs around the Silver Tree

def spiral_stair():
    """Treads without risers, on carved strings. The handrail is two branches twisted together, as in the shop: it climbs half a
    block over each step and goes on from one to the next."""
    wood = rgb(0x6A4529)
    planks("silverwood_spiral_stair_tread", wood, 4, 51).save()
    side = planks("silverwood_spiral_stair_side", shade(wood, -0.18), 8, 52)
    for x in range(16):
        # A carved wave along the string
        wave = 2 + round(1.2 * math.sin(x * math.pi / 8))
        side.set(x, wave, shade(wood, 0.2))
        side.set(x, wave + 1, shade(wood, -0.45))
    side.save()
    planks("silverwood_spiral_stair_rail", rgb(0x3F2B20), 2, 53, contrast=0.8).save()

    def step(low):
        out = [box((0, low + 6, 0), (16, low + 8, 16), "tread", cull=False), box((0.5, low + 5.25, 0.5), (15.5, low + 6, 15.5), "side", ("north", "south", "west", "east", "down"), [0, 7, 15, 7.75], False)]
        out += [box((x, low, 0), (x + 1.5, low + 5.25, 16), "side", ("north", "south", "west", "east", "down"),
                    {"west": [0, 0, 16, 5.25], "east": [0, 0, 16, 5.25], "down": [0, 8, 1.5, 16], "all": [6, 8, 7.5, 13.25]}, False) for x in (0.25, 14.25)]
        # The corbel under the middle
        out.append(box((1.75, low + 3.25, 5), (14.25, low + 5.25, 11), "tread", ("north", "south", "down"), cull=False))
        out.append(box((1.75, low + 1.75, 6.5), (14.25, low + 3.25, 9.5), "tread", ("north", "south", "down"), cull=False))
        return out

    def rail(low, south, north):
        """Along the west side: how far each end climbs, from 0 for level with this step to 1 for the next."""
        out, foot = [], low + 15 + 8 * south
        climb = 8 * (north - south)
        angle = math.degrees(math.atan(climb / 16))
        length = 16 / math.cos(math.radians(angle))
        middle = (1, foot + climb / 2, 8)
        for strand in (0, math.pi):
            for i in range(8):
                # Two turns over a block, so that the next one takes over where this one ends
                a, b = 0.62 * math.sin(strand + i * math.pi / 2 + 0.4), 0.62 * math.cos(strand + i * math.pi / 2 + 0.4)
                from_, to = -length / 2 + i * length / 8 - 0.1, -length / 2 + (i + 1) * length / 8 + 0.1
                out.append(box((1 + b - 0.65, middle[1] + a - 0.65, 8 - to), (1 + b + 0.65, middle[1] + a + 0.65, 8 - from_), "rail", cull=False,
                               turn=(middle, "x", round(angle, 3)) if climb else None, uv=[i * 2, strand and 8, i * 2 + 2, (strand and 8) + 2]))
        for z in (4, 12):
            out += baluster(1, z, low + 8, foot + climb * (1 - z / 16))
        return out

    def post(low, climb):
        """Where the railings of the west and of the north meet."""
        top = low + 15 + 8 * climb
        out = [box((0, low + 8, 0), (2, min(top + 1.2, 32), 2), "side", cull=False),
               box((-0.25, low + 8, -0.25), (2.25, low + 9, 2.25), "tread", cull=False, uv=[0, 0, 3, 3])]
        if top + 3 <= 32:
            out.append(box((-0.25, top + 1.2, -0.25), (2.25, top + 2, 2.25), "tread", cull=False, uv=[0, 0, 3, 3]))
            out.append(box((0.4, top + 2, 0.4), (1.6, top + 3, 1.6), "tread", cull=False, uv=[4, 0, 6, 2]))
        return out

    def baluster(x, z, low, high):
        """Turned: a foot, a thin shaft, a ring."""
        return [box((x - half, a, z - half), (x + half, b, z + half), "rail", ("north", "south", "west", "east", "up", "down"), cull=False)
                for half, a, b in ((0.8, low, low + 0.8), (0.45, low + 0.8, high), (0.7, (low + high) / 2 - 0.4, (low + high) / 2 + 0.4))]

    textures = {part: "silverwood_spiral_stair_" + part for part in ("tread", "side", "rail")}
    # Where a level railing meets one that climbs away from it, each takes half of the slope
    rails = {"flat": (0, 0), "right": (0, 1), "left": (1, 0), "right_low": (0, 0.5), "right_high": (0.5, 1), "left_low": (0.5, 0), "left_high": (1, 0.5)}
    posts = {"flat": 0, "half": 0.5, "high": 1}
    parts = []
    turns = {"west": 0, "north": 90, "east": 180, "south": 270}
    sides = list(turns)
    name = "silverwood_spiral_stair_"

    def part(which, y, when):
        apply = {"model": "witch_atelier:block/" + name + which}
        parts.append({"when": when, "apply": dict(apply, y=y) if y else apply})

    for half, low in ("bottom", 0), ("top", 8):
        model(f"{name}open_{half}", {k: v for k, v in textures.items() if k != "rail"}, step(low), "tread")
        for facing, y in ("north", 0), ("east", 90), ("south", 180), ("west", 270):
            part("open_" + half, y, {"facing": facing, "half": half})
        for kind, ends in rails.items():
            model(f"{name}rail_{kind}_{half}", {"rail": textures["rail"]}, rail(low, *ends), "rail")
        for kind, climb in posts.items():
            model(f"{name}post_{kind}_{half}", {k: v for k, v in textures.items() if k != "rail"}, post(low, climb), "tread")
        for i, side in enumerate(sides):
            y, right, across, left = turns[side], *(sides[(i + n) % 4] for n in (1, 2, 3))
            for kind, whens in {
                "right_high": [{side: "right", left: "flat"}],
                "right": [{side: "right", left: "none|left|right"}],
                "left_high": [{side: "left", right: "flat", across: "none|flat|left"}],
                "left": [{side: "left", right: "none|left|right"}, {side: "left", right: "flat", across: "right"}],
                "right_low": [{side: "flat", right: "right"}],
                "left_low": [{side: "flat", left: "left", right: "none|flat|left"}],
                "flat": [{side: "flat", left: "none|flat|right", right: "none|flat|left"}],
            }.items():
                for when in whens:
                    part(f"rail_{kind}_{half}", y, {"half": half, **when})
            for kind, whens in {
                "high": [{side: "right", right: "flat|left|right"}, {side: "flat|left", right: "left"}],
                "half": [{side: "flat", right: "right"}, {side: "left", right: "flat", across: "none|flat|left"}],
                "flat": [{side: "flat", right: "flat"}, {side: "left", right: "right"}, {side: "left", right: "flat", across: "right"}],
            }.items():
                for when in whens:
                    part(f"post_{kind}_{half}", y, {"half": half, **when})
    rows = ",\n".join("    " + json.dumps(row) for row in parts)
    (ASSETS / "blockstates/silverwood_spiral_stair.json").write_text('{\n  "multipart": [\n' + rows + "\n  ]\n}\n")

    # In the hand: a length of it, in the middle
    held = rail(0, 0, 0)
    for element in held:
        for at in element["from"], element["to"]:
            at[0], at[1] = round(at[0] + 7, 3), round(at[1] - 4, 3)
    model("../item/silverwood_railing", {"rail": textures["rail"]}, held, "rail")


vial_rack()
lattice_glass()
pen_rack()
pendant_lamp()
crate()
herb_bundle()
spiral_stair()
