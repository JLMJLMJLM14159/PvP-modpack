package com.breachpoint.net;

import com.breachpoint.Breachpoint;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server → client: one kill feed line. killer is "" when nobody gets the kill; then weapon says how they died.
 * Sides are "attackers", "defenders" or "".
 */
public record KillFeedPayload(String killer, String victim, String weapon, boolean headshot, String killerSide, String victimSide)
        implements CustomPacketPayload {
    public static final Type<KillFeedPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Breachpoint.MOD_ID, "kill"));
    public static final StreamCodec<ByteBuf, KillFeedPayload> CODEC = StreamCodec.of((b, p) -> {
        FriendlyByteBuf f = new FriendlyByteBuf(b);
        f.writeUtf(p.killer);
        f.writeUtf(p.victim);
        f.writeUtf(p.weapon);
        f.writeBoolean(p.headshot);
        f.writeUtf(p.killerSide);
        f.writeUtf(p.victimSide);
    }, b -> {
        FriendlyByteBuf f = new FriendlyByteBuf(b);
        return new KillFeedPayload(f.readUtf(), f.readUtf(), f.readUtf(), f.readBoolean(), f.readUtf(), f.readUtf());
    });

    @Override public Type<KillFeedPayload> type() { return TYPE; }
}
