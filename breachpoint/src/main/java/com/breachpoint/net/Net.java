package com.breachpoint.net;

import com.breachpoint.config.BpConfig;
import com.breachpoint.core.Loadout;
import com.breachpoint.core.PurchaseResult;
import com.breachpoint.core.Side;
import com.breachpoint.match.MatchManager;
import com.breachpoint.shop.ShopService;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.Locale;

/** Our packets. Every one is optional, so players without the mod can still join a server. */
public final class Net {
    private Net() {}

    /** Client-side handlers, set by the client setup (a dedicated server never has them). */
    public static java.util.function.Consumer<ShopStatePayload> onShopState = p -> {};

    public static void register(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar("1").optional();
        r.playToServer(OpenShopRequest.TYPE, OpenShopRequest.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) sendShopState(sp, true, "");
        });
        r.playToServer(BuyPayload.TYPE, BuyPayload.CODEC, (p, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                PurchaseResult res = ShopService.buy(sp, p.entryId());
                sendShopState(sp, false, ShopService.describe(res).getString());
            }
        });
        r.playToServer(LoadoutKeyPayload.TYPE, LoadoutKeyPayload.CODEC, (p, ctx) -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            java.util.Optional<String> why = switch (p.key()) {
                case LoadoutKeyPayload.PICKUP -> com.breachpoint.match.WeaponPickup.tryPickup(sp);
                case LoadoutKeyPayload.FRAG -> com.breachpoint.grenade.GrenadeItem.throwFrom(sp, com.breachpoint.grenade.GrenadeKind.FRAG);
                case LoadoutKeyPayload.SMOKE -> com.breachpoint.grenade.GrenadeItem.throwFrom(sp, com.breachpoint.grenade.GrenadeKind.SMOKE);
                case LoadoutKeyPayload.FLASH -> com.breachpoint.grenade.GrenadeItem.throwFrom(sp, com.breachpoint.grenade.GrenadeKind.FLASH);
                case LoadoutKeyPayload.BOMB -> { com.breachpoint.bomb.BombService.bombKey(sp, p.down()); yield java.util.Optional.<String>empty(); }
                case LoadoutKeyPayload.DROP -> com.breachpoint.match.WeaponPickup.dropHeld(sp);
                default -> java.util.Optional.<String>empty();
            };
            why.filter(w -> !w.isEmpty()).ifPresent(w -> sp.displayClientMessage(net.minecraft.network.chat.Component.literal(w)
                    .withStyle(net.minecraft.ChatFormatting.YELLOW), true));
        });
        r.playToClient(ShopStatePayload.TYPE, ShopStatePayload.CODEC, (p, ctx) -> onShopState.accept(p));
        HudNet.register(r);
    }

    public static void send(ServerPlayer p, CustomPacketPayload payload) {
        if (p.connection != null && p.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(p, payload);
    }

    public static void sendShopState(ServerPlayer p, boolean open, String message) {
        var m = MatchManager.get();
        if (m.isEmpty() || m.get().sideOf(p.getUUID()).isEmpty()) {
            if (open) p.displayClientMessage(net.minecraft.network.chat.Component.literal("The buy menu opens during a match"), true);
            return;
        }
        MatchManager mm = m.get();
        Side side = mm.sideOf(p.getUUID()).get();
        Loadout l = ShopService.loadout(p);
        send(p, new ShopStatePayload(open, BpConfig.shopJsonString(ShopService.entries()), mm.economy.money(p.getUUID()),
                side.name().toLowerCase(Locale.ROOT), mm.isBuyTime(), mm.inBuyZone(p), mm.isAlive(p.getUUID()),
                l.primary().orElse(""), l.secondary().orElse(""), l.vest(), l.helmet(), l.defuseKit(),
                new java.util.HashMap<>(l.grenades()), message));
    }
}
