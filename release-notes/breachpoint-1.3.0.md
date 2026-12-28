# Breachpoint 1.3.0

A new map, fixes from playing, and slower kills. The Breachpoint mod is now 1.1.0.

## New map: Frostbite

Snow and spruce. Defenders hold the north, attackers come from the south. **A** is the long west lane, which
defenders reach through a door in its north wall. **B** is a yard in the north-east with a raised deck. A log cabin
with doors on every side and low windows to shoot through sits in the middle. Start it with `/bp start frostbite`.
**Only in new worlds** (or a new server world): existing worlds keep their two maps.

## Every map dressed up

All three maps got more cover and decoration. Spawns, sites and routes stay where they were.

- **Dustline:** a plaza with a gold-topped obelisk in mid, market stalls with cloth roofs, a ruined house in the
  west lane, palm trees, awnings on pillars over both spawns, banners, and more crates and low walls on both sites.
- **Foundry:** storage tanks and shipping containers in both yards, pillars and hanging lamps in the hall, copper
  pipes along the walls, hazard stripes in the doorways, pallets by both spawns, and more cover on both sites.
- **Frostbite:** spruce trees, woodpiles, snowmen, lamp posts around the cabin, a chimney and eaves on the cabin
  with snow on the roof, a rug inside, and a worn dirt track from the attacker spawn.

**Maps only change in new worlds** (or a new server world).

## Fixes

- **Ammo refills every round.** Every gun you carry into a new round gets a full magazine and its spare
  magazines back.
- **No hunger.** Food stays full everywhere and the hunger bar is hidden.
- **Buying a gun no longer drops your old one.** The new gun takes the old one's slot. The old gun and its spare
  ammo are removed, and nothing ends up on the floor. (What you carry still drops when you die.)
- **Half time is announced.** After round 12 teams already swapped sides (attackers defend, defenders attack, money
  resets). Now the first round of the second half shows "Half time: Sides switched, you are now …" on screen.

- **Longer fights.** Guns now do 30% of TaCZ's damage to players. Before, an AK killed in 3 body shots
  (a fifth of a second). Now it takes 8 body shots or 5 headshots. An AWP still kills with one headshot, or two to the
  body. Every gun keeps its character, just slower. Server owners can change this with `gunDamagePercent` in
  `config/breachpoint/match.json` (100 = the old damage).
- **The Defuse Kit is used up** when you finish a defuse with it; buy another for the next one. A defuse you stop
  partway keeps the kit.

These work in existing worlds; no new world needed.
