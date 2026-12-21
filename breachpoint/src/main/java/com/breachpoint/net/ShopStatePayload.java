package com.breachpoint.net;

import com.breachpoint.Breachpoint;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * Server → client: everything the buy menu needs. shopJson is the shop list in shop.json's format;
 * side is "attackers", "defenders" or "" (not playing). open = open the menu if it isn't open already.
 */
public record ShopStatePayload(boolean open, String shopJson, int money, String side, boolean buyTime, boolean inZone, boolean alive,
                               String primary, String secondary, boolean vest, boolean helmet, boolean kit,
                               Map<String, Integer> grenades, String message) implements CustomPacketPayload {
    public static final Type<ShopStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Breachpoint.MOD_ID, "shop_state"));
    public static final StreamCodec<ByteBuf, ShopStatePayload> CODEC = StreamCodec.of(ShopStatePayload::write, ShopStatePayload::read);

    private static void write(ByteBuf b, ShopStatePayload p) {
        FriendlyByteBuf f = new FriendlyByteBuf(b);
        f.writeBoolean(p.open);
        f.writeUtf(p.shopJson, 1 << 20);
        f.writeVarInt(p.money);
        f.writeUtf(p.side);
        f.writeBoolean(p.buyTime);
        f.writeBoolean(p.inZone);
        f.writeBoolean(p.alive);
        f.writeUtf(p.primary);
        f.writeUtf(p.secondary);
        f.writeBoolean(p.vest);
        f.writeBoolean(p.helmet);
        f.writeBoolean(p.kit);
        f.writeMap(p.grenades, FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeVarInt);
        f.writeUtf(p.message);
    }

    private static ShopStatePayload read(ByteBuf b) {
        FriendlyByteBuf f = new FriendlyByteBuf(b);
        return new ShopStatePayload(f.readBoolean(), f.readUtf(1 << 20), f.readVarInt(), f.readUtf(), f.readBoolean(), f.readBoolean(),
                f.readBoolean(), f.readUtf(), f.readUtf(), f.readBoolean(), f.readBoolean(), f.readBoolean(),
                new HashMap<>(f.readMap(FriendlyByteBuf::readUtf, FriendlyByteBuf::readVarInt)), f.readUtf());
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
