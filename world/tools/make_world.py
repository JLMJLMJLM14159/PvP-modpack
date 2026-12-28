"""Writes the datapack that builds the Breachpoint template world: a lobby and two starter arenas.

Run from the repository root:  python3 world/tools/make_world.py
Output: world/datapack/breachpoint_build/  (run "function breachpoint_build:build" once on a dev server)

Each arena is described below as boxes of blocks on a 64x64 floor. The same description gives the /fill lines
and the /bp arena lines, so the walls, sites, buy zones and spawns always agree.
Coordinates in a description are relative: x and z from 0 to 63, y = 0 is the floor, y = 1 is where feet stand.
"""
from __future__ import annotations

import json
from dataclasses import dataclass, field
from pathlib import Path

FILL_LIMIT = 32768
FLOOR_Y = 64
NAMESPACE = "breachpoint_build"
PACK_FORMAT = 48  # Minecraft 1.21.1
OUT = Path(__file__).resolve().parent.parent / "datapack" / NAMESPACE

AIR = "minecraft:air"


@dataclass(frozen=True)
class Rect:
    x1: int
    z1: int
    x2: int
    z2: int

    def cells(self):
        for x in range(min(self.x1, self.x2), max(self.x1, self.x2) + 1):
            for z in range(min(self.z1, self.z2), max(self.z1, self.z2) + 1):
                yield x, z


@dataclass(frozen=True)
class Part:
    """Blocks filling a rectangle from y1 to y2 (relative). block AIR cuts a doorway."""
    rect: Rect
    y1: int
    y2: int
    block: str


@dataclass(frozen=True)
class Stairs:
    """A flight of `height` steps climbing towards `facing`, starting at (x, z) and spanning `width` blocks across."""
    x: int
    z: int
    facing: str  # north, south, east or west
    height: int
    width: int
    block: str  # e.g. minecraft:sandstone_stairs
    fill: str  # solid block under the upper steps


@dataclass
class Arena:
    name: str
    ox: int
    oz: int
    floor: str
    parts: list[Part]
    stairs: list[Stairs]
    sites: dict[str, tuple[Rect, str]]  # site -> (area, floor colour)
    letter_block: str
    spawns: dict[str, list[tuple[int, int, int]]]  # side -> [(x, z, yaw)]
    buyzones: dict[str, Rect]
    size: int = 64
    below: int = 6
    above: int = 16

    def rect_abs(self, r: Rect, y1: int, y2: int):
        lo = (self.ox + min(r.x1, r.x2), FLOOR_Y + y1, self.oz + min(r.z1, r.z2))
        hi = (self.ox + max(r.x1, r.x2), FLOOR_Y + y2, self.oz + max(r.z1, r.z2))
        return lo, hi

    def bounds_abs(self):
        return self.rect_abs(Rect(0, 0, self.size - 1, self.size - 1), -self.below, self.above)


# ---- block letters, 5x5, drawn on the site floor ----

LETTERS = {
    "A": [" ### ", "#   #", "#####", "#   #", "#   #"],
    "B": ["#### ", "#   #", "#### ", "#   #", "#### "],
}

STEP = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}


def letter_cells(site: str, rect: Rect):
    """Cells of the site's letter, centred in the site, reading correctly from the south."""
    cx = (min(rect.x1, rect.x2) + max(rect.x1, rect.x2)) // 2
    cz = (min(rect.z1, rect.z2) + max(rect.z1, rect.z2)) // 2
    for row, line in enumerate(LETTERS[site]):
        for col, ch in enumerate(line):
            if ch == "#":
                yield cx - 2 + col, cz - 2 + row


def stair_blocks(s: Stairs):
    """(x, y, z, block) for a flight of stairs: step i has i solid blocks under its stair block."""
    dx, dz = STEP[s.facing]
    # the flight's width runs across the climbing direction
    wx, wz = (0, 1) if dx else (1, 0)
    for i in range(s.height):
        for w in range(s.width):
            x = s.x + dx * i + wx * w
            z = s.z + dz * i + wz * w
            for y in range(1, i + 1):
                yield x, y, z, s.fill
            yield x, i + 1, z, f"{s.block}[facing={s.facing}]"


