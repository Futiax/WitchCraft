#!/usr/bin/env python3
"""Writes the block-based game tests of the mod: one structure and one test instance each.

Two kinds: those that check themselves, and the stands under stand/, that wait for someone to look and press a button.

    python3 tools/make_tests.py

In game, `/test run witch_atelier:*` lays them all out and runs them; `./gradlew :testmap:runGameTestServer` does it without a client.
They are made of vanilla test blocks and command blocks, so any of them can be opened, changed and run again by hand.

Coordinates are those of the arena: x 0 to 8, z 2 to 12, and y 0 is the ground. The console stands behind the wall at z 0:
START draws the seals and wakes the command blocks that watch, which set off ACCEPT or FAIL.

`/atelier testmap <pos>` lays all of them out for good, each on its test instance block.
"""
import gzip
import json
import re
import shutil
import struct
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / "testmap/src/main/resources/data/witch_atelier"
CORE = ROOT / "src/main/java/com/witchatelier/core/magic/spell"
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


class Structure:
    def __init__(self, size, bottom):
        self.size, self.bottom = size, bottom
        self.blocks = {}
        self.entities = []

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
            entry = {"pos": [x, y - self.bottom, z], "state": palette.index(block)}
            if nbt:
                entry["nbt"] = nbt
            blocks.append(entry)
        root = {"DataVersion": VERSION, "size": list(self.size), "palette": [state(b) for b in palette], "blocks": blocks, "entities": self.entities}
        path.write_bytes(gzip.compress(struct.pack(">bH", 10, 0) + payload(root)[1], mtime=0))


class Arena(Structure):
    def __init__(self, ground):
        super().__init__(SIZE, -1)
        for x in range(9):
            for z in range(13):
                self.set((x, -1, z), STONE)
                self.set((x, 0, z), ground if z > 1 else STONE)
            for y in range(1, 6):
                self.set((x, y, 1), STONE)
        for x in range(1, 9):
            self.set((x, 2, 0), STONE)


# ---------------------------------------------------------------- tests
TESTS = []


def run(condition, then):
    """After `positioned`, places count from there: go back before the end."""
    back = "".join(" positioned <<back %s>>" % at for at in re.findall(r"positioned <<([^>]+)>>", condition)[:1])
    return "execute %s%s run %s" % (condition, back, then)


def test(name, seals, accept, fail=None, message="", blocks=None, setup=(), ground=STONE, wait=0, ticks=600, blocked=(), then=None):
    """accept and fail are conditions of /execute. wait: tenths of 8 ticks between what is awaited and success, for what must not happen.
    then: a command to repeat all along."""
    a = Arena(ground)
    for at, block in (blocks or {}).items():
        a.set(at, *([block] if isinstance(block, str) else block))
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
    if then:
        assert len(accept) < 3, name
        a.command((4, 1, 1), then, "repeating_command_block")
    for i in range(wait):
        a.set((2 + i, 3, 0), "minecraft:repeater[facing=west,delay=4,locked=false,powered=false]")
    a.test_block((2 + wait, 3, 0), "accept")
    if fail:
        a.command((5, 1, 0), run(fail, "setblock <7,1,0> minecraft:redstone_block"), "repeating_command_block")
        a.test_block((8, 1, 0), "fail", message)
    TESTS.append((name, a, ticks))


MIDDLE = "<4,0,7> up"


