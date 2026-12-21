package com.breachpoint.core;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ArenaValidationTest {
    static final ArenaShape READY = new ArenaShape(5, 5, Set.of("A", "B"), Set.of(Side.ATTACKERS, Side.DEFENDERS), true);
    static final GameMode BOMB = new BombDefusalRules();
    static final GameMode NO_BOMB = new GameMode() {
        public String id() { return "elimination"; }
        public boolean usesBomb() { return false; }
        public Optional<RoundResult> check(RoundSnapshot s) { return Optional.empty(); }
    };

    @Test void readyArenaHasNoProblems() { assertEquals(List.of(), ArenaRules.problems(READY, BOMB)); }

    @Test void bombNeedsBothSites() {
        assertEquals(List.of("No site B (/bp arena site <name> B <from> <to>)"),
                ArenaRules.problems(new ArenaShape(5, 5, Set.of("A"), READY.buyZones(), true), BOMB));
    }

    @Test void needsSpawnEachSide() {
        assertEquals(List.of("No attacker spawns (/bp arena spawn <name> attackers)"),
                ArenaRules.problems(new ArenaShape(0, 1, READY.sites(), READY.buyZones(), true), BOMB));
    }

    @Test void needsBuyZones() {
        assertEquals(List.of("No defender buy zone (/bp arena buyzone <name> defenders <from> <to>)"),
                ArenaRules.problems(new ArenaShape(1, 1, READY.sites(), Set.of(Side.ATTACKERS), true), BOMB));
    }

    @Test void needsBounds() {
        assertEquals(List.of("No bounds (/bp arena bounds <name> <from> <to>)"),
                ArenaRules.problems(new ArenaShape(1, 1, READY.sites(), READY.buyZones(), false), BOMB));
    }

    @Test void eliminationIgnoresSites() {
        assertEquals(List.of(), ArenaRules.problems(new ArenaShape(1, 1, Set.of(), READY.buyZones(), true), NO_BOMB));
    }

    @Test void listsEveryProblem() {
        assertEquals(7, ArenaRules.problems(new ArenaShape(0, 0, Set.of(), Set.of(), false), BOMB).size());
    }
}