def voxels(a: Arena) -> dict[tuple[int, int, int], str]:
    """The arena as blocks (relative coordinates), built in the same order as the commands."""
    v: dict[tuple[int, int, int], str] = {}
    for x, z in Rect(0, 0, a.size - 1, a.size - 1).cells():
        v[(x, 0, z)] = a.floor
    for p in a.parts:
        for x, z in p.rect.cells():
            for y in range(p.y1, p.y2 + 1):
                if p.block == AIR:
                    v.pop((x, y, z), None)
                else:
                    v[(x, y, z)] = p.block
    for s in a.stairs:
        for x, y, z, b in stair_blocks(s):
            v[(x, y, z)] = b
    for site, (rect, colour) in a.sites.items():
        for x, z in rect.cells():
            v[(x, 0, z)] = colour
        for x, z in letter_cells(site, rect):
            v[(x, 0, z)] = a.letter_block
    return v


# ---- commands ----

def split_fill(x1, y1, z1, x2, y2, z2, block) -> list[str]:
    """/fill lines covering the box exactly, each within the 32,768-block limit."""
    x1, x2 = sorted((x1, x2))
    y1, y2 = sorted((y1, y2))
    z1, z2 = sorted((z1, z2))
    dims = (x2 - x1 + 1, y2 - y1 + 1, z2 - z1 + 1)
    if dims[0] * dims[1] * dims[2] <= FILL_LIMIT:
        return [f"fill {x1} {y1} {z1} {x2} {y2} {z2} {block}"]
    axis = dims.index(max(dims))
    lo, hi = [x1, y1, z1], [x2, y2, z2]
    mid = (lo[axis] + hi[axis]) // 2
    a_hi, b_lo = list(hi), list(lo)
    a_hi[axis], b_lo[axis] = mid, mid + 1
    return split_fill(*lo, *a_hi, block) + split_fill(*b_lo, *hi, block)


def box(a: Arena, rect: Rect, y1: int, y2: int) -> str:
    lo, hi = a.rect_abs(rect, y1, y2)
    return f"{lo[0]} {lo[1]} {lo[2]} {hi[0]} {hi[1]} {hi[2]}"


def build_arena(a: Arena) -> list[str]:
    out = [f"# {a.name}: clear, floor, walls, cover, sites"]
    (bx1, by1, bz1), (bx2, by2, bz2) = a.bounds_abs()
    out += split_fill(bx1, by1, bz1, bx2, by2, bz2, AIR)
    out += split_fill(a.ox, FLOOR_Y, a.oz, a.ox + a.size - 1, FLOOR_Y, a.oz + a.size - 1, a.floor)
    for p in a.parts:
        lo, hi = a.rect_abs(p.rect, p.y1, p.y2)
        out += split_fill(*lo, *hi, p.block)
    for s in a.stairs:
        for x, y, z, b in stair_blocks(s):
            out.append(f"setblock {a.ox + x} {FLOOR_Y + y} {a.oz + z} {b}")
    for site, (rect, colour) in a.sites.items():
        lo, hi = a.rect_abs(rect, 0, 0)
        out += split_fill(*lo, *hi, colour)
        for x, z in letter_cells(site, rect):
            out.append(f"setblock {a.ox + x} {FLOOR_Y} {a.oz + z} {a.letter_block}")
    out.append(f"# {a.name}: the arena for /bp start")
    out.append(f"bp arena delete {a.name}")
    out.append(f"bp arena create {a.name}")
    (bx1, by1, bz1), (bx2, by2, bz2) = a.bounds_abs()
    out.append(f"bp arena bounds {a.name} {bx1} {by1} {bz1} {bx2} {by2} {bz2}")
    for site, (rect, _) in a.sites.items():
        out.append(f"bp arena site {a.name} {site} {box(a, rect, 1, 4)}")
    for side, rect in a.buyzones.items():
        out.append(f"bp arena buyzone {a.name} {side} {box(a, rect, 1, 4)}")
    for side, spawns in a.spawns.items():
        for x, z, yaw in spawns:
            out.append(f"execute positioned {a.ox + x}.5 {FLOOR_Y + 1} {a.oz + z}.5 rotated {yaw} 0 run bp arena spawn {a.name} {side}")
    return out


# ---- the arenas ----

def walls(rect: Rect, h: int, block: str) -> Part:
    return Part(rect, 1, h, block)


def door(rect: Rect, h: int = 3) -> Part:
    return Part(rect, 1, h, AIR)


def crate(rect: Rect, h: int, block: str) -> Part:
    return Part(rect, 1, h, block)


def outer(block: str, h: int = 7) -> list[Part]:
    return [walls(Rect(0, 0, 63, 0), h, block), walls(Rect(0, 63, 63, 63), h, block),
            walls(Rect(0, 0, 0, 63), h, block), walls(Rect(63, 0, 63, 63), h, block)]


