package com.breachpoint.core;

import java.util.Set;

/** The parts of an arena that decide whether a match can be played on it. */
public record ArenaShape(int attackerSpawns, int defenderSpawns, Set<String> sites, Set<Side> buyZones, boolean hasBounds) {}
