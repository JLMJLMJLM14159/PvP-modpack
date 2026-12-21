package com.breachpoint.mode;

import com.breachpoint.match.MatchManager;

/** The Minecraft half of a game mode: what happens around rounds besides the shared match loop. */
public interface ModeHooks {
    ModeHooks NONE = new ModeHooks() {};

    default void onRoundStart(MatchManager m) {}

    default void onRoundEnd(MatchManager m) {}

    default void onMatchEnd(MatchManager m) {}

    /** Called every server tick while the match runs. */
    default void tick(MatchManager m) {}
}
