package com.breachpoint.core;

import java.util.Map;
import java.util.Optional;

/** What a player is carrying, as far as the shop cares. Guns are TaCZ gun ids. */
public record Loadout(Optional<String> primary, Optional<String> secondary, boolean vest, boolean helmet,
                      boolean defuseKit, Map<String, Integer> grenades) {
    public static Loadout empty() { return new Loadout(Optional.empty(), Optional.empty(), false, false, false, Map.of()); }
}
