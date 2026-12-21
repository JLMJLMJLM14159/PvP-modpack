"""Zips a built world as the Forced Template World template.

Usage: python3 world/tools/package_world.py <world folder> <out zip>
(normally breachpoint/run-server/world -> world/forcedtemplateworld.zip)

The template is copied unchanged into every new world, so level.dat is set up here: commands allowed (an op can
/bp start in singleplayer), adventure mode, and the name "Breachpoint". session.lock and level.dat_old are left out.
"""
from __future__ import annotations

import sys
import tempfile
import zipfile
from pathlib import Path

import nbtlib
from nbtlib.tag import Byte, Int, String

NAME = "Breachpoint"
SKIP = {"session.lock", "level.dat_old"}


def fixed_level_dat(src: Path, dst: Path) -> None:
    f = nbtlib.load(src)
    data = f["Data"]
    data["allowCommands"] = Byte(1)
    data["GameType"] = Int(2)
    data["LevelName"] = String(NAME)
    f.save(dst, gzipped=True)


def package(world: Path, out: Path) -> None:
    with tempfile.TemporaryDirectory() as tmp:
        level = Path(tmp) / "level.dat"
        fixed_level_dat(world / "level.dat", level)
        with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
            z.write(level, f"{NAME}/level.dat")
            for p in sorted(world.rglob("*")):
                rel = p.relative_to(world)
                if p.is_dir() or rel.name in SKIP or rel.as_posix() == "level.dat":
                    continue
                z.write(p, f"{NAME}/{rel.as_posix()}")


if __name__ == "__main__":
    package(Path(sys.argv[1]), Path(sys.argv[2]))
    print(f"wrote {sys.argv[2]}")
