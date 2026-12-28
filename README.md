# Breachpoint

A tactical, round-based PvP modpack for **Minecraft 1.21.1 (NeoForge)**. Two teams of up to 5 fight over two bomb
sites. Attackers plant the Breach Charge; defenders stop them or defuse it. You earn money every round and spend it
on guns ([Timeless and Classics Zero](https://modrinth.com/mod/timeless-and-classics-zero)), armor and grenades.

## What's in the pack

| Mod | Why |
|---|---|
| Breachpoint | the game mode: teams, rounds, economy, buy menu, Breach Charge, grenades, HUD |
| Forced Template World | every new world is a copy of the Breachpoint map (lobby + 3 arenas) |
| Timeless and Classics Zero | the guns |
| Simple Voice Chat | proximity voice |
| Sodium | rendering performance (client only) |
| Lithium, FerriteCore, ModernFix | server tick speed, memory, start-up time |
| ImmediatelyFast, EntityCulling, BadOptimizations | client rendering performance |
| e4mc | play with friends over the internet without a server (client only) |

## Install

**Players (singleplayer / joining a server):** import `Breachpoint-1.6.0.mrpack` into a launcher that reads Modrinth
packs (Modrinth App, Prism Launcher, ATLauncher). Create a new world: it opens straight into the lobby.

**Server:** unzip `Breachpoint-server-1.6.0.zip` and follow its `README.txt`: install NeoForge 21.1.268, run
`download-mods.sh` (or `download-mods.bat` on Windows) to fetch the other mods from Modrinth, accept the
EULA, run. The world is already built. Open UDP 24454 for voice chat.

**Friends, no server:** in your world press Esc → **Open to LAN** → **Start LAN World**. e4mc puts an address in chat
(like `something.e4mc.link`); click it to copy it and send it to your friends, who add it as a server in Multiplayer.
They need the same modpack. Keep **Allow Commands** on (you need it for `/bp start`); it gives your friends commands too.

## How to play

1. In the lobby, right-click a sign: **Attackers**, **Defenders** or **Any team** (or `/bp join attackers|defenders|auto`).
2. An operator starts a match: `/bp start dustline`, `/bp start foundry` or `/bp start frostbite` (add `deathmatch` for
   deathmatch, see below).
3. **Buy phase** (20 s): you're frozen in spawn and nobody can be hurt. Press **B** to open the buy menu (keys 1–8 switch category).
4. **Attackers** carry the Breach Charge (one random attacker gets it). Hold **4** on site A or B for 4 s to
   plant it. It explodes after 40 s.
5. **Defenders** hold **4** next to the planted charge (or right-click it) for 10 s (5 s with a Defuse Kit, which is used up by the defuse) to defuse it. Moving or
   taking damage cancels.
6. A round is won by killing the other team, by the charge exploding or being defused, or (defenders) when the
   clock runs out. First to **13** rounds wins. After round 12 teams swap sides: attackers defend, defenders attack, and money
   goes back to $800.
7. Survivors keep their guns, and every round starts with full ammo. There's no hunger.
   Guns do 30% of TaCZ's damage to players, so a fight lasts: an AK needs 8 body shots or 5 to the head, an AWP
   one headshot or two body shots.
   Uneven teams are balanced: the smaller side takes less damage from the other in proportion (1 v 2: half damage,
   2 v 3: two thirds), counted at the start of each round.
8. Dead players watch as spectators until the next round. What you were carrying drops where you died. Switching
   side mid-round counts as dying; you play for your new side from the next round.

### Deathmatch

`/bp start <arena> deathmatch [kills]`, for example `/bp start dustline deathmatch 30` (no number: 50 kills).

- Every kill scores for your team; the first team to the kill target wins. After 15 minutes the team ahead wins
  (a tie is a draw).
- Money is unlimited: everything in the buy menu is free and both teams can buy every gun. There's a 20 s buy phase at
  the start, and after that you can buy whenever you're in your own spawn.
- Everyone starts with the most grenades they can carry (1 frag, 1 smoke, 2 flashbangs).
- When you die you keep everything and respawn straight away in your spawn, with full health and ammo and 2 seconds
  where you can't be hurt.
- A kill refills your ammo (it reloads your guns too) and your grenades.
- No charge and no rounds. The kill target and time limit can be changed in `config/breachpoint/match.json`
  (`killTarget`, `deathmatchMinutes`).

### Your loadout and keys

In a match your hotbar has three fixed slots, like Valorant: **1** primary, **2** secondary (pistol), **3** knife.
Nothing can be moved around, the inventory screen doesn't open, and the off hand is unused. Ammo is kept inside each
gun (TaCZ shows it next to the magazine count) and refills every round.

| Key | What it does |
|---|---|
| 1 / 2 / 3 or mouse wheel | Primary, pistol, knife |
| **Q** | Throw a frag grenade |
| **E** | Throw a smoke grenade |
| **X** | Throw a flashbang |
| **4** (hold) | Plant the charge (attackers) or defuse it (defenders) |
| **F** | Swap for the gun on the floor you're looking at (the gun in that slot drops in its place) |
| **Y** | Drop the gun in your hands, for a teammate |
| **B** | Buy menu |

All of these can be changed in Options > Controls > Key Binds > Breachpoint. Guns on the floor are only picked up
with F, never by walking over them; grenades and the charge are still picked up by walking over them.

### Grenades

- **Frag**: goes off after 2 s; heavy damage up close, less further out, and a push. Walls and cover protect you.
- **Smoke**: blooms into a 5-block cloud for 15 s that nobody can see through.
- **Flashbang**: goes off after 1.5 s and whites out anyone looking at it within 20 blocks (not through walls or smokes).

Grenades bounce off walls and roll a few blocks on the floor before they stop.

### Money

You start with $800 (cap $9,000). Round win: $2,400 (or $2,600 by charge). Round loss: $1,100, +$400 for each loss
in a row, up to $2,700. Planting: +$600 for every attacker, +$200 for the planter. Kills pay by weapon: pistol $225,
SMG $450, shotgun $675, rifle $225, sniper $75, knife $1,125, grenade $225. Killing a teammate costs $300.
Buying a gun when you already have one in that slot sells the old one for half its price (the buy menu shows how much).

### Buy menu

Pistols, SMGs, shotguns, rifles (AK-47 attackers only, M4A1 defenders only), snipers, heavy, gear (Kevlar,
Kevlar + Helmet, Defuse Kit for defenders) and grenades (carry one frag, one smoke and two flashbangs).
Buying a second primary (or pistol) replaces the one you hold: the old one and its ammo go away. You can only buy in your spawn during the buy phase.

## Commands

| Command | Who | |
|---|---|---|
| `/bp join attackers\|defenders\|auto\|spectators` | everyone | pick a side |
| `/bp status` | everyone | score, round, phase |
| `/bp lobby tp` | everyone | back to the lobby |
| `/bp start <arena> [mode]` | op | start a match (mode `bomb`, the default) |
| `/bp stop` | op | end the match |
| `/bp lobby set` | op | lobby spawn = where you stand, facing where you look |
| `/bp arena …` | op | make and edit arenas (below) |

## Making your own arena

Build it anywhere in the world, then:

```
/bp arena create mymap
/bp arena bounds mymap <x1 y1 z1> <x2 y2 z2>       anything outside counts as out of the arena
/bp arena site mymap A <x1 y1 z1> <x2 y2 z2>       and B
/bp arena buyzone mymap attackers <x1 y1 z1> <x2 y2 z2>   and defenders
/bp arena spawn mymap attackers                     where you stand; repeat for up to 5 per side
/bp arena info mymap                                says what's missing, or "Ready for bomb"
```

`/bp arena clearspawns`, `/bp arena delete` and `/bp arena list` do what they say. The two built-in arenas come from
`world/tools/make_world.py`; see [world/README.md](world/README.md) to change them.

## Settings

The server writes its settings on first start to `config/breachpoint/`:

- `match.json` — buy time, round time, charge timer, rounds per half, rounds to win, and `gunDamagePercent`:
  how much of a TaCZ gun's damage a shot does to a player (default 30; 100 is TaCZ's own, a rifle kill in 0.2 s).
- `economy.json` — every money value above.
- `shop.json` — what's for sale: name, category, price, team, TaCZ item id, spare magazines.

A broken file is reported in the log and the defaults are used. Restart the server after editing.

## Building from source

```
cd forced-template-world && ./gradlew build
cd breachpoint && ./gradlew test runGameTestServer build
python3 -m pytest world/tools pack/tools
python3 pack/tools/make_pack.py          # dist/Breachpoint-<version>.mrpack and the server zip
```

Releases: Actions > Release > Run workflow with the version (or push a tag `v<version>`); the workflow in `.github/workflows/release.yml` builds and publishes everything,
with the text from `release-notes/breachpoint-<version>.md`.
