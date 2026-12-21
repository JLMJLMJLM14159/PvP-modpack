package com.breachpoint.core;

import java.util.Optional;

/** Mode A: attackers plant at a site, defenders stop them or defuse. */
public final class BombDefusalRules implements GameMode {
    @Override public String id() { return "bomb"; }

    @Override public boolean usesBomb() { return true; }

    @Override
    public Optional<RoundResult> check(RoundSnapshot s) {
        switch (s.bomb()) {
            case EXPLODED: return result(Side.ATTACKERS, RoundEndReason.BOMB_EXPLODED);
            case DEFUSED: return result(Side.DEFENDERS, RoundEndReason.BOMB_DEFUSED);
            case PLANTED:
                // Attackers being dead no longer matters: the charge has to be defused.
                return s.defendersAlive() == 0 ? result(Side.ATTACKERS, RoundEndReason.DEFENDERS_ELIMINATED) : Optional.empty();
            default:
                if (s.attackersAlive() == 0) return result(Side.DEFENDERS, RoundEndReason.ATTACKERS_ELIMINATED);
                if (s.defendersAlive() == 0) return result(Side.ATTACKERS, RoundEndReason.DEFENDERS_ELIMINATED);
                if (s.clockExpired()) return result(Side.DEFENDERS, RoundEndReason.TIME_EXPIRED);
                return Optional.empty();
        }
    }

    private static Optional<RoundResult> result(Side winner, RoundEndReason reason) {
        return Optional.of(new RoundResult(winner, reason));
    }
}
