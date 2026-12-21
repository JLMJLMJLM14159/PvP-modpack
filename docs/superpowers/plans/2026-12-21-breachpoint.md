# Breachpoint Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A NeoForge 1.21.1 tactical round-based PvP modpack: the Breachpoint game-mode mod (bomb defusal), a ported Forced Template World, a template world with a lobby and two arenas, and `.mrpack` plus server pack.

**Architecture:** The rules live in a pure-Java `core` package (match flow, round result checks, economy, shop rules) with JUnit tests and no Minecraft imports. A thin Minecraft layer (`match`, `arena`, `shop`, `bomb`, `grenade`, `hud`) feeds it events and applies its decisions. The game mode is an interface (`GameMode`), so elimination mode is one more implementation later.

**Tech Stack:** Java 21, NeoForge 21.1.268, ModDevGradle 2.0.151, Gradle wrapper 8.10+, JUnit 5, TaCZ `tacz-neoforge-1.21.1-1.2.0-hotfix2` (compileOnly + runtime in dev), Python 3 for the arena builder and pack tools.

**Spec:** `docs/superpowers/specs/2026-12-21-pvp-modpack-design.md`

## Global Constraints

- Minecraft 1.21.1, NeoForge `[21.1,)`, Java 21.
- Mod ids: `breachpoint`, `forcedtemplateworld`. Package roots `com.breachpoint`, `com.forcedtemplateworld`.
- Breachpoint version `1.0.0`; Forced Template World version `2.0.0`. Jar names `<modid>-1.21.1-<version>.jar`.
- No names, maps, art or sounds from CS or Valorant. Vanilla sounds and particles only.
- `core` package: no `net.minecraft` / `net.neoforged` imports (checked by a test, Task 2).
- Nothing in a match breaks blocks: players are in Adventure mode, explosions use `Level.ExplosionInteraction.NONE`.
- Every config file is created with defaults on first server start under `config/breachpoint/`; a broken file is logged and the defaults (or previous values) are used.
- Money cap $9,000; start $800; all values below are defaults in `economy.json`.
- After each task that changes gameplay: screenshots from the test client (runClient under Xvfb) sent to the user.

## Review Focus

1. **A player disconnects mid-round, or the bomb carrier does.** Counts as a death; the bomb drops at their position (or nearest attacker spawn if outside bounds); the round can still end. Test: Task 5 `disconnectCountsAsDeathAndRoundEnds`, Task 8 `carrierLeavingDropsBomb`.
2. **Only one team has players, or teams change mid-match.** `/bp start` refuses unless both sides have ≥1 player; joining mid-match puts you in spectator until the next round; an empty side at round start ends the match (other side wins). Test: Task 5 `emptySideEndsMatch`.
3. **Buying at the edge: exactly enough money, a full slot, the second primary, the grenade limit.** Exactly-enough succeeds and leaves $0; second primary drops the old one; 3rd flash refused. Test: Task 3 `ShopRulesTest`.
4. **Round ends on the same tick as the bomb explodes / defuse completes / clock hits 0.** Priority: bomb exploded or defused > elimination > time. A defuse finishing on the explosion tick counts as defused. Test: Task 2 `BombDefusalRulesTest.defuseBeatsExplosionSameTick`.
5. **Falling out of the arena or a player dying to non-gun damage (fall, grenade, bomb).** Counts as a death; kill reward goes to the last attacker within 5 s if any, else nobody. Test: Task 5 `voidDeathCounts`.

---

## File Structure

```
PvP-modpack/
  README.md                         pack overview, how to play, commands
  CLAUDE.md                         copied standing notes (screenshots; say if a new world is needed)
  forced-template-world/            Task 1 (port)
  breachpoint/
    build.gradle, settings.gradle, gradle.properties, gradlew*, gradle/
    libs/                           TaCZ jar for compileOnly (not committed if >50MB: downloaded by a gradle task)
    src/main/java/com/breachpoint/
      Breachpoint.java              mod entry, registries, config load
      core/                         pure rules (Tasks 2-3)
        Side.java Phase.java RoundEndReason.java RoundResult.java
        RoundSnapshot.java BombState.java
        GameMode.java BombDefusalRules.java
        MatchFlow.java MatchSettings.java
        Economy.java EconomySettings.java WeaponCategory.java
        ShopEntry.java ShopRules.java Loadout.java PurchaseResult.java
      config/BpConfig.java          json load/save for economy.json, shop.json, match.json
      arena/Arena.java ArenaStore.java ArenaCommands.java Box.java
      match/MatchManager.java Teams.java MatchCommands.java PlayerRules.java KillCredit.java
      mode/BombDefusalMode.java     MC side of mode A
      shop/ShopService.java ShopCatalog.java BuyPayload.java
      bomb/BreachChargeItem.java ChargeBlock.java ChargeBlockEntity.java DefuseKitItem.java BombService.java
      grenade/GrenadeItem.java GrenadeEntity.java GrenadeKind.java
      net/Payloads.java HudSyncPayload.java KillFeedPayload.java OpenShopPayload.java
      client/HudOverlay.java KillFeed.java ShopScreen.java Keys.java ClientState.java
    src/main/resources/... assets/breachpoint/(lang, models, textures, blockstates), data/breachpoint/...
    src/test/java/com/breachpoint/core/*Test.java
    src/test/java/com/breachpoint/gametest/MatchGameTests.java
  world/
    tools/make_world.py             writes the build function + arena setup commands
    tools/test_make_world.py
    datapack/breachpoint_build/     generated, used once on the dev server
  pack/
    tools/make_pack.py              .mrpack + server zip builder (adapted from mrpack-maker)
    tools/test_make_pack.py
  release-notes/
```

