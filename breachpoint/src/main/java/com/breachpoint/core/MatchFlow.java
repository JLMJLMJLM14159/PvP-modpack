package com.breachpoint.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Phases, clocks and score of one match. Fed once a second and on every change (death, plant, defuse,
 * explosion); returns what happened. Scores belong to teams: team 0 starts as attackers.
 */
public final class MatchFlow {
    private final GameMode mode;
    private final MatchSettings s;
    private Phase phase = Phase.WAITING;
    private int round;
    private int secondsLeft;
    private final int[] teamScore = new int[2];
    private Optional<Side> winner = Optional.empty();

    public MatchFlow(GameMode mode, MatchSettings settings) {
        this.mode = mode;
        this.s = settings;
    }

    public List<FlowEvent> start(RoundSnapshot snap) {
        if (snap.attackersAlive() == 0) return forfeit(Side.ATTACKERS);
        if (snap.defendersAlive() == 0) return forfeit(Side.DEFENDERS);
        return List.of(beginRound(1));
    }

    /** A side has no players left: the other side wins the match. */
    public List<FlowEvent> forfeit(Side empty) {
        if (phase == Phase.MATCH_END) return List.of();
        return List.of(endMatch(Optional.of(empty.other())));
    }

    public List<FlowEvent> tickSecond(RoundSnapshot snap) {
        List<FlowEvent> out = new ArrayList<>();
        switch (phase) {
            case BUY -> {
                if (--secondsLeft <= 0) {
                    phase = Phase.LIVE;
                    secondsLeft = mode.rounds() ? s.roundSeconds() : s.deathmatchMinutes() * 60;
                    out.add(new LivePhaseStarted(round));
                }
            }
            case LIVE -> {
                if (--secondsLeft <= 0 && !mode.rounds()) {
                    int a = teamScore[0], b = teamScore[1];
                    out.add(endMatch(a == b ? Optional.empty() : Optional.of(sideOf(a > b ? 0 : 1))));
                } else if (secondsLeft <= 0) {
                    secondsLeft = 0;
                    out.addAll(onChange(new RoundSnapshot(snap.attackersAlive(), snap.defendersAlive(), true, snap.bomb())));
                }
            }
            case PLANTED -> secondsLeft = Math.max(0, secondsLeft - 1);
            case ROUND_END -> {
                if (--secondsLeft <= 0) out.addAll(afterRound());
            }
            default -> { }
        }
        return out;
    }

    public List<FlowEvent> onChange(RoundSnapshot snap) {
        if (!mode.rounds()) return List.of(); // deathmatch: kills score, a wiped-out team just respawns
        if (phase != Phase.BUY && phase != Phase.LIVE && phase != Phase.PLANTED) return List.of();
        if (phase == Phase.LIVE && snap.bomb() == BombState.PLANTED) {
            phase = Phase.PLANTED;
            secondsLeft = s.bombSeconds();
        }
        Optional<RoundResult> result = mode.check(snap);
        if (result.isEmpty()) return List.of();
        teamScore[teamOf(result.get().winner())]++;
        phase = Phase.ROUND_END;
        secondsLeft = s.roundEndSeconds();
        return List.of(new RoundEnded(result.get(), score(Side.ATTACKERS), score(Side.DEFENDERS)));
    }

    private List<FlowEvent> afterRound() {
        int a = teamScore[0], b = teamScore[1];
        if (a >= s.roundsToWin() || b >= s.roundsToWin()) {
            return List.of(endMatch(Optional.of(sideOf(a > b ? 0 : 1))));
        }
        if (round >= s.roundsPerHalf() * 2) return List.of(endMatch(Optional.empty()));
        if (round == s.roundsPerHalf()) return List.of(new HalfTime(), beginRound(round + 1));
        return List.of(beginRound(round + 1));
    }

    private FlowEvent beginRound(int n) {
        round = n;
        phase = Phase.BUY;
        secondsLeft = s.buySeconds();
        return new RoundStarted(n);
    }

    private FlowEvent endMatch(Optional<Side> w) {
        phase = Phase.MATCH_END;
        secondsLeft = 0;
        winner = w;
        return new MatchEnded(w);
    }

    /** Deathmatch: a player on this side got a kill. */
    public List<FlowEvent> onKill(Side killer) {
        if (mode.rounds() || phase != Phase.LIVE) return List.of();
        if (++teamScore[teamOf(killer)] < s.killTarget()) return List.of();
        return List.of(endMatch(Optional.of(killer)));
    }

    public int killTarget() { return s.killTarget(); }

    public boolean sidesSwapped() { return round > s.roundsPerHalf(); }

    /** Which team (0 started as attackers) currently plays the given side. */
    private int teamOf(Side side) {
        boolean team0Attacks = !sidesSwapped();
        return (side == Side.ATTACKERS) == team0Attacks ? 0 : 1;
    }

    private Side sideOf(int team) { return teamOf(Side.ATTACKERS) == team ? Side.ATTACKERS : Side.DEFENDERS; }

    public int score(Side side) { return teamScore[teamOf(side)]; }
    public Phase phase() { return phase; }
    public int round() { return round; }
    public int secondsLeft() { return secondsLeft; }
    public Optional<Side> matchWinner() { return winner; }
    public GameMode mode() { return mode; }
    public MatchSettings settings() { return s; }
}
