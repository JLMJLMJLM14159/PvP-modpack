package com.breachpoint.net;

import com.breachpoint.Breachpoint;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client → server: buy one shop entry. */
public record BuyPayload(String entryId) implements CustomPacketPayload {
    public static final Type<BuyPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Breachpoint.MOD_ID, "buy"));
    public static final StreamCodec<ByteBuf, BuyPayload> CODEC = ByteBufCodecs.STRING_UTF8.map(BuyPayload::new, BuyPayload::entryId);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
