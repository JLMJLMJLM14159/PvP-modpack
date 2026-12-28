"""Builds the Breachpoint modpack (.mrpack for Modrinth-format launchers) and the dedicated-server zip.

Usage (from the repository root, after building both mods):
    python3 pack/tools/make_pack.py
Output: dist/Breachpoint-<VERSION>.mrpack and dist/Breachpoint-server-<VERSION>.zip

Mods from Modrinth are pinned by version id below; their jars are downloaded once into pack/cache/ (for the server
zip and for the hashes) and checked against the hashes Modrinth publishes.
"""
from __future__ import annotations

import hashlib
import json
import sys
import time
import urllib.request
import zipfile
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
NAME = "Breachpoint"
VERSION = "1.3.0"  # the pack
MOD_VERSION = next(l.split("=", 1)[1].strip() for l in (ROOT / "breachpoint/gradle.properties").read_text().splitlines()
                   if l.startswith("mod_version="))
MINECRAFT = "1.21.1"
NEOFORGE = "21.1.268"

# (Modrinth version id, server side). "unsupported" = client only: left out of the server's download script.
REMOTE = [
    ("ynVt8gti", "required"),     # Timeless and Classics Zero 1.2.0-hotfix2
    ("2s7zUspF", "required"),     # Simple Voice Chat 2.6.22
    ("npJ9iftz", "unsupported"),  # Sodium 0.8.15
    # performance, tested with TaCZ and all 38 game tests; their default settings are used
    ("DDUrRVCA", "required"),     # Lithium 0.15.4: server tick
    ("x7kQWVju", "required"),     # FerriteCore 7.0.3: memory
    ("bxqTIGhS", "required"),     # ModernFix 5.28.0: start-up time, memory
    ("EJzmEPZV", "unsupported"),  # ImmediatelyFast 1.6.15: HUD, text and entity rendering
    ("pp9lpd91", "unsupported"),  # EntityCulling 1.12.3: skips entities hidden behind walls
    ("vMfAKInY", "unsupported"),  # BadOptimizations 3.0.1: small client optimisations
    # play with friends without a server: "Open to LAN" gives an address anyone can join (host only)
    ("HXD8kS5O", "unsupported"),  # e4mc 6.2.3
]
OURS = {
    f"mods/breachpoint-1.21.1-{MOD_VERSION}.jar": ROOT / f"breachpoint/build/libs/breachpoint-1.21.1-{MOD_VERSION}.jar",
    "mods/forcedtemplateworld-1.21.1-2.0.0.jar": ROOT / "forced-template-world/build/libs/forcedtemplateworld-1.21.1-2.0.0.jar",
}
CLIENT_ONLY_OURS = {"mods/forcedtemplateworld-1.21.1-2.0.0.jar"}  # the server gets the world already unzipped
TEMPLATE = ROOT / "world/forcedtemplateworld.zip"

SERVER_PROPERTIES = """\
# Breachpoint server
level-name=world
gamemode=adventure
force-gamemode=true
difficulty=normal
pvp=true
allow-flight=true
spawn-protection=0
enable-command-block=false
spawn-monsters=false
spawn-animals=false
spawn-npcs=false
max-players=20
motd=Breachpoint
"""

SERVER_README = f"""\
Breachpoint server {VERSION} (Minecraft {MINECRAFT}, NeoForge {NEOFORGE})

1. Install Java 21.
2. Download the NeoForge {NEOFORGE} installer:
   https://maven.neoforged.net/releases/net/neoforged/neoforge/{NEOFORGE}/neoforge-{NEOFORGE}-installer.jar
3. In this folder run:  java -jar neoforge-{NEOFORGE}-installer.jar --installServer
   then download the other mods (Timeless and Classics Zero, Simple Voice Chat, Lithium, FerriteCore,
   ModernFix) from Modrinth:
   download-mods.bat (Windows) or ./download-mods.sh (Linux/macOS)
4. Read the Minecraft EULA (https://aka.ms/MinecraftEULA) and set eula=true in eula.txt.
5. Start the server with run.sh (Linux/macOS) or run.bat (Windows).
6. In the console, make yourself an operator:  op <your name>

The world in world/ already has the lobby and two arenas (dustline, foundry).
Players join a team with the signs in the lobby; an op starts a match with  /bp start dustline
Simple Voice Chat needs UDP port 24454 open as well as the game port.
"""


@dataclass(frozen=True)
class ModFile:
    path: str  # inside the instance, e.g. mods/tacz.jar
    url: str
    sha1: str
    sha512: str
    size: int
    local: Path
    client: str = "required"
    server: str = "required"


def hashes(p: Path) -> tuple[str, str, int]:
    body = p.read_bytes()
    return hashlib.sha1(body).hexdigest(), hashlib.sha512(body).hexdigest(), len(body)


def mod_from_file(local: Path, url: str, client: str = "required", server: str = "required") -> ModFile:
    sha1, sha512, size = hashes(local)
    return ModFile(f"mods/{local.name}", url, sha1, sha512, size, local, client, server)