def dustline() -> Arena:
    """Sandstone and terracotta. Defenders hold the north with A (west) and B (east); attackers come from the south
    through the west lane, the east lane or the walled middle."""
    sand, crate_a, crate_b = "minecraft:cut_sandstone", "minecraft:chiseled_sandstone", "minecraft:orange_terracotta"
    parts = outer("minecraft:sandstone") + [
        walls(Rect(20, 14, 21, 50), 5, sand), door(Rect(20, 30, 21, 32)),        # west lane | middle
        walls(Rect(42, 14, 43, 50), 5, sand), door(Rect(42, 34, 43, 36)),        # middle | east lane
        walls(Rect(22, 14, 41, 15), 5, sand), door(Rect(30, 14, 33, 15)),        # middle -> defender side
        walls(Rect(22, 44, 41, 45), 5, sand), door(Rect(30, 44, 33, 45)),        # attacker side -> middle
        walls(Rect(1, 24, 19, 25), 5, sand), door(Rect(8, 24, 11, 25)),          # A main
        walls(Rect(44, 24, 62, 25), 5, sand), door(Rect(51, 24, 54, 25)),        # B main
        Part(Rect(20, 14, 21, 50), 6, 6, "minecraft:smooth_sandstone_slab"),     # wall caps
        Part(Rect(42, 14, 43, 50), 6, 6, "minecraft:smooth_sandstone_slab"),
        # cover
        crate(Rect(6, 7, 7, 8), 2, crate_a), crate(Rect(14, 13, 15, 14), 2, crate_b), crate(Rect(5, 16, 6, 16), 1, crate_b),
        crate(Rect(48, 6, 49, 7), 2, crate_a), crate(Rect(56, 5, 57, 6), 2, crate_b),
        crate(Rect(9, 36, 10, 37), 2, crate_b), crate(Rect(53, 40, 54, 41), 2, crate_b),
        crate(Rect(26, 26, 27, 27), 2, crate_a), crate(Rect(36, 34, 37, 35), 2, crate_a),
        crate(Rect(28, 7, 29, 8), 2, crate_b), crate(Rect(37, 9, 38, 10), 1, crate_a),
        crate(Rect(25, 55, 26, 56), 2, crate_b), crate(Rect(38, 53, 39, 54), 2, crate_a),
        # raised platform on B, reached by stairs from the west
        crate(Rect(57, 14, 61, 18), 2, "minecraft:smooth_sandstone"),
    ]
    stairs = [Stairs(55, 14, "east", 2, 5, "minecraft:sandstone_stairs", "minecraft:smooth_sandstone")]
    return Arena(
        name="dustline", ox=0, oz=0, floor="minecraft:smooth_sandstone", parts=parts, stairs=stairs,
        sites={"A": (Rect(4, 4, 16, 18), "minecraft:red_terracotta"), "B": (Rect(47, 4, 59, 18), "minecraft:yellow_terracotta")},
        letter_block="minecraft:white_terracotta",
        spawns={
            "attackers": [(28, 58, 180), (31, 58, 180), (34, 58, 180), (29, 60, 180), (33, 60, 180)],
            "defenders": [(27, 3, 0), (30, 3, 0), (33, 3, 0), (36, 3, 0), (31, 5, 0)],
        },
        buyzones={"attackers": Rect(23, 52, 40, 62), "defenders": Rect(23, 1, 40, 11)},
    )


