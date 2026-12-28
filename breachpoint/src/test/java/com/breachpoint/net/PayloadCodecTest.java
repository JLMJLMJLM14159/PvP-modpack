package com.breachpoint.net;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PayloadCodecTest {
    private static RegistryFriendlyByteBuf buf() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
    }

    @Test
    void hudSyncRoundTrip() {
        HudSyncPayload p = new HudSyncPayload(true, "PLANTED", 37, 14, 7, 6, 3, 5, 2, 5, 2450, -300, 12, "attackers", "B", 50,
                List.of(new HudSyncPayload.Smoke(10.5, 64, -3.25, 5f), new HudSyncPayload.Smoke(-1, 70, 2, 5f)));
        var b = buf();
        HudSyncPayload.CODEC.encode(b, p);
        assertEquals(p, HudSyncPayload.CODEC.decode(b));
        assertEquals(0, b.readableBytes());
    }

    @Test
    void hudSyncEmptyRoundTrip() {
        var b = buf();
        HudSyncPayload.CODEC.encode(b, HudSyncPayload.NONE);
        assertEquals(HudSyncPayload.NONE, HudSyncPayload.CODEC.decode(b));
    }

    @Test
    void killFeedRoundTrip() {
        KillFeedPayload p = new KillFeedPayload("Alex", "Steve", "AK-47", true, "attackers", "defenders");
        var b = buf();
        KillFeedPayload.CODEC.encode(b, p);
        assertEquals(p, KillFeedPayload.CODEC.decode(b));
        KillFeedPayload none = new KillFeedPayload("", "Steve", "fell out of the arena", false, "", "defenders");
        KillFeedPayload.CODEC.encode(b, none);
        assertEquals(none, KillFeedPayload.CODEC.decode(b));
    }
}
