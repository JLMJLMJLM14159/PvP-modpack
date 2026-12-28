package com.breachpoint.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class MatchFlowTest {
    static final RoundSnapshot FULL = new RoundSnapshot(2, 2, false, BombState.NOT_PLANTED);
    static final RoundSnapshot DEFENDERS_DEAD = new RoundSnapshot(2, 0, false, BombState.NOT_PLANTED);
    static final RoundSnapshot ATTACKERS_DEAD = new RoundSnapshot(0, 2, false, BombState.NOT_PLANTED);

    private MatchFlow started() {
        MatchFlow f = new MatchFlow(new BombDefusalRules(), MatchSettings.defaults());
        f.start(FULL);
        return f;
    }

    private static List<FlowEvent> ticks(MatchFlow f, int n) {
        List<FlowEvent> all = new ArrayList<>();
        for (int i = 0; i < n; i++) all.addAll(f.tickSecond(FULL));
        return all;
    }

    /** Plays one round from the buy phase to the next buy phase (or match end), won by the given current side. */
    private static List<FlowEvent> playRound(MatchFlow f, Side winner) {
        List<FlowEvent> all = new ArrayList<>(ticks(f, 20));
        all.addAll(f.onChange(winner == Side.ATTACKERS ? DEFENDERS_DEAD : ATTACKERS_DEAD));
        all.addAll(ticks(f, 5));
        return all;
    }

    @Test void defaults() {
        assertEquals(new MatchSettings(20, 115, 40, 5, 12, 13, 30, 50, 15), MatchSettings.defaults());
    }

    @Test void startGoesToBuyWith20s() {
        MatchFlow f = new MatchFlow(new BombDefusalRules(), MatchSettings.defaults());
        assertEquals(Phase.WAITING, f.phase());
        assertEquals(List.of(new RoundStarted(1)), f.start(FULL));
        assertEquals(Phase.BUY, f.phase());
        assertEquals(1, f.round());
        assertEquals(20, f.secondsLeft());
    }

    @Test void buyThenLiveAfter20Ticks() {
        MatchFlow f = started();
        assertTrue(ticks(f, 19).isEmpty());
        assertEquals(Phase.BUY, f.phase());
        assertEquals(List.of(new LivePhaseStarted(1)), f.tickSecond(FULL));
        assertEquals(Phase.LIVE, f.phase());
        assertEquals(115, f.secondsLeft());
    }

    @Test void roundEndsAfter5sStartsNextBuy() {
        MatchFlow f = started();
        ticks(f, 20);
        assertEquals(List.of(new RoundEnded(new RoundResult(Side.ATTACKERS, RoundEndReason.DEFENDERS_ELIMINATED), 1, 0)),
                f.onChange(DEFENDERS_DEAD));
        assertEquals(Phase.ROUND_END, f.phase());
        assertEquals(5, f.secondsLeft());
        assertTrue(ticks(f, 4).isEmpty());
        assertEquals(List.of(new RoundStarted(2)), f.tickSecond(FULL));
        assertEquals(Phase.BUY, f.phase());
        assertEquals(2, f.round());
    }

    @Test void clockRunningOutEndsRound() {
        MatchFlow f = started();
        ticks(f, 20 + 114);
        assertEquals(Phase.LIVE, f.phase());
        assertEquals(List.of(new RoundEnded(new RoundResult(Side.DEFENDERS, RoundEndReason.TIME_EXPIRED), 0, 1)),
                f.tickSecond(FULL));
    }

    @Test void plantSwitchesTo40sClock() {
        MatchFlow f = started();
        ticks(f, 30);
        assertTrue(f.onChange(new RoundSnapshot(2, 2, false, BombState.PLANTED)).isEmpty());
        assertEquals(Phase.PLANTED, f.phase());
        assertEquals(40, f.secondsLeft());
        // the bomb clock stops at 0 and waits for the bomb code to report the explosion
        for (int i = 0; i < 45; i++) assertTrue(f.tickSecond(new RoundSnapshot(2, 2, false, BombState.PLANTED)).isEmpty());
        assertEquals(0, f.secondsLeft());
        assertEquals(List.of(new RoundEnded(new RoundResult(Side.ATTACKERS, RoundEndReason.BOMB_EXPLODED), 1, 0)),
                f.onChange(new RoundSnapshot(2, 2, false, BombState.EXPLODED)));
    }

    @Test void changesIgnoredAfterRoundEnded() {
        MatchFlow f = started();
        ticks(f, 20);
        f.onChange(DEFENDERS_DEAD);
        assertTrue(f.onChange(ATTACKERS_DEAD).isEmpty());
        assertEquals(1, f.score(Side.ATTACKERS));
        assertEquals(0, f.score(Side.DEFENDERS));
    }

    @Test void halfTimeAfterRound12SwapsSides() {
        MatchFlow f = started();
        for (int r = 1; r < 12; r++) playRound(f, Side.ATTACKERS);
        List<FlowEvent> last = playRound(f, Side.ATTACKERS);
        assertEquals(List.of(new LivePhaseStarted(12),
                new RoundEnded(new RoundResult(Side.ATTACKERS, RoundEndReason.DEFENDERS_ELIMINATED), 12, 0),
                new HalfTime(), new RoundStarted(13)), last);
        assertTrue(f.sidesSwapped());
        // the team that won 12 rounds as attackers now plays defence
        assertEquals(12, f.score(Side.DEFENDERS));
        assertEquals(0, f.score(Side.ATTACKERS));
    }

    @Test void firstTo13Wins() {
        MatchFlow f = started();
        for (int r = 1; r <= 12; r++) playRound(f, Side.ATTACKERS);
        List<FlowEvent> last = playRound(f, Side.DEFENDERS); // same team, now defending
        assertEquals(new MatchEnded(Optional.of(Side.DEFENDERS)), last.get(last.size() - 1));
        assertEquals(Phase.MATCH_END, f.phase());
        assertEquals(Optional.of(Side.DEFENDERS), f.matchWinner());
        assertTrue(f.tickSecond(FULL).isEmpty());
    }

    @Test void twelveAllIsDraw() {
        MatchFlow f = started();
        for (int r = 1; r <= 12; r++) playRound(f, Side.ATTACKERS);   // team 1: 12
        List<FlowEvent> last = List.of();
        for (int r = 13; r <= 24; r++) last = playRound(f, Side.ATTACKERS); // team 2: 12
        assertEquals(new MatchEnded(Optional.empty()), last.get(last.size() - 1));
        assertEquals(Phase.MATCH_END, f.phase());
        assertEquals(Optional.empty(), f.matchWinner());
    }

    @Test void emptySideEndsMatch() {
        MatchFlow f = started();
        assertEquals(List.of(new MatchEnded(Optional.of(Side.ATTACKERS))), f.forfeit(Side.DEFENDERS));
        assertEquals(Phase.MATCH_END, f.phase());
    }

    @Test void startWithEmptySideEndsMatchAtOnce() {
        MatchFlow f = new MatchFlow(new BombDefusalRules(), MatchSettings.defaults());
        assertEquals(List.of(new MatchEnded(Optional.of(Side.DEFENDERS))), f.start(new RoundSnapshot(0, 1, false, BombState.NOT_PLANTED)));
    }

    // ---- deathmatch ----

    private static MatchFlow deathmatch(int target) {
        MatchFlow f = new MatchFlow(new DeathmatchRules(), MatchSettings.defaults().withKillTarget(target));
        f.start(FULL);
        ticks(f, 20);
        return f;
    }

    @Test void deathmatchIsOneLongRoundWithoutABomb() {
        DeathmatchRules r = new DeathmatchRules();
        assertEquals("deathmatch", r.id());
        assertFalse(r.usesBomb());
        assertFalse(r.rounds());
        assertTrue(new BombDefusalRules().rounds());
    }

    @Test void deathmatchGoesLiveWithAFifteenMinuteClock() {
        MatchFlow f = deathmatch(50);
        assertEquals(Phase.LIVE, f.phase());
        assertEquals(15 * 60, f.secondsLeft());
        assertEquals(50, f.killTarget());
    }

    @Test void deathmatchKillsScoreForTheKillersTeamAndEndAtTheTarget() {
        MatchFlow f = deathmatch(3);
        assertEquals(List.of(), f.onKill(Side.ATTACKERS));
        assertEquals(List.of(), f.onKill(Side.DEFENDERS));
        assertEquals(List.of(), f.onKill(Side.ATTACKERS));
        assertEquals(2, f.score(Side.ATTACKERS));
        assertEquals(1, f.score(Side.DEFENDERS));
        assertEquals(List.of(new MatchEnded(Optional.of(Side.ATTACKERS))), f.onKill(Side.ATTACKERS));
        assertEquals(Phase.MATCH_END, f.phase());
        assertEquals(List.of(), f.onKill(Side.DEFENDERS), "nothing counts after the end");
    }

    @Test void deathmatchIgnoresATeamBeingWipedOut() {
        MatchFlow f = deathmatch(3);
        assertEquals(List.of(), f.onChange(DEFENDERS_DEAD));
        assertEquals(List.of(), f.onChange(ATTACKERS_DEAD));
        assertEquals(Phase.LIVE, f.phase());
    }

    @Test void deathmatchKillsOnlyCountOnceLive() {
        MatchFlow f = new MatchFlow(new DeathmatchRules(), MatchSettings.defaults().withKillTarget(1));
        f.start(FULL);
        assertEquals(List.of(), f.onKill(Side.ATTACKERS));
        assertEquals(0, f.score(Side.ATTACKERS));
    }

    @Test void deathmatchClockRunningOutGivesTheLeaderTheWin() {
        MatchFlow f = deathmatch(50);
        f.onKill(Side.DEFENDERS);
        List<FlowEvent> out = ticks(f, 15 * 60);
        assertEquals(List.of(new MatchEnded(Optional.of(Side.DEFENDERS))), out);
    }

    @Test void deathmatchTiedAtTheClockIsADraw() {
        MatchFlow f = deathmatch(50);
        f.onKill(Side.DEFENDERS);
        f.onKill(Side.ATTACKERS);
        assertEquals(List.of(new MatchEnded(Optional.empty())), ticks(f, 15 * 60));
    }

    @Test void killsDoNothingInBombMode() {
        MatchFlow f = started();
        ticks(f, 20);
        assertEquals(List.of(), f.onKill(Side.ATTACKERS));
        assertEquals(0, f.score(Side.ATTACKERS));
    }
}
