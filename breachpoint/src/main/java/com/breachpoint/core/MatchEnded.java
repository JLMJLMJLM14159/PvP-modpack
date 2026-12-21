package com.breachpoint.core;

import java.util.Optional;

/** winner is empty for a draw. */
public record MatchEnded(Optional<Side> winner) implements FlowEvent {}
