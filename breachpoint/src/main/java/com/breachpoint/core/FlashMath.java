package com.breachpoint.core;

/** How long a flashbang blinds someone. */
public final class FlashMath {
    private FlashMath() {}

    public static final double RANGE = 20;
    public static final int MAX_TICKS = 60, MIN_TICKS = 10;

    /**
     * dot: how directly the player looks at the flash (1 = straight at it, -1 = away); distance in blocks.
     * Returns blindness ticks, or 0 when it would be under half a second.
     */
    public static int flashTicks(double dot, double distance) {
        if (distance >= RANGE) return 0;
        double facing = Math.max(0, Math.min(1, (dot + 0.2) / 1.2));
        int ticks = (int) Math.round(MAX_TICKS * facing * (1 - distance / RANGE));
        return ticks >= MIN_TICKS ? ticks : 0;
    }
}