def waiting(condition, memory=12, block=DETECTOR):
    """A detector with a condition, as (block, nbt): lines joined by &, choices by |, ! for the contrary."""
    return block, {"id": DETECTOR, "condition": condition, "memory": memory}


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

    # ---- Detectors that wait for something precise
    fire, water, passing = (pair[0], "fire 40"), (pair[1], "water 40"), DETECTOR + "[open=true]"
    test("detector_wants_both", [fire, water], felt("4,1,7"), blocks={(4, 1, 7): waiting("fire & water")})
    test("detector_misses_one", [fire], felt("2,1,8"), felt("2,1,6"), "It did not wait for the water", wait=5,
         blocks={(2, 1, 8): waiting("fire & !water"), (2, 1, 6): waiting("fire & water")})
    test("detector_wants_either", [water], felt("6,1,8"), blocks={(6, 1, 8): waiting("fire | water & wets | burns & !crushes")})
    test("detector_tells_steam", [fire, water], felt("4,1,7"), blocks={(4, 1, 7): waiting("steams", block=passing)})
    test("detector_tells_carried_flames", [("<0,2,7> east", "wind 24 columns:inwards"), ("<3,0,7> up", "fire 40")], felt("7,2,7"), blocks=wall | {(7, 2, 7): waiting("blazes")})
    test("detector_tells_setting_water", [(pair[0], "freezing 40"), water], felt("4,1,7"), blocks={(4, 1, 7): waiting("sets", block=passing)})
    test("detector_tells_conduction", [(pair[0], "lightning 40"), water], felt("4,1,7"), blocks={(4, 1, 7): waiting("conducts", block=passing)})
    test("detector_tells_crushing", [(MIDDLE, "earth 40 crushing:inwards")], felt("4,-1,7"), felt("0,1,2"), "It felt a crushing from afar", wait=2,
         blocks={(4, -1, 7): waiting("earth & crushes", 1200), (0, 1, 2): waiting("crushes", 1200)})
    test("detector_remembers", [(MIDDLE, "light 24")], felt("5,1,7"), blocks={(5, 1, 7): waiting("light & water", 1200), (3, 1, 7): waiting("light")},
         then="execute %s run atelier seal %s water 24" % (felt("3,1,7"), MIDDLE))


# ---------------------------------------------------------------- stands
GROUND = 17
HEIGHT = 17
CONSOLE = 3
STANDS = []


class Stand(Structure):
    """A ground of 17 x 17 behind a console. Places are those of the ground: x and z 0 to 16, and y 0 is the ground itself."""

    def __init__(self, name, ground, *seals):
        super().__init__((GROUND, HEIGHT, GROUND + CONSOLE), 0)
        for x in range(GROUND):
            for z in range(-CONSOLE, GROUND):
                self.block(x, 0, z, ground if z >= 0 else "minecraft:polished_andesite")
        for x, mode in (6, "accept"), (12 - 8, "fail"):
            self.test_block((x, 1, 1), mode, "It does not look right" if mode == "fail" else "")
            self.set((x, 1, 0), "minecraft:stone_button[face=wall,facing=north,powered=false]")
        self.test_block((1, 1, 1), "start")
        # The game walls tests in with barriers: open them, and give the ground around back
        commands = ["fill <-1,-1,-1> <%d,0,%d> minecraft:grass_block replace minecraft:barrier" % (GROUND, GROUND + CONSOLE),
                    "fill <-1,1,-1> <%d,%d,%d> minecraft:air replace minecraft:barrier" % (GROUND, HEIGHT, GROUND + CONSOLE),
                    # Way down to the test instance block
                    "setblock <0,0,-1> minecraft:air"]
        # Climate changes spells: neither dry nor cold here, wherever the map was laid out
        commands.append("fillbiome <0,0,0> <%d,%d,%d> minecraft:plains" % (GROUND - 1, HEIGHT - 1, GROUND + CONSOLE - 1))
        for (x, y, z), face, drawing in seals:
            commands.append("atelier seal <%d,%d,%d> %s %s" % (x, y, z + CONSOLE, face, drawing))
        self.started = 0
        for text in commands:
            self.start(text)
        STANDS.append((name, self))

    def start(self, text):
        """One more command when the stand is run."""
        assert self.started < HEIGHT - 2
        self.command((1, 2 + self.started, 1), text, "chain_command_block" if self.started else "command_block", auto=self.started > 0)
        self.started += 1
        return self

    def give(self, item, count=1):
        """To whoever runs the stand, unless they still have some."""
        return self.start("execute as @p[distance=..24] unless items entity @s container.* %s run give @s %s %d" % (re.sub(r"\[.*", "", item), item, count))

    def block(self, x, y, z, block):
        self.set((x, y, z + CONSOLE), block)
        return self

    def fill(self, x, y, z, x2, y2, z2, block, hollow=False):
        for at in ((a, b, c) for a in range(x, x2 + 1) for b in range(y, y2 + 1) for c in range(z, z2 + 1)):
            if not hollow or at[0] in (x, x2) or at[1] in (y, y2) or at[2] in (z, z2):
                self.block(*at, block)
        return self

    def entity(self, kind, x, y, z, **nbt):
        at = [float(x), float(y), float(z + CONSOLE)]
        self.entities.append({"pos": at, "blockPos": [int(v) for v in at], "nbt": {"id": "minecraft:" + kind} | nbt})
        return self

    def item(self, kind, count, x, y, z, **nbt):
        # Neither picked up by whoever comes to look, nor gone after five minutes
        return self.entity("item", x, y, z, Item={"id": "minecraft:" + kind, "count": count} | nbt.pop("more", {}), PickupDelay=32767, Age=-32768, **nbt)