---

### Task 1: Forced Template World 2.0.0 for NeoForge 1.21.1

**Files:**
- Create: `forced-template-world/` copied from `Dungeon-crawler-modpack/forced-template-world/` (git history not needed)
- Modify: `build.gradle` (plugin `net.neoforged.moddev` 2.0.151, `neoForge { version = "21.1.268" }`, Java 21, mixin via `neoforge.mods.toml` `[[mixins]]`), `gradle.properties`, `src/main/templates/META-INF/neoforge.mods.toml` (rename from mods.toml), `ForcedTemplateWorld.java` (`net.neoforged.fml.common.Mod`, `net.neoforged.fml.loading.FMLPaths`, constructor `(IEventBus, ModContainer)`), `CreateWorldScreenMixin.java` (check 1.21.1 signature of `openFresh(Minecraft, Screen)` and `WorldOpenFlows.openWorld`/`loadLevel`), `README.md`.

**Interfaces:** Produces `forcedtemplateworld-1.21.1-2.0.0.jar`; reads `config/forcedtemplateworld.zip`.

- [ ] **Step 1:** Copy, switch build to NeoForge, fix imports. `./gradlew build` → BUILD SUCCESSFUL.
- [ ] **Step 2:** In 1.21.1 `CreateWorldScreen.openFresh` is `openFresh(Minecraft, @Nullable Screen)` and the load call is `mc.createWorldOpenFlows().openWorld(folder, onFail)` (1.20.1's `loadLevel(Screen,String)` was renamed). Verify against the decompiled 1.21.1 class in the Gradle cache and adjust. Check `WorldCopier` uses only JDK APIs (unchanged).
- [ ] **Step 3:** runClient under Xvfb with a test zip (any 1.21.1 world) in `run/config/`: Singleplayer with no worlds shows the empty list; Create New World shows the progress screen then loads the world; Cancel removes the half-copied folder; missing zip shows the error naming the path. Screenshot each.
- [ ] **Step 4:** README: "NeoForge 1.21.1", jar name, save the template in 1.21.1. Commit `Forced Template World 2.0.0: NeoForge 1.21.1 port`.

### Task 2: Breachpoint project and the pure round rules

**Files:**
- Create: `breachpoint/` gradle project (ModDevGradle, JUnit 5 `testImplementation`, TaCZ `compileOnly files("libs/tacz-...jar")` + `runtimeOnly` for dev runs; a `downloadTacz` task fetches the jar from `https://cdn.modrinth.com/data/SzzJttH8/versions/ynVt8gti/tacz-neoforge-1.21.1-1.2.0-hotfix2.jar` into `libs/` if missing, `libs/` is git-ignored). `neoforge.mods.toml` declares `tacz` as `required`, `versionRange="[1.2.0,)"`.
- Create: `core/Side.java`, `Phase.java`, `RoundEndReason.java`, `RoundResult.java`, `BombState.java`, `RoundSnapshot.java`, `GameMode.java`, `BombDefusalRules.java`, `MatchSettings.java`, `MatchFlow.java`
- Test: `core/BombDefusalRulesTest.java`, `core/MatchFlowTest.java`, `core/PurityTest.java`

**Interfaces (Produces):**
```java
enum Side { ATTACKERS, DEFENDERS; Side other(); }
enum Phase { WAITING, BUY, LIVE, PLANTED, ROUND_END, MATCH_END }
enum RoundEndReason { ATTACKERS_ELIMINATED, DEFENDERS_ELIMINATED, TIME_EXPIRED, BOMB_EXPLODED, BOMB_DEFUSED }
record RoundResult(Side winner, RoundEndReason reason) {}
enum BombState { NOT_PLANTED, PLANTED, EXPLODED, DEFUSED }
record RoundSnapshot(int attackersAlive, int defendersAlive, boolean clockExpired, BombState bomb) {}
interface GameMode {               // rules half of a mode; pure
  String id();                      // "bomb", later "elimination"
  boolean usesBomb();
  Optional<RoundResult> check(RoundSnapshot s);
}
final class BombDefusalRules implements GameMode { ... }
record MatchSettings(int buySeconds, int roundSeconds, int bombSeconds, int roundEndSeconds,
                     int roundsPerHalf, int roundsToWin) { static MatchSettings defaults(); } // 20,115,40,5,12,13
final class MatchFlow {
  MatchFlow(GameMode mode, MatchSettings s);
  void start();                     // -> BUY, round 1, seconds = buySeconds
  List<FlowEvent> tickSecond(RoundSnapshot s); // advances clocks, returns events
  List<FlowEvent> onChange(RoundSnapshot s);   // call on death/plant/defuse/explode, same tick
  Phase phase(); int round(); int secondsLeft(); int score(Side s);
  boolean sidesSwapped();           // true from round roundsPerHalf+1
  Optional<Side> matchWinner();     // empty + phase MATCH_END = draw
}
sealed interface FlowEvent permits RoundStarted, LivePhaseStarted, RoundEnded, HalfTime, MatchEnded {}
record RoundStarted(int round) ; record LivePhaseStarted(int round);
record RoundEnded(RoundResult result, int attackersScore, int defendersScore);
record HalfTime(); record MatchEnded(Optional<Side> winner);
```
Scores are kept per **team as it started** ("team 1" = attackers in the first half) — `score(Side)` answers for the side that team currently plays. Implementer stores `int[] teamScore` and maps through `sidesSwapped()`.

- [ ] **Step 1: Failing tests.**
  - `BombDefusalRulesTest`: `defendersWinWhenAttackersDeadBeforePlant` (0,3,false,NOT_PLANTED → DEFENDERS/ATTACKERS_ELIMINATED); `plantedBombNeedsDefuseEvenIfAttackersDead` (0,3,false,PLANTED → empty); `attackersWinOnElimination` (2,0,…,NOT_PLANTED → ATTACKERS/DEFENDERS_ELIMINATED); `timeOutWithoutPlantDefendersWin` (2,2,true,NOT_PLANTED → DEFENDERS/TIME_EXPIRED); `clockIgnoredOncePlanted` (2,2,true,PLANTED → empty); `explosionAttackersWin`; `defuseDefendersWin`; `defuseBeatsExplosionSameTick` (callers pass DEFUSED when both happen — assert MatchFlow chooses DEFUSED: see MatchFlowTest).
  - `MatchFlowTest`: `startGoesToBuyWith20s`; `buyThenLiveAfter20Ticks`; `roundEndsAfter5sStartsNextBuy`; `plantSwitchesTo40sClock` (onChange PLANTED → phase PLANTED, secondsLeft 40); `halfTimeAfterRound12SwapsSides` (team 1 wins 12 rounds as attackers → after round 12 a HalfTime event, `sidesSwapped()`, `score(DEFENDERS)==12`); `firstTo13Wins`; `twelveAllIsDraw` (24 rounds split → MATCH_END, `matchWinner()` empty); `emptySideEndsMatch` (RoundStarted with snapshot (2,0) → MatchEnded(ATTACKERS)).
  - `PurityTest`: scans `src/main/java/com/breachpoint/core/**/*.java` text for `import net.minecraft` / `import net.neoforged` → none.
- [ ] **Step 2:** `./gradlew test` → FAIL (classes missing).
- [ ] **Step 3:** Implement the types above. Tie rule in `MatchFlow.onChange`: when a snapshot has bomb DEFUSED it wins over EXPLODED (the MC layer reports the higher-priority state when both happen in one tick: defused).
- [ ] **Step 4:** `./gradlew test` → all PASS; `./gradlew build` → BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit `Breachpoint: project and round rules`.

### Task 3: Economy and shop rules (pure)

**Files:**
- Create: `core/WeaponCategory.java`, `EconomySettings.java`, `Economy.java`, `ShopEntry.java`, `Loadout.java`, `PurchaseResult.java`, `ShopRules.java`
- Test: `core/EconomyTest.java`, `core/ShopRulesTest.java`

**Interfaces (Produces):**
```java
enum WeaponCategory { PISTOL, SMG, SHOTGUN, RIFLE, SNIPER, HEAVY, MELEE, GRENADE, BOMB, OTHER }
record EconomySettings(int start, int cap, int winElimination, int winBomb, int lossBase, int lossStep, int lossMax,
                       int plantTeamBonus, int plantPlanterBonus, Map<WeaponCategory,Integer> killReward, int teamKillPenalty)
  { static EconomySettings defaults(); }   // 800, 9000, 3250, 3500, 1400, 500, 3400, 800, 300,
                                           // PISTOL 300 RIFLE 300 SMG 600 SHOTGUN 900 SNIPER 100 HEAVY 300 MELEE 1500 GRENADE 300 BOMB 300 OTHER 300, 300
final class Economy {
  Economy(EconomySettings s);
  void resetHalf(Collection<UUID> players);   // everyone = start, loss streaks 0
  int money(UUID p);  int lastChange(UUID p);
  boolean spend(UUID p, int amount);         // false if not enough, nothing changes
  void add(UUID p, int amount);              // clamps to [0, cap]
  void payKill(UUID killer, WeaponCategory c);
  void payTeamKill(UUID killer);             // -penalty, not below 0
  void payPlant(UUID planter);               // +planterBonus
  void payRound(RoundResult r, Map<UUID,Side> sides, Set<UUID> alive, boolean bombWasPlanted);
  int lossStreak(Side s);
}
record ShopEntry(String id, String name, ShopCategory category, int price, Optional<Side> team,
                 String itemKind /* "gun","armor_vest","armor_helmet","defuse_kit","grenade" */,
                 String itemId /* TaCZ gun id or grenade kind */, int spareMagazines, WeaponCategory killCategory, int carryLimit) {}
enum ShopCategory { PISTOLS, SMGS, SHOTGUNS, RIFLES, SNIPERS, HEAVY, GEAR, GRENADES }
record Loadout(Optional<String> primary, Optional<String> secondary, boolean vest, boolean helmet,
               boolean defuseKit, Map<String,Integer> grenades) {}
enum PurchaseResult { OK, NOT_BUY_TIME, NOT_IN_BUY_ZONE, NOT_ENOUGH_MONEY, WRONG_TEAM, ALREADY_OWNED, CARRY_LIMIT, DEAD }
final class ShopRules {
  static PurchaseResult check(ShopEntry e, Side side, int money, Loadout l, boolean buyTime, boolean inZone, boolean alive);
  static Loadout apply(ShopEntry e, Loadout l);   // new primary replaces old (caller drops the old item)
}
```
Payout rules (from the spec): winners get `winBomb` when the reason is BOMB_EXPLODED or BOMB_DEFUSED, else `winElimination`; winners' loss streak → 0. Losers get `min(lossBase + lossStep*streak, lossMax)` where `streak` is the count *before* this loss, then streak+1. Attackers who lose by TIME_EXPIRED and are alive get 0. If `bombWasPlanted` and attackers lost, every attacker also gets `plantTeamBonus`.

- [ ] **Step 1: Failing tests.**
  - `EconomyTest`: `startIs800`; `capAt9000`; `winByEliminationPays3250`; `winByDefusePays3500`; `lossBonusGrows1400_1900_2400_2900_3400_3400`; `winResetsLossStreak`; `attackersSurvivingTimeoutGetNothing` (alive attacker 0, dead attacker 1400); `plantBonusToAttackersOnLoss` (+800 on top of loss bonus); `killRewardsByCategory` (SMG +600, SNIPER +100, MELEE +1500); `teamKillNeverBelowZero`; `spendExactlyAllMoneyLeavesZero`; `spendTooMuchChangesNothing`; `lastChangeRecordsLatest`.
  - `ShopRulesTest`: `defuseKitDefendersOnly` (WRONG_TEAM for attackers); `notBuyTime`; `notInZone`; `deadCannotBuy`; `exactMoneyOk`; `secondPrimaryReplacesFirst` (apply ak47 then m4a1 → primary m4a1); `samePrimaryAlreadyOwned`; `thirdFlashRefused` (carryLimit 2 → CARRY_LIMIT); `helmetBundleWhenVestOwned` (vest+helmet entry price unchanged, sets both; ALREADY_OWNED if both owned).
- [ ] **Step 2:** `./gradlew test` → FAIL.
- [ ] **Step 3:** Implement. Money stored per UUID in a `HashMap`; unknown UUID treated as 0 for `money`.
- [ ] **Step 4:** `./gradlew test` → PASS.
- [ ] **Step 5:** Commit `Breachpoint: economy and shop rules`.

### Task 4: Arenas and config

**Files:**
- Create: `arena/Box.java` (record of two `BlockPos`, `contains(Vec3)`), `arena/Arena.java` (name; `List<Spawn>` per side (pos + yaw, ≤5); `Map<String,Box> sites` ("A","B"); `Map<Side,Box> buyZones`; `Box bounds`; Codec), `arena/ArenaStore.java` (`SavedData` in the overworld, key `breachpoint_arenas`; also stores the lobby spawn), `arena/ArenaCommands.java`, `config/BpConfig.java`, `config` default files `shop.json` (the spec's lineup), `economy.json`, `match.json`.
- Test: `src/test/.../core/ArenaValidationTest.java` for `ArenaRules.problems(ArenaShape, GameMode)` → `List<String>` (pure: counts of spawns per side, site names, buy zones, bounds present). Put `ArenaRules` and `ArenaShape` (record of counts/flags) in `core`.

**Commands (op level 2), under `/bp`:** `arena create|delete|list <name>`, `arena spawn <name> attackers|defenders` (adds at player pos/yaw; 6th refused), `arena clearspawns <name> <side>`, `arena site <name> A|B <from> <to>`, `arena buyzone <name> <side> <from> <to>`, `arena bounds <name> <from> <to>`, `arena info <name>` (lists problems or "Ready for bomb / elimination"), `lobby set`, `lobby tp`. Shows boxes with particle outlines for 10 s after setting them.

- [ ] **Step 1:** Failing `ArenaValidationTest`: `bombNeedsBothSites`, `needsSpawnEachSide`, `needsBuyZones`, `needsBounds`, `eliminationIgnoresSites` (use a stub `GameMode` with `usesBomb()=false`).
- [ ] **Step 2:** FAIL → implement `ArenaRules` → PASS.
- [ ] **Step 3:** Implement store, codecs, commands, config loading (Gson, pretty-printed; on parse error log and keep defaults). Shop entries whose TaCZ gun id isn't loaded (`TimelessAPI.getCommonGunIndex(id).isEmpty()`) are skipped with a log line at server start.
- [ ] **Step 4:** runClient: create an arena with every command, `/bp arena info` shows "Ready for bomb"; quit and reload the world → arena still there. Screenshot of info output and a site outline.
- [ ] **Step 5:** Commit `Breachpoint: arenas and config`.

### Task 5: Teams and the match loop

**Files:**
- Create: `match/Teams.java` (vanilla scoreboard teams `bp_attackers` red / `bp_defenders` blue / `bp_spectators` gray; friendly fire off; `nameTagVisibility HIDE_FOR_OTHER_TEAMS`), `match/MatchManager.java` (one match per server; owns `MatchFlow`, `Economy`, side map, alive set; ticks once per 20 ticks; applies FlowEvents), `match/PlayerRules.java` (freeze during BUY via movement-speed attribute modifier −100% and jump cancel; Adventure mode; full hunger; `naturalRegeneration` gamerule false during a match, restored after), `match/KillCredit.java` (last player damage within 5 s), `match/MatchCommands.java` (`/bp join attackers|defenders|spectators|auto`, `/bp start <arena> [bomb]`, `/bp stop`, `/bp status`).
- Test: `src/test/java/com/breachpoint/gametest/MatchGameTests.java` (NeoForge GameTest, mock server players via `GameTestHelper.makeMockServerPlayerInLevel()`), run with `./gradlew runGameTestServer`.

**Behaviour to wire:**
- `RoundStarted`: clear item entities inside the arena bounds; teleport each player to spawns (round-robin), heal to full, set Adventure (or Spectator for spectators/late joiners), freeze; dead players get the free pistol (attackers `glock_17`, defenders `p320`) + knife (`minecraft:iron_sword` renamed "Knife", unbreakable); `mode.onRoundStart`.
- `LivePhaseStarted`: unfreeze.
- Player death (`LivingDeathEvent`, server, in match): drop the TaCZ guns and grenades as items at the death spot, clear the rest, set Spectator after respawn (`gameRules doImmediateRespawn` true during match), update alive set, `flow.onChange`. Kill credit: `EntityKillByGunEvent` (category from shop entry of the gun id, headshot flag for the feed) else `KillCredit` (grenade → GRENADE, melee → MELEE, bomb → BOMB); teamkill → `payTeamKill`.
- Disconnect = death. Join mid-match = spectator, added to the alive set at the next RoundStarted.
- Players outside `bounds` during BUY/LIVE/PLANTED are killed (`/kill` equivalent with a generic damage source).
- `RoundEnded`: title to everyone ("Attackers win" / "Defenders win" + reason line), `economy.payRound`.
- `HalfTime`: swap scoreboard teams, clear inventories, `economy.resetHalf`.
- `MatchEnded`: title with the winner or "Draw", everyone to lobby in Adventure, inventories cleared, gamerules restored.
- `/bp start` refuses: no arena / arena problems (lists them) / a side with no players / match already running.

- [ ] **Step 1: Failing game tests.** `startRefusedWithEmptySide`; `roundStartTeleportsAndFreezes` (mock attacker and defender at their spawns, movement speed 0); `killingLastDefenderEndsRoundForAttackers` (score ATTACKERS 1, attacker money 800+3250+300); `disconnectCountsAsDeathAndRoundEnds`; `voidDeathCounts` (teleport victim below bounds → dead, round ends); `emptySideEndsMatch` (only defender leaves between rounds → match ends, attackers win).
- [ ] **Step 2:** `./gradlew runGameTestServer` → FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew runGameTestServer` → all pass; `./gradlew test` still pass.
- [ ] **Step 5:** runClient (one real player + `/bp` debug: allow `/bp start` with `-Dbreachpoint.solo=true` system property so one player can play a side against an empty side without the match ending; dev only). Screenshot buy-phase freeze and round-end title.
- [ ] **Step 6:** Commit `Breachpoint: teams and match loop`.

### Task 6: Shop (buy menu)

**Files:**
- Create: `shop/ShopCatalog.java` (loads `ShopEntry` list from `shop.json`), `shop/ShopService.java` (server: `PurchaseResult buy(ServerPlayer, String entryId)`; builds items: guns via `GunItemBuilder.create().setId(id).setAmmoCount(magSize).setAmmoInBarrel(true).setFireMode(default).build()` plus `AmmoItemBuilder.create().setId(ammoId).setCount(magSize*spareMagazines)`; mag size and ammo id from `TimelessAPI.getCommonGunIndex(id)`; vest = unbreakable iron chestplate named "Kevlar Vest", helmet = unbreakable iron helmet; tags items with `CustomData` `breachpoint:bought=true`), `net/OpenShopPayload.java`, `net/BuyPayload.java` (c→s `entryId`), `client/Keys.java` (B), `client/ShopScreen.java`.
- Modify: `match/MatchManager.java` (expose `boolean canBuy(ServerPlayer)`: phase BUY, or LIVE within first 15 s; inside own buy zone; alive).

**Screen:** left column = 8 category tabs; right = entries as rows (name, price, a TaCZ gun item icon rendered from a built stack); greyed with the reason when `ShopRules.check` fails on the client copy; money top right; click = buy; Esc closes. The server's answer (OK or the reason) shows as an action-bar message.

- [ ] **Step 1:** Add `ShopRulesTest` cases if any rule changed (none expected). Failing game test `buyAk47AsAttackerGivesGunAndAmmo` (money 2700 → 0, inventory has a TaCZ gun with gun id `tacz:ak47` and ≥60 ammo of its type) and `buyOutsideZoneRefused`.
- [ ] **Step 2:** FAIL → implement → PASS.
- [ ] **Step 3:** runClient: open with B during buy phase, buy a pistol, a vest, a smoke; try the defuse kit as attacker (greyed "Defenders only"). Screenshots of the shop and the gun in hand.
- [ ] **Step 4:** Commit `Breachpoint: buy menu`.

### Task 7: HUD and kill feed

**Files:**
- Create: `net/HudSyncPayload.java` (s→c every second and on change: phase, secondsLeft, round, scores per side, alive per side, own money, last change, own side, bomb planted site or none), `net/KillFeedPayload.java` (killer name, victim name, gun display name or "Grenade"/"Knife"/"Charge", headshot, killer side, victim side), `client/ClientState.java`, `client/HudOverlay.java` (registered with `RegisterGuiLayersEvent` above the hotbar), `client/KillFeed.java` (last 5 entries, 6 s each).
- Layout: top centre `[ATK 3]  1:42  [7 DEF]`, alive counts under each score as small squares; clock shows the charge icon (an item render of the Breach Charge) and red seconds when planted; bottom right `$ 2,450` and `+3,250` in green / `−300` in red for 3 s; buy phase banner "BUY PHASE — press B" centre-top under the clock.

- [ ] **Step 1:** Payload codec round-trip unit tests (StreamCodec on a `RegistryFriendlyByteBuf` built over `Unpooled.buffer()`): `hudSyncRoundTrip`, `killFeedRoundTrip`.
- [ ] **Step 2:** FAIL → implement → PASS.
- [ ] **Step 3:** runClient: HUD during buy, live and planted; a kill feed entry (kill a test zombie in dev with a gun: dev-only flag `breachpoint.solo` also feeds mob kills to the feed). Screenshots.
- [ ] **Step 4:** Commit `Breachpoint: HUD and kill feed`.

### Task 8: Breach Charge (plant and defuse) and Bomb mode

**Files:**
- Create: `bomb/BreachChargeItem.java` (use duration 80 ticks; only plants when `MatchManager` says the player is an attacker, alive, phase LIVE, standing inside a site box, on the ground; moving > 0.1 block cancels; on finish places `ChargeBlock` at feet, `payPlant`, `flow.onChange(PLANTED)`, broadcast "Charge planted at site A"), `bomb/ChargeBlock.java` + `ChargeBlockEntity.java` (counts down `bombSeconds`; beep `NOTE_BLOCK_PLING` every 20 ticks for the first 20 s, every 10 for the next 15, every 4 for the last 5; red particle at the top; on 0 → explosion visual (`EXPLOSION_EMITTER` particle + sound), damage: players ≤15 blocks killed, 15–25 linear damage 20→0, no block changes; → EXPLODED), defuse: holding use on the block (`useItemOn`/`useWithoutItem` starts; server tracks defuser, cancelled when they move >0.1, look away, or take damage; 200 ticks or 100 with kit; progress bar on the action bar; → DEFUSED), `bomb/DefuseKitItem.java` (plain item, kit flag), `bomb/BombService.java` (who carries, drop/pickup rules: `ItemEntity` pickup event cancelled for non-attackers; tossed outside bounds or on carrier disconnect/death → item at death spot, or at nearest attacker spawn if outside bounds), `mode/BombDefusalMode.java` (MC side: gives the charge to a random alive attacker at RoundStarted; removes the block and any charge items at RoundStarted and match end).
- Textures: 16×16 `breach_charge.png` (item), `charge_block` top/side (red/black device), `defuse_kit.png` — drawn with a small Python/PIL script committed in `breachpoint/tools/make_textures.py`.

- [ ] **Step 1: Failing game tests.** `plantOutsideSiteRefused`; `plantInSiteStartsBombClock` (phase PLANTED, secondsLeft 40, attackers +800 recorded on loss later); `defuseWithKitTakes5s`; `defuseCancelledByMoving`; `explosionKillsNearbyAndAttackersWin` (defender 10 blocks away dead, score ATTACKERS 1); `defenderCannotPickUpCharge`; `carrierLeavingDropsBomb`; `defuseBeatsExplosionSameTick` (defuse completes on the tick the timer hits 0 → DEFUSED).
- [ ] **Step 2:** FAIL → implement → PASS.
- [ ] **Step 3:** runClient (solo mode): plant at A, watch beeps and HUD, defuse with kit. Screenshots of planting progress, the planted charge, defuse progress.
- [ ] **Step 4:** Commit `Breachpoint: Breach Charge and bomb mode`.

### Task 9: Grenades

**Files:**
- Create: `grenade/GrenadeKind.java` (`FRAG`, `SMOKE`, `FLASH`), `grenade/GrenadeItem.java` (use = throw, velocity 1.2, cooldown 10 ticks, stack carries kind), `grenade/GrenadeEntity.java` (extends `ThrowableItemProjectile`; bounces with 0.4 restitution off blocks, stops on the ground; fuse: FRAG 40 ticks, FLASH 30 ticks, SMOKE starts when resting or after 60 ticks), textures for the three items.
- Effects:
  - FRAG: `level.explode(thrower, …, 0f, Level.ExplosionInteraction.NONE)` for the visual, damage per player = `20 * (1 - d/6)` for d<6, through a damage source attributed to the thrower (kill credit GRENADE).
  - SMOKE: 15 s; every 4 ticks spawn `CAMPFIRE_SIGNAL_SMOKE` particles filling radius 5; players whose eyes are inside get Blindness 2 s (refreshed); `MatchManager` hides name tags of players inside a smoke (send team-less name visibility via `Player#isInvisibleTo` override event? Use `RenderNameTagEvent` client-side with synced smoke positions in `HudSyncPayload` — add `List<Vec3> smokes`).
  - FLASH: for each player within 20 blocks with a clear line of sight (`level.clip` from eyes to the grenade), `dot = look · dirToFlash`; blindness ticks = `round(60 * clamp((dot+0.2)/1.2, 0, 1) * (1 - d/20))`; ≥10 ticks to count; Nausea not used.
- Carry limits enforced by `ShopRules` (1 frag, 1 smoke, 2 flash).

- [ ] **Step 1: Failing tests.** Pure: `core/FlashMathTest` for `static int flashTicks(double dot, double distance)` in `core/FlashMath.java` — `lookingStraightAtCloseIs60`, `lookingAwayIsZero` (dot −1 → 0), `farIsZero` (d 20 → 0), `sideOnIsPartial`. Game tests: `fragKillsWithinTwoBlocks`, `fragNoBlockDamage` (stone stays), `smokeBlindsInside`.
- [ ] **Step 2:** FAIL → implement → PASS.
- [ ] **Step 3:** runClient: throw each; screenshots of the smoke cloud from outside and the flash white-out.
- [ ] **Step 4:** Commit `Breachpoint: grenades`.

### Task 10: Template world (lobby + two arenas)

**Files:**
- Create: `world/tools/make_world.py`, `world/tools/test_make_world.py`, generated `world/datapack/breachpoint_build/` (`pack.mcmeta` format 48, `data/breachpoint_build/function/build.mcfunction` and per-arena functions).
- Arenas (original layouts, sandstone/terracotta "Dustline" and concrete/glass "Foundry"), each ~64×64 inside its own region far apart (Dustline at x 0, Foundry at x 1000, lobby at x −1000), built from a small Python description: rectangles of walls with heights, doorways, boxes for cover, two site areas marked with a coloured floor and a letter made of blocks, ramps. The script emits `/fill` lines (each ≤32,768 blocks, split otherwise) then `/bp arena …` lines with the same coordinates, and lobby: a room with three buttons running `/bp join attackers|defenders|auto` (command blocks under the floor), a sign board with how-to-play text, `/bp lobby set`.
- World settings: superflat void preset (`minecraft:the_void` layer), `doDaylightCycle false`, `doWeatherCycle false`, `doMobSpawning false`, `keepInventory false`, `announceAdvancements false`, peaceful difficulty off → `normal` (mobs don't spawn anyway), spawn in the lobby, the saved player at the lobby in Adventure mode.

- [ ] **Step 1:** Failing `test_make_world.py`: `test_fills_never_exceed_volume_limit`; `test_each_arena_gets_both_sites_spawns_buyzones_bounds`; `test_sites_inside_bounds`; `test_spawns_on_solid_floor` (block under each spawn is a filled block in the description); `test_output_is_deterministic`.
- [ ] **Step 2:** FAIL → implement → PASS (`python3 -m pytest world/tools`).
- [ ] **Step 3:** Run a dev server (`./gradlew runServer` from `breachpoint/` with TaCZ and the datapack in `run/world/datapacks`, world type void flat via `server.properties`), feed `function breachpoint_build:build` on stdin, check `/bp arena info dustline` and `foundry` say "Ready for bomb", stop. Then open the world once in runClient as the template player, stand in the lobby, save, quit. Zip to `world/forcedtemplateworld.zip` (folder inside the zip, `level.dat` present, no `session.lock`).
- [ ] **Step 4:** runClient with both mods and the zip in `config/`: Create New World → lobby; `/bp join attackers`, solo-mode `/bp start dustline` round flows. Screenshots of the lobby, both arenas from above, and site A.
- [ ] **Step 5:** Commit `Template world: lobby, Dustline and Foundry`.

### Task 11: Modpack, server pack, docs, release

**Files:**
- Create: `pack/tools/make_pack.py` (+ tests): builds `dist/Breachpoint-1.0.0.mrpack` — `modrinth.index.json` with `dependencies: {"minecraft":"1.21.1","neoforge":"21.1.268"}`, files: TaCZ (Modrinth version `ynVt8gti`, sha1/sha512 from the API at build time), Simple Voice Chat (latest NeoForge 1.21.1 release), Sodium (latest NeoForge 1.21.1 release, only if Step 2 passes) as `downloads` entries; our two jars and `config/forcedtemplateworld.zip` in `overrides/`; plus `dist/Breachpoint-server-1.0.0.zip` (mods without Sodium, `world/` unzipped from the template, `server.properties` with `allow-flight=true`, `spawn-protection=0`, `level-name=world`, `README.txt` with NeoForge installer steps).
- Create: `README.md` (what it is, install, how to play, commands, making your own arena, shop/economy config), `release-notes/breachpoint-1.0.0.md`, `release-notes/forced-template-world-2.0.0.md`, `CLAUDE.md`.
- `.github/workflows/release.yml`: on tag `v*`, build both mods, run unit tests, build packs, attach to a GitHub release.

- [ ] **Step 1:** `test_make_pack.py`: `test_index_has_neoforge_and_minecraft`; `test_overrides_contain_template_zip_and_our_jars`; `test_server_zip_has_no_client_only_mods` (Sodium excluded); `test_hashes_match_files`.
- [ ] **Step 2:** Sodium check: runClient with Sodium + TaCZ; aim down sights and fire an AK; if rendering breaks or crashes, drop Sodium from the pack and say so in the release notes.
- [ ] **Step 3:** FAIL → implement → PASS; build the packs; install the `.mrpack` into a clean instance folder (unpack + download) and launch once under Xvfb to the lobby. Screenshot.
- [ ] **Step 4:** Commit, push to `JLMJLMJLM14159/PvP-modpack` once the user has created it, tag `v1.0.0`, check the workflow passes and the release has both pack files.

---

## Not in this plan

Elimination mode (B). The seam it plugs into: a new `core/EliminationRules implements GameMode` (`usesBomb()=false`; elimination results only; TIME_EXPIRED → team with more alive wins, equal → defenders), a no-op MC side in `mode/`, and `"elimination"` accepted by `/bp start`. `ArenaRules` already skips sites when `usesBomb()` is false.
