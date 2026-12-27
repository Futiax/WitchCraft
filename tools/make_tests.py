#!/usr/bin/env python3
"""Writes the block-based game tests of the mod: one structure and one test instance each.

    python3 tools/make_tests.py

In game, `/test run witch_atelier:*` lays them all out and runs them; `./gradlew runGameTestServer` does it without a client.
They are made of vanilla test blocks and command blocks, so any of them can be opened, changed and run again by hand.

Coordinates are those of the arena: x 0 to 8, z 2 to 12, and y 0 is the ground. The console stands behind the wall at z 0:
START draws the seals and wakes the command blocks that watch, which set off ACCEPT or FAIL.
"""
import gzip
import json
import re
import shutil
import struct
from pathlib import Path

DATA = Path(__file__).resolve().parent.parent / "src/main/resources/data/witch_atelier"
VERSION = 5141
SIZE = (9, 10, 13)
STONE = "minecraft:smooth_stone"
DETECTOR = "witch_atelier:spell_detector"


# ---------------------------------------------------------------- NBT
class Byte(int):
    pass


def payload(value):
    if isinstance(value, (Byte, bool)):
        return 1, struct.pack(">b", value)
    if isinstance(value, int):
        return 3, struct.pack(">i", value)
    if isinstance(value, float):
        return 6, struct.pack(">d", value)
    if isinstance(value, str):
        raw = value.encode()
        return 8, struct.pack(">H", len(raw)) + raw
    if isinstance(value, (list, tuple)):
        items = [payload(v) for v in value]
        return 9, struct.pack(">bi", items[0][0] if items else 0, len(items)) + b"".join(raw for _, raw in items)
    out = b""
    for key, v in value.items():
        kind, raw = payload(v)
        out += struct.pack(">bH", kind, len(key)) + key.encode() + raw
    return 10, out + b"\0"


# ---------------------------------------------------------------- structures
def state(text):
    name, _, props = text.partition("[")
    out = {"id": name}
    if props:
        out["properties"] = dict(p.split("=") for p in props.rstrip("]").split(","))
    return out


class Arena:
    def __init__(self, ground):
        self.blocks = {}
        for x in range(9):
            for z in range(13):
                self.set((x, -1, z), STONE)
                self.set((x, 0, z), ground if z > 1 else STONE)
            for y in range(1, 6):
                self.set((x, y, 1), STONE)
        for x in range(1, 9):
            self.set((x, 2, 0), STONE)

    def set(self, at, block, nbt=None):
        self.blocks[at] = (block, nbt)

    def command(self, at, text, kind="command_block", facing="up", auto=False):
        # <x,y,z> in a command is a block of the arena, and <<x,y,z>> a point. Commands run from the middle of their block
        def near(m, middle=0.0):
            place = [float(v) for v in m.group(1).split(",")]
            return " ".join("~%g" % (p - a - middle) for p, a in zip(place, at))
        text = re.sub(r"<<back ([-\d.,]+)>>", lambda m: " ".join("~%g" % (a + 0.5 - float(v)) for v, a in zip(m.group(1).split(","), at)), text)
        text = re.sub(r"<<([-\d.,]+)>>", lambda m: near(m, 0.5), text)
        self.set(at, "minecraft:%s[facing=%s,conditional=false]" % (kind, facing),
                 {"id": "minecraft:command_block", "Command": re.sub(r"<([-\d.,]+)>", near, text), "auto": Byte(auto), "powered": Byte(0),
                  "conditionMet": Byte(1), "TrackOutput": Byte(1)})

    def test_block(self, at, mode, message=""):
        self.set(at, "minecraft:test_block[mode=%s]" % mode, {"id": "minecraft:test_block", "mode": mode, "message": message, "powered": Byte(0)})

    def save(self, path):
        palette, blocks = [], []
        for (x, y, z), (block, nbt) in self.blocks.items():
            if block not in palette:
                palette.append(block)
            entry = {"pos": [x, y + 1, z], "state": palette.index(block)}
            if nbt:
                entry["nbt"] = nbt
            blocks.append(entry)
        root = {"DataVersion": VERSION, "size": list(SIZE), "palette": [state(b) for b in palette], "blocks": blocks, "entities": []}
        path.write_bytes(gzip.compress(struct.pack(">bH", 10, 0) + payload(root)[1], mtime=0))


# ---------------------------------------------------------------- tests
TESTS = []


def run(condition, then):
    """After `positioned`, places count from there: go back before the end."""
    back = "".join(" positioned <<back %s>>" % at for at in re.findall(r"positioned <<([^>]+)>>", condition)[:1])
    return "execute %s%s run %s" % (condition, back, then)


