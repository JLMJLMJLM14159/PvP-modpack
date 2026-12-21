package com.breachpoint.grenade;

import java.util.Optional;

/** The three grenades. id matches the shop entry's itemId ("frag", "smoke", "flash"). */
public enum GrenadeKind {
    FRAG("frag", "Frag Grenade"),
    SMOKE("smoke", "Smoke Grenade"),
    FLASH("flash", "Flashbang");

    public final String id, displayName;

    GrenadeKind(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public static Optional<GrenadeKind> byId(String id) {
        for (GrenadeKind k : values()) if (k.id.equals(id)) return Optional.of(k);
        return Optional.empty();
    }
}
