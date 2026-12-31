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
    then: a command to repeat all along, or two."""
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
    then = [then] if isinstance(then, str) else then or []
    assert len(accept) + len(then) <= 4 and len(then) <= 2 and (not then or len(accept) < 3), name
    for at, text in zip([(4, 1, 1), (4, 2, 0)], then):
        a.command(at, text, "repeating_command_block")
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

    # ---- Through what conducts, see data_maps/block/matter.json
    candle = "minecraft:candle[candles=1,lit=false,waterlogged=false]"
    lit = "if block <%s> minecraft:candle[lit=true]"
    bar = lambda x, metal, end: {(x, 1, z): metal for z in range(4, end + 1)}
    hearth = [("<4,0,4> up", "fire 40")]
    copper, iron = "minecraft:copper_block", "minecraft:iron_block"
    strips = {(x, 0, z): copper for x in range(9) for z in (6, 7, 8, 11) if (x, z) != (6, 7)}
    test("lightning_runs_through_copper", [("<6,0,7> up", "lightning 15")], "positioned <<0.5,1,7.5>> if entity @e[type=cow,distance=..2,nbt=!{Health:10.0f}]",
         "positioned <<0.5,1,11.5>> if entity @e[type=cow,distance=..2,nbt=!{Health:10.0f}]", "The cow on the other piece of copper was struck", wait=5,
         blocks=strips, setup=[cow % "0.5,1,7.5", cow % "0.5,1,11.5"])
    test("copper_carries_frost", [("<4,0,4> up", "freezing 40")], "if block <5,0,11> minecraft:ice", "if block <3,0,11> minecraft:ice", "Water froze without copper", wait=5, ticks=1200,
         blocks=bar(5, copper, 11) | bar(3, STONE, 11) | {(5, 0, 11): "minecraft:water", (3, 0, 11): "minecraft:water"})

    # Husks do not mind the sun. Same copper, as hot, under both
    husk = 'summon husk <<%s>> {NoAI:1b,Silent:1b,Tags:["%s"],equipment:{feet:{id:"minecraft:%s_boots",count:1%s}}}'
    hurt = "if entity @e[type=husk,tag=%s,distance=..16,nbt=!{Health:20.0f}]"
    test("leather_boots_keep_heat_out", hearth, hurt % "iron", hurt % "leather", "Hot copper burnt through leather boots", wait=5, ticks=1200,
         blocks=bar(5, copper, 11) | bar(3, copper, 11), setup=[husk % ("3.5,2,11.5", "iron", "iron", ""), husk % ("5.5,2,11.5", "leather", "leather", "")])
    protected = ',components:{"minecraft:enchantments":{"minecraft:fire_protection":4}}'
    test("fire_protection_insulates", hearth, hurt % "plain", hurt % "protected", "Hot copper burnt through Fire Protection", wait=5, ticks=1200,
         blocks=bar(5, copper, 10) | bar(3, copper, 10), setup=[husk % ("3.5,2,8.5", "plain", "leather", ""), husk % ("5.5,2,8.5", "protected", "leather", protected)])

    # What /atelier debug tells, as a score
    scores = ["scoreboard objectives add witch_atelier_debug dummy"]
    reading = lambda name, at, what: "execute store result score $%s witch_atelier_debug run atelier debug <%s> %s" % (name, at, what)
    told = lambda name, wanted: "if score $%s witch_atelier_debug matches %s" % (name, wanted)
    # Both strips get hot enough to light a candle, one sooner: what they reach tells them apart, not who is first.
    # Run again, a test starts hot: its last spell still burns
    for name, other, most, message, under in (("copper_carries_heat", iron, 590, "Iron carried as much heat as copper", {}),
                                              ("water_cools_copper", copper, 400, "Water did not cool the copper", {(3, 0, z): "minecraft:water" for z in range(6, 11)})):
        test(name, hearth, told(name, "610.."), told(name + "_other", "%d.." % most), message, wait=5, ticks=1200, blocks=bar(5, copper, 10) | bar(3, other, 10) | under,
             setup=scores + ["scoreboard players set $%s witch_atelier_debug 0" % score for score in (name, name + "_other")],
             then=[reading(name, "5,1,10", "temperature"), reading(name + "_other", "3,1,10", "temperature")])
    test("debug_tells_heat", hearth, told("heat", "200..900"), blocks=bar(5, copper, 10), setup=scores, then=reading("heat", "5,1,10", "temperature"), ticks=1200)
    test("debug_tells_cold", [("<4,0,4> up", "freezing 40")], told("cold", "..10"), blocks=bar(5, copper, 10), setup=scores, then=reading("cold", "5,1,10", "temperature"), ticks=1200)
    test("debug_tells_no_heat", hearth, told("no_heat", "20"), told("no_heat", "21.."), "Stone carried heat", wait=5, blocks=bar(5, STONE, 10), setup=scores,
         then=reading("no_heat", "5,1,10", "temperature"))
    test("debug_tells_heat_of_stone_in_flames", hearth, told("flames", "200.."), blocks=bar(5, STONE, 10), setup=scores, then=reading("flames", "5,1,4", "temperature"))
    # What it resists gives off heat. The other strip is not touched
    test("lightning_heats_iron", [("<6,0,7> up", "lightning 15")], told("joule", "60.."), blocks={at: iron for at in strips}, setup=scores, then=reading("joule", "0,0,7", "temperature"), ticks=1200)
    test("lightning_heats_nothing_else", [("<6,0,7> up", "lightning 15")], told("no_joule", "20"), told("no_joule", "21.."), "The other piece of iron got warm", wait=5,
         blocks={at: iron for at in strips}, setup=scores, then=reading("no_joule", "0,0,11", "temperature"))
    for quantity in "current", "voltage", "power":
        test("debug_tells_" + quantity, [("<6,0,7> up", "lightning 15")], told(quantity, "1.."), blocks=strips, setup=scores, then=reading(quantity, "0,0,7", quantity))
    test("debug_tells_no_current", [("<6,0,7> up", "lightning 15")], told("no_current", "0"), told("no_current", "1.."), "The other piece of copper was struck", wait=5, blocks=strips, setup=scores,
         then=reading("no_current", "0,0,11", "current"))

    goggles = "witch_atelier:observer_goggles"
    test("goggles_go_on_the_head", [(MIDDLE, "light")], "if items entity @e[type=armor_stand,distance=..8] armor.head " + goggles,
         setup=["summon armor_stand <2,1,4>", "item replace entity @e[type=armor_stand,distance=..8] armor.head with " + goggles])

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
# Of the measures
SCORES = "witch_atelier"
STORAGE = "witch_atelier:stands"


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
        # They would tell each tick what they measure
        commands.append("gamerule command_block_output false")
        commands.append("fillbiome <0,0,0> <%d,%d,%d> minecraft:plains" % (GROUND - 1, HEIGHT - 1, GROUND + CONSOLE - 1))
        for (x, y, z), face, drawing in seals:
            commands.append("atelier seal <%d,%d,%d> %s %s" % (x, y, z + CONSOLE, face, drawing))
        self.name, self.started = name, 0
        self.values, self.checks, self.nevers, self.later = [], [], [], []
        self.within, self.complete = 0, False
        for text in commands:
            self.start(text)
        STANDS.append((name, self))

    def start(self, text):
        """One more command when the stand is run."""
        assert self.started < HEIGHT - 2
        self.command((1, 2 + self.started, 1), text, "chain_command_block" if self.started else "command_block", auto=self.started > 0)
        self.started += 1
        return self

    # ---- What the stand measures by itself. Places are those of the ground, and {name} is a value
    # ({name!} after < or >)

    def value(self, name, command):
        """A number to compare in the conditions, from the result of a command."""
        self.values.append((name, command))
        return self

    def count(self, name, a, b, block):
        return self.value(name, "atelier count <%s> <%s> %s" % (a, b, block))

    def see(self, what, condition):
        """A condition of /execute that must come true, at any time."""
        self.checks.append((what, condition))
        return self

    def never(self, what, condition):
        self.nevers.append((what, condition))
        return self

    def at(self, tick, command):
        self.later.append((tick, command))
        return self

    def measure(self, within=600, hold=0, complete=True):
        """within: ticks before it is a failure. hold: ticks to wait for what must not happen.
        complete: nothing is left for eyes to judge, so the stand gives its own verdict."""
        # Without a spell, it must not succeed
        assert self.checks, self.name
        self.within, self.complete = within, complete
        # An animal that walks around would get there without any spell. Those that are called do walk
        measures_speed = any("movement_speed" in text for _, text in self.values)
        looked = "" if measures_speed or self.name == "element_calling" else " ".join(text for _, text in self.checks + self.nevers if "positioned" in text)
        for entity in self.entities:
            kind = entity["nbt"]["id"].removeprefix("minecraft:")
            if "PersistenceRequired" in entity["nbt"] and re.search(r"type=(minecraft:)?%s\b" % kind, looked):
                entity["nbt"].setdefault("attributes", []).append({"id": "minecraft:movement_speed", "base": 0.0})
        score = lambda name: "score $%s.%s %s" % (self.name, name, SCORES)
        told = lambda name: "data storage %s %s.%s" % (STORAGE, self.name, name)
        fill = lambda text: re.sub(r"<([-\d.]+,[-\d.]+),([-\d.]+)>", lambda m: "<%s,%g>" % (m.group(1), float(m.group(2)) + CONSOLE),
                                   re.sub(r"\{(\w+)(!?)\}", lambda m: score(m.group(1))[6 if m.group(2) else 0:], text))
        first = ["scoreboard players add $%s.t %s 1" % (self.name, SCORES), "execute if %s matches 1 run setblock <15,2,1> minecraft:light_blue_concrete" % score("t")]
        first += ["execute if %s matches %d run %s" % (score("t"), tick, fill(command)) for tick, command in self.later]
        first += ["execute store result %s run %s" % (score(name), fill(command)) for name, command in self.values]
        first += ["execute %s run data modify storage %s %s.c%d set value 1b" % (fill(condition), STORAGE, self.name, i) for i, (_, condition) in enumerate(self.checks)]
        second = ["execute if %s matches %d.. unless %s run data modify block <10,1,2> message set value %s" % (score("t"), within, told("c%d" % i), json.dumps("Measured, but not seen: " + what))
                  for i, (what, _) in enumerate(self.checks)]
        second += ["execute %s run data modify block <10,1,2> message set value %s" % (fill(condition), json.dumps("Measured, but wrong: " + what)) for what, condition in self.nevers]
        second += ['execute unless data block <10,1,2> {message:""} run data modify storage %s %s.wrong set value 1b' % (STORAGE, self.name),
                   "execute if %s run setblock <15,2,1> minecraft:red_concrete" % told("wrong"),
                   "execute if %s run setblock <10,2,2> minecraft:redstone_block" % told("wrong"),
                   "execute if %s run setblock <15,1,1> minecraft:air" % told("wrong")]
        done = "execute unless %s if %s matches %d..%s run " % (told("wrong"), score("t"), max(hold, 1), "".join(" if " + told("c%d" % i) for i in range(len(self.checks))))
        second += [done + "setblock <15,2,1> minecraft:lime_concrete"] + ([done + "setblock <12,2,2> minecraft:redstone_block"] if self.complete else []) + [done + "setblock <15,1,1> minecraft:air"]
        for x, commands in (14, first), (16, second):
            assert len(commands) < HEIGHT, (self.name, len(commands))
            for i, text in enumerate(commands):
                self.command((x, 1 + i, 1), text, "chain_command_block" if i else "repeating_command_block", auto=i > 0)
        self.test_block((12, 1, 2), "accept", "Measured")
        self.test_block((10, 1, 2), "fail")
        self.set((15, 2, 1), "minecraft:yellow_concrete")
        self.start("scoreboard objectives add %s dummy" % SCORES)
        self.start("scoreboard players set $%s.t %s 0" % (self.name, SCORES))
        self.start("data remove storage %s %s" % (STORAGE, self.name))
        # Spells rest when nobody is around
        self.start("summon armor_stand <<8.5,1,1.5>> {Marker:1b,Invisible:1b}")
        self.start("setblock <15,1,1> minecraft:redstone_block")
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
        if kind != "item":
            # Monsters vanish as soon as every player is far away
            nbt = {"PersistenceRequired": Byte(1)} | nbt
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
     .item("salmon", 3, 8.5, 1.3, 10, NoGravity=Byte(1)))
    Stand("mud", "minecraft:dirt", up("water rain:inwards")).block(10, 1, 8, "minecraft:sponge").block(6, 1, 8, "minecraft:dried_ghast")
    cloud = Stand("cloud", grass, up("billow levitation:inwards")).fill(8, 1, 11, 8, 3, 11, "minecraft:oak_log")
    for y in 1, 2, 3:
        cloud.block(8, y, 10, "minecraft:ladder[facing=north]")
    (Stand("undead", STONE, up("light 40")).fill(3, 7, 3, 13, 7, 13, STONE).entity("zombie", 10.5, 1, 8.5, **still).entity("skeleton", 6.5, 1, 8.5, **still)
     .entity("zombie", 8.5, 1, 10.5, equipment={"head": {"id": "minecraft:iron_helmet", "count": 1}}, **still))
    (Stand("lightning", STONE, up("lightning 60")).entity("pig", 10.5, 1, 8.5, **still).entity("villager", 6.5, 1, 8.5, **still).entity("creeper", 8.5, 1, 10.5, attributes=[{"id": "minecraft:max_health", "base": 1000.0}], Health=1000.0, **still)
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

    held = " ".join("%s:inwards@%d/8" % ("binding", i) for i in range(1, 8, 2))
    # Sand that stands as it is, and gravel that falls into bound water
    Stand("binding", "minecraft:sand", up("sand 56 " + pillar, 4), up("sand 56 " + pillar + " " + held, 12), ((8, 0, 13), "up", "water 56 " + pillar + " " + held))
    # Around someone, and over what the seal is drawn on when nobody is there
    wrapped = Stand("envelopment", STONE, up("fire 48 envelopment:inwards", 4), ((12, 3, 8), "up", "water 56 envelopment:inwards")).fill(10, 1, 6, 14, 3, 10, STONE)
    wrapped.entity("cow", 4.5, 1, 8.5, **still).entity("pig", 6.1, 1, 8.5, **still)
    wrapped.set((10, 2, 8 + CONSOLE), *waiting("water", 1200))

    Stand("rain_cloud", "minecraft:dirt", up("billow 40", 4), up("billow 40 gathering:inwards", 12))
    Stand("heavy_water", grass, up("water 40", 4), up("water 40 gathering:inwards", 12)).fill(16, 0, 0, 16, 0, 16, "minecraft:water")
    Stand("deep_snow", STONE, up("freezing 40", 4), up("freezing 40 gathering:inwards", 12))
    Stand("steam", STONE, up("fire 40", 6), up("water 40", 10))
    (Stand("blaze", grass, ((4, 2, 8), "east", "wind 24 columns:inwards"), up("fire 40", 7)).fill(4, 1, 7, 4, 3, 9, "minecraft:stone")
     .fill(13, 1, 6, 13, 3, 10, "minecraft:hay_block"))
    Stand("ice_wall", STONE, up("freezing 40", 6), up("water 40", 10))
    (Stand("pond", STONE, up("lightning 15")).fill(2, 0, 6, 14, 0, 10, "minecraft:water").block(8, 0, 8, STONE).entity("cow", 3.5, 0.2, 8.5, **still)
     .entity("cow", 3.5, 1, 13.5, **still))

    (Stand("conduction", STONE, ((8, 0, 5), "up", "fire 40")).fill(9, 1, 5, 9, 1, 14, "minecraft:copper_block").fill(7, 1, 5, 7, 1, 14, "minecraft:iron_block")
     .block(9, 1, 15, "minecraft:candle[candles=3,lit=false]").block(7, 1, 15, "minecraft:candle[candles=3,lit=false]"))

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
    furniture()
    attire()


def furniture():
    """No spell: the blocks of the workshops, to be looked at. Consoles are to the north, and so is their front."""
    wood, mod = "minecraft:dark_oak_planks", "witch_atelier:"
    stand = Stand("furniture", "minecraft:oak_planks").fill(1, 1, 12, 15, 5, 12, wood).fill(1, 5, 9, 15, 5, 11, wood)
    inks = [
        mod + "magic_ink", mod + "azuremoon_ink", mod + "crimson_ink",
        mod + "verdant_ink", mod + "luminous_ink", mod + "gilded_ink",
        mod + "amethyst_ink", mod + "amber_honey_ink", "minecraft:glass_bottle",
    ]

    def rack_nbt(slots):
        return {
            "id": mod + "apothecary_vial_rack",
            "Items": [{"Slot": Byte(s), "id": inks[(s + len(slots)) % len(inks)], "count": 1} for s in slots],
            "last_interacted_slot": slots[-1] if slots else -1,
        }

    patterns = [[], [1, 4], [0, 2, 4, 7], [0, 1, 2, 3, 5, 6, 8], list(range(9))]
    for col, slots in enumerate(patterns):
        stand.set((2 + col, 1 + col % 2, 11 + CONSOLE), mod + "apothecary_vial_rack[facing=north]", rack_nbt(slots))
        stand.set((2 + col, 2 - col % 2, 11 + CONSOLE), mod + "apothecary_vial_rack[facing=north]", rack_nbt(list(range(9))))
    stand.give(mod + "azuremoon_ink").give(mod + "crimson_ink")
    for x in 8, 9:
        stand.block(x, 2, 11, mod + "pen_display_rack[facing=north]")
    for variant in range(3):
        stand.block(11 + variant, 1, 10, mod + "market_spice_crate[facing=north,variant=%d]" % variant)
    # Each of its sides, the way it is turned in a town
    for at, facing in ((3, 5), "west"), ((4, 4), "north"), ((5, 5), "east"), ((4, 6), "south"):
        stand.block(at[0], 1, at[1], mod + "market_spice_crate[facing=%s,variant=0]" % facing)
    for x in 4, 8:
        stand.block(x, 4, 10, mod + "atelier_pendant_lamp[extended=false]").block(x + 2, 4, 10, mod + "dried_herb_bundle")
    stand.block(12, 5, 10, "minecraft:dark_oak_slab[type=top]").block(12, 4, 10, mod + "atelier_pendant_lamp[extended=true]").block(14, 4, 10, mod + "dried_herb_bundle")
    stand.fill(9, 1, 5, 13, 4, 5, mod + "atelier_lattice_glass")


def attire():
    """What mages wear, in several dyes, and to be tried on. Behind, stairs around a trunk as in the shop."""
    stand = Stand("attire", "minecraft:oak_planks")
    for i, (cloth, legs, boots) in enumerate(((0xF2ECE1, 0xDFD5C5, 0x4A3A2E), (0x3F8F8E, 0x5A4C46, 0x4A3A2E), (0x6D2E46, 0x4A2535, 0x3A2622), (0x263455, 0x1C253B, 0x2B231E))):
        worn = {slot: {"id": "witch_atelier:mage_" + piece, "count": 1, "components": {"minecraft:dyed_color": dye}}
                for slot, piece, dye in (("head", "hat", cloth), ("chest", "robe", cloth), ("legs", "leggings", legs), ("feet", "boots", boots))}
        stand.entity("armor_stand", 3.5 + 3 * i, 1, 5.5, equipment=worn, ShowArms=Byte(1), Rotation=[180.0, 0.0])
    for piece in "hat", "robe", "leggings", "boots":
        stand.give("witch_atelier:mage_" + piece)
    stand.fill(7, 1, 11, 9, 8, 13, "witch_atelier:silverwood_log[axis=y]")
    around = [(-2, z, "north") for z in (1, 0, -1)] + [(x, -2, "east") for x in range(-1, 2)] + [(2, z, "south") for z in range(-1, 2)]
    corners = {3: (-2, -2, "north"), 7: (2, -2, "east")}
    path = around[:3] + [corners[3]] + around[3:6] + [corners[7]] + around[6:]
    for step, (x, z, facing) in enumerate(path):
        # The railing is on the outside, on the left of who climbs, and ahead too where the stairs turn
        outside = {"north": "west", "east": "north", "south": "east"}[facing]
        rails = "" if step in (0, len(path) - 1) else ",%s=flat,%s=right" % (outside, facing) if step in corners else ",%s=right" % outside
        stand.block(8 + x, 1 + step // 2, 12 + z, "witch_atelier:silverwood_spiral_stair[facing=%s,half=%s%s]" % (facing, "top" if step % 2 else "bottom", rails))


def by(kind, place, reach, more=""):
    """A condition: such an entity is there."""
    return "positioned <<%s>> if entity @e[type=%s,distance=..%s%s]" % (place, kind, reach, more and "," + more)


def has(effect):
    return 'nbt={active_effects:[{id:"minecraft:%s"}]}' % effect


def item(kind):
    return 'nbt={Item:{id:"minecraft:%s"}}' % kind


def measures():
    """What commands can check on each stand."""
    s = dict(STANDS)
    middle = "8.5,1,8.5"
    block = lambda at, what: "if block <%s> minecraft:%s" % (at, what)
    lit = lambda at: "if block <%s> %s[powered=true]" % (at, DETECTOR)
    speed = lambda kind, at: "execute positioned <<%s>> run attribute @e[type=%s,distance=..2,limit=1,sort=nearest] minecraft:movement_speed get 10000" % (at, kind)
    still = {"NoAI": Byte(1)}
    grown = lambda stand: stand.count("young", "5,1,5", "11,1,11", "minecraft:wheat[age=0]").see("the wheat grows", "if {young} matches ..3")
    glows = lambda stand: stand.see("the pig glows", by("pig", middle, 5, has("glowing"))).see("the cow glows", by("cow", middle, 5, has("glowing")))
    shines = lambda stand, what="light": stand.count("lights", "0,1,0", "16,14,16", "minecraft:light").see(what, "if {lights} matches 1..")
    lifted = lambda stand, kind="pig": stand.see("the %s is lifted" % kind, by(kind, "8.5,5.2,8.5", 3.5))

    for x, z in (5, 8), (11, 8), (8, 5), (8, 11):
        s["closed_box"].never("the whirlwind went through the glass", lit("%d,1,%d" % (x, z)))
        if x != 5:
            s["open_box"].never("the whirlwind went through the glass", lit("%d,1,%d" % (x, z)))
    (s["closed_box"].item("feather", 1, 7.5, 1.1, 7.5).see("the whirlwind takes the feather", "if {t} matches 40.. positioned <<7.5,1.1,7.5>> unless entity @e[type=item,distance=..0.7]")
     .measure(hold=200))
    s["open_box"].see("the whirlwind comes out", lit("5,1,8")).measure(hold=200)
    for at in "8,3,8", "8,5,8":
        s["detectors"].see("detector at " + at, lit(at))
    s["detectors"].measure()
    for what, x in ("water without fire", 11), ("steam", 8), ("fire without water", 5):
        s["conditions"].see(what, lit("%d,1,8" % x))
    s["conditions"].measure()
    (s["wind"].see("the door opens", block("10,1,8", "oak_door[open=true]")).see("the gate opens", block("6,1,8", "oak_fence_gate[open=true]"))
     .see("the snow leaves", block("9,1,9", "air")).see("the leaves leave", block("7,1,9", "air")).never("the iron trapdoor opened", block("8,1,10", "iron_trapdoor[open=true]")).measure(hold=100))
    s["smoke"].see("the salmon is smoked", by("item", "8.5,1.3,10", 3, item("cooked_salmon"))).measure(1200, complete=False)
    (s["mud"].count("mud", "0,0,0", "16,0,16", "minecraft:mud").see("the ground turns to mud", "if {mud} matches 3..").see("the sponge fills", block("10,1,8", "wet_sponge"))
     .see("the dried ghast wakes up", "unless " + block("6,1,8", "dried_ghast[hydration=0]")[3:]).measure(2400))
    (s["cloud"].see("the cloud forms", "if block <8,3,8> witch_atelier:cloud").at(160, "summon pig <<8.5,14,8.5>> {NoAI:0b}")
     .see("it holds a pig", by("pig", "8.5,4,8.5", 0.9, "nbt={OnGround:1b}")).never("the pig was hurt", by("pig", middle, 14, "nbt=!{Health:10.0f}")).measure(hold=260))
    (s["undead"].see("the zombie burns", "positioned <<10.5,1,8.5>> unless entity @e[type=zombie,distance=..1,nbt={Health:20.0f}]")
     .see("the skeleton burns", "positioned <<6.5,1,8.5>> unless entity @e[type=skeleton,distance=..1,nbt={Health:20.0f}]")
     .value("helmet", 'execute positioned <<8.5,1,10.5>> run data get entity @e[type=zombie,distance=..1,limit=1] equipment.head.components."minecraft:damage"')
     .see("the helmet wears out", "if {helmet} matches 1..").measure())
    (s["lightning"].see("the pig changes", by("zombified_piglin", middle, 6)).see("the villager changes", by("witch", middle, 6)).see("the creeper is charged", by("creeper", middle, 6, "nbt={powered:1b}"))
     .see("iron comes closer", by("item", middle, 2.5, item("iron_ingot"))).never("gold came closer", by("item", middle, 2.5, item("gold_ingot"))).measure(hold=200))
    (s["sand"].see("stone is worn", block("9,1,8", "cobblestone")).see("bricks crack", block("7,1,8", "cracked_stone_bricks")).see("moss goes", block("8,1,9", "cobblestone")).measure(2400))
    for kind in "smooth_stone", "sandstone", "dirt":
        s["mixed_ground"].count(kind, "4,1,4", "12,8,12", "minecraft:" + kind).see(kind + " in the wall", "if {%s} matches 1.." % kind)
    s["mixed_ground"].measure()
    for name in "sand_clouds", "heavy_water":
        stand = s[name].entity("cow", 4.5, 1, 8.5, **still).entity("cow", 12.5, 1, 8.5, **still)
        stand.value("plain", speed("cow", "4.5,1,8.5")).value("gathered", speed("cow", "12.5,1,8.5"))
        stand.see("slowed down much more with Gathering", "if {gathered} < {plain!} " + by("cow", "12.5,1,8.5", 2)).measure()
    s["gathering"].see("the pillar with Gathering", block("12,4,8", "sandstone")).never("sandstone without Gathering", block("4,1,8", "sandstone")).measure(hold=200)
    (s["binding"].see("sand is packed to stand without Binding", block("4,4,8", "sandstone")).see("bound, it stands as it is", block("12,4,8", "sand"))
     .at(120, 'summon falling_block <<8.5,12,13.5>> {BlockState:{id:"minecraft:gravel"},Time:1}').count("gravel", "7,3,12", "9,14,14", "minecraft:gravel")
     .see("gravel sticks in bound water", "if {gravel} matches 1..").measure(hold=300))
    (s["envelopment"].see("fire around the cow burns the pig next to it", "positioned <<6.1,1,8.5>> unless entity @e[type=pig,distance=..1,nbt={Health:10.0f}]")
     .see("water runs down the side of the stone", lit("10,2,8")).never("the cow was burnt", by("cow", "4.5,1,8.5", 1.5, "nbt=!{Health:10.0f}")).measure(hold=200))
    (s["rain_cloud"].count("mud", "9,0,0", "16,0,16", "minecraft:mud").count("other", "0,0,0", "7,0,16", "minecraft:mud").see("mud under the cloud with Gathering", "if {mud} matches 1..")
     .never("mud under the other cloud", "if {other} matches 1..").measure(1200, hold=400))
    (s["deep_snow"].count("deep", "9,1,0", "16,1,16", "minecraft:snow[layers=4]").count("other", "0,1,0", "7,1,16", "minecraft:snow[layers=4]")
     .see("deep snow with Gathering", "if {deep} matches 1..").never("snow as deep without it", "if {other} matches 1..").measure(2400))
    (s["steam"].entity("cow", 8.5, 1, 8.5, NoGravity=Byte(1), **still).see("steam lifts", by("cow", middle, 4, has("levitation")))
     .never("steam burnt the cow", by("cow", middle, 4, "nbt=!{Health:10.0f}")).measure(hold=200))
    s["blaze"].count("fire", "10,1,4", "15,6,12", "minecraft:fire").see("the hay catches fire", "if {fire} matches 1..").measure(1200, complete=False)
    s["ice_wall"].see("ice in between", block("8,1,8", "packed_ice")).at(300, "setblock <6,0,8> minecraft:air").at(310, "setblock <6,0,8> minecraft:smooth_stone").see("it goes away with the spell", "if {t} matches 301.. unless " + block("8,1,8", "packed_ice")[3:]).measure()
    (s["pond"].see("the cow in the water is struck", by("cow", "3.5,0.2,8.5", 2, "nbt=!{Health:10.0f}")).never("the cow on dry land was struck", by("cow", "3.5,1,13.5", 2, "nbt=!{Health:10.0f}")).measure(hold=200))

    (s["conduction"].see("the candle at the end of the copper lights up", block("9,1,15", "candle[lit=true]"))
     .never("the candle at the end of the iron was lit", block("7,1,15", "candle[lit=true]")).measure(1200, hold=600))

    for name in "element_fire", "spell_ring_of_fire":
        s[name].see("the candle lights up", block("6,1,8", "candle[lit=true]")).see("the pork chop cooks", by("item", "8.5,1.3,10", 3, item("cooked_porkchop")))
    s["element_fire"].see("the snow melts", "unless " + block("10,1,8", "snow")[3:]).measure(1200)
    s["spell_ring_of_fire"].measure(1200)
    (s["spell_snugstone"].see("the snow melts", "unless " + block("10,1,8", "snow")[3:]).never("the candle was lit", block("6,1,8", "candle[lit=true]"))
     .never("the pork chop cooked", by("item", "8.5,1.3,10", 3, item("cooked_porkchop"))).measure(1200, hold=400))
    (s["element_water"].see("the candle goes out", block("6,1,8", "candle[lit=false]")).see("the cauldron fills", block("10,1,8", "water_cauldron"))
     .see("the farmland gets wet", block("8,0,10", "farmland[moisture=7]")).measure(2400))
    (s["element_wind"].see("the pig is pushed", "positioned <<9.5,1,8.5>> unless entity @e[type=pig,distance=..1.5]").see("the leaves fly off", block("6,1,8", "air"))
     .see("the candle goes out", block("8,1,10", "candle[lit=false]")).measure())
    shines(glows(s["element_light"])).measure()
    shines(glows(s["element_flickering_light"])).measure(complete=False)
    (s["element_freezing"].count("water", "9,0,6", "11,0,10", "minecraft:water").see("the water freezes", "if {water} matches ..10").see("the candle goes out", block("6,1,8", "candle[lit=false]"))
     .count("snow", "0,1,0", "16,1,16", "minecraft:snow").see("snow settles", "if {snow} matches 1..").measure(1200))
    metal = {place: {"id": "minecraft:iron_" + piece, "count": 1} for place, piece in (("head", "helmet"), ("chest", "chestplate"), ("legs", "leggings"), ("feet", "boots"))}
    (s["element_lightning"].entity("husk", 7.5, 1, 9.5, **still).entity("husk", 9.5, 1, 9.5, equipment=metal, **still)
     .see("it hurts", "positioned <<7.5,1,9.5>> unless entity @e[type=husk,distance=..0.8,nbt={Health:20.0f}]")
     .never("it went through a full suit of metal", "positioned <<9.5,1,9.5>> unless entity @e[type=husk,distance=..0.8,nbt={Health:20.0f}]").measure(hold=200))
    for name in "element_purification", "spell_purify":
        (s[name].see("moss leaves", block("6,1,8", "cobblestone")).see("vermin leaves", block("10,1,8", "stone")).see("the potatoes become good", by("item", middle, 6, item("potato")))
         .never("the diamond changed", "positioned <<8.5,1,8.5>> unless entity @e[type=item,distance=..8,%s]" % item("diamond")))
    s["element_purification"].measure(1200, hold=200)
    s["spell_purify"].see("the rotten flesh is moved away", "positioned <<7.5,1.2,9.5>> unless entity @e[type=item,distance=..1,%s]" % item("rotten_flesh")).measure(1200, hold=200)
    for name in "element_aeriforms", "spell_bubble_carriage":
        s[name].count("water", "7,1,7", "9,2,9", "minecraft:water").see("no water over the seal", "if {t} matches 60.. if {water} matches 0").measure()
    for name in "element_wind_underfoot", "element_undulation", "spell_rising_platform", "spell_sylph_shoes", "element_selection":
        # It walks around
        for tick in 60, 120, 240, 360:
            s[name].at(tick, "tp @e[type=pig,distance=..20,limit=1,sort=nearest] <<8.5,1,8.5>>")
        lifted(s[name]).measure()
    (s["element_whorling_wind"].see("the feather goes around", by("item", "10.5,1.2,8.5", 1.5, item("feather"))).measure(complete=False))
    s["element_sand"].see("the pig is slowed down", by("pig", middle, 4, has("slowness"))).measure()
    s["element_billow"].see("the candle goes out", block("9,1,9", "candle[lit=false]")).measure()
    (s["element_sword"].see("it hurts", "positioned <<8.5,1,7.5>> unless entity @e[type=pig,distance=..1,nbt={Health:10.0f}]").see("the cobweb is cut", block("9,1,8", "air"))
     .count("ripe", "6,1,7", "10,1,10", "minecraft:wheat[age=7]").see("the wheat is reaped", "if {ripe} matches 0").measure())
    s["element_guidance"].see("the cows go where the sign points", by("cow", "8.5,1,14.5", 3)).measure(1200, complete=False)
    s["element_calling"].value("cows", "execute positioned <<8.5,1,8.5>> if entity @e[type=cow,distance=..4.5]").see("the four cows come", "if {cows} matches 4..").measure(2400)
    (s["element_bridging"].see("the bridge gets to the other side", block("8,4,5", "glass")).count("astray", "0,4,0", "5,4,16", "minecraft:glass").never("the bridge is not straight", "if {astray} matches 1..").measure(hold=100))
    s["element_doorways"].at(60, "tp @e[type=chicken,distance=..20,limit=1,sort=nearest] <<4.5,1,8.5>>").see("the chicken comes out of the other door", by("chicken", "12.5,1,8.5", 2)).measure()
    for name in "element_flower", "element_flower_water_dragon", "element_flower_light", "element_flower_water_rose":
        grown(s[name])
    for name in "element_flower_water_dragon", "element_flower_water_rose":
        s[name].count("wet", "5,0,5", "11,0,11", "minecraft:farmland[moisture=7]").see("the farmland gets wet", "if {wet} matches 1..")
    shines(s["element_flower_light"])
    for name in "element_flower", "element_flower_water_dragon", "element_flower_light", "element_flower_water_rose":
        s[name].measure(2400, complete=False)
    for name in "element_repetition", "spell_repetition":
        (s[name].value("damage", 'execute positioned <<8.5,1.2,8.5>> run data get entity @e[type=item,distance=..3,limit=1,%s] Item.components."minecraft:damage"' % item("iron_sword"))
         .see("the sword mends", "if {damage} matches 1..199").measure(1200, complete=False))
    for name in "element_concealment", "spell_borrowshade":
        s[name].see("the pig disappears", by("pig", middle, 4, has("invisibility")))
    s["element_concealment"].see("the cow disappears", by("cow", middle, 4, has("invisibility"))).measure()
    s["spell_borrowshade"].measure()
    for name in "spell_light_beacon", "spell_wall_floatglow_lamp", "spell_floatglow_lamp", "spell_light_tracer", "spell_glowstone_path":
        shines(s[name], "it sheds light").measure(complete=False)
    s["spell_wall_breaker"].see("the stone becomes gravel", block("8,0,8", "gravel")).see("the gravel stays there", "if {t} matches 60.. " + block("8,0,8", "gravel")).measure()
    cloud = lambda at: "if block <%s> witch_atelier:dust_cloud" % at
    (s["spell_bed_of_sand"].count("bed", "1,1,1", "15,5,15", "witch_atelier:dust_cloud").see("a large bed", "if {bed} matches 300..")
     .count("sand", "1,1,1", "15,5,15", "witch_atelier:dust_cloud[matter=sand]").see("sand in it", "if {sand} matches 100..")
     .see("the pig lies on it", by("pig", "8.5,4.6,8.5", 0.5)).at(200, "setblock <10,1,8> minecraft:air").see("it takes its shape again", "if {t} matches 215.. " + cloud("10,1,8"))
     .never("the ground was dug", "unless " + block("7,0,7", "sand")[3:]).never("gravel", block("7,0,7", "gravel")).measure(hold=300))
    for kind in "iron_ingot", "stick", "string":
        s["spell_integration"].see(kind, by("item", middle, 5, item(kind)))
    s["spell_integration"].see("no sword is left", "if {t} matches 60.. positioned <<8.5,1,8.5>> unless entity @e[type=item,distance=..5,%s]" % item("iron_sword")).measure()
    for name in "spell_grasping_wind", "spell_grasping_wind_slanted", "spell_billow_cluster":
        s[name].value("items", "execute positioned <<8.5,1.5,8.5>> if entity @e[type=item,distance=..1.5]").see("the four items come", "if {items} matches 4..").measure(complete=name == "spell_billow_cluster")
    s["spell_skysoaring"].see("the pig is pushed to the buttons", by("pig", "8.5,1,3", 3.5)).measure()
    s["spell_flying_puppet"].value("items", "execute positioned <<8.5,4.2,8.5>> if entity @e[type=item,distance=..2.5]").see("the four items take off", "if {items} matches 4..").measure(complete=False)
    (s["spell_rainflinger"].see("the pig is pushed", "positioned <<9.5,1,9.5>> unless entity @e[type=pig,distance=..1.5]").see("the snow melts", "unless " + block("10,1,8", "snow")[3:])
     .never("the candle was lit", block("6,1,8", "candle[lit=true]")).measure(1200, hold=200))
    for name, wanted in ("spell_expansion", "101.."), ("spell_reduction", "1..99"):
        s[name].value("size", "execute positioned <<8.5,1,8.5>> run attribute @e[type=pig,distance=..4,limit=1] minecraft:scale get 100").see("the pig changes size", "if {size} matches " + wanted).measure()
    s["spell_magic_cookpot"].value("damage", 'data get block <8,0,8> Items[0].components."minecraft:damage"').see("the sword mends", "if {damage} matches 1..199").measure(1200)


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
        # Dry farmland may turn to dirt before the water gets there
        stand.block(6, 1, 8, "minecraft:candle[candles=3,lit=true]").block(10, 1, 8, "minecraft:cauldron").block(8, 0, 10, "minecraft:farmland[moisture=6]")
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
        stand.fill(7, 1, 1, 9, 1, 16, "minecraft:cobblestone_slab[type=bottom,waterlogged=false]")
    elif name == "spell_integration":
        stand.item("iron_sword", 1, 8.5, 1.2, 8.5).item("bow", 1, 9.2, 1.2, 8.5)
    elif name == "spell_bed_of_sand":
        stand.entity("pig", 8.5, 1, 8.5)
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
measures()
for folder in (DATA / "structure/test", DATA / "test_instance"):
    shutil.rmtree(folder, ignore_errors=True)
    folder.mkdir(parents=True)
(DATA / "structure/test/stand").mkdir()
for name, arena, ticks in TESTS:
    arena.save(DATA / "structure/test" / (name + ".nbt"))
    instance(name, ticks, padding=2)
for name, stand in STANDS:
    stand.save(DATA / "structure/test/stand" / (name + ".nbt"))
    # An hour to make up one's mind. manual_only: neither the server nor /test run witch_atelier:* waits for them.
    # Those that measure all there is to see answer on their own
    if stand.complete:
        instance("stand/" + name, stand.within + 200, sky_access=True)
    else:
        instance("stand/" + name, 72000, manual_only=True, sky_access=True)
print(len(TESTS), "tests,", len(STANDS), "stands,", sum(bool(s.within) for _, s in STANDS), "measured,", sum(s.complete for _, s in STANDS), "of them completely")
