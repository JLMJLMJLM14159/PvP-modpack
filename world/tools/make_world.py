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


@dataclass(frozen=True)
class Deco:
    """One block with its state (relative coordinates). keep: only into air, never over something already there."""
    x: int
    y: int
    z: int
    block: str
    keep: bool = False


# Blocks a player walks through: they don't make a cell blocked.
PASSABLE = ("carpet", "snow[layers=1]", "snow[layers=2]", "dead_bush", "short_grass", "fern", "wall_banner", "torch",
            "_wall_fan", "lantern[hanging=true]")


def passable(block: str) -> bool:
    return any(p in block for p in PASSABLE)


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
    floors: list[tuple[Rect, str]] = field(default_factory=list)  # floor patterns, drawn before the sites
    deco: list[Deco] = field(default_factory=list)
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
    for rect, b in a.floors:
        for x, z in rect.cells():
            v[(x, 0, z)] = b
    for d in a.deco:
        if not (d.keep and (d.x, d.y, d.z) in v):
            v[(d.x, d.y, d.z)] = d.block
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
    for rect, b in a.floors:
        lo, hi = a.rect_abs(rect, 0, 0)
        out += split_fill(*lo, *hi, b)
    out.append(f"# {a.name}: decoration")
    for d in a.deco:
        out.append(f"setblock {a.ox + d.x} {FLOOR_Y + d.y} {a.oz + d.z} {d.block}{' keep' if d.keep else ''}")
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


# ---- decoration helpers (relative coordinates; y 1 is the first block above the floor) ----

def column(x: int, z: int, y1: int, y2: int, block: str) -> list[Deco]:
    return [Deco(x, y, z, block) for y in range(y1, y2 + 1)]


def palm(x: int, z: int, h: int = 6) -> list[Deco]:
    """A trunk with a leafy crown above head height."""
    leaves = "minecraft:jungle_leaves[persistent=true]"
    out = column(x, z, 1, h, "minecraft:jungle_log")
    out.append(Deco(x, h + 1, z, leaves))
    for dx, dz in STEP.values():
        out += [Deco(x + dx, h + 1, z + dz, leaves), Deco(x + 2 * dx, h, z + 2 * dz, leaves), Deco(x + 3 * dx, h - 1, z + 3 * dz, leaves)]
    for dx, dz in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
        out.append(Deco(x + dx, h, z + dz, leaves))
    return out


def spruce(x: int, z: int, h: int = 7) -> list[Deco]:
    """A snowy spruce: the branches start at y 4, out of the way of a standing player."""
    leaves = "minecraft:spruce_leaves[persistent=true]"
    out = column(x, z, 1, h, "minecraft:spruce_log")
    for y, r in ((4, 2), (5, 1), (6, 2), (7, 1)):
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                if (dx or dz) and abs(dx) + abs(dz) <= r + (r > 1):
                    out.append(Deco(x + dx, y, z + dz, leaves))
    out += [Deco(x, h + 1, z, leaves), Deco(x, h + 2, z, "minecraft:snow[layers=2]")]
    for dx, dz in ((2, 0), (-2, 0), (0, 2), (0, -2)):
        out.append(Deco(x + dx, 7, z + dz, "minecraft:snow[layers=1]", keep=True))
    return out


def lamp_post(x: int, z: int, post: str, h: int = 2) -> list[Deco]:
    return column(x, z, 1, h, post) + [Deco(x, h + 1, z, "minecraft:lantern")]


def stall(r: Rect, roof: str, post: str = "minecraft:oak_fence") -> list[Deco]:
    """Four posts and a cloth roof at y 3: you can walk under it, it hides you from above."""
    x1, x2, z1, z2 = min(r.x1, r.x2), max(r.x1, r.x2), min(r.z1, r.z2), max(r.z1, r.z2)
    out = []
    for x, z in ((x1, z1), (x1, z2), (x2, z1), (x2, z2)):
        out += column(x, z, 1, 2, post)
    out += [Deco(x, 3, z, roof) for x, z in r.cells()]
    return out