def test(name, seals, accept, fail=None, message="", blocks=None, setup=(), ground=STONE, wait=0, ticks=600, blocked=()):
    """accept and fail are conditions of /execute. wait: tenths of 8 ticks between what is awaited and success, for what must not happen."""
    a = Arena(ground)
    for at, block in (blocks or {}).items():
        a.set(at, block)
    for at in blocked:
        a.test_block(at, "fail", message)
    a.test_block((0, 1, 0), "start")
    start = ["atelier seal %s %s" % (where, drawing) for where, drawing in seals] + list(setup)
    assert len(start) <= 5, name
    for i, text in enumerate(start):
        a.command((0, 1 + i, 1), text, "chain_command_block" if i else "command_block", auto=i > 0)
    a.command((0, 2, 0), "setblock <4,1,0> minecraft:redstone_block")
    # Several conditions: any of them will do, and then there is no room for a failure
    accept = [accept] if isinstance(accept, str) else accept
    assert len(accept) == 1 or not fail and len(accept) <= 4, name
    for at, condition in zip([(3, 1, 0), (4, 2, 0), (4, 1, 1), (5, 1, 0)], accept):
        a.command(at, run(condition, "setblock <1,3,0> minecraft:redstone_block"), "repeating_command_block")
    for i in range(wait):
        a.set((2 + i, 3, 0), "minecraft:repeater[facing=west,delay=4,locked=false,powered=false]")
    a.test_block((2 + wait, 3, 0), "accept")
    if fail:
        a.command((5, 1, 0), run(fail, "setblock <7,1,0> minecraft:redstone_block"), "repeating_command_block")
        a.test_block((8, 1, 0), "fail", message)
    TESTS.append((name, a, ticks))


MIDDLE = "<4,0,7> up"


def felt(at):
    return "if block <%s> %s[powered=true]" % (at, DETECTOR)


