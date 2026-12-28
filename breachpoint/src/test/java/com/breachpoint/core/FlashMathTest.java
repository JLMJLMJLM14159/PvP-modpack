package com.breachpoint.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FlashMathTest {
    @Test void lookingStraightAtCloseIs60() { assertEquals(60, FlashMath.flashTicks(1.0, 0)); }

    @Test void lookingAwayIsZero() { assertEquals(0, FlashMath.flashTicks(-1.0, 2)); }

    @Test void farIsZero() {
        assertEquals(0, FlashMath.flashTicks(1.0, 20));
        assertEquals(0, FlashMath.flashTicks(1.0, 35));
    }

    @Test void sideOnIsPartial() {
        // 60 * (0.5 + 0.2) / 1.2 * (1 - 4/20) = 28
        assertEquals(28, FlashMath.flashTicks(0.5, 4));
    }

    @Test void underTenTicksDoesNotCount() {
        // 60 * 0.2/1.2 * (1 - 2/20) = 9 -> too short to count
        assertEquals(0, FlashMath.flashTicks(0.0, 2));
    }

    @Test void aSphereOnTheLineBlocksIt() {
        assertTrue(FlashMath.segmentHitsSphere(0, 0, 0, 10, 0, 0, 5, 0.5, 0, 2));
        assertFalse(FlashMath.segmentHitsSphere(0, 0, 0, 10, 0, 0, 5, 3, 0, 2), "passes beside it");
        assertFalse(FlashMath.segmentHitsSphere(0, 0, 0, 10, 0, 0, 14, 0, 0, 2), "sphere beyond the end");
        assertTrue(FlashMath.segmentHitsSphere(0, 0, 0, 10, 0, 0, 0, 0, 0, 2), "starts inside it");
    }
}