def foundry() -> Arena:
    """Concrete and glass. Attackers start west, defenders east; A is the north yard, B the south yard, and a
    glass-walled hall in the middle links them."""
    wall, accent, glass = "minecraft:light_gray_concrete", "minecraft:cyan_concrete", "minecraft:glass"
    crate_a, crate_b = "minecraft:smooth_stone", "minecraft:cyan_terracotta"
    parts = outer("minecraft:gray_concrete") + [
        # middle hall
        walls(Rect(22, 24, 41, 24), 5, wall), walls(Rect(22, 39, 41, 39), 5, wall),
        walls(Rect(22, 24, 22, 39), 5, wall), walls(Rect(41, 24, 41, 39), 5, wall),
        Part(Rect(22, 24, 41, 39), 6, 6, accent),                                 # roof
        Part(Rect(25, 24, 28, 24), 2, 3, glass), Part(Rect(35, 24, 38, 24), 2, 3, glass),
        Part(Rect(25, 39, 28, 39), 2, 3, glass), Part(Rect(35, 39, 38, 39), 2, 3, glass),
        door(Rect(30, 24, 33, 24)), door(Rect(30, 39, 33, 39)), door(Rect(22, 30, 22, 33)), door(Rect(41, 30, 41, 33)),
        # inner walls in front of each spawn, three doors each
        walls(Rect(14, 10, 15, 53), 5, wall), door(Rect(14, 16, 15, 19)), door(Rect(14, 30, 15, 33)), door(Rect(14, 44, 15, 47)),
        walls(Rect(48, 10, 49, 53), 5, wall), door(Rect(48, 16, 49, 19)), door(Rect(48, 30, 49, 33)), door(Rect(48, 44, 49, 47)),
        Part(Rect(14, 10, 15, 53), 5, 5, accent), Part(Rect(48, 10, 49, 53), 5, 5, accent),
        # cover
        crate(Rect(28, 7, 29, 8), 2, crate_a), crate(Rect(34, 12, 35, 13), 2, crate_b), crate(Rect(36, 5, 37, 5), 1, crate_a),
        crate(Rect(28, 55, 29, 56), 2, crate_a), crate(Rect(34, 50, 35, 51), 2, crate_b), crate(Rect(31, 58, 32, 58), 1, crate_a),
        crate(Rect(26, 28, 27, 29), 2, crate_b), crate(Rect(36, 34, 37, 35), 2, crate_b),
        crate(Rect(19, 20, 20, 21), 2, crate_a), crate(Rect(43, 42, 44, 43), 2, crate_a),
        # raised platform at the north-west of A, stairs climbing north from the hall side
        crate(Rect(22, 2, 25, 5), 2, crate_a),
    ]
    stairs = [Stairs(22, 7, "north", 2, 4, "minecraft:stone_brick_stairs", crate_a)]
    return Arena(
        name="foundry", ox=1000, oz=0, floor="minecraft:gray_concrete", parts=parts, stairs=stairs,
        sites={"A": (Rect(26, 4, 37, 15), "minecraft:yellow_concrete"), "B": (Rect(26, 48, 37, 59), "minecraft:orange_concrete")},
        letter_block="minecraft:black_concrete",
        spawns={
            "attackers": [(4, 28, -90), (4, 31, -90), (4, 34, -90), (6, 29, -90), (6, 33, -90)],
            "defenders": [(59, 28, 90), (59, 31, 90), (59, 34, 90), (57, 29, 90), (57, 33, 90)],
        },
        buyzones={"attackers": Rect(1, 24, 12, 39), "defenders": Rect(51, 24, 62, 39)},
    )


