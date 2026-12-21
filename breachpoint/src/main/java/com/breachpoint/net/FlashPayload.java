package com.breachpoint.net;

import com.breachpoint.Breachpoint;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server → client: a flashbang caught you; white out the screen for this many ticks. */
public record FlashPayload(int ticks) implements CustomPacketPayload {
    public static final Type<FlashPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Breachpoint.MOD_ID, "flash"));
    public static final StreamCodec<ByteBuf, FlashPayload> CODEC = ByteBufCodecs.VAR_INT.map(FlashPayload::new, FlashPayload::ticks);

    @Override public Type<FlashPayload> type() { return TYPE; }
}
