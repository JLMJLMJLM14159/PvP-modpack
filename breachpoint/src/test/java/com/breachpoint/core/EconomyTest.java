package com.breachpoint.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class EconomyTest {
    static final UUID A1 = new UUID(0, 1), A2 = new UUID(0, 2), D1 = new UUID(0, 3), D2 = new UUID(0, 4);
    static final Map<UUID, Side> SIDES = Map.of(A1, Side.ATTACKERS, A2, Side.ATTACKERS, D1, Side.DEFENDERS, D2, Side.DEFENDERS);
    static final Set<UUID> ALL = SIDES.keySet();
    Economy e;

    @BeforeEach void setUp() {
        e = new Economy(EconomySettings.defaults());
        e.resetHalf(ALL);
    }

    private void zeroAll() { for (UUID p : ALL) e.spend(p, e.money(p)); }

    private RoundResult win(Side s, RoundEndReason r) { return new RoundResult(s, r); }

    @Test void changeCounterCountsEveryAddEvenSameAmount() {
        int c0 = e.changes(A1);
        e.payKill(A1, WeaponCategory.RIFLE);
        e.payKill(A1, WeaponCategory.RIFLE);
        assertEquals(c0 + 2, e.changes(A1));
        assertEquals(300, e.lastChange(A1));
        e.spend(A1, 100);
        assertEquals(c0 + 3, e.changes(A1));
    }

    @Test void startIs800() { for (UUID p : ALL) assertEquals(800, e.money(p)); }

    @Test void unknownPlayerHasZero() { assertEquals(0, e.money(new UUID(9, 9))); }

    @Test void capAt9000() {
        e.add(A1, 20000);
        assertEquals(9000, e.money(A1));
    }

    @Test void winByEliminationPays3250() {
        zeroAll();
        e.payRound(win(Side.ATTACKERS, RoundEndReason.DEFENDERS_ELIMINATED), SIDES, Set.of(A1), false);
        assertEquals(3250, e.money(A1));
        assertEquals(3250, e.money(A2));
    }

    @Test void winByDefusePays3500() {
        zeroAll();
        e.payRound(win(Side.DEFENDERS, RoundEndReason.BOMB_DEFUSED), SIDES, Set.of(D1), true);
        assertEquals(3500, e.money(D1));
    }

    @Test void winByExplosionPays3500() {
        zeroAll();
        e.payRound(win(Side.ATTACKERS, RoundEndReason.BOMB_EXPLODED), SIDES, Set.of(), true);
        assertEquals(3500, e.money(A2));
    }

    @Test void lossBonusGrows1400_1900_2400_2900_3400_3400() {
        int[] expected = {1400, 1900, 2400, 2900, 3400, 3400};
        for (int want : expected) {
            zeroAll();
            e.payRound(win(Side.ATTACKERS, RoundEndReason.DEFENDERS_ELIMINATED), SIDES, Set.of(), false);
            assertEquals(want, e.money(D1));
        }
        assertEquals(6, e.lossStreak(Side.DEFENDERS));
    }

    @Test void winResetsLossStreak() {
        e.payRound(win(Side.ATTACKERS, RoundEndReason.DEFENDERS_ELIMINATED), SIDES, Set.of(), false);
        e.payRound(win(Side.ATTACKERS, RoundEndReason.DEFENDERS_ELIMINATED), SIDES, Set.of(), false);
        e.payRound(win(Side.DEFENDERS, RoundEndReason.ATTACKERS_ELIMINATED), SIDES, Set.of(), false);
        assertEquals(0, e.lossStreak(Side.DEFENDERS));
        assertEquals(1, e.lossStreak(Side.ATTACKERS));
    }

    @Test void attackersSurvivingTimeoutGetNothing() {
        zeroAll();
        e.payRound(win(Side.DEFENDERS, RoundEndReason.TIME_EXPIRED), SIDES, Set.of(A1, D1), false);
        assertEquals(0, e.money(A1));
        assertEquals(1400, e.money(A2));
    }

    @Test void plantBonusToAttackersOnLoss() {
        zeroAll();
        e.payRound(win(Side.DEFENDERS, RoundEndReason.BOMB_DEFUSED), SIDES, Set.of(D1), true);
        assertEquals(1400 + 800, e.money(A1));
        assertEquals(1400 + 800, e.money(A2));
    }

    @Test void planterGets300() {
        zeroAll();
        e.payPlant(A1);
        assertEquals(300, e.money(A1));
    }

    @Test void killRewardsByCategory() {
        zeroAll();
        e.payKill(A1, WeaponCategory.SMG);
        assertEquals(600, e.money(A1));
        e.payKill(A1, WeaponCategory.SNIPER);
        assertEquals(700, e.money(A1));
        e.payKill(A1, WeaponCategory.MELEE);
        assertEquals(2200, e.money(A1));
        e.payKill(A1, WeaponCategory.SHOTGUN);
        assertEquals(3100, e.money(A1));
    }

    @Test void teamKillNeverBelowZero() {
        e.spend(A1, 700);
        e.payTeamKill(A1);
        assertEquals(0, e.money(A1));
        e.add(A2, 0);
        e.payTeamKill(A2);
        assertEquals(500, e.money(A2));
    }

    @Test void spendExactlyAllMoneyLeavesZero() {
        assertTrue(e.spend(A1, 800));
        assertEquals(0, e.money(A1));
    }

    @Test void spendTooMuchChangesNothing() {
        assertFalse(e.spend(A1, 801));
        assertEquals(800, e.money(A1));
    }

    @Test void lastChangeRecordsLatest() {
        e.payKill(A1, WeaponCategory.RIFLE);
        assertEquals(300, e.lastChange(A1));
        e.spend(A1, 200);
        assertEquals(-200, e.lastChange(A1));
        e.add(A1, 20000);
        assertEquals(9000 - 900, e.lastChange(A1)); // capped: only what was actually added
    }

    @Test void resetHalfRestoresStartAndStreaks() {
        e.add(A1, 5000);
        e.payRound(win(Side.ATTACKERS, RoundEndReason.DEFENDERS_ELIMINATED), SIDES, Set.of(), false);
        e.resetHalf(ALL);
        assertEquals(800, e.money(A1));
        assertEquals(0, e.lossStreak(Side.DEFENDERS));
    }
}
