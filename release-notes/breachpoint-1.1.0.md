# Breachpoint 1.1.0

Performance mods added to the pack. Gameplay is unchanged (the Breachpoint mod is still 1.0.0).

- **Lithium** 0.15.4: faster server ticks (singleplayer too).
- **FerriteCore** 7.0.3: less memory.
- **ModernFix** 5.28.0: faster start-up, less memory.
- **ImmediatelyFast** 1.6.15 (client): faster HUD, text and entity rendering.
- **EntityCulling** 1.12.3 (client): players and items hidden behind walls aren't drawn.
- **BadOptimizations** 3.0.1 (client): small rendering optimisations.

All were tested with Timeless and Classics Zero: the HUD, buy menu, guns, smoke and flashbang work, and all 38 game
tests pass with the server-side ones loaded. Their default settings are used.

The server pack's `download-mods.sh` / `download-mods.bat` now also fetch Lithium, FerriteCore and ModernFix.

Existing worlds keep working; no new world needed.
