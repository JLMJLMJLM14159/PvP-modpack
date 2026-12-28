package com.breachpoint.core;

/** Uneven teams: the smaller side takes less damage from the other, so one player is worth two of a team twice its size. */
public final class Handicap {
    private Handicap() {}

    public static float damageTaken(int ownSize, int otherSize) {
        if (ownSize <= 0 || otherSize <= 0 || ownSize >= otherSize) return 1f;
        return (float) ownSize / otherSize;
    }

    public static int percent(int ownSize, int otherSize) {
        return Math.round(damageTaken(ownSize, otherSize) * 100);
    }
}
