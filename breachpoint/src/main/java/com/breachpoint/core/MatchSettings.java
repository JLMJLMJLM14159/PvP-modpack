package com.breachpoint.core;

/**
 * gunDamagePercent: how much of a TaCZ gun's damage a shot does to a player in a match (100 = TaCZ's own numbers).
 * killTarget and deathmatchMinutes are for deathmatch: first team to killTarget kills wins, or the leader when the clock runs out.
 */
public record MatchSettings(int buySeconds, int roundSeconds, int bombSeconds, int roundEndSeconds,
                            int roundsPerHalf, int roundsToWin, int gunDamagePercent, int killTarget, int deathmatchMinutes) {
    public static MatchSettings defaults() { return new MatchSettings(20, 115, 40, 5, 12, 13, 30, 50, 15); }

    public MatchSettings withKillTarget(int target) {
        return new MatchSettings(buySeconds, roundSeconds, bombSeconds, roundEndSeconds, roundsPerHalf, roundsToWin, gunDamagePercent, target, deathmatchMinutes);
    }
}
