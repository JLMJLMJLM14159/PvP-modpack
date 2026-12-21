# Forced Template World (NeoForge 1.21.1)

Every new world is a copy of one pre-made world. Pressing **Create New World**
skips the world creation screen completely: the template is unzipped and the
game loads straight into it.

Opening Singleplayer with no worlds (or deleting the last world) shows the
empty world list instead of jumping into world creation, so a world is only
ever made when the player presses Create New World.

No other mods are required.

## Setup (modpack makers)

1. Build the world in singleplayer, with the same modpack, on 1.21.1.
2. Before saving, set up the player the way new players should start
   (position, game mode, inventory). See the note below.
3. Zip the world folder (the one containing `level.dat`). The files can be at
   the zip root or inside one folder.
4. Name the zip **`forcedtemplateworld.zip`** and put it in the instance's
   **`config`** folder:

```
<instance>/
├── mods/
│   └── forcedtemplateworld-1.21.1-2.0.0.jar
└── config/
    └── forcedtemplateworld.zip
```

If the zip is missing, pressing Create New World shows an error that tells you
where the zip should be.

## Behaviour

- The copy is exact, byte for byte: name, seed, game mode, difficulty, cheats,
  game rules, data packs and the player all come from the template.
- Every world gets the template's name. Save folders are kept apart
  automatically ("My World", "My World (1)", ...). Players can rename a world
  afterwards with the world list's Edit button.
- The copy runs in the background with a progress bar and a Cancel button.
  Cancelling deletes the half-copied world.

### The player is copied too

In singleplayer, the world owner's player is loaded from `level.dat`, not from
`playerdata/<uuid>.dat`. Whoever opens a copied world gets the template's
saved player: position, inventory, XP, health and game mode.

## Notes

- Client-side only (singleplayer / LAN). On a dedicated server, unzip the
  world into the server folder as `world/` yourself.
- Save the template in 1.21.1, or players get the vanilla "back up this
  world?" prompt.

## Building

```bash
./gradlew build
```

The jar is written to `build/libs/forcedtemplateworld-1.21.1-2.0.0.jar`.