def tank(cx: int, cz: int, h: int, body: str, top: str) -> list[Deco]:
    """A round-ish 3x3 tank."""
    out = []
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            if dx and dz:
                continue
            out += column(cx + dx, cz + dz, 1, h, body)
            out.append(Deco(cx + dx, h + 1, cz + dz, top))
    return out


def every(x1: int, x2: int, step: int):
    return range(x1, x2 + 1, step)


def outer_trim(block: str, y1: int, y2: int, step: int = 8, size: int = 64) -> list[Deco]:
    """Pillars set into the outer wall every few blocks (replacing wall blocks, nothing sticks out)."""
    out = []
    for i in every(step, size - 1 - step, step):
        for x, z in ((i, 0), (i, size - 1), (0, i), (size - 1, i)):
            out += column(x, z, y1, y2, block)
    return out


def checker(r: Rect, a: str, b: str) -> list[tuple[Rect, str]]:
    return [(Rect(x, z, x, z), a if (x + z) % 2 else b) for x, z in r.cells()]


def tops(rects: list[tuple[Rect, int]], block: str) -> list[Deco]:
    """Something lying on top of crates of the given heights (snow, carpets)."""
    return [Deco(x, h + 1, z, block, keep=True) for r, h in rects for x, z in r.cells()]


def dustline_dressing():
    """A desert market town: a plaza with an obelisk in the middle, market stalls, a ruined house in the west lane,
    palms in the corners, awnings over both spawns, more crates on the sites and lanes."""
    cut, chis, orange, smooth = "minecraft:cut_sandstone", "minecraft:chiseled_sandstone", "minecraft:orange_terracotta", "minecraft:smooth_sandstone"
    slab = "minecraft:smooth_sandstone_slab"
    house = "minecraft:sandstone"
    parts = [
        # mid plaza: a knee-high base and an obelisk
        Part(Rect(30, 28, 33, 31), 1, 1, cut), Part(Rect(31, 29, 32, 30), 2, 4, chis), Part(Rect(31, 29, 32, 30), 5, 5, "minecraft:gold_block"),
        # low walls in mid
        Part(Rect(24, 35, 27, 35), 1, 1, cut), Part(Rect(36, 22, 39, 22), 1, 1, cut),
        # ruined house in the west lane: doors east and north, a window south, the north-west corner fallen in
        Part(Rect(3, 46, 9, 46), 1, 4, house), Part(Rect(3, 53, 9, 53), 1, 4, house),
        Part(Rect(3, 46, 3, 53), 1, 4, house), Part(Rect(9, 46, 9, 53), 1, 4, house),
        door(Rect(9, 48, 9, 50)), door(Rect(5, 46, 6, 46)), Part(Rect(5, 53, 7, 53), 2, 3, AIR),
        Part(Rect(3, 46, 4, 47), 3, 4, AIR), Part(Rect(5, 49, 9, 53), 5, 5, slab),
        crate(Rect(4, 51, 5, 52), 1, orange),
        # lanes
        crate(Rect(13, 31, 14, 32), 2, chis), crate(Rect(12, 33, 12, 33), 1, orange), crate(Rect(15, 44, 15, 45), 1, orange),
        crate(Rect(16, 56, 17, 57), 2, orange), crate(Rect(49, 30, 50, 31), 2, cut), crate(Rect(58, 36, 59, 37), 1, orange),
        crate(Rect(59, 37, 59, 37), 2, orange), crate(Rect(47, 56, 47, 57), 2, chis),
        # sites
        Part(Rect(11, 16, 13, 16), 1, 1, cut), crate(Rect(5, 9, 6, 10), 2, orange),
        crate(Rect(49, 14, 50, 15), 2, chis), Part(Rect(52, 16, 54, 16), 1, 1, cut), crate(Rect(57, 10, 58, 11), 1, orange),
        # awnings over both spawns, on pillars
        Part(Rect(22, 1, 41, 2), 5, 5, "minecraft:orange_wool"), Part(Rect(22, 61, 41, 62), 5, 5, "minecraft:red_wool"),
        # outer wall cap
        Part(Rect(0, 0, 63, 0), 8, 8, slab), Part(Rect(0, 63, 63, 63), 8, 8, slab),
        Part(Rect(0, 0, 0, 63), 8, 8, slab), Part(Rect(63, 0, 63, 63), 8, 8, slab),
    ]
    floors = [
        (Rect(30, 16, 33, 43), "minecraft:sandstone"), (Rect(28, 26, 35, 33), "minecraft:cut_sandstone"),
        (Rect(8, 26, 11, 44), "minecraft:sandstone"), (Rect(51, 26, 54, 44), "minecraft:sandstone"),
        (Rect(14, 50, 18, 54), "minecraft:terracotta"), (Rect(54, 52, 60, 58), "minecraft:terracotta"),
        (Rect(23, 38, 26, 42), "minecraft:terracotta"),
    ]
    deco = []
    for x, z in ((2, 2), (61, 2), (2, 61), (61, 61), (19, 60), (44, 60)):
        deco += palm(x, z)
    for x in (24, 29, 34, 39):
        deco += column(x, 2, 1, 4, chis) + column(x, 61, 1, 4, chis)
    deco += stall(Rect(23, 18, 25, 20), "minecraft:red_wool") + stall(Rect(38, 39, 40, 41), "minecraft:yellow_wool")
    deco += stall(Rect(56, 47, 58, 49), "minecraft:blue_wool") + stall(Rect(5, 32, 7, 34), "minecraft:lime_wool")
    deco += outer_trim(chis, 1, 7)
    deco += [Deco(x, 4, z, f"minecraft:{c}_wall_banner[facing={f}]") for x, z, c, f in (
        (22, 20, "red", "east"), (22, 40, "yellow", "east"), (41, 20, "yellow", "west"), (41, 40, "red", "west"),
        (10, 26, "red", "south"), (53, 26, "yellow", "south"), (31, 13, "orange", "north"), (32, 46, "orange", "south"))]
    deco += [Deco(x, 1, z, "minecraft:dead_bush") for x, z in ((15, 51), (17, 53), (55, 53), (59, 57), (57, 55), (24, 41), (25, 39))]
    deco += [Deco(x, 1, z, "minecraft:brown_carpet", keep=True) for x, z in Rect(4, 47, 8, 52).cells()]
    deco += lamp_post(29, 27, "minecraft:sandstone_wall") + lamp_post(34, 32, "minecraft:sandstone_wall")
    return parts, floors, deco


