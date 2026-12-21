package com.breachpoint.gametest;

import com.breachpoint.Breachpoint;
import com.breachpoint.arena.Arena;
import com.breachpoint.arena.Box;
import com.breachpoint.arena.Spawn;
import com.breachpoint.core.*;
import com.breachpoint.match.KillCredit;
import com.breachpoint.match.MatchManager;
import com.breachpoint.match.PlayerRules;
import com.breachpoint.match.Teams;
import com.breachpoint.shop.GunItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

/** One match per server, so every test runs in its own batch (batches run one after another). */
@GameTestHolder(Breachpoint.MOD_ID)
@PrefixGameTestTemplate(false)
public class MatchGameTests {
    static final GameMode BOMB = new BombDefusalRules();

    static Arena arena(GameTestHelper h) {
        Arena a = new Arena("test");
        a.spawns.get(Side.ATTACKERS).add(new Spawn(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 1, 2))), 0));
        a.spawns.get(Side.DEFENDERS).add(new Spawn(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(13, 1, 13))), 180));
        a.buyZones.put(Side.ATTACKERS, Box.of(h.absolutePos(new BlockPos(0, 1, 0)), h.absolutePos(new BlockPos(4, 4, 4))));
        a.buyZones.put(Side.DEFENDERS, Box.of(h.absolutePos(new BlockPos(11, 1, 11)), h.absolutePos(new BlockPos(15, 4, 15))));
        a.sites.put("A", Box.of(h.absolutePos(new BlockPos(11, 1, 0)), h.absolutePos(new BlockPos(15, 3, 4))));
        a.sites.put("B", Box.of(h.absolutePos(new BlockPos(0, 1, 11)), h.absolutePos(new BlockPos(4, 3, 15))));
        a.bounds = Box.of(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(15, 8, 15)));
        return a;
    }

    record Setup(ServerPlayer atk, ServerPlayer def, MatchManager m) {}

    static Setup startMatch(GameTestHelper h) {
        ServerPlayer atk = TestPlayers.join(h, "atk");
        ServerPlayer def = TestPlayers.join(h, "def");
        Teams.put(atk, Side.ATTACKERS);
        Teams.put(def, Side.DEFENDERS);
        h.getLevel().getServer().setPvpAllowed(true); // a PvP server; the game test server has it off
        Optional<String> err = MatchManager.start(h.getLevel().getServer(), arena(h), BOMB, false);
        if (err.isPresent()) throw new AssertionError("start failed: " + err.get());
        return new Setup(atk, def, MatchManager.get().orElseThrow());
    }

    /** Runs a test body on a Peaceful server (common for PvP servers: no mobs), then puts the difficulty back. */
    static void peaceful(GameTestHelper h, Runnable body) {
        var server = h.getLevel().getServer();
        var before = server.getWorldData().getDifficulty();
        server.setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
        try {
            body.run();
        } finally {
            server.setDifficulty(before, true);
        }
    }

    static void cleanup(GameTestHelper h, ServerPlayer... players) {
        MatchManager.get().ifPresent(MatchManager::stop);
        for (ServerPlayer p : players) {
            Teams.remove(p);
            if (h.getLevel().getServer().getPlayerList().getPlayer(p.getUUID()) != null) TestPlayers.leave(p);
        }
    }

    static void seconds(MatchManager m, int n) { for (int i = 0; i < n * 20; i++) m.tick(); }

    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    static void eq(Object want, Object got, String what) {
        if (!java.util.Objects.equals(want, got)) throw new AssertionError(what + ": expected " + want + " but was " + got);
    }

    @GameTest(template = "arena16", batch = "bp_start_refused")
    public static void startRefusedWithEmptySide(GameTestHelper h) {
        ServerPlayer atk = TestPlayers.join(h, "atk");
        Teams.put(atk, Side.ATTACKERS);
        Optional<String> err = MatchManager.start(h.getLevel().getServer(), arena(h), BOMB, false);
        try {
            check(err.isPresent() && err.get().startsWith("Both teams"), "start should be refused, got " + err);
            check(MatchManager.get().isEmpty(), "no match should run");
        } finally {
            cleanup(h, atk);
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_round_start")
    public static void roundStartTeleportsAndFreezes(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            eq(Phase.BUY, s.m().flow.phase(), "phase");
            check(s.atk().blockPosition().equals(h.absolutePos(new BlockPos(2, 1, 2))), "attacker at spawn, was " + s.atk().blockPosition());
            check(s.def().blockPosition().equals(h.absolutePos(new BlockPos(13, 1, 13))), "defender at spawn");
            check(PlayerRules.isFrozen(s.atk()) && PlayerRules.isFrozen(s.def()), "frozen in buy phase");
            eq(GameType.ADVENTURE, s.atk().gameMode.getGameModeForPlayer(), "game mode");
            check(s.atk().getInventory().items.stream().anyMatch(GunItems::isKnife), "has a knife");
            eq(Optional.of("tacz:glock_17"), s.atk().getInventory().items.stream().filter(GunItems::isGun).findFirst().flatMap(GunItems::gunId), "attacker pistol");
            eq(Optional.of("tacz:p320"), s.def().getInventory().items.stream().filter(GunItems::isGun).findFirst().flatMap(GunItems::gunId), "defender pistol");
            seconds(s.m(), 20);
            eq(Phase.LIVE, s.m().flow.phase(), "live after 20 s");
            check(!PlayerRules.isFrozen(s.atk()), "unfrozen when live");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_last_defender")
    public static void killingLastDefenderEndsRoundForAttackers(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            s.m().onDeath(s.def(), new KillCredit.Hit(s.atk().getUUID(), WeaponCategory.RIFLE, Component.literal("AK-47"), true, 0));
            eq(Phase.ROUND_END, s.m().flow.phase(), "phase");
            eq(1, s.m().flow.score(Side.ATTACKERS), "attacker score");
            eq(800 + 300 + 3250, s.m().economy.money(s.atk().getUUID()), "attacker money");
            eq(800 + 1400, s.m().economy.money(s.def().getUUID()), "defender money");
            eq(GameType.SPECTATOR, s.def().gameMode.getGameModeForPlayer(), "dead defender spectates");
            check(s.def().getInventory().isEmpty(), "dead defender's inventory cleared");
            seconds(s.m(), 5);
            eq(2, s.m().flow.round(), "next round");
            eq(GameType.ADVENTURE, s.def().gameMode.getGameModeForPlayer(), "defender plays again");
            check(s.def().getInventory().items.stream().anyMatch(GunItems::isGun), "defender gets a pistol again");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_disconnect")
    public static void disconnectCountsAsDeathAndRoundEnds(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            TestPlayers.leave(s.def());
            eq(Phase.ROUND_END, s.m().flow.phase(), "round ends when the last defender leaves");
            eq(1, s.m().flow.score(Side.ATTACKERS), "attacker score");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_void")
    public static void voidDeathCounts(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            BlockPos out = h.absolutePos(new BlockPos(8, -20, 8));
            s.def().teleportTo(h.getLevel(), out.getX(), out.getY(), out.getZ(), 0, 0);
            s.m().tick();
            check(!s.m().isAlive(s.def().getUUID()), "defender outside the bounds is dead");
            eq(Phase.ROUND_END, s.m().flow.phase(), "round over");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_empty_side")
    public static void emptySideEndsMatch(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            TestPlayers.leave(s.def());
            seconds(s.m(), 5); // the next round can't start without defenders
            check(MatchManager.get().isEmpty(), "match over");
            eq(Phase.MATCH_END, s.m().flow.phase(), "phase");
            eq(Optional.of(Side.ATTACKERS), s.m().flow.matchWinner(), "winner");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "bp_gun_kill")
    public static void realDeathIsCaughtAndCredited(GameTestHelper h) {
        Setup s = startMatch(h);
        try {
            seconds(s.m(), 20);
            s.m().credit.record(s.def().getUUID(), new KillCredit.Hit(s.atk().getUUID(), WeaponCategory.SMG, Component.literal("MP5"), false, h.getLevel().getGameTime()));
            s.def().hurt(h.getLevel().damageSources().genericKill(), 1000f); // bypasses the just-joined grace period
            check(s.def().isAlive(), "the player is not really killed");
            eq(0, s.def().getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.DEATHS)), "no vanilla death happened");
            check(!s.m().isAlive(s.def().getUUID()), "but counts as dead");
            eq(800 + 600 + 3250, s.m().economy.money(s.atk().getUUID()), "SMG kill reward credited to the last attacker");
        } finally {
            cleanup(h, s.atk(), s.def());
        }
        h.succeed();
    }
}
