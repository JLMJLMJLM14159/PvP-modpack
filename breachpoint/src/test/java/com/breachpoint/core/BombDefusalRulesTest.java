package com.breachpoint.core;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class BombDefusalRulesTest {
    private final GameMode rules = new BombDefusalRules();

    private Optional<RoundResult> check(int atk, int def, boolean expired, BombState bomb) {
        return rules.check(new RoundSnapshot(atk, def, expired, bomb));
    }

    @Test void usesBomb() { assertTrue(rules.usesBomb()); assertEquals("bomb", rules.id()); }

    @Test void nothingHappensMidRound() { assertEquals(Optional.empty(), check(3, 3, false, BombState.NOT_PLANTED)); }

    @Test void defendersWinWhenAttackersDeadBeforePlant() {
        assertEquals(Optional.of(new RoundResult(Side.DEFENDERS, RoundEndReason.ATTACKERS_ELIMINATED)),
                check(0, 3, false, BombState.NOT_PLANTED));
    }

    @Test void plantedBombNeedsDefuseEvenIfAttackersDead() {
        assertEquals(Optional.empty(), check(0, 3, false, BombState.PLANTED));
    }

    @Test void attackersWinOnElimination() {
        assertEquals(Optional.of(new RoundResult(Side.ATTACKERS, RoundEndReason.DEFENDERS_ELIMINATED)),
                check(2, 0, false, BombState.NOT_PLANTED));
    }

    @Test void defendersDeadAfterPlantAttackersWin() {
        assertEquals(Optional.of(new RoundResult(Side.ATTACKERS, RoundEndReason.DEFENDERS_ELIMINATED)),
                check(1, 0, false, BombState.PLANTED));
    }

    @Test void timeOutWithoutPlantDefendersWin() {
        assertEquals(Optional.of(new RoundResult(Side.DEFENDERS, RoundEndReason.TIME_EXPIRED)),
                check(2, 2, true, BombState.NOT_PLANTED));
    }

    @Test void clockIgnoredOncePlanted() { assertEquals(Optional.empty(), check(2, 2, true, BombState.PLANTED)); }

    @Test void explosionAttackersWin() {
        assertEquals(Optional.of(new RoundResult(Side.ATTACKERS, RoundEndReason.BOMB_EXPLODED)),
                check(0, 2, false, BombState.EXPLODED));
    }

    @Test void defuseDefendersWin() {
        assertEquals(Optional.of(new RoundResult(Side.DEFENDERS, RoundEndReason.BOMB_DEFUSED)),
                check(2, 1, false, BombState.DEFUSED));
    }

    @Test void bothSidesDeadBeforePlantDefendersWin() {
        // e.g. a grenade kills the last of both teams in the same tick
        assertEquals(Optional.of(new RoundResult(Side.DEFENDERS, RoundEndReason.ATTACKERS_ELIMINATED)),
                check(0, 0, false, BombState.NOT_PLANTED));
    }
}
