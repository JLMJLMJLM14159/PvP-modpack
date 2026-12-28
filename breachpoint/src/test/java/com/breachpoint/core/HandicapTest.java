package com.breachpoint.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HandicapTest {
    @Test void evenTeamsTakeFullDamage() {
        assertEquals(1f, Handicap.damageTaken(3, 3));
        assertEquals(1f, Handicap.damageTaken(1, 1));
    }

    @Test void theSmallerTeamTakesLessInProportion() {
        assertEquals(0.5f, Handicap.damageTaken(1, 2), 1e-6);
        assertEquals(2f / 3f, Handicap.damageTaken(2, 3), 1e-6);
        assertEquals(0.25f, Handicap.damageTaken(1, 4), 1e-6);
    }

    @Test void theBiggerTeamIsNotHelped() {
        assertEquals(1f, Handicap.damageTaken(2, 1));
        assertEquals(1f, Handicap.damageTaken(5, 1));
    }

    @Test void anEmptySideChangesNothing() {
        assertEquals(1f, Handicap.damageTaken(0, 2));
        assertEquals(1f, Handicap.damageTaken(2, 0));
    }

    @Test void percentForMessages() {
        assertEquals(50, Handicap.percent(1, 2));
        assertEquals(67, Handicap.percent(2, 3));
        assertEquals(100, Handicap.percent(3, 3));
    }
}