def up(drawing, x=8):
    return (x, 0, 8), "up", drawing


def ids(file, pattern):
    found = re.findall(pattern, (CORE / file).read_text())
    assert found, file
    return found


def all_stands():
    grass, still = "minecraft:grass_block", {"NoAI": Byte(1)}
    for name in "closed_box", "open_box":
        # As tight as the ring allows: the whirlwind would go well past the glass if nothing held it
        box = Stand(name, STONE, up("whorling_wind 45 dispersion:outwards")).fill(6, 1, 6, 10, 4, 10, "minecraft:glass", hollow=True)
        for x, z in [(x, z) for x in range(7, 10) for z in range(7, 10)]:
            del box.blocks[x, 1, z + CONSOLE]
        for x, z in (5, 8), (11, 8), (8, 5), (8, 11):
            # They stay lit for a minute, so that nothing goes unseen
            box.set((x, 1, z + CONSOLE), *waiting("whirls", 1200, DETECTOR + "[open=true]"))
        if name == "open_box":
            for y, z in [(y, z) for y in range(1, 4) for z in range(7, 10)]:
                del box.blocks[6, y, z + CONSOLE]
    Stand("detectors", STONE, up("fire 24 columns:inwards")).block(6, 1, 8, DETECTOR).block(10, 1, 8, DETECTOR).block(8, 3, 8, DETECTOR + "[open=true]").block(8, 5, 8, DETECTOR)
    several = Stand("conditions", STONE, up("fire 40", 6), up("water 40", 10))
    for x, condition in (11, "water & !fire"), (8, "steams"), (5, "fire & !water"):
        # Matters only mix where both get to: a solid one would keep them apart
        several.set((x, 1, 8 + CONSOLE), *waiting(condition, 100, DETECTOR + "[open=%s]" % str(condition == "steams").lower()))
    door = "minecraft:oak_door[facing=east,half=%s]"
    (Stand("wind", grass, up("wind 40")).block(10, 1, 8, door % "lower").block(10, 2, 8, door % "upper").block(6, 1, 8, "minecraft:oak_fence_gate[facing=west]")
     .block(8, 1, 6, "minecraft:bell[attachment=floor]").block(9, 1, 9, "minecraft:snow").block(7, 1, 9, "minecraft:leaf_litter[segment_amount=4]").block(8, 1, 10, "minecraft:iron_trapdoor"))
    (Stand("smoke", grass, up("smoke 40")).block(9, 1, 8, "minecraft:beehive[honey_level=5]").block(7, 1, 8, "minecraft:beehive[honey_level=5]")
     .give("minecraft:shears").give("minecraft:glass_bottle").entity("bee", 7, 2, 9).entity("bee", 9, 3, 7)
     .item("salmon", 3, 7.5, 1.3, 8.5, NoGravity=Byte(1)))
    Stand("mud", "minecraft:dirt", up("water rain:inwards")).block(10, 1, 8, "minecraft:sponge").block(6, 1, 8, "minecraft:dried_ghast")
    cloud = Stand("cloud", grass, up("billow levitation:inwards")).fill(8, 1, 11, 8, 3, 11, "minecraft:oak_log")
    for y in 1, 2, 3:
        cloud.block(8, y, 10, "minecraft:ladder[facing=north]")
    (Stand("undead", STONE, up("light 40")).fill(3, 7, 3, 13, 7, 13, STONE).entity("zombie", 10.5, 1, 8.5, **still).entity("skeleton", 6.5, 1, 8.5, **still)
     .entity("zombie", 8.5, 1, 10.5, equipment={"head": {"id": "minecraft:iron_helmet", "count": 1}}, **still))
    (Stand("lightning", STONE, up("lightning 60")).entity("pig", 10.5, 1, 8.5, **still).entity("villager", 6.5, 1, 8.5, **still).entity("creeper", 8.5, 1, 10.5, **still)
     .item("iron_ingot", 5, 11.5, 1.2, 10.5).item("gold_ingot", 5, 5.5, 1.2, 10.5))
    Stand("sand", "minecraft:sand", up("sand 40")).block(9, 1, 8, "minecraft:stone").block(7, 1, 8, "minecraft:stone_bricks").block(8, 1, 9, "minecraft:mossy_cobblestone")
    (Stand("mixed_ground", STONE, up("earth 40 partition:outwards")).fill(8, 0, 0, 16, 0, 16, "minecraft:sand").fill(0, 0, 9, 16, 0, 16, "minecraft:dirt"))
    Stand("sand_clouds", "minecraft:sand", up("sand 40", 4), up("sand 40 gathering:inwards", 12))
    # The same pillar twice, too far from the sand for the one that does not gather, and from the sandstone paths around the stand
    pillar = " ".join("columns:inwards@%d/8" % i for i in range(0, 8, 2))
    (Stand("gathering", STONE, up("sand 56 " + pillar, 4), up("sand 56 " + pillar + " " + " ".join("gathering:inwards@%d/8" % i for i in range(1, 8, 2)), 12))
     .fill(2, 0, 14, 14, 0, 14, "minecraft:sand")
     # There is sandstone under the map too
     .start("fill <0,-7,%d> <16,-1,%d> minecraft:oak_planks" % (CONSOLE, CONSOLE + 16)))

    Stand("rain_cloud", "minecraft:dirt", up("billow 40", 4), up("billow 40 gathering:inwards", 12))
    Stand("heavy_water", grass, up("water 40", 4), up("water 40 gathering:inwards", 12)).fill(16, 0, 0, 16, 0, 16, "minecraft:water")
    Stand("deep_snow", STONE, up("freezing 40", 4), up("freezing 40 gathering:inwards", 12))
    Stand("steam", STONE, up("fire 40", 6), up("water 40", 10))
    (Stand("blaze", grass, ((4, 2, 8), "east", "wind 24 columns:inwards"), up("fire 40", 7)).fill(4, 1, 7, 4, 3, 9, "minecraft:stone")
     .fill(13, 1, 6, 13, 3, 10, "minecraft:hay_block"))
    Stand("ice_wall", STONE, up("freezing 40", 6), up("water 40", 10))
    (Stand("pond", STONE, up("lightning 15")).fill(2, 0, 6, 14, 0, 10, "minecraft:water").block(8, 0, 8, STONE).entity("cow", 3.5, 0.2, 8.5, **still)
     .entity("cow", 3.5, 1, 13.5, **still))

    for name, drawing in ("fire", "fire 24 dispersion:outwards"), ("frost", "freezing 60"), ("lightning", "lightning 60"), ("water", "water 60"), ("wind", "wind 60"):
        stand = Stand("traces_" + name, grass, up(drawing))
        if name != "wind":
            (stand.fill(0, 0, 0, 8, 0, 8, "minecraft:stone").fill(9, 0, 0, 16, 0, 8, "minecraft:sand").fill(0, 0, 9, 8, 0, 16, "minecraft:dirt")
             .block(10, 1, 8, "minecraft:chest").block(6, 1, 8, "minecraft:ender_chest").block(8, 1, 10, "minecraft:barrel"))
    Stand("traces_wall", grass, up("fire 24 dispersion:outwards")).fill(11, 1, 2, 11, 5, 14, "minecraft:stone_bricks")
    for element in ids("SpellElement.java", r'(?m)^    [A-Z_]+\((.+)\)[,;]'):
        element = element.strip('"') if '"' in element else ids("../SymbolShapes.java", r'%s = "(\w+)"' % element.split(".")[1])[0]
        if element != "bearer":
            alone("element_" + element, element + " 40")
    for spell in ids("ReferenceSpell.java", r'(?m)^            (?:exact|partial)\("(\w+)"'):
        alone("spell_" + spell, "spell:" + spell)


