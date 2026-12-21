# Breachpoint: tactical round-based PvP modpack (NeoForge 1.21.1)

## Intent

A CS / Valorant style team shooter inside Minecraft. Two teams play short rounds on one of several arenas, earn
money from round results and kills, and spend it in a buy phase on guns, armour and utility. Guns come from
Timeless and Classics Zero (TaCZ). Every new world is a copy of one template world that already contains the lobby
and all arenas, using our Forced Template World mod.

The user asked for **bomb plant/defuse (mode A)** now, and for the code to be ready for **elimination rounds
(mode B)** later.

## Goals

- First to 13 round wins, bomb plant/defuse, side swap at half time.
- A round economy that makes CS-style decisions matter: buy, save, force buy.
- Several arenas in one world, selected when starting a match.
- Works in singleplayer-hosted LAN and on a dedicated server.
- Mode B can be added as one new class, without touching the round engine, economy or shop.

## Non-goals

- Mode B itself (only the seam for it).
- Matchmaking, ranked play, persistent stats between matches.
- Agents or abilities (Valorant style). Utility is limited to grenades.
- Our own guns. Every gun is a TaCZ gun.

## Anti-goals (a failure even if it works)

- Copying CS or Valorant names, maps, art or sounds. Names, arenas and the bomb are our own.
- Arenas that get damaged during play (blocks broken by players or explosions).
- A shop that can be exploited: buying outside the buy phase or the spawn area, or selling for money.
- Rounds that can get stuck (a disconnect, a death in the void, the bomb carrier leaving).

## Constraints

- NeoForge 1.21.1, Java 21, built with ModDevGradle.
- TaCZ official NeoForge 1.21.1 build, 1.2.0-hotfix2 (Modrinth `timeless-and-classics-zero`). It has no hand
  grenades, so the grenades are ours.
- TaCZ API used: `GunItemBuilder` (gun with full magazine and fire mode), `AmmoItemBuilder`, `IGun`,
  `EntityKillByGunEvent` (attacker, victim, gun id, headshot) for kill rewards and the kill feed.
- Forced Template World only runs on the client (Create New World). On a dedicated server the template world is
  unzipped as `world/` by hand. The game mode itself is server-side and doesn't depend on the template mod.

## Approaches

1. **One game-mode mod, round engine with a pluggable mode (picked).** A Java NeoForge mod owns teams, the round state
   machine, economy, shop, bomb and HUD. A `GameMode` interface decides win conditions and per-mode payouts;
   `BombDefusalMode` is the first implementation and `EliminationMode` comes later. Pick: full control over
   timers, the HUD and anti-exploit rules, and it's how the user's other mods are built.
2. **KubeJS scripts plus a shop mod.** Faster to start, but round timers, freezing, a bomb with plant/defuse
   progress and a HUD are awkward in scripts, and we'd lean on two extra mods. Dropped.
3. **Separate mods per mode.** Duplicates the engine, economy and shop for mode B. Dropped.

## What gets built

### 1. Forced Template World 2.0.0 (NeoForge 1.21.1 port)

Same behaviour as 1.0.1 (see the Dungeon-crawler-modpack repo, `forced-template-world/`): Create New World skips the
creation screen and copies `config/forcedtemplateworld.zip`, with a progress bar and a Cancel button; an empty world
list stays on the list. Port only: `neoforge.mods.toml`, NeoForge mod entry point, `FMLPaths`, 1.21.1 names for
`CreateWorldScreen.openFresh` and `loadLevel`. Lives in this repo as `forced-template-world/`. The 1.20.1 version in
the dungeon repo is left alone.

### 2. Breachpoint mod (`breachpoint`)

**Teams.** Attackers and Defenders, backed by vanilla scoreboard teams (coloured names, friendly fire off, enemy name
tags hidden through walls). `/bp join attackers|defenders|spectators`, `/bp join auto` (balances), and a lobby sign
or button can run the same commands.

**Arenas.** Stored in the world's saved data, so arenas travel with the template world. Made by an operator
standing in the world:
- `/bp arena create <name>`, `/bp arena delete <name>`, `/bp arena list`
- `/bp arena spawn <name> attackers|defenders` adds a spawn point at your position and facing (up to 5 a side)
- `/bp arena site <name> A|B <from> <to>`: the box where the bomb can be planted
- `/bp arena buyzone <name> attackers|defenders <from> <to>`: where the buy menu works
- `/bp arena bounds <name> <from> <to>`: anyone outside it during a round dies (void, out-of-map)
- `/bp lobby`: where players go between matches
An arena is only playable when it has at least one spawn per side and, for mode A, both sites.

**Match flow (mode A).**
`/bp start <arena> [mode]` (operators). Then, per round:
1. **Buy phase, 20 s.** Everyone teleports to their team's spawns, is healed, frozen in place (can look around and
   buy), in Adventure mode so no blocks can be broken. Dropped items in the arena are cleared. One attacker gets the
   bomb.
2. **Live, 1:55.** Movement is freed. Natural regeneration is off for the whole match; hunger is kept full.
3. **Bomb planted, 40 s** (replaces the round clock). Defenders must defuse.
4. **Round end, 5 s.** Result title, money paid, then next round.

Round ends: all attackers dead before a plant → defenders win; all defenders dead → attackers win; clock runs out
with no plant → defenders win; bomb explodes → attackers win; bomb defused → defenders win. Killing all attackers
after a plant doesn't end the round: the bomb still has to be defused.

