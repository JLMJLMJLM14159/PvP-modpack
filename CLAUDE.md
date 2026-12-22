# Notes for Claude

- After every update that changes gameplay, send the user in-game screenshots of the change (from the test client), without being asked.
- When listing changes, say whether the user has to start a new world for each one.

## This repo

- `breachpoint/` — the game-mode mod. Rules live in `core/` (no Minecraft imports, checked by `PurityTest`).
  Tests: `./gradlew test` (unit) and `./gradlew runGameTestServer` (in-game, fake players).
- `forced-template-world/` — copies `config/forcedtemplateworld.zip` into every new world.
- `world/` — the template world and the scripts that build it (see `world/README.md`).
- `pack/tools/make_pack.py` — builds `dist/Breachpoint-<version>.mrpack` and the server zip.
- Releases: Actions > Release > Run workflow (enter the version), or push a tag `v<version>`; `.github/workflows/release.yml` builds, tests and attaches everything.
  The notes come from `release-notes/breachpoint-<version>.md`.
