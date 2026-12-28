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

    /** Whether the segment a→b passes through the sphere at c with radius r (a smoke between a flash and someone's eyes). */
    public static boolean segmentHitsSphere(double ax, double ay, double az, double bx, double by, double bz,
                                            double cx, double cy, double cz, double r) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double len2 = dx * dx + dy * dy + dz * dz;
        double t = len2 == 0 ? 0 : ((cx - ax) * dx + (cy - ay) * dy + (cz - az) * dz) / len2;
        t = Math.max(0, Math.min(1, t));
        double px = ax + t * dx - cx, py = ay + t * dy - cy, pz = az + t * dz - cz;
        return px * px + py * py + pz * pz <= r * r;
    }
}