def frostbite() -> Arena:
    """Snow and spruce. Defenders hold the north, attackers come from the south. A is the long west lane (defenders
    drop in through a door in its north wall), B a yard in the north-east with a raised deck; a log cabin with
    doors on every side and low windows sits in the middle."""
    wood, cap, log, ice = "minecraft:spruce_planks", "minecraft:spruce_slab", "minecraft:spruce_log", "minecraft:packed_ice"
    parts = outer("minecraft:stone_bricks") + [
        # middle cabin
        walls(Rect(24, 26, 39, 26), 5, wood), walls(Rect(24, 37, 39, 37), 5, wood),
        walls(Rect(24, 26, 24, 37), 5, wood), walls(Rect(39, 26, 39, 37), 5, wood),
        Part(Rect(24, 26, 39, 37), 6, 6, "minecraft:dark_oak_planks"),            # roof
        door(Rect(30, 26, 33, 26)), door(Rect(30, 37, 33, 37)), door(Rect(24, 30, 24, 32)), door(Rect(39, 30, 39, 32)),
        Part(Rect(26, 26, 28, 26), 2, 3, AIR), Part(Rect(35, 26, 37, 26), 2, 3, AIR),   # windows over a waist-high sill
        Part(Rect(26, 37, 28, 37), 2, 3, AIR), Part(Rect(35, 37, 37, 37), 2, 3, AIR),
        # A lane (west): walled off from the middle, defenders come in from the north
        walls(Rect(18, 20, 19, 52), 5, wood), door(Rect(18, 30, 19, 32)), Part(Rect(18, 20, 19, 52), 6, 6, cap),
        walls(Rect(1, 18, 19, 19), 5, wood), door(Rect(7, 18, 10, 19)),
        # east lane and B main
        walls(Rect(44, 20, 45, 52), 5, wood), door(Rect(44, 40, 45, 42)), Part(Rect(44, 20, 45, 52), 6, 6, cap),
        walls(Rect(44, 18, 62, 19), 5, wood), door(Rect(52, 18, 55, 19)),
        # a wall between the defender spawn and B, so B isn't just a step away
        walls(Rect(42, 1, 43, 11), 5, wood),
        # cover
        crate(Rect(5, 26, 6, 27), 2, log), crate(Rect(12, 31, 13, 31), 1, ice), crate(Rect(14, 40, 15, 41), 2, log),
        crate(Rect(8, 44, 9, 45), 2, ice), crate(Rect(50, 6, 51, 7), 2, log), crate(Rect(54, 46, 55, 47), 2, log),
        crate(Rect(30, 46, 31, 47), 2, ice), crate(Rect(36, 15, 37, 16), 2, log), crate(Rect(12, 8, 13, 9), 2, ice),
        crate(Rect(25, 14, 26, 14), 1, log), crate(Rect(28, 31, 29, 32), 1, ice), crate(Rect(35, 29, 35, 30), 2, log),
        # raised deck on B, stairs climbing east
        crate(Rect(56, 9, 60, 13), 2, wood),
    ]
    stairs = [Stairs(54, 9, "east", 2, 5, "minecraft:spruce_stairs", wood)]
    return Arena(
        name="frostbite", ox=2000, oz=0, floor="minecraft:snow_block", parts=parts, stairs=stairs,
        sites={"A": (Rect(3, 22, 15, 34), "minecraft:light_blue_concrete"), "B": (Rect(47, 3, 60, 14), "minecraft:purple_concrete")},
        letter_block="minecraft:white_concrete",
        spawns={
            "attackers": [(28, 58, 180), (31, 58, 180), (34, 58, 180), (29, 60, 180), (33, 60, 180)],
            "defenders": [(27, 4, 0), (30, 4, 0), (33, 4, 0), (36, 4, 0), (31, 6, 0)],
        },
        buyzones={"attackers": Rect(22, 53, 41, 62), "defenders": Rect(23, 1, 40, 9)},
    )


ARENAS = [dustline(), foundry(), frostbite()]

# ---- the lobby ----

LOBBY_X, LOBBY_Z = -1000, 0
LOBBY_SPAWN = (LOBBY_X, FLOOR_Y + 1, LOBBY_Z + 3)


def text(t: str, **style) -> str:
    return json.dumps({"text": t, **style}, separators=(",", ":"))


def sign(x, y, z, facing, lines, wood="oak") -> str:
    """A waxed wall sign; lines are JSON text components (4)."""
    messages = ",".join("'" + line.replace("'", "\\'") + "'" for line in lines)
    return (f"setblock {x} {y} {z} minecraft:{wood}_wall_sign[facing={facing}]"
            f"{{is_waxed:1b,front_text:{{messages:[{messages}]}}}}")


def join_sign(x, z, team, label, colour) -> list[str]:
    run = {"action": "run_command", "value": f"/bp join {team}"}
    return [
        sign(x, FLOOR_Y + 2, z, "south", [
            text("Join", color="black"),
            text(label, color=colour, bold=True, clickEvent=run),
            text("(click)", color="dark_gray"),
            text(""),
        ]),
    ]


HOW_TO_PLAY = [
    ["HOW TO PLAY", "Pick a team on", "the signs to", "your right"],
    ["An op starts:", "/bp start", "dustline", "or foundry"],
    ["Buy phase:", "press B to buy", "guns, armor", "and grenades"],
    ["Attackers:", "plant the", "Breach Charge", "at site A or B"],
    ["Defenders:", "stop them or", "hold right-click", "on it to defuse"],
    ["First to 13", "rounds wins.", "Sides swap", "after round 12"],
]


