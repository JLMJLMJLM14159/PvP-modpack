package com.breachpoint.core;

import java.util.Optional;

/** The rules half of a game mode: decides when a round is over and who won. */
public interface GameMode {
    /** "bomb", later "elimination". */
    String id();

    /** Whether rounds have a bomb (and arenas need sites). */
    boolean usesBomb();

    Optional<RoundResult> check(RoundSnapshot s);
}