def foundry_dressing():
    """A working plant: storage tanks and shipping containers in both yards, pillars and hanging lamps in the
    hall, copper pipes along the walls, hazard stripes in the doorways, pallets by both spawns."""
    stone, cyan, iron = "minecraft:smooth_stone", "minecraft:cyan_terracotta", "minecraft:iron_block"
    pipe = "minecraft:waxed_cut_copper"
    parts = [
        # shipping containers
        crate(Rect(39, 9, 40, 14), 3, "minecraft:orange_concrete"), crate(Rect(17, 12, 21, 13), 2, "minecraft:blue_concrete"),
        crate(Rect(17, 50, 21, 51), 3, "minecraft:red_concrete"), crate(Rect(39, 49, 40, 54), 2, "minecraft:green_concrete"),
        # sites: low walls and more crates
        Part(Rect(30, 15, 33, 15), 1, 1, "minecraft:smooth_stone_slab"), crate(Rect(35, 8, 36, 9), 2, cyan),
        Part(Rect(30, 48, 33, 48), 1, 1, "minecraft:smooth_stone_slab"), crate(Rect(27, 51, 28, 52), 2, cyan),
        # hall pillars
        crate(Rect(25, 27, 25, 27), 5, "minecraft:polished_andesite"), crate(Rect(38, 27, 38, 27), 5, "minecraft:polished_andesite"),
        crate(Rect(25, 36, 25, 36), 5, "minecraft:polished_andesite"), crate(Rect(38, 36, 38, 36), 5, "minecraft:polished_andesite"),
        # pallets by the spawns
        crate(Rect(3, 12, 4, 13), 2, stone), crate(Rect(9, 50, 10, 51), 1, stone), crate(Rect(5, 45, 5, 46), 2, cyan),
        crate(Rect(59, 12, 60, 13), 2, stone), crate(Rect(53, 50, 54, 51), 1, stone), crate(Rect(58, 45, 58, 46), 2, cyan),
        crate(Rect(8, 5, 9, 6), 1, cyan), crate(Rect(54, 57, 55, 58), 1, cyan),
        # pipes along the north and south walls, above head height
        Part(Rect(1, 1, 62, 1), 5, 5, pipe), Part(Rect(1, 62, 62, 62), 5, 5, pipe),
    ]
    floors = [(Rect(16, 30, 21, 33), "minecraft:light_gray_concrete"), (Rect(42, 30, 47, 33), "minecraft:light_gray_concrete"),
              (Rect(30, 16, 33, 23), "minecraft:light_gray_concrete"), (Rect(30, 40, 33, 47), "minecraft:light_gray_concrete")]
    for z1, z2 in ((16, 19), (30, 33), (44, 47)):
        floors += checker(Rect(14, z1, 15, z2), "minecraft:yellow_concrete", "minecraft:black_concrete")
        floors += checker(Rect(48, z1, 49, z2), "minecraft:yellow_concrete", "minecraft:black_concrete")
    deco = tank(18, 4, 5, iron, "minecraft:waxed_cut_copper_slab") + tank(44, 4, 4, iron, "minecraft:waxed_cut_copper_slab")
    deco += tank(19, 58, 4, iron, "minecraft:waxed_cut_copper_slab") + tank(44, 58, 5, iron, "minecraft:waxed_cut_copper_slab")
    deco += [Deco(x, 5, z, "minecraft:lantern[hanging=true]") for x, z in ((28, 28), (35, 28), (28, 35), (35, 35), (31, 31), (32, 32))]
    deco += outer_trim("minecraft:sea_lantern", 5, 5) + outer_trim("minecraft:polished_deepslate", 1, 4)
    for x in every(4, 60, 7):
        deco += column(x, 1, 1, 4, pipe) + column(x, 62, 1, 4, pipe)
    for z in range(10, 54):
        if z % 2 == 0:
            deco += [Deco(14, 6, z, "minecraft:iron_bars"), Deco(49, 6, z, "minecraft:iron_bars")]
    deco += column(17, 7, 1, 2, "minecraft:chain") + [Deco(17, 3, 7, "minecraft:heavy_core")]
    deco += [Deco(x, 1, z, "minecraft:gray_carpet", keep=True) for x, z in Rect(23, 25, 40, 38).cells()]
    return parts, floors, deco


