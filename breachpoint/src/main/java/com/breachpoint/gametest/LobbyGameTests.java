package com.breachpoint.gametest;

import com.breachpoint.Breachpoint;
import com.breachpoint.arena.ArenaStore;
import com.breachpoint.arena.Spawn;
import com.breachpoint.match.Lobby;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.breachpoint.gametest.MatchGameTests.eq;

@GameTestHolder(Breachpoint.MOD_ID)
@PrefixGameTestTemplate(false)
public class LobbyGameTests {
    /** Runs body with a lobby set inside the test area, then puts the world's lobby back. */
    static void withLobby(GameTestHelper h, Spawn lobby, Runnable body) {
        ArenaStore store = ArenaStore.get(h.getLevel().getServer());
        Spawn before = store.lobby().orElse(null);
        store.setLobby(lobby);
        try {
            body.run();
        } finally {
            store.setLobby(before);
        }
    }

    @GameTest(template = "arena16", batch = "lobby_first")
    public static void firstLoginGoesToLobbyFacingTheSigns(GameTestHelper h) {
        Spawn lobby = new Spawn(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 2, 8))), 180);
        withLobby(h, lobby, () -> {
            ServerPlayer p = TestPlayers.join(h, "new"); // joining fires the login event
            eq(lobby.pos(), p.position(), "position");
            eq(180f, p.getYRot(), "yaw");
        });
        h.succeed();
    }

    @GameTest(template = "arena16", batch = "lobby_second")
    public static void laterLoginsStayWhereTheyLeft(GameTestHelper h) {
        Spawn lobby = new Spawn(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 2, 8))), 180);
        withLobby(h, lobby, () -> {
            ServerPlayer p = TestPlayers.join(h, "back");
            Vec3 elsewhere = lobby.pos().add(3, 0, 0);
            p.teleportTo(h.getLevel(), elsewhere.x, elsewhere.y, elsewhere.z, 0, 0);
            Lobby.onLogin(p);
            eq(elsewhere, p.position(), "position");
        });
        h.succeed();
    }
}