def build_lobby() -> list[str]:
    x1, x2, z1, z2, y = LOBBY_X - 7, LOBBY_X + 7, LOBBY_Z - 7, LOBBY_Z + 7, FLOOR_Y
    out = ["# lobby: a glass-roofed room with team signs and a how-to-play board"]
    out += split_fill(x1 - 2, y - 2, z1 - 2, x2 + 2, y + 8, z2 + 2, AIR)
    out += split_fill(x1, y, z1, x2, y, z2, "minecraft:polished_andesite")
    out += split_fill(x1 + 2, y, z1 + 2, x2 - 2, y, z2 - 2, "minecraft:smooth_stone")
    for wx1, wz1, wx2, wz2 in ((x1, z1, x2, z1), (x1, z2, x2, z2), (x1, z1, x1, z2), (x2, z1, x2, z2)):
        out += split_fill(wx1, y + 1, wz1, wx2, y + 5, wz2, "minecraft:white_concrete")
    out += split_fill(x1, y + 6, z1, x2, y + 6, z2, "minecraft:glass")
    out += split_fill(x1, y + 1, z1, x2, y + 1, z1, "minecraft:light_gray_concrete")
    # team signs on the north wall, on coloured panels
    for x, team, label, colour, panel in ((LOBBY_X - 3, "attackers", "ATTACKERS", "dark_red", "minecraft:red_concrete"),
                                          (LOBBY_X, "auto", "ANY TEAM", "dark_gray", "minecraft:white_wool"),
                                          (LOBBY_X + 3, "defenders", "DEFENDERS", "dark_aqua", "minecraft:light_blue_concrete")):
        out += split_fill(x - 1, y + 1, z1, x + 1, y + 3, z1, panel)
        out += join_sign(x, z1 + 1, team, label, colour)
    out.append(sign(LOBBY_X, y + 4, z1 + 1, "south", [text(""), text("BREACHPOINT", color="dark_red", bold=True), text("tactical PvP", color="dark_gray"), text("")], wood="dark_oak"))
    # how to play on the west wall (read left to right facing west: south to north)
    for i, lines in enumerate(HOW_TO_PLAY):
        z = LOBBY_Z + 2 - 2 * (i % 3)
        sy = y + 3 if i < 3 else y + 2
        out.append(sign(x1 + 1, sy, z, "east", [text(lines[0], bold=True)] + [text(t) for t in lines[1:]], wood="birch"))
    # arena list on the east wall
    out.append(sign(x2 - 1, y + 3, LOBBY_Z, "west", [text("ARENAS", bold=True)] + [text(a.name) for a in ARENAS], wood="spruce"))
    out.append(sign(x2 - 1, y + 2, LOBBY_Z, "west", [text(""), text("/bp start", color="dark_gray"), text("<arena>", color="dark_gray"), text("")], wood="spruce"))
    sx, sy, sz = LOBBY_SPAWN
    out.append(f"execute positioned {sx}.5 {sy} {sz}.5 rotated 180 0 run bp lobby set")
    out.append(f"setworldspawn {sx} {sy} {sz} 180")
    return out


# ---- the datapack ----

def chunk_box(x1, z1, x2, z2, margin=16):
    return f"{x1 - margin} {z1 - margin} {x2 + margin} {z2 + margin}"


def regions():
    yield chunk_box(LOBBY_X - 9, LOBBY_Z - 9, LOBBY_X + 9, LOBBY_Z + 9)
    for a in ARENAS:
        yield chunk_box(a.ox, a.oz, a.ox + a.size - 1, a.oz + a.size - 1)


def functions() -> dict[str, list[str]]:
    build = [
        "# Builds the template world. Run once: /function breachpoint_build:build",
        "gamerule doDaylightCycle false",
        "gamerule doWeatherCycle false",
        "gamerule doMobSpawning false",
        "gamerule keepInventory false",
        "gamerule announceAdvancements false",
        "gamerule spawnRadius 0",
        "difficulty normal",
        "defaultgamemode adventure",
        "time set 6000",
        "weather clear",
    ]
    build += [f"forceload add {r}" for r in regions()]
    build.append(f"schedule function {NAMESPACE}:build_2 40t")
    build_2 = [
        "# chunks are loaded now",
        f"function {NAMESPACE}:build_lobby",
    ] + [f"function {NAMESPACE}:build_{a.name}" for a in ARENAS]
    build_2 += [f"forceload remove {r}" for r in regions()]
    build_2.append('tellraw @a {"text":"Breachpoint template world built","color":"green"}')
    out = {"build": build, "build_2": build_2, "build_lobby": build_lobby()}
    for a in ARENAS:
        out[f"build_{a.name}"] = build_arena(a)
    return out


def write_datapack(root: Path = OUT) -> None:
    root.mkdir(parents=True, exist_ok=True)
    (root / "pack.mcmeta").write_text(json.dumps(
        {"pack": {"pack_format": PACK_FORMAT, "description": "Builds the Breachpoint template world"}}, indent=2) + "\n")
    fdir = root / "data" / NAMESPACE / "function"
    fdir.mkdir(parents=True, exist_ok=True)
    for name, lines in functions().items():
        (fdir / f"{name}.mcfunction").write_text("\n".join(lines) + "\n")


if __name__ == "__main__":
    write_datapack()
    print(f"wrote {OUT}")
