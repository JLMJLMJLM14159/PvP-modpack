package com.breachpoint.core;

import java.util.Optional;

/** The rules half of a game mode: decides when a round is over and who won. */
public interface GameMode {
    /** "bomb" or "deathmatch". */
    String id();

    /** Whether rounds have a bomb (and arenas need sites). */
    boolean usesBomb();

    Optional<RoundResult> check(RoundSnapshot s);

    /** Whether the match is played in rounds (false: one long round scored by kills, with respawns). */
    default boolean rounds() { return true; }
}
