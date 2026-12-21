package com.breachpoint.core;

public record MatchSettings(int buySeconds, int roundSeconds, int bombSeconds, int roundEndSeconds,
                            int roundsPerHalf, int roundsToWin) {
    public static MatchSettings defaults() { return new MatchSettings(20, 115, 40, 5, 12, 13); }
}
