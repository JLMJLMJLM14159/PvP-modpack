package com.breachpoint.core;

import java.util.Optional;

/** Deathmatch: no rounds and no bomb; kills score for the team, first to the kill target wins. */
public final class DeathmatchRules implements GameMode {
    @Override public String id() { return "deathmatch"; }

    @Override public boolean usesBomb() { return false; }

    @Override public boolean rounds() { return false; }

    @Override public Optional<RoundResult> check(RoundSnapshot s) { return Optional.empty(); }
}
