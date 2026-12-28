package com.breachpoint.net;

import com.breachpoint.Breachpoint;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Server → client, every second and on every change: what the HUD shows. active=false clears the HUD.
 * phase is a core Phase name; side is "attackers", "defenders" or "" (spectating); bombSite is "" unless planted.
 * killTarget is 0 in round modes; in deathmatch the scores are team kills and money is unlimited.
 * changeId goes up on every money change, so the client can flash the same amount twice in a row.
 */
public record HudSyncPayload(boolean active, String phase, int seconds, int round, int atkScore, int defScore,
                             int atkAlive, int atkTotal, int defAlive, int defTotal,
                             int money, int lastChange, int changeId, String side, String bombSite, int killTarget,
                             List<Smoke> smokes) implements CustomPacketPayload {
    public record Smoke(double x, double y, double z, float radius) {}

    public static final HudSyncPayload NONE = new HudSyncPayload(false, "", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "", "", 0, List.of());
    public static final Type<HudSyncPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Breachpoint.MOD_ID, "hud"));
    public static final StreamCodec<ByteBuf, HudSyncPayload> CODEC = StreamCodec.of(HudSyncPayload::write, HudSyncPayload::read);

    private static void write(ByteBuf b, HudSyncPayload p) {
        FriendlyByteBuf f = new FriendlyByteBuf(b);
        f.writeBoolean(p.active);
        f.writeUtf(p.phase);
        f.writeVarInt(p.seconds);
        f.writeVarInt(p.round);
        f.writeVarInt(p.atkScore);
        f.writeVarInt(p.defScore);
        f.writeVarInt(p.atkAlive);
        f.writeVarInt(p.atkTotal);
        f.writeVarInt(p.defAlive);
        f.writeVarInt(p.defTotal);
        f.writeVarInt(p.money);
        f.writeInt(p.lastChange);
        f.writeVarInt(p.changeId);
        f.writeUtf(p.side);
        f.writeUtf(p.bombSite);
        f.writeVarInt(p.killTarget);
        f.writeCollection(p.smokes, (buf, s) -> {
            buf.writeDouble(s.x());
            buf.writeDouble(s.y());
            buf.writeDouble(s.z());
            buf.writeFloat(s.radius());
        });
    }

    private static HudSyncPayload read(ByteBuf b) {
        FriendlyByteBuf f = new FriendlyByteBuf(b);
        return new HudSyncPayload(f.readBoolean(), f.readUtf(), f.readVarInt(), f.readVarInt(), f.readVarInt(), f.readVarInt(),
                f.readVarInt(), f.readVarInt(), f.readVarInt(), f.readVarInt(),
                f.readVarInt(), f.readInt(), f.readVarInt(), f.readUtf(), f.readUtf(), f.readVarInt(),
                List.copyOf(f.readList(buf -> new Smoke(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat()))));
    }

    @Override public Type<HudSyncPayload> type() { return TYPE; }
}
