import zipfile

import nbtlib
from nbtlib.tag import Byte, Compound, Int, String

import package_world as pw


def fake_world(tmp_path):
    w = tmp_path / "world"
    (w / "region").mkdir(parents=True)
    (w / "region" / "r.0.0.mca").write_bytes(b"x")
    (w / "session.lock").write_bytes(b"lock")
    (w / "level.dat_old").write_bytes(b"old")
    nbtlib.File({"Data": Compound({"LevelName": String("world"), "allowCommands": Byte(0), "GameType": Int(0)})}).save(w / "level.dat", gzipped=True)
    return w


def test_zip_has_one_folder_with_level_dat_and_no_lock(tmp_path):
    out = tmp_path / "t.zip"
    pw.package(fake_world(tmp_path), out)
    names = zipfile.ZipFile(out).namelist()
    assert "Breachpoint/level.dat" in names
    assert "Breachpoint/region/r.0.0.mca" in names
    assert all(n.startswith("Breachpoint/") for n in names)
    assert not any(n.endswith("session.lock") or n.endswith("level.dat_old") for n in names)


def test_level_dat_allows_commands_in_adventure(tmp_path):
    out = tmp_path / "t.zip"
    pw.package(fake_world(tmp_path), out)
    with zipfile.ZipFile(out) as z:
        (tmp_path / "check.dat").write_bytes(z.read("Breachpoint/level.dat"))
    data = nbtlib.load(tmp_path / "check.dat")["Data"]
    assert data["allowCommands"] == 1
    assert data["GameType"] == 2
    assert data["LevelName"] == "Breachpoint"
