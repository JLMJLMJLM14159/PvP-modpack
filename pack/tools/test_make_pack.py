import hashlib
import json
import zipfile

import make_pack as mp


def jar(tmp_path, name, body):
    p = tmp_path / name
    p.write_bytes(body)
    return p


def setup(tmp_path):
    tacz = mp.mod_from_file(jar(tmp_path, "tacz.jar", b"tacz"), "https://cdn.modrinth.com/tacz.jar")
    sodium = mp.mod_from_file(jar(tmp_path, "sodium.jar", b"sodium"), "https://cdn.modrinth.com/sodium.jar", server="unsupported")
    ours = {
        "mods/breachpoint-1.21.1-1.0.0.jar": jar(tmp_path, "bp.jar", b"bp"),
        "mods/forcedtemplateworld-1.21.1-2.0.0.jar": jar(tmp_path, "ftw.jar", b"ftw"),
    }
    template = tmp_path / "forcedtemplateworld.zip"
    with zipfile.ZipFile(template, "w") as z:
        z.writestr("Breachpoint/level.dat", b"lvl")
        z.writestr("Breachpoint/region/r.0.0.mca", b"r")
    return [tacz, sodium], ours, template


def test_index_has_neoforge_and_minecraft(tmp_path):
    mods, ours, template = setup(tmp_path)
    out = tmp_path / "p.mrpack"
    mp.build_mrpack(out, mods, ours, template)
    index = json.loads(zipfile.ZipFile(out).read("modrinth.index.json"))
    assert index["formatVersion"] == 1 and index["game"] == "minecraft"
    assert index["dependencies"] == {"minecraft": "1.21.1", "neoforge": "21.1.268"}
    assert index["versionId"] == mp.VERSION
    assert {f["path"] for f in index["files"]} == {"mods/tacz.jar", "mods/sodium.jar"}
    sodium = next(f for f in index["files"] if f["path"] == "mods/sodium.jar")
    assert sodium["env"] == {"client": "required", "server": "unsupported"}


def test_overrides_contain_template_zip_and_our_jars(tmp_path):
    mods, ours, template = setup(tmp_path)
    out = tmp_path / "p.mrpack"
    mp.build_mrpack(out, mods, ours, template)
    names = set(zipfile.ZipFile(out).namelist())
    assert {"overrides/mods/breachpoint-1.21.1-1.0.0.jar", "overrides/mods/forcedtemplateworld-1.21.1-2.0.0.jar",
            "overrides/config/forcedtemplateworld.zip"} <= names


def test_server_zip_has_no_client_only_mods(tmp_path):
    mods, ours, template = setup(tmp_path)
    out = tmp_path / "s.zip"
    mp.build_server_zip(out, mods, ours, template)
    names = set(zipfile.ZipFile(out).namelist())
    assert "mods/breachpoint-1.21.1-1.0.0.jar" in names
    assert "mods/sodium.jar" not in names
    assert "mods/forcedtemplateworld-1.21.1-2.0.0.jar" not in names
    assert {"world/level.dat", "world/region/r.0.0.mca", "server.properties", "README.txt", "eula.txt"} <= names
    props = zipfile.ZipFile(out).read("server.properties").decode()
    for line in ("allow-flight=true", "spawn-protection=0", "level-name=world"):
        assert line in props.splitlines()
    assert b"eula=false" in zipfile.ZipFile(out).read("eula.txt")


def test_hashes_match_files(tmp_path):
    mods, ours, template = setup(tmp_path)
    out = tmp_path / "p.mrpack"
    mp.build_mrpack(out, mods, ours, template)
    index = json.loads(zipfile.ZipFile(out).read("modrinth.index.json"))
    for f in index["files"]:
        body = (tmp_path / f["path"].split("/")[-1]).read_bytes()
        assert f["hashes"]["sha1"] == hashlib.sha1(body).hexdigest()
        assert f["hashes"]["sha512"] == hashlib.sha512(body).hexdigest()
        assert f["fileSize"] == len(body)


def test_server_zip_downloads_other_mods_instead_of_bundling_them(tmp_path):
    mods, ours, template = setup(tmp_path)
    out = tmp_path / "s.zip"
    mp.build_server_zip(out, mods, ours, template)
    z = zipfile.ZipFile(out)
    assert "mods/tacz.jar" not in z.namelist()  # third-party jars are not ours to republish
    for script in ("download-mods.sh", "download-mods.bat"):
        text = z.read(script).decode()
        assert "https://cdn.modrinth.com/tacz.jar" in text and "mods/tacz.jar" in text.replace("\\", "/")
        assert "sodium" not in text
    assert mods[0].sha512 in z.read("download-mods.sh").decode()
    assert z.getinfo("download-mods.sh").external_attr >> 16 & 0o111


def test_release_notes_exist_for_the_pack_version():
    # the release workflow publishes the text of this file; a missing one fails the release at the very end
    assert (mp.ROOT / f"release-notes/breachpoint-{mp.VERSION}.md").exists()


def test_pack_ships_the_mod_version_gradle_builds():
    props = (mp.ROOT / "breachpoint/gradle.properties").read_text()
    version = [l.split("=", 1)[1].strip() for l in props.splitlines() if l.startswith("mod_version=")][0]
    assert f"mods/breachpoint-1.21.1-{version}.jar" in mp.OURS
