package com.breachpoint.core;

public record RoundEnded(RoundResult result, int attackersScore, int defendersScore) implements FlowEvent {}
