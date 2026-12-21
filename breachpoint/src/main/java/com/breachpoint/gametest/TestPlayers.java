package com.breachpoint.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.network.registration.ChannelAttributes;

import java.util.HashSet;
import java.util.UUID;

/** Fake players that are really on the server (in the player list), with their own names. */
final class TestPlayers {
    private static int next;

    /** A fake client "listens" on every mod channel, so mods (TaCZ, us) can send it their packets. */
    private static final class AllChannels extends HashSet<ResourceLocation> {
        @Override public boolean contains(Object o) { return true; }
    }

    private TestPlayers() {}

    static ServerPlayer join(GameTestHelper h, String prefix) {
        String name = prefix + (next++);
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override public boolean isSpectator() { return gameMode.getGameModeForPlayer() == GameType.SPECTATOR; }
            @Override public boolean isCreative() { return false; }
        };
        Connection c = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(c);
        channel.attr(ChannelAttributes.ADHOC_CHANNELS).set(new AllChannels());
        h.getLevel().getServer().getPlayerList().placeNewPlayer(c, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        noSpawnProtection(p);
        return p;
    }

    /** Real players lose the 3 s spawn protection by ticking; fake ones don't tick, so take it away here. */
    private static void noSpawnProtection(ServerPlayer p) {
        try {
            var f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            f.setAccessible(true);
            f.setInt(p, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void leave(ServerPlayer p) {
        p.getServer().getPlayerList().remove(p);
    }
}
