# Breachpoint template world

`forcedtemplateworld.zip` is the world every new singleplayer world (and the server) starts from: a lobby at
x −1000 with team-join signs, **Dustline** at x 0, **Foundry** at x 1000 and
**Frostbite** at x 2000, all registered and "Ready for bomb".

Rebuild it after changing an arena in `tools/make_world.py`:

1. `python3 world/tools/make_world.py` writes `datapack/breachpoint_build/`.
2. Copy that folder to `breachpoint/run-server/world/datapacks/` (delete `run-server/world` first for a clean world;
   `run-server/server.properties` must make a void flat world).
3. `cd breachpoint && ./gradlew runServer`, then type `function breachpoint_build:build`, wait for
   "Breachpoint template world built", check `bp arena info dustline`, `foundry` and `frostbite`, then `stop`.
4. `python3 world/tools/package_world.py breachpoint/run-server/world world/forcedtemplateworld.zip`

Tests: `python3 -m pytest world/tools`.
