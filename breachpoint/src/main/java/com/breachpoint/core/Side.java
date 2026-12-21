package com.breachpoint.core;

public enum Side {
    ATTACKERS, DEFENDERS;

    public Side other() { return this == ATTACKERS ? DEFENDERS : ATTACKERS; }
}
