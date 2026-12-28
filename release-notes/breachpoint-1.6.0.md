# Breachpoint 1.6.0

## New mode: deathmatch

Start it with `/bp start <arena> deathmatch [kills]`, for example `/bp start dustline deathmatch 30`. Without a number
the target is 50 kills.

- Every kill scores for your team. The first team to the kill target wins, or the team ahead after 15 minutes.
- Unlimited money: the whole buy menu is free and both teams can buy every gun. Buy in the 20 s buy phase, or any time
  you're back in your own spawn.
- Everyone starts with the most grenades they can carry: 1 frag, 1 smoke and 2 flashbangs.
- Keep inventory: when you die you keep everything and respawn at once in your spawn, with full health and ammo and
  2 seconds where you can't be hurt.
- Each kill refills your ammo, reloads your guns and gives back the grenades you've used.
- The top of the screen shows the kill target, and your money shows as ∞.

## Slower economy in the bomb mode

Money comes in about 25% slower, so a full buy usually needs a round win or two:

| | Before | Now |
|---|---|---|
| Round win | $3,250 | $2,400 |
| Win by the charge | $3,500 | $2,600 |
| Round loss | $1,400, +$500 a loss in a row, up to $3,400 | $1,100, +$400 a loss in a row, up to $2,700 |
| Planting (team / planter) | $800 / $300 | $600 / $200 |
| Kill rewards | pistol and rifle $300, SMG $600, shotgun $900, sniper $100, knife $1,500 | all 25% lower: $225, $450, $675, $75, $1,125 |

You still start with $800 and can hold up to $9,000. Prices are unchanged. If you had already changed
`config/breachpoint/economy.json`, your numbers are kept; a file that still has the old defaults is updated.

## Updating

The Breachpoint mod is now 1.4.0, so everyone needs pack 1.6.0 to play together. **No new world needed.**
