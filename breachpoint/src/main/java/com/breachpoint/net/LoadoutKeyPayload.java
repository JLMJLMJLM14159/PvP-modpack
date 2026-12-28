package com.breachpoint.net;

import com.breachpoint.Breachpoint;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client → server: a loadout key went down (or up, for the bomb key). key: one of the constants below. */
public record LoadoutKeyPayload(int key, boolean down) implements CustomPacketPayload {
    public static final int PICKUP = 0, FRAG = 1, SMOKE = 2, FLASH = 3, BOMB = 4, DROP = 5;
    public static final Type<LoadoutKeyPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Breachpoint.MOD_ID, "loadout_key"));
    public static final StreamCodec<ByteBuf, LoadoutKeyPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LoadoutKeyPayload::key, ByteBufCodecs.BOOL, LoadoutKeyPayload::down, LoadoutKeyPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
