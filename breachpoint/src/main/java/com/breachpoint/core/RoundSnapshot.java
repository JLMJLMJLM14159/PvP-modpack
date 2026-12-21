package com.breachpoint.core;

/** What the round looks like right now, as far as deciding a winner goes. */
public record RoundSnapshot(int attackersAlive, int defendersAlive, boolean clockExpired, BombState bomb) {}