def index(mods: list[ModFile]) -> dict:
    return {
        "formatVersion": 1,
        "game": "minecraft",
        "versionId": VERSION,
        "name": NAME,
        "summary": "Round-based tactical PvP with TaCZ guns: buy, plant, defuse.",
        "files": [{
            "path": m.path,
            "hashes": {"sha1": m.sha1, "sha512": m.sha512},
            "env": {"client": m.client, "server": m.server},
            "downloads": [m.url],
            "fileSize": m.size,
        } for m in mods],
        "dependencies": {"minecraft": MINECRAFT, "neoforge": NEOFORGE},
    }


def build_mrpack(out: Path, mods: list[ModFile], ours: dict[str, Path], template: Path) -> None:
    out.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("modrinth.index.json", json.dumps(index(mods), indent=2))
        for path, local in ours.items():
            z.write(local, f"overrides/{path}")
        z.write(template, "overrides/config/forcedtemplateworld.zip")


def build_server_zip(out: Path, mods: list[ModFile], ours: dict[str, Path], template: Path) -> None:
    out.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        server_mods = [m for m in mods if m.server != "unsupported"]
        # Third-party jars are downloaded from Modrinth by the owner, not republished in our zip.
        text(z, "download-mods.sh", download_sh(server_mods), 0o755)
        text(z, "download-mods.bat", download_bat(server_mods))
        for path, local in ours.items():
            if path not in CLIENT_ONLY_OURS:
                z.write(local, path)
        with zipfile.ZipFile(template) as t:
            for name in t.namelist():
                rel = name.split("/", 1)[1] if "/" in name else ""
                if rel and not name.endswith("/"):
                    text(z, f"world/{rel}", t.read(name))
        text(z, "server.properties", SERVER_PROPERTIES)
        text(z, "eula.txt", "# Set to true once you have read https://aka.ms/MinecraftEULA\neula=false\n")
        text(z, "README.txt", SERVER_README)


def text(z: zipfile.ZipFile, name: str, data, mode: int = 0o644) -> None:
    """Writes generated content with normal file permissions (writestr alone gives 0600) and today's date."""
    info = zipfile.ZipInfo(name, date_time=time.localtime()[:6])
    info.external_attr = mode << 16
    info.compress_type = zipfile.ZIP_DEFLATED
    z.writestr(info, data)


def download_sh(mods: list[ModFile]) -> str:
    lines = ["#!/bin/sh", "# Downloads the other mods this server needs from Modrinth and checks them.", "set -e",
             'cd "$(dirname "$0")"', "mkdir -p mods"]
    for m in mods:
        lines.append(f"curl -fL -o '{m.path}' '{m.url}'")
        lines.append(f"echo '{m.sha512}  {m.path}' | sha512sum -c -")
    return "\n".join(lines) + "\n"


def download_bat(mods: list[ModFile]) -> str:
    lines = ["@echo off", "rem Downloads the other mods this server needs from Modrinth.", 'cd /d "%~dp0"',
             "if not exist mods mkdir mods"]
    for m in mods:
        path = m.path.replace("/", "\\")
        lines.append(f'curl -fL -o "{path}" "{m.url}" || goto :error')
    lines += ["echo Done.", "goto :eof", ":error", "echo A download failed. Check your internet connection and run this again.",
              "exit /b 1"]
    return "\r\n".join(lines) + "\r\n"


def get(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": f"breachpoint-pack-builder/{VERSION}"})
    with urllib.request.urlopen(req) as r:
        return r.read()


def fetch(version_id: str, server: str, cache: Path) -> ModFile:
    """The version's primary file, downloaded into cache once and checked against Modrinth's sha512."""
    v = json.loads(get(f"https://api.modrinth.com/v2/version/{version_id}"))
    f = next(f for f in v["files"] if f["primary"])
    local = cache / f["filename"]
    if not local.exists() or hashes(local)[1] != f["hashes"]["sha512"]:
        cache.mkdir(parents=True, exist_ok=True)
        local.write_bytes(get(f["url"]))
    m = mod_from_file(local, f["url"], server=server)
    if m.sha512 != f["hashes"]["sha512"] or m.sha1 != f["hashes"]["sha1"]:
        raise SystemExit(f"hash mismatch for {f['filename']}")
    return m


def main() -> None:
    missing = [p for p in [*OURS.values(), TEMPLATE] if not p.exists()]
    if missing:
        sys.exit("build first, missing: " + ", ".join(map(str, missing)))
    mods = [fetch(vid, server, ROOT / "pack/cache") for vid, server in REMOTE]
    dist = ROOT / "dist"
    build_mrpack(dist / f"{NAME}-{VERSION}.mrpack", mods, OURS, TEMPLATE)
    build_server_zip(dist / f"{NAME}-server-{VERSION}.zip", mods, OURS, TEMPLATE)
    for p in sorted(dist.iterdir()):
        print(f"{p.relative_to(ROOT)}  {p.stat().st_size // 1024} KiB")


if __name__ == "__main__":
    main()
