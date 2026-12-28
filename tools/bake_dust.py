"""Draws the soft clouds of ground matter, in the shades of the cubes that spells of Earth throw (see SpellVisual).

    python3 tools/bake_dust.py
"""
import json
import random
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).parent.parent / "src/main/resources/assets/witch_atelier"
# Map colors of what a spell of Earth makes of each ground, as in EarthMatter.color
MATTERS = {"sand": 0xF7E9A3, "red_sand": 0xD87F33, "dirt": 0x976D4D, "gravel": 0x707070}
ALPHA = 175
HEIGHTS = [16, 13, 10, 8]
# Side of a cube, in pixels
CUBE = 4


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def texture(color, seed):
    ground = color >> 16 & 255, color >> 8 & 255, color & 255
    # Close to each other, so that a bed looks like one cloud
    shades = [mix(ground, (255, 255, 255), 0.14), mix(ground, (255, 255, 255), 0.07), ground, mix(ground, (0, 0, 0), 0.06)]
    hand = random.Random(seed)
    image = Image.new("RGBA", (16, 16))
    cells = 16 // CUBE
    # As many of each shade
    order = shades * (cells * cells // len(shades))
    hand.shuffle(order)
    for v in range(16):
        for u in range(16):
            image.putpixel((u, v), order[v // CUBE * cells + u // CUBE] + (ALPHA,))
    return image


def write(path, content):
    path.write_text(json.dumps(content, indent=2) + "\n")


for matter, color in MATTERS.items():
    texture(color, 7).save(ASSETS / f"textures/block/dust_cloud_{matter}.png")
    for sunk in range(len(HEIGHTS)):
        write(ASSETS / f"models/block/dust_cloud_{matter}_{sunk}.json", {"parent": f"witch_atelier:block/dust_cloud_{sunk}", "textures": {
            "all": {"force_translucent": True, "sprite": f"witch_atelier:block/dust_cloud_{matter}"}}})
for sunk, height in enumerate(HEIGHTS):
    # DustCloudBlock tells which sides are inside the cloud, and only sides with a cullface are asked for
    faces = {side: {"uv": [0, 16 - height, 16, 16], "texture": "#all", "cullface": side} for side in ("north", "south", "west", "east")}
    faces["up"] = {"uv": [0, 0, 16, 16], "texture": "#all"} | ({"cullface": "up"} if height == 16 else {})
    faces["down"] = {"uv": [0, 0, 16, 16], "texture": "#all", "cullface": "down"}
    write(ASSETS / f"models/block/dust_cloud_{sunk}.json", {"parent": "minecraft:block/block", "textures": {"particle": "#all"},
                                                             "elements": [{"from": [0, 0, 0], "to": [16, height, 16], "faces": faces}]})
