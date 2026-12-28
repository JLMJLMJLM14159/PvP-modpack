package com.breachpoint.gametest;

import com.breachpoint.Breachpoint;
import com.breachpoint.core.Side;
import com.breachpoint.match.MatchManager;
import com.breachpoint.match.Teams;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

import static com.breachpoint.gametest.MatchGameTests.*;

/** 2 v 1: the lone defender takes half damage, the attackers full damage. */
@GameTestHolder(Breachpoint.MOD_ID)
@PrefixGameTestTemplate(false)
public class HandicapGameTests {
    static float hit(GameTestHelper h, ServerPlayer from, ServerPlayer to, float amount) {
        to.invulnerableTime = 0;
        float before = to.getHealth();
        to.hurt(h.getLevel().damageSources().playerAttack(from), amount);
        return before - to.getHealth();
    }

    @GameTest(template = "arena16", batch = "bp_handicap")
    public static void outnumberedSideTakesLessDamage(GameTestHelper h) {
        ServerPlayer a1 = TestPlayers.join(h, "a1"), a2 = TestPlayers.join(h, "a2"), d = TestPlayers.join(h, "d");
        Teams.put(a1, Side.ATTACKERS);
        Teams.put(a2, Side.ATTACKERS);
        Teams.put(d, Side.DEFENDERS);
        h.getLevel().getServer().setPvpAllowed(true);
        Optional<String> err = MatchManager.start(h.getLevel().getServer(), arena(h), BOMB, false);
        try {
            check(err.isEmpty(), "start: " + err);
            seconds(MatchManager.get().orElseThrow(), 20);
            eq(4f, hit(h, a1, d, 8f), "the lone defender takes half");
            eq(8f, hit(h, d, a1, 8f), "an attacker takes it all");
        } finally {
            cleanup(h, a1, a2, d);
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_handicap_even")
    public static void evenTeamsTakeFullDamage(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            eq(8f, hit(h, s.atk(), s.def(), 8f), "1 v 1: full damage");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }
}
