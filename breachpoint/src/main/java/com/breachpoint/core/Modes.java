package com.breachpoint.core;

import java.util.List;
import java.util.Optional;

/** Every game mode. Elimination (mode B) is added here when it exists. */
public final class Modes {
    private static final List<GameMode> ALL = List.of(new BombDefusalRules());

    private Modes() {}

    public static List<GameMode> all() { return ALL; }

    public static Optional<GameMode> byId(String id) { return ALL.stream().filter(m -> m.id().equals(id)).findFirst(); }
}
