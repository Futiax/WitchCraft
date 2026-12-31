#!/usr/bin/env python3
"""Draws the observer goggles: the item, and what is worn (the head of an armor texture)."""
from pathlib import Path
from PIL import Image

TEXTURES = Path(__file__).resolve().parent.parent / "src/main/resources/assets/witch_atelier/textures"
COLORS = {"s": "5b3a24", "S": "7a5233", "d": "7d5312", "g": "c9922e", "G": "f3cf6b", "b": "2f8fa8", "c": "6fd6e0", "w": "e6fdff"}

ITEM = """
................
................
................
................
s..............s
S.dgg......ggd.S
SdgGGg....gGGgdS
.gGbcGg..gGbcGg.
.gbbcwgGGgbbcwg.
.gbbccgddgbbccg.
.gbbbcg..gbbbcg.
.dgbbgd..dgbbgd.
..dggd....dggd..
................
................
................
"""
# Right side, front, left side and back of the head, 8 pixels each, from row 11
WORN = """
........dGGddGGd
SSSSSSSSgbwggbwgSSSSSSSSSSSSSSSS
ssssssssgbcggbcgssssssssssssssss
........dggddggd
"""


def draw(image, rows, left, top):
    for y, row in enumerate(rows.strip("\n").split("\n")):
        for x, code in enumerate(row):
            if code != "." and left + x < image.width:
                image.putpixel((left + x, top + y), tuple(bytes.fromhex(COLORS[code])) + (255,))


item = Image.new("RGBA", (16, 16))
draw(item, ITEM, 0, 0)
item.save(TEXTURES / "item/observer_goggles.png")
worn = Image.new("RGBA", (64, 32))
draw(worn, WORN, 0, 11)
worn.save(TEXTURES / "entity/equipment/humanoid/observer_goggles.png")