def all_tests():
    # ---- Collisions: over the seal, a room with a detector in it. Closed, nothing gets in. Without its floor, the spell does,
    # which shows that it reaches that far
    room = {(4, 4, 7): DETECTOR, (4, 3, 7): STONE, (3, 4, 7): STONE, (5, 4, 7): STONE, (4, 4, 6): STONE, (4, 4, 8): STONE, (4, 5, 7): STONE}
    for element in "fire", "water", "wind", "whorling_wind", "freezing", "lightning", "light", "smoke", "billow", "sand":
        drawing = [(MIDDLE, element + " 24 columns:inwards")]
        ground = "minecraft:sand" if element == "sand" else STONE
        test("closed_room_" + element, drawing, felt("4,1,7"), message="The spell went through the wall", ground=ground, wait=5,
             blocks=room | {(4, 1, 7): DETECTOR + "[open=true]"}, blocked=[(4, 5, 7)])
        test("open_room_" + element, drawing, felt("4,4,7"), ground=ground, blocks={at: b for at, b in room.items() if at != (4, 3, 7)})
    wall = {(0, y, z): STONE for y in range(1, 4) for z in range(6, 9)}
    jet = [("<0,2,7> east", "wind 24 columns:inwards")]
    test("jet_reaches", jet, felt("7,2,7"), blocks=wall | {(7, 2, 7): DETECTOR})
    test("jet_stops_at_wall", jet, felt("3,2,7"), message="The jet went through the wall", wait=5, blocked=[(8, 2, 7)],
         blocks=wall | {(6, y, z): STONE for y in range(1, 9) for z in range(2, 13)} | {(3, 2, 7): DETECTOR + "[open=true]", (7, 2, 7): DETECTOR})

    # ---- What the world answers
    door = "[facing=east,half=%s,hinge=left,open=false,powered=false]"
    test("wind_opens_door", [(MIDDLE, "wind 40")], "if block <6,1,7> minecraft:oak_door[open=true]",
         blocks={(6, 1, 7): "minecraft:oak_door" + door % "lower", (6, 2, 7): "minecraft:oak_door" + door % "upper"})
    test("wind_spares_iron_door", [(MIDDLE, "wind 40")], felt("3,1,7"), "if block <6,1,7> minecraft:iron_door[open=true]", "Wind opened an iron door", wait=5,
         blocks={(6, 1, 7): "minecraft:iron_door" + door % "lower", (6, 2, 7): "minecraft:iron_door" + door % "upper", (3, 1, 7): DETECTOR})
    test("wind_sweeps_leaves", [(MIDDLE, "wind 40")], "if block <5,1,7> minecraft:air", blocks={(5, 1, 7): "minecraft:leaf_litter[facing=north,segment_amount=2]"})
    test("water_makes_mud", [(MIDDLE, "water rain:inwards")], "if block <6,0,7> minecraft:mud", ground="minecraft:dirt", ticks=1600)
    test("water_fills_sponge", [(MIDDLE, "water 40")], "if block <5,1,7> minecraft:wet_sponge", blocks={(5, 1, 7): "minecraft:sponge"}, ticks=1200)
    test("water_puts_out_candle", [(MIDDLE, "water 40")], "if block <5,1,7> minecraft:candle[lit=false]", blocks={(5, 1, 7): "minecraft:candle[candles=1,lit=true,waterlogged=false]"})
    test("fire_lights_candle", [(MIDDLE, "fire 40")], "if block <5,1,7> minecraft:candle[lit=true]", blocks={(5, 1, 7): "minecraft:candle[candles=1,lit=false,waterlogged=false]"})
    test("frost_lays_snow", [(MIDDLE, "freezing 24 rain:inwards")], ["if block <%s> minecraft:snow" % at for at in ("6,1,7", "2,1,7", "4,1,9", "4,1,5")], ticks=1600)
    test("frost_freezes_water", [(MIDDLE, "freezing 40")], "unless block <5,0,7> minecraft:water", blocks={(5, 0, 7): "minecraft:water"})
    test("sand_wears_stone", [(MIDDLE, "sand 40")], "if block <5,1,7> minecraft:cobblestone", blocks={(5, 1, 7): "minecraft:stone"}, ground="minecraft:sand", ticks=1600)
    test("light_shines", [(MIDDLE, "light 24")], "if block <4,1,7> minecraft:light")
    test("cloud_carries", [(MIDDLE, "billow levitation:inwards")], "if block <5,3,8> witch_atelier:cloud")
    test("fire_cooks", [(MIDDLE, "fire 40")], "positioned <<4.5,1,7.5>> if items entity @e[type=item,distance=..4] contents minecraft:cooked_porkchop",
         setup=['summon item <<5.5,1.2,7.5>> {Item:{id:"minecraft:porkchop",count:1},Motion:[0d,0d,0d],NoGravity:1b}'], ticks=1200)
    test("lightning_draws_iron", [(MIDDLE, "lightning 60")], "positioned <<4.5,1,7.5>> if entity @e[type=item,distance=..1.6]",
         setup=['summon item <<7.5,1.2,7.5>> {Item:{id:"minecraft:iron_ingot",count:1},Motion:[0d,0d,0d],Age:-32768s}'])
    test("lightning_turns_pig", [(MIDDLE, "lightning 40")], "positioned <<4.5,1,7.5>> if entity @e[type=zombified_piglin,distance=..5]",
         setup=["summon pig <<5.5,1,7.5>> {NoAI:1b}"])

    # ---- Spells that meet
    pair = "<2,0,7> up", "<6,0,7> up"
    cow = "summon cow <<%s>> {NoAI:1b,NoGravity:1b}"
    test("steam_lifts", [(pair[0], "fire 40"), (pair[1], "water 40")], 'positioned <<4.5,1,7.5>> if entity @e[type=cow,distance=..4,nbt={active_effects:[{id:"minecraft:levitation"}]}]',
         setup=[cow % "4.5,1,7.5"])
    test("ice_wall", [(pair[0], "freezing 40"), (pair[1], "water 40")], "if block <4,1,7> minecraft:packed_ice")
    pond = {(x, 0, z): "minecraft:water" for x in range(9) for z in range(6, 9) if (x, z) != (6, 7)}
    test("lightning_runs_through_pond", [("<6,0,7> up", "lightning 15")], "positioned <<0.5,0,7.5>> if entity @e[type=cow,distance=..2,nbt=!{Health:10.0f}]",
         "positioned <<0.5,1,11.5>> if entity @e[type=cow,distance=..2,nbt=!{Health:10.0f}]", "The cow on dry land was struck",
         blocks=pond, setup=[cow % "0.5,0,7.5", cow % "0.5,1,11.5"])


all_tests()
for folder in (DATA / "structure/test", DATA / "test_instance"):
    shutil.rmtree(folder, ignore_errors=True)
    folder.mkdir(parents=True)
for name, arena, ticks in TESTS:
    arena.save(DATA / "structure/test" / (name + ".nbt"))
    (DATA / "test_instance" / (name + ".json")).write_text(json.dumps({
        "type": "minecraft:block_based", "environment": "minecraft:default", "structure": "witch_atelier:test/" + name, "max_ticks": ticks, "padding": 2}, indent=2) + "\n")
print(len(TESTS), "tests")
