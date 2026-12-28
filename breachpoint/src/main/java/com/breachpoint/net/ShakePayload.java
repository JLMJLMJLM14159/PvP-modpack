package com.breachpoint.net;

import com.breachpoint.Breachpoint;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server → client: shake the camera (a frag going off nearby). strength 0..1. */
public record ShakePayload(float strength) implements CustomPacketPayload {
    public static final Type<ShakePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Breachpoint.MOD_ID, "shake"));
    public static final StreamCodec<ByteBuf, ShakePayload> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, ShakePayload::strength, ShakePayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
