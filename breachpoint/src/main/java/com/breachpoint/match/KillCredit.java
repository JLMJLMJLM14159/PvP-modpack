package com.breachpoint.match;

import com.breachpoint.core.WeaponCategory;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Who last hurt each player, with what, and when. A death within 5 seconds of the last hit by another player is
 * credited to them (so a fall or the void after a hit still counts).
 */
public final class KillCredit {
    public static final long WINDOW_TICKS = 100;

    public record Hit(UUID attacker, WeaponCategory category, Component weapon, boolean headshot, long gameTime) {}

    private final Map<UUID, Hit> last = new HashMap<>();

    public void record(UUID victim, Hit hit) {
        if (!hit.attacker().equals(victim)) last.put(victim, hit);
    }

    public Optional<Hit> creditFor(UUID victim, long now) {
        Hit h = last.remove(victim);
        if (h == null || now - h.gameTime() > WINDOW_TICKS) return Optional.empty();
        return Optional.of(h);
    }

    public void clear() { last.clear(); }

    /** Forgets who last hit this player (they respawned). */
    public void forget(UUID victim) { last.remove(victim); }
}
