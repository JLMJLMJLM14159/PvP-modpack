package com.breachpoint.net;

import com.breachpoint.Breachpoint;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client → server: the player pressed the buy key. */
public record OpenShopRequest() implements CustomPacketPayload {
    public static final Type<OpenShopRequest> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Breachpoint.MOD_ID, "open_shop"));
    public static final StreamCodec<ByteBuf, OpenShopRequest> CODEC = StreamCodec.unit(new OpenShopRequest());

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
