package com.breachpoint.core;

/** gunDamagePercent: how much of a TaCZ gun's damage a shot does to a player in a match (100 = TaCZ's own numbers). */
public record MatchSettings(int buySeconds, int roundSeconds, int bombSeconds, int roundEndSeconds,
                            int roundsPerHalf, int roundsToWin, int gunDamagePercent) {
    public static MatchSettings defaults() { return new MatchSettings(20, 115, 40, 5, 12, 13, 30); }
}