def alone(name, drawing):
    """A single symbol or a known spell, with what it takes to see it at work."""
    still = {"NoAI": Byte(1)}
    ground = {"element_sand": "minecraft:sand", "spell_bed_of_sand": "minecraft:sand", "spell_wall_breaker": "minecraft:stone",
              "spell_integration": "minecraft:stone", "spell_boulder_stretch_rope": "minecraft:stone"}.get(name, "minecraft:grass_block")
    if name == "element_bridging":
        # From one platform to the other: it only builds over what is empty
        stand = Stand(name, ground, ((8, 4, 13), "up", drawing)).fill(6, 4, 1, 10, 4, 4, STONE).fill(6, 4, 11, 10, 4, 15, STONE)
        for x in 3, 4, 5:
            stand.fill(x, 1, 12, x, x - 2, 14, STONE).fill(x, x - 2, 12, x, x - 2, 14, "minecraft:stone_brick_stairs[facing=east]")
        return
    if name == "element_doorways":
        Stand(name, ground, up(drawing, 4), up(drawing, 12)).entity("chicken", 6.5, 1, 8.5)
        return
    if name == "spell_wall_floatglow_lamp":
        Stand(name, ground, ((8, 5, 10), "north", drawing)).fill(3, 1, 10, 13, 9, 10, STONE)
        return
    stand = Stand(name, ground, up({"element_guidance": "guidance 40 columns:outwards@2/4", "element_selection": "selection 40 levitation:inwards"}.get(name, drawing)))
    around = [(6, 8), (10, 8), (8, 6), (8, 10)]
    if name in ("element_fire", "spell_ring_of_fire", "spell_snugstone"):
        stand.block(6, 1, 8, "minecraft:candle[candles=3,lit=false]").block(10, 1, 8, "minecraft:snow[layers=2]").item("porkchop", 1, 8.5, 1.3, 10, NoGravity=Byte(1))
    elif name == "element_water":
        stand.block(6, 1, 8, "minecraft:candle[candles=3,lit=true]").block(10, 1, 8, "minecraft:cauldron").block(8, 0, 10, "minecraft:farmland[moisture=0]")
    elif name == "element_wind":
        stand.entity("pig", 9.5, 1, 8.5).block(6, 1, 8, "minecraft:leaf_litter[segment_amount=4]").block(8, 1, 10, "minecraft:candle[candles=3,lit=true]")
    elif name in ("element_whorling_wind", "spell_grasping_wind", "spell_grasping_wind_slanted", "spell_flying_puppet", "spell_billow_cluster"):
        near = [(7, 8), (9, 8), (8, 7), (8, 9)]
        for (x, z), kind in zip(near if name == "spell_flying_puppet" else around, ("feather", "paper", "stick", "apple")):
            stand.item(kind, 1, x + 0.5, 1.2, z + 0.5)
    elif name in ("element_light", "element_flickering_light", "element_concealment"):
        stand.entity("pig", 6.5, 1, 8.5, **still).entity("cow", 10.5, 1, 8.5, **still)
    elif name == "element_freezing":
        stand.fill(9, 0, 6, 11, 0, 10, "minecraft:water").block(6, 1, 8, "minecraft:candle[candles=3,lit=true]")
    elif name in ("element_purification", "spell_purify"):
        (stand.block(6, 1, 8, "minecraft:mossy_cobblestone").block(10, 1, 8, "minecraft:infested_stone")
         .item("poisonous_potato", 3, 8.5, 1.2, 10).item("rotten_flesh", 3, 7.5, 1.2, 9.5).item("diamond", 1, 9.5, 1.2, 9.5))
    elif name in ("element_aeriforms", "spell_bubble_carriage"):
        stand.fill(3, 1, 3, 13, 6, 13, "minecraft:glass", hollow=True).fill(4, 1, 4, 12, 5, 12, "minecraft:water")
        for x, z in [(x, z) for x in range(4, 13) for z in range(4, 13)]:
            del stand.blocks[x, 6, z + CONSOLE]
    elif name in ("element_wind_underfoot", "element_undulation", "spell_skysoaring", "spell_sylph_shoes", "spell_rising_platform"):
        stand.entity("pig", 8.5, 1, 8.5).entity("chicken", 7.5, 1, 8.5)
    elif name == "element_sand":
        stand.entity("pig", 7.5, 1, 8.5, **still)
    elif name == "element_lightning":
        for piece in "helmet", "chestplate", "leggings", "boots":
            stand.give("minecraft:iron_" + piece)
    elif name == "element_smoke":
        stand.entity("bee", 7, 2, 9).entity("bee", 9, 3, 7)
    elif name == "element_billow":
        stand.block(9, 1, 9, "minecraft:candle[candles=3,lit=true]")
    elif name == "element_sword":
        stand.entity("pig", 8.5, 1, 7.5, **still).block(9, 1, 8, "minecraft:cobweb")
        for x, z in (7, 8), (8, 9):
            stand.block(x, 0, z, "minecraft:farmland[moisture=7]").block(x, 1, z, "minecraft:wheat[age=7]")
    elif name in ("element_guidance", "element_calling"):
        for x, z in ((8, 8), (7, 9), (9, 9)) if name == "element_guidance" else ((2, 2), (14, 2), (2, 14), (14, 14)):
            stand.entity("cow", x + 0.5, 1, z + 0.5)
    elif name in ("element_repetition", "spell_repetition"):
        stand.fill(6, 1, 8, 6, 2, 8, "minecraft:stone_bricks").fill(10, 1, 8, 10, 2, 8, "minecraft:stone_bricks")
        stand.item("iron_sword", 1, 8.5, 1.2, 8.5, more={"components": {"minecraft:damage": 200}}).give('minecraft:iron_pickaxe[can_break={blocks:"minecraft:stone_bricks"}]')
    elif name == "spell_magic_cookpot":
        stand.set((8, 0, 8 + CONSOLE), "minecraft:barrel[facing=down]", {"id": "minecraft:barrel", "Items": [
            {"Slot": Byte(13), "id": "minecraft:iron_sword", "count": 1, "components": {"minecraft:damage": 200}}]})
    elif name in ("element_selection", "spell_borrowshade", "spell_expansion", "spell_reduction"):
        stand.entity("pig", 8.5, 1, 8.5, **({} if name == "element_selection" else still))
    elif name in ("element_rain_flipped", "spell_rainwarding"):
        stand.start("weather rain 45s")
    elif name.startswith("element_flower"):
        for x, z in around:
            stand.block(x, 0, z, "minecraft:farmland[moisture=0]").block(x, 1, z, "minecraft:wheat[age=0]")
    elif name == "spell_glowstone_path":
        stand.fill(7, 0, 1, 9, 0, 16, "minecraft:cobblestone")
    elif name == "spell_integration":
        stand.item("iron_sword", 1, 8.5, 1.2, 8.5).item("bow", 1, 9.2, 1.2, 8.5)
    elif name == "spell_wind_wall":
        stand.give("minecraft:snowball", 16)
    elif name == "spell_rainflinger":
        stand.block(6, 1, 8, "minecraft:candle[candles=3,lit=false]").block(10, 1, 8, "minecraft:snow[layers=2]").entity("pig", 9.5, 1, 9.5)


def instance(name, ticks, **more):
    path = DATA / "test_instance" / (name + ".json")
    path.parent.mkdir(exist_ok=True)
    path.write_text(json.dumps({"type": "minecraft:block_based", "environment": "minecraft:default", "structure": "witch_atelier:test/" + name, "max_ticks": ticks} | more, indent=2) + "\n")


all_tests()
all_stands()
for folder in (DATA / "structure/test", DATA / "test_instance"):
    shutil.rmtree(folder, ignore_errors=True)
    folder.mkdir(parents=True)
(DATA / "structure/test/stand").mkdir()
for name, arena, ticks in TESTS:
    arena.save(DATA / "structure/test" / (name + ".nbt"))
    instance(name, ticks, padding=2)
for name, stand in STANDS:
    stand.save(DATA / "structure/test/stand" / (name + ".nbt"))
    # An hour to make up one's mind. manual_only: neither the server nor /test run witch_atelier:* waits for them
    instance("stand/" + name, 72000, manual_only=True, sky_access=True)
print(len(TESTS), "tests,", len(STANDS), "stands")
