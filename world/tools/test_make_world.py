"""Tests for the template world builder: python3 -m pytest world/tools"""
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import make_world as mw  # noqa: E402

FILL = re.compile(r"^fill (-?\d+) (-?\d+) (-?\d+) (-?\d+) (-?\d+) (-?\d+) ")


def all_lines():
    return [line for lines in mw.functions().values() for line in lines]


def test_fills_never_exceed_volume_limit():
    fills = [FILL.match(line) for line in all_lines() if line.startswith("fill ")]
    assert fills, "the build should use fill"
    for m in fills:
        x1, y1, z1, x2, y2, z2 = map(int, m.groups())
        vol = (abs(x2 - x1) + 1) * (abs(y2 - y1) + 1) * (abs(z2 - z1) + 1)
        assert vol <= mw.FILL_LIMIT, m.string


def test_split_fill_covers_the_box_exactly():
    parts = mw.split_fill(0, 0, 0, 99, 9, 99, "minecraft:air")
    cells = set()
    for line in parts:
        x1, y1, z1, x2, y2, z2 = map(int, FILL.match(line).groups())
        for x in range(x1, x2 + 1):
            for y in range(y1, y2 + 1):
                for z in range(z1, z2 + 1):
                    assert (x, y, z) not in cells
                    cells.add((x, y, z))
    assert len(cells) == 100 * 10 * 100


def test_each_arena_gets_both_sites_spawns_buyzones_bounds():
    lines = all_lines()
    for a in mw.ARENAS:
        n = a.name
        assert f"bp arena create {n}" in lines
        assert any(l.startswith(f"bp arena bounds {n} ") for l in lines)
        for site in ("A", "B"):
            assert any(l.startswith(f"bp arena site {n} {site} ") for l in lines), (n, site)
        for side in ("attackers", "defenders"):
            assert any(l.startswith(f"bp arena buyzone {n} {side} ") for l in lines), (n, side)
            spawns = [l for l in lines if l.endswith(f"run bp arena spawn {n} {side}")]
            assert 1 <= len(spawns) <= 5, (n, side, len(spawns))


def test_sites_inside_bounds():
    for a in mw.ARENAS:
        b = a.bounds_abs()
        for site, (rect, _) in a.sites.items():
            lo, hi = a.rect_abs(rect, 1, 3)
            assert all(b[0][i] <= lo[i] and hi[i] <= b[1][i] for i in range(3)), (a.name, site)


def test_spawns_on_solid_floor():
    for a in mw.ARENAS:
        vox = mw.voxels(a)
        for side, spawns in a.spawns.items():
            for x, z, _yaw in spawns:
                assert vox.get((x, 0, z)), (a.name, side, x, z, "no floor")
                assert not vox.get((x, 1, z)) and not vox.get((x, 2, z)), (a.name, side, x, z, "spawn inside a block")


def test_spawns_inside_own_buy_zone():
    for a in mw.ARENAS:
        for side, spawns in a.spawns.items():
            r = a.buyzones[side]
            for x, z, _ in spawns:
                assert r.x1 <= x <= r.x2 and r.z1 <= z <= r.z2, (a.name, side, x, z)


def test_lobby_signs_join_each_team():
    lobby = "\n".join(mw.functions()["build_lobby"])
    for cmd in ("/bp join attackers", "/bp join defenders", "/bp join auto"):
        assert cmd in lobby
    assert "bp lobby set" in lobby


def test_output_is_deterministic(tmp_path):
    a, b = tmp_path / "a", tmp_path / "b"
    mw.write_datapack(a)
    mw.write_datapack(b)
    fa = sorted(p.relative_to(a) for p in a.rglob("*") if p.is_file())
    fb = sorted(p.relative_to(b) for p in b.rglob("*") if p.is_file())
    assert fa == fb and fa
    for rel in fa:
        assert (a / rel).read_bytes() == (b / rel).read_bytes(), rel


def test_new_players_spawn_facing_the_join_signs():
    lines = mw.functions()["build_lobby"]
    spawn = next(l for l in lines if l.startswith("setworldspawn "))
    assert spawn.split()[4] == "180"  # yaw 180 faces north, where the signs are


def test_frostbite_is_the_third_arena():
    assert [a.name for a in mw.ARENAS] == ["dustline", "foundry", "frostbite"]
    origins = [(a.ox, a.oz) for a in mw.ARENAS]
    assert len(set(origins)) == len(origins)


def test_lobby_lists_every_arena():
    lobby = "\n".join(mw.build_lobby())
    for a in mw.ARENAS:
        assert a.name in lobby


def _walkable(a):
    v = mw.voxels(a)

    def free(c):
        return c not in v or mw.passable(v[c])
    return {(x, z) for x in range(a.size) for z in range(a.size) if free((x, 1, z)) and free((x, 2, z))}


def test_every_site_reachable_from_both_spawns():
    from collections import deque
    for a in mw.ARENAS:
        free = _walkable(a)
        for side, spawns in a.spawns.items():
            start = spawns[0][:2]
            seen, todo = {start}, deque([start])
            while todo:
                x, z = todo.popleft()
                for n in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)):
                    if n in free and n not in seen:
                        seen.add(n)
                        todo.append(n)
            for site, (rect, _) in a.sites.items():
                assert any(c in seen for c in rect.cells()), f"{a.name}: {side} can't walk to site {site}"
            other = [s for s in a.spawns if s != side][0]
            assert a.spawns[other][0][:2] in seen, f"{a.name}: {side} can't walk to the {other}' spawn"


# Blocks a player in Adventure mode can open, use, light or put out: none of them belong in an arena.
USABLE = ("chest", "barrel", "door", "button", "lever", "furnace", "smoker", "crafting_table", "anvil", "grindstone",
          "stonecutter", "loom", "cartography", "smithing", "brewing", "flower_pot", "potted_", "candle", "decorated_pot",
          "hopper", "dispenser", "dropper", "jukebox", "note_block", "bell", "lectern", "enchanting", "beacon", "shulker",
          "_bed", "cake", "comparator", "repeater", "daylight", "fence_gate", "respawn_anchor", "composter", "cauldron",
          "campfire", "sign", "tnt", "water", "lava", "sand[", "gravel", "concrete_powder")


def test_no_usable_or_falling_blocks():
    for a in mw.ARENAS:
        for pos, b in mw.voxels(a).items():
            name = b.split("[")[0] + ("[" if b.split("[")[0].endswith(":sand") else "")
            assert not any(u in name for u in USABLE), (a.name, pos, b)


def test_every_arena_is_decorated():
    for a in mw.ARENAS:
        assert len(a.deco) >= 80, (a.name, len(a.deco))
        assert len(a.floors) >= 4, (a.name, len(a.floors))


def test_spawns_have_room_to_move():
    for a in mw.ARENAS:
        free = _walkable(a)
        for side, spawns in a.spawns.items():
            for x, z, _ in spawns:
                assert sum((x + dx, z + dz) in free for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))) >= 3, (a.name, side, x, z)


def test_lines_fit_one_function_run():
    # a function's commands, nested calls included, are capped at 65,536 per run (maxCommandChainLength)
    assert len(all_lines()) < 60000