def frostbite_dressing():
    """A snowed-in camp: spruces in the corners, woodpiles and snowmen for cover, lamp posts round the cabin, a
    chimney, eaves and snow on the roof, a dirt track worn from the attacker spawn to the cabin."""
    ice, log = "minecraft:packed_ice", "minecraft:spruce_log"
    crates = [(Rect(49, 24, 50, 25), 2, ice), (Rect(58, 33, 59, 34), 2, log), (Rect(30, 12, 31, 12), 1, log),
              (Rect(24, 56, 24, 57), 2, ice), (Rect(40, 56, 40, 56), 1, log), (Rect(11, 50, 12, 51), 2, ice),
              (Rect(58, 22, 59, 22), 1, ice)]
    parts = [crate(r, h, b) for r, h, b in crates] + [
        crate(Rect(50, 30, 52, 30), 2, "minecraft:spruce_log[axis=x]"), crate(Rect(57, 44, 57, 46), 1, "minecraft:spruce_log[axis=z]"),
        crate(Rect(33, 50, 35, 50), 1, "minecraft:spruce_log[axis=x]"), crate(Rect(6, 38, 8, 38), 1, "minecraft:spruce_log[axis=x]"),
        Part(Rect(37, 35, 38, 36), 1, 8, "minecraft:cobblestone"),                 # chimney, through the roof
        Part(Rect(0, 0, 63, 0), 8, 8, "minecraft:stone_brick_slab"), Part(Rect(0, 63, 63, 63), 8, 8, "minecraft:stone_brick_slab"),
        Part(Rect(0, 0, 0, 63), 8, 8, "minecraft:stone_brick_slab"), Part(Rect(63, 0, 63, 63), 8, 8, "minecraft:stone_brick_slab"),
    ]
    floors = [(Rect(31, 38, 32, 52), "minecraft:dirt_path"), (Rect(8, 17, 9, 21), "minecraft:dirt_path"),
              (Rect(53, 15, 54, 22), "minecraft:dirt_path"), (Rect(20, 30, 23, 31), "minecraft:dirt_path"),
              (Rect(40, 30, 43, 31), "minecraft:dirt_path")]
    deco = []
    for x, z in ((3, 4), (60, 58), (3, 59), (61, 27), (20, 15), (13, 56), (47, 3)):
        deco += spruce(x, z)
        floors.append((Rect(x - 1, z - 1, x + 1, z + 1), "minecraft:podzol"))
    for x, z in ((22, 24), (41, 24), (22, 39), (41, 39)):
        deco += lamp_post(x, z, "minecraft:spruce_fence")
    for x, z in ((21, 12), (5, 13), (58, 55)):
        deco += column(x, z, 1, 2, "minecraft:snow_block") + [Deco(x, 3, z, "minecraft:carved_pumpkin[facing=south]")]
    # cabin: eaves, snow on the roof, a rug and a lamp table inside
    deco += [Deco(x, 6, 25, "minecraft:spruce_stairs[facing=south]") for x in range(23, 41)]
    deco += [Deco(x, 6, 38, "minecraft:spruce_stairs[facing=north]") for x in range(23, 41)]
    deco += [Deco(23, 6, z, "minecraft:spruce_stairs[facing=east]") for z in range(26, 38)]
    deco += [Deco(40, 6, z, "minecraft:spruce_stairs[facing=west]") for z in range(26, 38)]
    deco += [Deco(x, 7, z, "minecraft:snow[layers=2]", keep=True) for x, z in Rect(24, 26, 39, 37).cells()]
    deco += [Deco(x, 1, z, "minecraft:red_carpet", keep=True) for x, z in Rect(26, 29, 36, 34).cells()]
    deco += [Deco(27, 1, 34, "minecraft:spruce_fence"), Deco(27, 2, 34, "minecraft:lantern")]
    deco += tops([(r, h) for r, h, _ in crates], "minecraft:snow[layers=1]")
    deco += [Deco(x, 6, z, "minecraft:snow[layers=1]", keep=True) for x, z in Rect(18, 20, 19, 52).cells()]
    deco += [Deco(x, 6, z, "minecraft:snow[layers=1]", keep=True) for x, z in Rect(44, 20, 45, 52).cells()]
    deco += outer_trim("minecraft:mossy_stone_bricks", 1, 7, step=5) + outer_trim("minecraft:cracked_stone_bricks", 2, 5, step=11)
    deco += [Deco(x, 1, z, "minecraft:fern") for x, z in ((2, 6), (4, 2), (59, 60), (62, 56), (2, 57), (5, 61))]
    return parts, floors, deco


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
    more, floors, deco = dustline_dressing()
    parts = parts + more
    return Arena(
        floors=floors, deco=deco, name="dustline", ox=0, oz=0, floor="minecraft:smooth_sandstone", parts=parts, stairs=stairs,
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
    more, floors, deco = foundry_dressing()
    parts = parts + more
    return Arena(
        floors=floors, deco=deco, name="foundry", ox=1000, oz=0, floor="minecraft:gray_concrete", parts=parts, stairs=stairs,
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
    more, floors, deco = frostbite_dressing()
    parts = parts + more
    return Arena(
        floors=floors, deco=deco, name="frostbite", ox=2000, oz=0, floor="minecraft:snow_block", parts=parts, stairs=stairs,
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