12 rounds per half, sides swap after round 12 (money reset to the start amount, loss streaks reset). First to 13 wins.
At 12–12 the match ends as a draw (my call; overtime is a later option). `/bp stop` ends a match early.
Match end: winner title, everyone back to the lobby, inventories cleared.

**Death.** A killed player drops their guns, armour stays lost, and they become a spectator until the round ends.
Dropped guns can be picked up by anyone. Survivors keep everything into the next round, like CS.
Disconnecting counts as dying; rejoining mid-round puts you in spectator until the next round.

**The bomb ("Breach Charge").** A held item given to one random attacker. Hold use for 4 s inside a site, standing
still, to plant; it becomes a block that ticks faster as it runs out. Hold use on it for 10 s (5 s with a defuse
kit) to defuse, cancelled by moving or taking damage. Dropped on death; only attackers can pick it up. Explosion
kills every player within 15 blocks and damages players up to 25 blocks, with no block damage. It can't be thrown
away out of the arena (dropping outside the bounds teleports it to the nearest attacker spawn).

**Economy.** Money is per match, capped at $9,000. Values (all in `config/breachpoint/economy.json`):
- Start of each half: $800
- Round win: $3,250 (bomb exploded: $3,500; defused: $3,500)
- Round loss: $1,400, +$500 for each consecutive loss, up to $3,400
- Planting the bomb: +$300 to the planter, and +$800 to every attacker even if they lose
- Kills: weapon category reward (pistol $300, rifle $300, SMG $600, shotgun $900, sniper $100, melee $1,500,
  grenade $300). Teamkills: −$300.
- Attackers who survive a round they lost by time run-out get no loss bonus (they saved instead of planting).

**Shop.** Opens with **B** (rebindable) while in your buy zone during the buy phase, and for the first 15 s of
the live phase while still in the buy zone. Categories: Pistols, SMGs, Shotguns, Rifles, Snipers, Heavy, Gear,
Grenades. Buying a gun gives a TaCZ gun with a full magazine and 2 spare magazines of its ammo; buying a second
primary drops the old one. Gear: Kevlar vest $650 (unbreakable iron chestplate), vest + helmet $1,000, defuse kit
$400 (defenders only). Grenades: frag $300, smoke $300, flash $200; carry limits 1 frag, 1 smoke, 2 flash.
Every price and item is in `config/breachpoint/shop.json`, using TaCZ gun ids, so a pack maker can change
guns or prices. The server checks every purchase (phase, zone, money, team, limits). No selling, no refunds.
Everyone starts with a free pistol (Glock 17 for attackers, P320 for defenders) and a knife.

Default lineup (TaCZ ids, CS-like prices):
- Pistols: glock_17 (free/$200), p320 ($200), cz75 ($500), deagle ($700)
- SMGs: hk_mp5a5 ($1,500), ump45 ($1,200), p90 ($2,350), vector45 ($1,700)
- Shotguns: m870 ($1,050), m1014 ($2,000)
- Rifles: ak47 ($2,700, attackers), m4a1 ($2,900, defenders), aug ($3,000), sks_tactical ($1,800)
- Snipers: ai_awp ($4,750), m700 ($1,700)
- Heavy: m249 ($5,200)

**Grenades (our items, thrown with use).**
- Frag: bounces, explodes after 2 s, damage with falloff over 6 blocks, no block damage.
- Smoke: lands, then for 15 s fills a 5-block sphere with thick particles; players inside get blindness, and
  name tags inside the cloud are hidden.
- Flash: explodes after 1.5 s; players with line of sight get blindness for up to 3 s, scaled by how directly
  they were looking at it.

**HUD.** Top centre: attacker score, round clock (or bomb icon when planted), defender score, alive count per team.
Bottom right: your money, and the last money change (+$3,250). Buy phase banner. Kill feed in the top right
(killer, gun name, headshot mark, victim). Titles for round and match results.

**Mode seam.** `GameMode` decides: whether the arena is valid for it, what happens at round start (who gets the
bomb), win checks on death / clock / bomb events, and payouts by round result. `EliminationMode` will be: no bomb,
no sites, last team alive wins, time run-out is a draw round (or win by team with most alive). The round engine,
teams, economy, shop, HUD and arenas don't know which mode runs.

### 3. Template world

A flat void world containing:
- A lobby with team join buttons and a "how to play" board.
- Two small starter arenas built by us with blocks, each with A and B sites, buy zones, spawns and bounds set
  up, so `/bp start <arena>` works on a fresh copy. They're placeholders for the user's own maps.
Built by script on a dev server (a reproducible build, not hand-saved), saved in 1.21.1, zipped as
`forcedtemplateworld.zip`. The same zip is shipped for servers (unzip as `world/`).

### 4. The modpack

`Breachpoint-<version>.mrpack` (made with the user's `mrpack-maker`, updated for NeoForge if needed) with:
TaCZ, Breachpoint, Forced Template World, Simple Voice Chat, and Sodium if it's compatible with TaCZ's
renderer (checked in the test client; dropped if not). The template zip goes in `overrides/config/`.
A server pack zip too: server mods (no Sodium), `world/`, and a README.

## Left to the builder

- Exact class layout, networking (payloads for buy requests, HUD sync), and data formats beyond the fields above.
- Arena layouts for the two starter maps.
- Particle and sound choices for grenades and the bomb (vanilla sounds/particles only).
- How to test multiplayer flows (fake players / game tests for round logic, unit tests for the economy and
  state machine, plus screenshots from the test client per the user's standing request).
