package com.breachpoint.core;

/** Something the match flow decided; the Minecraft side acts on these. */
public sealed interface FlowEvent permits RoundStarted, LivePhaseStarted, RoundEnded, HalfTime, MatchEnded {}
